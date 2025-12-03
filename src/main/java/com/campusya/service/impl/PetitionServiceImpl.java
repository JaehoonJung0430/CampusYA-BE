package com.campusya.service.impl;

import com.campusya.domain.enums.PetitionCategory;
import com.campusya.domain.enums.PetitionStatus;
import com.campusya.domain.petition.Petition;
import com.campusya.domain.petition.PetitionImage;
import com.campusya.domain.petition.Signature;
import com.campusya.domain.user.User;
import com.campusya.dto.petition.PetitionCreateRequestDto;
import com.campusya.dto.petition.PetitionResponseDto;
import com.campusya.dto.petition.SignatureCreateRequestDto;
import com.campusya.repository.petition.PetitionRepository;
import com.campusya.repository.petition.SignatureRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.AiService; // 👈 Import 확인
import com.campusya.service.PetitionService;
import com.campusya.service.S3UploadService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.Collections;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PetitionServiceImpl implements PetitionService {

    private final PetitionRepository petitionRepository;
    private final SignatureRepository signatureRepository;
    private final UserRepository userRepository;
    private final S3UploadService s3UploadService;
    
    private final AiService aiService; // 👈 [추가] 필드 선언 필수!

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
        String textToEmbed = "제목: " + dto.title() + "\n내용: " + dto.content();
        List<Double> vector = aiService.generateEmbedding(textToEmbed);
        
        if (vector != null) {
            petition.updateEmbedding(vector); 
        }
    }

    @Override
    public Page<PetitionResponseDto> getPetitions(PetitionStatus status, PetitionCategory category, String query, Pageable pageable) {
        User user = getCurrentUser();
        Long campusId = user.getCampus().getId();
        
        // 🔹 [핵심] Repository 호환을 위해 List로 변환
        List<Long> targetCampusIds = Collections.singletonList(campusId);

        Page<Petition> petitions;

        if (query != null && !query.isBlank()) {
            // searchPetitions: campusId(Long) -> campusIds(List<Long>) 변경됨
            petitions = petitionRepository.searchPetitions(targetCampusIds, query, status, category, pageable);
        } else {
            // findAll... 메서드들도 모두 List<Long>을 받도록 변경됨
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
        petition = petitionRepository.findById(petitionId).orElseThrow();
    }
}