package com.campusya.service.impl;

import com.campusya.domain.board.comment.Comment; // 👈 Comment 임포트
import com.campusya.domain.board.post.Post; // 👈 Post 임포트
import com.campusya.domain.enums.ReportTargetType; // 👈 ReportTargetType 임포트
import com.campusya.domain.report.Report;
import com.campusya.domain.report.ReportReason;
import com.campusya.domain.user.User;
import com.campusya.dto.report.ReportCreateRequestDto;
import com.campusya.dto.report.ReportReasonResponseDto;
import com.campusya.repository.board.comment.CommentRepository; // 👈 CommentRepository 임포트
import com.campusya.repository.board.post.PostRepository; // 👈 PostRepository 임포트
import com.campusya.repository.report.ReportReasonRepository;
import com.campusya.repository.report.ReportRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.ReportService;
import lombok.RequiredArgsConstructor;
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
    private final PostRepository postRepository; // 👈 의존성 주입
    private final CommentRepository commentRepository; // 👈 의존성 주입

    private static final int POST_REPORT_THRESHOLD = 5;
    private static final int COMMENT_REPORT_THRESHOLD = 3;

    @Override
    @Transactional(readOnly = true)
    public List<ReportReasonResponseDto> getReportReasons() {
        return reportReasonRepository.findAll()
                .stream()
                .map(ReportReasonResponseDto::from)
                .collect(Collectors.toList());
    }

    @Override
    public void createReport(ReportCreateRequestDto dto) {
        // 1. 현재 로그인한 사용자(신고자) 정보 조회
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User reporter = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        // 👇 [추가] 2. 중복 신고 확인
        if (reportRepository.existsByReporterAndTargetIdAndTargetType(reporter, dto.targetId(), dto.targetType())) {
            throw new IllegalArgumentException("이미 신고한 콘텐츠입니다.");
        }
        
        // 3. 신고 사유 정보 조회
        ReportReason reason = reportReasonRepository.findById(dto.reasonId())
                .orElseThrow(() -> new IllegalArgumentException("신고 사유를 찾을 수 없습니다."));

        // 4. 신고 대상 타입과 사유가 일치하는지 확인
        if (reason.getTargetType() != dto.targetType()) {
            throw new IllegalArgumentException("신고 사유가 대상 타입과 일치하지 않습니다.");
        }

        // 5. 원본 콘텐츠의 reportCount 증가 로직
        if (dto.targetType() == ReportTargetType.POST) {
            Post post = postRepository.findById(dto.targetId())
                    .orElseThrow(() -> new IllegalArgumentException("신고할 게시글을 찾을 수 없습니다."));
            post.markAsReported(POST_REPORT_THRESHOLD); // 👈 임계값 전달
        } else if (dto.targetType() == ReportTargetType.COMMENT) {
            Comment comment = commentRepository.findById(dto.targetId())
                    .orElseThrow(() -> new IllegalArgumentException("신고할 댓글을 찾을 수 없습니다."));
            comment.markAsReported(COMMENT_REPORT_THRESHOLD); // 👈 임계값 전달
        }
        // AI_RESPONSE는 reportCount가 없으므로 별도 처리 없음
        // --- [로직 종료] ---

        // 6. Report 엔티티 생성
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