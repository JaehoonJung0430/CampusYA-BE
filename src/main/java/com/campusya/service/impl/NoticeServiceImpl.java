package com.campusya.service.impl;

import com.campusya.domain.notice.Notice;
import com.campusya.domain.user.User;
import com.campusya.dto.notice.NoticeDetailResponseDto;
import com.campusya.dto.notice.NoticeListResponseDto;
import com.campusya.repository.notice.NoticeRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.NoticeService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NoticeServiceImpl implements NoticeService {

    private final NoticeRepository noticeRepository;
    private final UserRepository userRepository;

    @Override
    public Page<NoticeListResponseDto> getNotices(String query, Pageable pageable) {
        // 1. 현재 사용자 및 캠퍼스 ID 조회
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
        Long campusId = user.getCampus().getId();

        Page<Notice> notices;
        if (query == null || query.isBlank()) {
            // 2-1. [검색어 없음]: 기존 로직 (캠퍼스 전체 공지 최신순)
            notices = noticeRepository.findAllByCampusIdOrderByCreatedAtDesc(campusId, pageable);
        } else {
            // 2-2. [검색어 있음]: FTS 검색 (캠퍼스 내 검색)
            // (주의: FTS Native Query는 Pageable 정렬이 복잡하므로, Service에서 수동 페이징 처리하거나,
            //  findAllByCampusIdAndTitleContaining... 같은 JPA 쿼리 메소드로 대체해야 합니다.)
            
            // [수정] MVP에서는 FTS 대신 LIKE 검색과 JPA Pageable을 사용 (더 간단하고 안정적)
            notices = noticeRepository.findAllByCampusIdAndTitleContainingIgnoreCaseOrderByCreatedAtDesc(campusId, query, pageable);
        }

        return notices.map(NoticeListResponseDto::from);
    }

    @Override
    public NoticeDetailResponseDto getNoticeDetail(Long noticeId) {
        Notice notice = noticeRepository.findById(noticeId)
                .orElseThrow(() -> new IllegalArgumentException("해당 공지사항을 찾을 수 없습니다."));
        return NoticeDetailResponseDto.from(notice);
    }
}