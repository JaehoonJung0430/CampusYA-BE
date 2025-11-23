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
import com.campusya.service.S3UploadService; // 👈 S3 서비스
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
    private final S3UploadService s3UploadService; // 👈 주입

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

        // 이미지 업로드 처리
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
                    petition.getImages().add(petitionImage); // 연관관계 편의 메서드 대신 직접 리스트에 추가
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
            // 검색 (제목+내용)
            petitions = petitionRepository.searchPetitions(campusId, query, status, category, pageable);
        } else {
            // 목록 조회 (필터링)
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

        return petitions.map(p -> PetitionResponseDto.from(p, false, null));
    }

    @Override
    public PetitionResponseDto getPetitionDetail(Long petitionId) {
        User user = getCurrentUser();
        Petition petition = petitionRepository.findById(petitionId)
                .orElseThrow(() -> new IllegalArgumentException("해당 청원을 찾을 수 없습니다."));

        if (!petition.getCampus().getId().equals(user.getCampus().getId())) {
            throw new AccessDeniedException("타 캠퍼스의 청원은 조회할 수 없습니다.");
        }

        // 내가 동의했는지 확인 (메시지까지 가져오지는 않음, 필요하면 findByPetitionAndUser 구현 필요)
        boolean isAgreed = signatureRepository.existsByPetitionAndUser(petition, user);
        
        return PetitionResponseDto.from(petition, isAgreed, null);
    }
    
    @Override
    public List<PetitionResponseDto> getHotPetitions() {
        User user = getCurrentUser();
        // 상위 3개 조회
        return petitionRepository.findTop3ByCampusIdOrderBySignatureCountDesc(user.getCampus().getId(), PageRequest.of(0, 3))
                .stream()
                .map(p -> PetitionResponseDto.from(p, false, null))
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

        if (petition.getStatus() != PetitionStatus.ONGOING) {
            throw new IllegalArgumentException("진행 중인 청원에만 동의할 수 있습니다.");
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