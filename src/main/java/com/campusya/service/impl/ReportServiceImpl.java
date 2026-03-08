package com.campusya.service.impl;

import com.campusya.domain.ai.AiChatMessage;
import com.campusya.domain.board.comment.Comment;
import com.campusya.domain.board.post.Post;
import com.campusya.domain.enums.ReportTargetType;
import com.campusya.domain.petition.Petition;
import com.campusya.domain.report.Report;
import com.campusya.domain.report.ReportReason;
import com.campusya.domain.user.User;
import com.campusya.dto.report.ReportCreateRequestDto;
import com.campusya.dto.report.ReportReasonResponseDto;
import com.campusya.repository.ai.AiChatMessageRepository;
import com.campusya.repository.board.comment.CommentRepository;
import com.campusya.repository.board.post.PostRepository;
import com.campusya.repository.petition.PetitionRepository;
import com.campusya.repository.report.ReportReasonRepository;
import com.campusya.repository.report.ReportRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class ReportServiceImpl implements ReportService {

    private final ReportRepository reportRepository;
    private final ReportReasonRepository reportReasonRepository;
    private final UserRepository userRepository;
    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final AiChatMessageRepository aiChatMessageRepository;
    private final PetitionRepository petitionRepository;

    private static final int POST_REPORT_THRESHOLD = 10;
    private static final int COMMENT_REPORT_THRESHOLD = 5;
    private static final int PETITION_REPORT_THRESHOLD = 15;

    @Override
    @Transactional(readOnly = true)
    public List<ReportReasonResponseDto> getReportReasons(ReportTargetType targetType) {
        List<ReportReason> reasons;

        // 👇 [수정] 대분류(level=1)만 조회하도록 변경
        // 하위 소분류(level=2)는 DTO의 from() 메서드 내부에서 지연 로딩(Lazy Loading)으로 가져와 트리를 구성합니다.
        if (targetType != null) {
            reasons = reportReasonRepository.findAllByTargetTypeAndLevelAndIsActiveTrue(targetType, 1);
        } else {
            reasons = reportReasonRepository.findAllByLevelAndIsActiveTrue(1);
        }

        return reasons.stream()
                .map(ReportReasonResponseDto::from)
                .collect(Collectors.toList());
    }

    @Override
    public void createReport(ReportCreateRequestDto dto) {
        // 1. 현재 로그인한 사용자(신고자) 정보 조회
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User reporter = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        // 2. 중복 신고 확인
        if (reportRepository.existsByReporterAndTargetIdAndTargetType(reporter, dto.targetId(), dto.targetType())) {
            throw new IllegalArgumentException("이미 신고한 콘텐츠입니다.");
        }
        
        // 3. 신고 사유 정보 조회
        ReportReason reason = reportReasonRepository.findById(dto.reasonId())
                .orElseThrow(() -> new IllegalArgumentException("신고 사유를 찾을 수 없습니다."));

        // 👇 [추가] 3-1. AI_RESPONSE 신고 시 2-Depth(소분류) 유효성 검사 로직
        if (dto.targetType() == ReportTargetType.AI_RESPONSE) {
            // "그냥 별로예요"는 예외적으로 하위 소분류가 없으므로 1-Depth 그대로 통과시킵니다.
            boolean isJustBad = "그냥 별로예요".equals(reason.getReasonName());
            
            // "그냥 별로예요"가 아닌데 1-Depth(대분류)를 선택해서 보낸 경우 예외 처리
            if (!isJustBad && reason.getLevel() != 2) {
                throw new IllegalArgumentException("상세 신고 사유(소분류)를 선택해주세요.");
            }
        }

        // 4. 신고 대상 타입과 사유가 일치하는지 확인
        if (reason.getTargetType() != dto.targetType()) {
            throw new IllegalArgumentException("신고 사유가 대상 타입과 일치하지 않습니다.");
        }

        // 5. 대상 존재 확인 및 '권한(캠퍼스/소유권)' 검증
        if (dto.targetType() == ReportTargetType.POST) {
            Post post = postRepository.findById(dto.targetId())
                    .orElseThrow(() -> new IllegalArgumentException("신고할 게시글을 찾을 수 없습니다."));
            
            if (!post.getBoard().getCampus().getId().equals(reporter.getCampus().getId())) {
                throw new AccessDeniedException("타 캠퍼스의 게시글은 신고할 수 없습니다.");
            }
            post.markAsReported(POST_REPORT_THRESHOLD);

        } else if (dto.targetType() == ReportTargetType.COMMENT) {
            Comment comment = commentRepository.findById(dto.targetId())
                    .orElseThrow(() -> new IllegalArgumentException("신고할 댓글을 찾을 수 없습니다."));
            
            if (!comment.getPost().getBoard().getCampus().getId().equals(reporter.getCampus().getId())) {
                throw new AccessDeniedException("타 캠퍼스의 댓글은 신고할 수 없습니다.");
            }
            comment.markAsReported(COMMENT_REPORT_THRESHOLD);

        } else if (dto.targetType() == ReportTargetType.AI_RESPONSE) {
            // AI_RESPONSE 대상 확인
            AiChatMessage message = aiChatMessageRepository.findById(dto.targetId())
                    .orElseThrow(() -> new IllegalArgumentException("신고할 AI 대화 내용을 찾을 수 없습니다."));
            
            // 🚨 [보안] 본인의 AI 대화만 신고 가능 (프라이버시 보호)
            if (!message.getChatRoom().getUser().getId().equals(reporter.getId())) {
                throw new AccessDeniedException("본인의 AI 대화 내용만 신고할 수 있습니다.");
            }
            // 💡 [연구용 데이터 기록 포인트]
            // report 엔티티의 target_id로 message_id가 저장됩니다. 
            // 향후 분석 시 ai_generation_log와 JOIN하여 모델/프롬프트 메타데이터를 완벽히 추적할 수 있습니다.

        } else if (dto.targetType() == ReportTargetType.PETITION) {
            Petition petition = petitionRepository.findById(dto.targetId())
                    .orElseThrow(() -> new IllegalArgumentException("신고할 청원을 찾을 수 없습니다."));
            
            if (!petition.getCampus().getId().equals(reporter.getCampus().getId())) {
                throw new AccessDeniedException("타 캠퍼스의 청원은 신고할 수 없습니다.");
            }
            petition.markAsReported(PETITION_REPORT_THRESHOLD);
        }

        // 6. Report 엔티티 생성 및 저장 (3-Depth 상세 내용은 dto.description()에 저장됨)
        Report report = Report.builder()
                .reporter(reporter)
                .reason(reason)
                .targetType(dto.targetType())
                .targetId(dto.targetId())
                .description(dto.description())
                .build();

        reportRepository.save(report);
    }
}