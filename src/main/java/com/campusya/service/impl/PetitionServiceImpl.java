package com.campusya.service.impl;

import com.campusya.domain.enums.PetitionCategory;
import com.campusya.domain.enums.PetitionStatus;
import com.campusya.domain.enums.Role;
import com.campusya.domain.petition.Petition;
import com.campusya.domain.petition.PetitionImage;
import com.campusya.domain.petition.Signature;
import com.campusya.domain.user.User;
import com.campusya.dto.petition.PetitionAnswerRequestDto;
import com.campusya.dto.petition.PetitionCreateRequestDto;
import com.campusya.dto.petition.PetitionResponseDto;
import com.campusya.dto.petition.SignatureCreateRequestDto;
import com.campusya.repository.petition.PetitionRepository;
import com.campusya.repository.petition.SignatureRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.AiService;
import com.campusya.service.PetitionService;
import com.campusya.service.S3UploadService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PetitionServiceImpl implements PetitionService {

    private final PetitionRepository petitionRepository;
    private final SignatureRepository signatureRepository;
    private final UserRepository userRepository;
    private final S3UploadService s3UploadService;
    private final AiService aiService;

    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
    }

    @Override
    @Transactional
    public void createPetition(PetitionCreateRequestDto dto, List<MultipartFile> images) throws IOException {
        User user = getCurrentUser();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime endDate = now.plusDays(30);

        Petition petition = Petition.builder()
                .campus(user.getCampus())
                .user(user)
                .title(dto.title())
                .content(dto.content())
                .category(dto.category())
                .startDate(now)
                .endDate(endDate)
                .build();

        if (images != null && !images.isEmpty()) {
            AtomicInteger imageOrder = new AtomicInteger(0);
            for (MultipartFile file : images) {
                if (!file.isEmpty()) {
                    String imageUrl = s3UploadService.uploadFile(file, "petition");
                    PetitionImage petitionImage = PetitionImage.builder()
                            .petition(petition)
                            .imageUrl(imageUrl)
                            .imageOrder(imageOrder.getAndIncrement())
                            .build();
                    petition.getImages().add(petitionImage);
                }
            }
        }
        
        petitionRepository.save(petition);

        // 2. 임베딩 생성 (즉시 실행)
        try {
            String textToEmbed = "제목: " + dto.title() + "\n내용: " + dto.content();
            List<Double> vector = aiService.generateEmbedding(textToEmbed);
            if (vector != null) {
                petition.updateEmbedding(vector); 
            }
        } catch (Exception e) {
            log.error("청원 임베딩 생성 실패 (ID: {}): {}", petition.getId(), e.getMessage());
            // 임베딩 실패해도 청원 등록은 성공 처리
        }
    }

    @Override
    public Page<PetitionResponseDto> getPetitions(PetitionStatus status, PetitionCategory category, String query, Pageable pageable) {
        User user = getCurrentUser();
        Long campusId = user.getCampus().getId();
        List<Long> targetCampusIds = Collections.singletonList(campusId);

        Page<Petition> petitions;

        if (query != null && !query.isBlank()) {
            petitions = petitionRepository.searchPetitions(targetCampusIds, query, status, category, pageable);
        } else {
            if (status != null && category != null) {
                petitions = petitionRepository.findAllByCampusIdInAndStatusAndCategory(targetCampusIds, status, category, pageable);
            } else if (status != null) {
                petitions = petitionRepository.findAllByCampusIdInAndStatus(targetCampusIds, status, pageable);
            } else if (category != null) {
                petitions = petitionRepository.findAllByCampusIdInAndCategory(targetCampusIds, category, pageable);
            } else {
                petitions = petitionRepository.findAllByCampusIdIn(targetCampusIds, pageable);
            }
        }
        return petitions.map(PetitionResponseDto::fromForList);
    }

    @Override
    @Transactional
    public PetitionResponseDto getPetitionDetail(Long petitionId) {
        User user = getCurrentUser();
        Petition petition = petitionRepository.findById(petitionId)
                .orElseThrow(() -> new IllegalArgumentException("해당 청원을 찾을 수 없습니다."));

        if (!petition.getCampus().getId().equals(user.getCampus().getId())) {
            throw new AccessDeniedException("타 캠퍼스의 청원은 조회할 수 없습니다.");
        }

        petitionRepository.incrementViewCount(petitionId);
        // refresh
        petition = petitionRepository.findById(petitionId).orElseThrow();
        
        boolean isAgreed = signatureRepository.existsByPetitionAndUser(petition, user);
        boolean isMine = petition.getUser().getId().equals(user.getId());
        
        return PetitionResponseDto.fromForDetail(petition, isAgreed, null, isMine);
    }
    
    @Override
    @Transactional
    public void signPetition(Long petitionId, SignatureCreateRequestDto dto) {
        User user = getCurrentUser();
        Petition petition = petitionRepository.findById(petitionId)
                .orElseThrow(() -> new IllegalArgumentException("해당 청원을 찾을 수 없습니다."));

        if (!petition.getCampus().getId().equals(user.getCampus().getId())) {
            throw new AccessDeniedException("타 캠퍼스의 청원에는 동의할 수 없습니다.");
        }

        // ONGOING(진행중) 또는 WAITING(답변대기) 상태일 때만 서명 가능
        if (petition.getStatus() != PetitionStatus.ONGOING && petition.getStatus() != PetitionStatus.WAITING) {
            throw new IllegalArgumentException("진행 중이거나 답변 대기 중인 청원에만 동의할 수 있습니다.");
        }

        if (signatureRepository.existsByPetitionAndUser(petition, user)) {
            throw new IllegalArgumentException("이미 동의한 청원입니다.");
        }

        Signature signature = Signature.builder()
                .petition(petition)
                .user(user)
                .message(dto.message())
                .build();
        signatureRepository.save(signature);

        petitionRepository.incrementSignatureCount(petitionId);
    }

    // 👇 [추가] 공식 답변 등록 로직
    @Override
    @Transactional
    public void answerPetition(Long petitionId, PetitionAnswerRequestDto dto) {
        User user = getCurrentUser();

        // 1. 권한 체크 (학생회 또는 관리자)
        if (user.getRole() != Role.ADMIN && user.getRole() != Role.STUDENT_COUNCIL) {
            throw new AccessDeniedException("공식 답변을 등록할 권한이 없습니다.");
        }

        Petition petition = petitionRepository.findById(petitionId)
                .orElseThrow(() -> new IllegalArgumentException("해당 청원을 찾을 수 없습니다."));

        // 2. 상태 체크 (이미 답변 완료된 경우 중복 등록 방지)
        if (petition.getStatus() == PetitionStatus.ANSWERED) {
            throw new IllegalArgumentException("이미 답변이 등록된 청원입니다. 수정 기능을 이용해주세요.");
        }

        // 3. 답변 등록 (엔티티 메서드 호출 -> 상태 ANSWERED 변경, 시간 기록)
        petition.registerAnswer(dto.answerContent(), user);
        log.info("청원 답변 등록 완료 (ID: {}, 답변자: {})", petitionId, user.getNickname());
    }

    // 👇 [추가] 공식 답변 수정 로직
    @Override
    @Transactional
    public void updatePetitionAnswer(Long petitionId, PetitionAnswerRequestDto dto) {
        User user = getCurrentUser();

        // 1. 권한 체크 (학생회 또는 관리자) - 작성자 본인이 아니더라도 같은 권한이면 수정 가능
        if (user.getRole() != Role.ADMIN && user.getRole() != Role.STUDENT_COUNCIL) {
            throw new AccessDeniedException("답변을 수정할 권한이 없습니다.");
        }

        Petition petition = petitionRepository.findById(petitionId)
                .orElseThrow(() -> new IllegalArgumentException("해당 청원을 찾을 수 없습니다."));

        if (petition.getStatus() != PetitionStatus.ANSWERED) {
            throw new IllegalArgumentException("등록된 답변이 없습니다.");
        }

        // 2. 답변 수정 (엔티티 메서드 호출 -> 내용 변경, 수정 시간 기록)
        petition.updateAnswer(dto.answerContent(), user);
        log.info("청원 답변 수정 완료 (ID: {}, 수정자: {})", petitionId, user.getNickname());
    }
}