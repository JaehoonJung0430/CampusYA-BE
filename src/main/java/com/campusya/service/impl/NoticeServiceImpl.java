package com.campusya.service.impl;

import com.campusya.domain.notice.Notice;
import com.campusya.domain.notice.NoticeScrap;
import com.campusya.domain.user.User;
import com.campusya.dto.scrap.ScrapResponseDto;
import com.campusya.dto.notice.NoticeDetailResponseDto;
import com.campusya.dto.notice.NoticeListResponseDto;
import com.campusya.repository.notice.NoticeScrapRepository;
import com.campusya.repository.notice.NoticeRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.NoticeService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NoticeServiceImpl implements NoticeService {

    private final NoticeRepository noticeRepository;
    private final NoticeScrapRepository noticeScrapRepository;
    private final UserRepository userRepository;
    private final SchoolServiceImpl schoolService;

    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
    }

    @Override
    @Transactional
    public NoticeDetailResponseDto getNoticeDetail(Long noticeId) {
        User user = getCurrentUser();
        Notice notice = noticeRepository.findById(noticeId)
                .orElseThrow(() -> new IllegalArgumentException("해당 공지사항을 찾을 수 없습니다."));

        List<Long> accessibleIds = schoolService.getAccessibleCampusIds(user);
        
        if (!accessibleIds.contains(notice.getCampus().getId())) {
            throw new AccessDeniedException("타 캠퍼스의 공지사항은 조회할 수 없습니다.");
        }

        noticeRepository.incrementViewCount(noticeId);
        notice = noticeRepository.findById(noticeId).orElseThrow();

        boolean isScrapped = noticeScrapRepository.existsByNoticeAndUser(notice, user);

        return NoticeDetailResponseDto.from(notice, isScrapped);
    }

    @Override
    @Transactional
    public ScrapResponseDto toggleNoticeScrap(Long noticeId) {
        User user = getCurrentUser();
        Notice notice = noticeRepository.findById(noticeId)
                .orElseThrow(() -> new IllegalArgumentException("해당 공지사항을 찾을 수 없습니다."));

        List<Long> accessibleIds = schoolService.getAccessibleCampusIds(user);

        if (!accessibleIds.contains(notice.getCampus().getId())) {
            throw new AccessDeniedException("타 캠퍼스의 공지사항은 스크랩할 수 없습니다.");
        }

        Optional<NoticeScrap> existingScrap = noticeScrapRepository.findByNoticeAndUser(notice, user);
        boolean isScrapped;

        if (existingScrap.isPresent()) {
            noticeScrapRepository.delete(existingScrap.get());
            noticeScrapRepository.flush();
            noticeRepository.decrementScrapCount(noticeId);
            isScrapped = false;
        } else {
            NoticeScrap newScrap = NoticeScrap.builder().notice(notice).user(user).build();
            noticeScrapRepository.save(newScrap);
            noticeScrapRepository.flush();
            noticeRepository.incrementScrapCount(noticeId);
            isScrapped = true;
        }
        
        Notice updatedNotice = noticeRepository.findById(noticeId).orElse(notice);

        return ScrapResponseDto.builder()
                .scrapCount(updatedNotice.getScrapCount())
                .isScrapped(isScrapped)
                .build();
    }

    @Override
    public List<String> getNoticeCategories(Long departmentId) {
        User user = getCurrentUser();
        List<Long> targetIds = schoolService.getAccessibleCampusIds(user);
        return noticeRepository.findDistinctCategories(targetIds, departmentId);
    }

    @Override
    public Page<NoticeListResponseDto> getNotices(Long departmentId, List<String> categories, String query, Pageable pageable) {
        User user = getCurrentUser();
        List<Long> targetIds = schoolService.getAccessibleCampusIds(user);

        String safeQuery = (query != null && !query.isBlank()) ? query : null;

        // 리스트 Null Safety 처리
        // 1. null이거나 비어있으면 -> null로 전달 (Repository에서 무시)
        // 2. "전체"라는 텍스트가 포함되어 있으면 -> null로 전달 (필터 해제)
        List<String> safeCategories = (categories == null || categories.isEmpty() || categories.contains("전체")) 
                                      ? null : categories;

        Page<Notice> notices = noticeRepository.searchNotices(targetIds, departmentId, safeCategories, safeQuery, pageable);

        return notices.map(NoticeListResponseDto::from);
    }
}