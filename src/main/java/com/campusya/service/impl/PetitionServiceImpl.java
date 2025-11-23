// src/main/java/com/campusya/service/impl/PetitionServiceImpl.java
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
import com.campusya.service.PetitionService;
import com.campusya.service.S3UploadService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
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
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PetitionServiceImpl implements PetitionService {

    private final PetitionRepository petitionRepository;
    private final SignatureRepository signatureRepository;
    private final UserRepository userRepository;
    private final S3UploadService s3UploadService;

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
    }

    @Override
    public Page<PetitionResponseDto> getPetitions(PetitionStatus status, PetitionCategory category, String query, Pageable pageable) {
        User user = getCurrentUser();
        Long campusId = user.getCampus().getId();

        Page<Petition> petitions;

        if (query != null && !query.isBlank()) {
            petitions = petitionRepository.searchPetitions(campusId, query, status, category, pageable);
        } else {
            if (status != null && category != null) {
                petitions = petitionRepository.findAllByCampusIdAndStatusAndCategory(campusId, status, category, pageable);
            } else if (status != null) {
                petitions = petitionRepository.findAllByCampusIdAndStatus(campusId, status, pageable);
            } else if (category != null) {
                petitions = petitionRepository.findAllByCampusIdAndCategory(campusId, category, pageable);
            } else {
                petitions = petitionRepository.findAllByCampusId(campusId, pageable);
            }
        }

        // 👇 [수정] 목록 조회용 경량화 메서드(fromForList) 사용
        return petitions.map(PetitionResponseDto::fromForList);
    }

    @Override
    @Transactional // 👈 [중요] 조회수 변경 사항(UPDATE 쿼리)이 DB에 반영되려면 Transactional이 필수입니다.
    public PetitionResponseDto getPetitionDetail(Long petitionId) {
        User user = getCurrentUser();
        Petition petition = petitionRepository.findById(petitionId)
                .orElseThrow(() -> new IllegalArgumentException("해당 청원을 찾을 수 없습니다."));

        if (!petition.getCampus().getId().equals(user.getCampus().getId())) {
            throw new AccessDeniedException("타 캠퍼스의 청원은 조회할 수 없습니다.");
        }

        // 👇 [추가] 조회수 1 증가
        petition.increaseViewCount();

        boolean isAgreed = signatureRepository.existsByPetitionAndUser(petition, user);
        
        // 내 글인지 확인
        boolean isMine = petition.getUser().getId().equals(user.getId());
        
        return PetitionResponseDto.fromForDetail(petition, isAgreed, null, isMine);
    }
    
    @Override
    public List<PetitionResponseDto> getHotPetitions() {
        User user = getCurrentUser();
        
        // 👇 [수정] 목록 조회용 경량화 메서드(fromForList) 사용
        return petitionRepository.findTop3ByCampusIdOrderBySignatureCountDesc(user.getCampus().getId(), PageRequest.of(0, 3))
                .stream()
                .map(PetitionResponseDto::fromForList)
                .collect(Collectors.toList());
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

        petition.addSignature();
    }
}