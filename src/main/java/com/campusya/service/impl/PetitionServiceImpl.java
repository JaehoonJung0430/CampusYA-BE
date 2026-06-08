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
import com.campusya.dto.petition.PetitionStatusUpdateRequestDto;
import com.campusya.repository.ai.DocumentChunkRepository;
import com.campusya.repository.petition.PetitionRepository;
import com.campusya.repository.petition.SignatureRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.AiService;
import com.campusya.service.PetitionExportService;
import com.campusya.service.PetitionService;
import com.campusya.service.S3UploadService;
import com.campusya.service.TermService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import com.campusya.domain.enums.TermCategory;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PetitionServiceImpl implements PetitionService {

    private final PetitionRepository petitionRepository;
    private final SignatureRepository signatureRepository;
    private final UserRepository userRepository;
    private final S3UploadService s3UploadService;
    private final DocumentChunkRepository documentChunkRepository;
    private final AiService aiService;
    private final PetitionExportService petitionExportService;
    private final TermService termService;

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

        termService.validateTermAgreements(dto.agreedTermIds(), TermCategory.PETITION_CREATE);

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime endDate = now.plusDays(user.getCampus().getPetitionDurationDays());

        Petition petition = Petition.builder()
                .campus(user.getCampus())
                .user(user)
                .title(dto.title())
                .content(dto.content())
                .category(dto.category())
                .startDate(now)
                .endDate(endDate)
                .signatureGoal(user.getCampus().getPetitionThreshold())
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
        
        petitionRepository.save(petition); 
        termService.saveTermAgreements(user, dto.agreedTermIds(), getClientIp(), getClientUserAgent(), petition.getId());

        try {
            String textToEmbed = "제목: " + dto.title() + "\n내용: " + dto.content();
            List<String> chunks = aiService.chunkText(textToEmbed, 800);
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

    @Override
    public Page<PetitionResponseDto> getPetitions(PetitionStatus status, PetitionCategory category, String query, Pageable pageable) {
        User user = getCurrentUser();
        List<Long> campusIds = Collections.singletonList(user.getCampus().getId());
        
        Page<PetitionListQueryDto> queryResult = petitionRepository.searchPetitionsOptimized(
                campusIds, query, status, category, pageable
        );
        
        return queryResult.map(PetitionResponseDto::fromQueryDto);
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

        boolean isAgreed = signatureRepository.existsByPetitionAndUser(petition, user);
        boolean isMine = petition.getUser().getId().equals(user.getId());
        
        // DTO 변환을 먼저 수행하여 지연 로딩(Lazy Loading)을 모두 안전하게 끝마침
        PetitionResponseDto responseDto = PetitionResponseDto.fromForDetail(petition, isAgreed, null, isMine);
        
        // 조회수 증가 쿼리를 트랜잭션 맨 마지막으로 이동
        // 다중 사용자 접속 시, UPDATE 쿼리로 인한 DB 레코드 잠금(Row-level Lock) 유지 시간을 최소화하여 병목 현상을 방지합니다.
        petitionRepository.incrementViewCount(petitionId);

        return responseDto;
    }

    @Override
    @Transactional
    public void signPetition(Long petitionId, SignatureCreateRequestDto dto) {
        User user = getCurrentUser();

        if (user.getStudentIdImageUrl() == null) {
            throw new AccessDeniedException("청원 동의를 위해 모바일 학생증 등록이 필요합니다.");
        }

        termService.validateTermAgreements(dto.agreedTermIds(), TermCategory.PETITION_SIGN);
        
        Petition petition = petitionRepository.findById(petitionId).orElseThrow(() -> new IllegalArgumentException("해당 청원을 찾을 수 없습니다."));

        if (!petition.getCampus().getId().equals(user.getCampus().getId())) throw new AccessDeniedException("타 캠퍼스의 청원에는 동의할 수 없습니다.");
        if (petition.getStatus() != PetitionStatus.ONGOING && petition.getStatus() != PetitionStatus.WAITING) throw new IllegalArgumentException("진행 중이거나 답변 대기 중인 청원에만 동의할 수 있습니다.");
        if (signatureRepository.existsByPetitionAndUser(petition, user)) throw new IllegalArgumentException("이미 동의한 청원입니다.");

        Signature signature = Signature.builder()
                .petition(petition)
                .user(user)
                .message(dto.message())
                .isPublic(dto.isPublic())
                .signerStudentIdImageUrl(user.getStudentIdImageUrl())
                .build();
                
        signatureRepository.save(signature);
        petitionRepository.incrementSignatureCount(petitionId);

        termService.saveTermAgreements(user, dto.agreedTermIds(), getClientIp(), getClientUserAgent(), petition.getId());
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
        
        // 👇 [신규 추가] 상태 기반 방어 로직 (비즈니스 제약 조건)
        if (petition.getStatus() == PetitionStatus.ONGOING) {
            throw new IllegalArgumentException("아직 서명이 진행 중인 청원에는 답변을 등록할 수 없습니다. (마감 후 가능)");
        }
        if (petition.getStatus() == PetitionStatus.ANSWERED) {
            throw new IllegalArgumentException("이미 답변이 등록된 청원입니다. (수정 API를 이용해 주세요)");
        }
        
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

    @Override
    @Transactional
    public void updatePetitionStatus(Long petitionId, PetitionStatusUpdateRequestDto dto) {
        User user = getCurrentUser();
        if (user.getRole() != Role.ADMIN) throw new AccessDeniedException("권한 없음");

        Petition petition = petitionRepository.findById(petitionId)
                .orElseThrow(() -> new IllegalArgumentException("해당 청원을 찾을 수 없습니다."));

        petition.updateStatus(dto.status());
    }

    // 추출 비동기 호출 트리거
    @Override
    public void exportPetition(Long petitionId) {
        User user = getCurrentUser();
        
        // 1. 권한 재검증
        if (user.getRole() != Role.ADMIN && user.getRole() != Role.STUDENT_COUNCIL) {
            throw new AccessDeniedException("리포트 추출 권한이 없습니다.");
        }
        
        // 2. 청원 존재 여부 및 캠퍼스 권한 확인
        Petition petition = petitionRepository.findById(petitionId)
                .orElseThrow(() -> new IllegalArgumentException("해당 청원을 찾을 수 없습니다."));
        
        if (!petition.getCampus().getId().equals(user.getCampus().getId())) {
            throw new AccessDeniedException("타 캠퍼스의 청원 데이터는 추출할 수 없습니다.");
        }

        // 3. 비동기 워커 호출 (Fire and Forget)
        // @Async 메서드이므로 이 호출은 백그라운드 스레드풀(aiTaskExecutor)에 넘겨지고, 즉시 리턴됩니다.
        petitionExportService.exportAndSendEmail(petitionId, user.getEmail());
    }

    private String getClientIp() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes != null) {
            HttpServletRequest request = attributes.getRequest();
            String ip = request.getHeader("X-Forwarded-For");
            if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
                ip = request.getRemoteAddr();
            }
            return ip;
        }
        return null;
    }

    // 컨트롤러 수정 없이 HTTP Request Context에서 User-Agent를 추출하는 헬퍼 메서드
    private String getClientUserAgent() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes != null) {
            return attributes.getRequest().getHeader("User-Agent");
        }
        return null;
    }

    @Override
    public com.campusya.dto.petition.ExportReissueResponseDto reissueExportData(Long exportId) {
        User user = getCurrentUser();
        
        // 권한 검증: 관리자만 열람 가능
        if (user.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("추출 내역 열람 권한이 없습니다.");
        }
        
        // 실제 복호화 및 URL 재발급은 ExportService에 위임
        return petitionExportService.reissueExportData(exportId);
    }

    // =========================================================================
    // [V2] 로그인/비로그인 통합을 위한 Optional User 추출 헬퍼 메서드
    // =========================================================================
    private Optional<User> getOptionalCurrentUser() {
        org.springframework.security.core.Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return Optional.empty();
        }
        return userRepository.findByEmail(auth.getName());
    }

    // =========================================================================
    // [V2] 청원 목록 조회 (외부인 공개)
    // =========================================================================
    @Override
    public Page<PetitionResponseDto> getPetitionsV2(Long campusId, PetitionStatus status, PetitionCategory category, String query, Pageable pageable) {
        // campusId를 리스트로 변환하여 기존 최적화 검색 로직 활용
        return petitionRepository.searchPetitionsOptimized(
                List.of(campusId), query, status, category, pageable
        ).map(PetitionResponseDto::fromQueryDto);
    }

    /*
     * 🚨 [기획/보안 정책] 상세 및 서명 조회 기능은 현재 사용하지 않으므로 주석 처리함.
     * @Override
    @Transactional
    public PetitionResponseDto getPetitionDetailV2(Long campusId, Long petitionId) {
        Petition petition = petitionRepository.findById(petitionId)
                .orElseThrow(() -> new IllegalArgumentException("해당 청원을 찾을 수 없습니다."));

        if (!petition.getCampus().getId().equals(campusId)) {
            throw new AccessDeniedException("해당 캠퍼스의 청원이 아닙니다.");
        }

        boolean isAgreed = false;
        boolean isMine = false;

        Optional<User> optionalUser = getOptionalCurrentUser();
        if (optionalUser.isPresent()) {
            User user = optionalUser.get();
            isAgreed = signatureRepository.existsByPetitionAndUser(petition, user);
            isMine = petition.getUser().getId().equals(user.getId());
        }

        PetitionResponseDto responseDto = PetitionResponseDto.fromForDetail(petition, isAgreed, null, isMine);
        petitionRepository.incrementViewCount(petitionId);

        return responseDto;
    }

    @Override
    public Page<SignatureResponseDto> getPetitionSignaturesV2(Long campusId, Long petitionId, Pageable pageable) {
        Petition petition = petitionRepository.findById(petitionId)
                .orElseThrow(() -> new IllegalArgumentException("해당 청원을 찾을 수 없습니다."));

        if (!petition.getCampus().getId().equals(campusId)) {
            throw new AccessDeniedException("해당 캠퍼스의 청원이 아닙니다.");
        }

        return signatureRepository.findByPetitionOrderByCreatedAtDesc(petition, pageable)
                .map(sig -> {
                    String displayMessage = Boolean.TRUE.equals(sig.getIsPublic()) ? sig.getMessage() : "비공개 의견입니다.";
                    return com.campusya.dto.petition.SignatureResponseDto.builder()
                            .signatureId(sig.getId())
                            .message(displayMessage)
                            .createdAt(sig.getCreatedAt())
                            .build();
                });
    }
    */
}