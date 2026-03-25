package com.campusya.service.impl;

import com.campusya.domain.enums.AiSourceType;
import com.campusya.domain.enums.PetitionCategory;
import com.campusya.domain.enums.PetitionStatus;
import com.campusya.domain.enums.Role;
import com.campusya.domain.petition.Petition;
import com.campusya.domain.petition.PetitionImage;
import com.campusya.domain.petition.Signature;
import com.campusya.domain.user.User;
import com.campusya.dto.petition.*;
import com.campusya.repository.ai.DocumentChunkRepository;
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
    private final DocumentChunkRepository documentChunkRepository; // 🔴 신규 주입
    private final AiService aiService;

    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email).orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
    }

    @Override
    @Transactional
    public Long createPetition(PetitionCreateRequestDto dto, List<MultipartFile> images) throws IOException {
        User user = getCurrentUser();

        if (user.getStudentIdImageUrl() == null) {
            throw new AccessDeniedException("청원 작성을 위해 모바일 학생증 등록이 필요합니다.");
        }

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
                .authorStudentIdImageUrl(user.getStudentIdImageUrl())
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
        
        petitionRepository.save(petition); // save 호출 시 ID 생성됨

        // 🔴 [핵심 변경] 청크 단위로 쪼개어 임베딩 저장
        try {
            String textToEmbed = "제목: " + dto.title() + "\n내용: " + dto.content();
            List<String> chunks = aiService.chunkText(textToEmbed, 400);
            int idx = 1;
            for (String chunk : chunks) {
                List<Double> vector = aiService.generateEmbedding(chunk);
                if (vector != null) {
                    documentChunkRepository.insertChunk(
                        AiSourceType.PETITION, 
                        petition.getId(), 
                        user.getCampus().getId(), 
                        idx++, 
                        chunk, 
                        vector.toString()
                    );
                }
            }
        } catch (Exception e) {
            log.error("Embedding Error", e);
        }

        return petition.getId(); 
    }

    // ... (이하 조회 로직 및 서명 로직은 100% 동일하게 유지됨) ...

    @Override
    public Page<PetitionResponseDto> getPetitions(PetitionStatus status, PetitionCategory category, String query, Pageable pageable) {
        User user = getCurrentUser();
        List<Long> campusIds = Collections.singletonList(user.getCampus().getId());
        
        Page<Petition> result;
        if(query != null && !query.isBlank()) {
            result = petitionRepository.searchPetitions(campusIds, query, status, category, pageable);
        } else if (status != null && category != null) {
            result = petitionRepository.findAllByCampusIdInAndStatusAndCategory(campusIds, status, category, pageable);
        } else if (status != null) {
            result = petitionRepository.findAllByCampusIdInAndStatus(campusIds, status, pageable);
        } else if (category != null) {
            result = petitionRepository.findAllByCampusIdInAndCategory(campusIds, category, pageable);
        } else {
            result = petitionRepository.findAllByCampusIdIn(campusIds, pageable);
        }
        return result.map(PetitionResponseDto::fromForList);
    }

    @Override
    @Transactional
    public PetitionResponseDto getPetitionDetail(Long petitionId) {
        User user = getCurrentUser();
        Petition petition = petitionRepository.findById(petitionId).orElseThrow(() -> new IllegalArgumentException("해당 청원을 찾을 수 없습니다."));

        if (!petition.getCampus().getId().equals(user.getCampus().getId())) throw new AccessDeniedException("타 캠퍼스의 청원은 조회할 수 없습니다.");

        petitionRepository.incrementViewCount(petitionId);
        petition = petitionRepository.findById(petitionId).orElseThrow();
        
        boolean isAgreed = signatureRepository.existsByPetitionAndUser(petition, user);
        boolean isMine = petition.getUser().getId().equals(user.getId());
        
        return PetitionResponseDto.fromForDetail(petition, isAgreed, null, isMine);
    }

    @Override
    @Transactional
    public void signPetition(Long petitionId, SignatureCreateRequestDto dto) {
        User user = getCurrentUser();

        if (user.getStudentIdImageUrl() == null) {
            throw new AccessDeniedException("청원 동의를 위해 모바일 학생증 등록이 필요합니다.");
        }
        
        Petition petition = petitionRepository.findById(petitionId).orElseThrow(() -> new IllegalArgumentException("해당 청원을 찾을 수 없습니다."));

        if (!petition.getCampus().getId().equals(user.getCampus().getId())) throw new AccessDeniedException("타 캠퍼스의 청원에는 동의할 수 없습니다.");
        if (petition.getStatus() != PetitionStatus.ONGOING && petition.getStatus() != PetitionStatus.WAITING) throw new IllegalArgumentException("진행 중이거나 답변 대기 중인 청원에만 동의할 수 있습니다.");
        if (signatureRepository.existsByPetitionAndUser(petition, user)) throw new IllegalArgumentException("이미 동의한 청원입니다.");

        Signature signature = Signature.builder()
                .petition(petition)
                .user(user)
                .message(dto.message())
                .isPublic(dto.isPublic())
                .signerStudentIdImageUrl(user.getStudentIdImageUrl()) // 👈 [신규 추가]
                .build();
                
        signatureRepository.save(signature);
        petitionRepository.incrementSignatureCount(petitionId);
    }

    @Override
    public Page<SignatureResponseDto> getPetitionSignatures(Long petitionId, Pageable pageable) {
        Petition petition = petitionRepository.findById(petitionId).orElseThrow(() -> new IllegalArgumentException("해당 청원을 찾을 수 없습니다."));
        User user = getCurrentUser();
        if (!petition.getCampus().getId().equals(user.getCampus().getId())) throw new AccessDeniedException("타 캠퍼스의 청원 서명 목록은 볼 수 없습니다.");

        Page<Signature> signatures = signatureRepository.findByPetitionOrderByCreatedAtDesc(petition, pageable);

        return signatures.map(sig -> {
            String displayMessage = Boolean.TRUE.equals(sig.getIsPublic()) ? sig.getMessage() : "비공개 의견입니다.";
            return SignatureResponseDto.builder().signatureId(sig.getId()).message(displayMessage).createdAt(sig.getCreatedAt()).build();
        });
    }

    @Override
    @Transactional
    public void answerPetition(Long petitionId, PetitionAnswerRequestDto dto) {
        User user = getCurrentUser();
        if (user.getRole() != Role.ADMIN && user.getRole() != Role.STUDENT_COUNCIL) throw new AccessDeniedException("권한 없음");
        Petition petition = petitionRepository.findById(petitionId).orElseThrow();
        if (petition.getStatus() == PetitionStatus.ANSWERED) throw new IllegalArgumentException("이미 답변 등록됨");
        petition.registerAnswer(dto.answerContent(), user);
    }

    @Override
    @Transactional
    public void updatePetitionAnswer(Long petitionId, PetitionAnswerRequestDto dto) {
        User user = getCurrentUser();
        if (user.getRole() != Role.ADMIN && user.getRole() != Role.STUDENT_COUNCIL) throw new AccessDeniedException("권한 없음");
        Petition petition = petitionRepository.findById(petitionId).orElseThrow();
        if (petition.getStatus() != PetitionStatus.ANSWERED) throw new IllegalArgumentException("답변 없음");
        petition.updateAnswer(dto.answerContent(), user);
    }
}