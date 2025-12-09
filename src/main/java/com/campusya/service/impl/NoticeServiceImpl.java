package com.campusya.service.impl;

import com.campusya.domain.notice.Notice;
import com.campusya.domain.notice.NoticeScrap; // 👈 변경
import com.campusya.domain.user.User;
import com.campusya.dto.scrap.ScrapResponseDto; // 👈 변경
import com.campusya.dto.notice.NoticeDetailResponseDto;
import com.campusya.dto.notice.NoticeListResponseDto;
import com.campusya.repository.notice.NoticeScrapRepository; // 👈 변경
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
import com.campusya.service.impl.SchoolServiceImpl;

import java.util.Optional;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NoticeServiceImpl implements NoticeService {

    private final NoticeRepository noticeRepository;
    private final NoticeScrapRepository noticeScrapRepository; // 👈 변경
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

        // 🔴 [수정] 단일 비교(equals) -> 리스트 포함 여부 확인(contains)
        // 내 캠퍼스(서울)거나 공통(본교) 캠퍼스 글이면 통과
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

        // 🔴 [수정] 단일 비교(equals) -> 리스트 포함 여부 확인(contains)
        // 공통 캠퍼스 글도 스크랩 가능해야 함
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
    public List<String> getNoticeCategories() {
        User user = getCurrentUser();
        List<Long> targetIds = schoolService.getAccessibleCampusIds(user);
        
        return noticeRepository.findDistinctCategoriesByCampusIdIn(targetIds);
    }

    @Override
    public Page<NoticeListResponseDto> getNotices(String category, String query, Pageable pageable) {
        User user = getCurrentUser();
        List<Long> targetIds = schoolService.getAccessibleCampusIds(user);

        // 검색어가 빈 문자열("")로 들어오면 null로 처리 (쿼리 단순화)
        String safeQuery = (query != null && !query.isBlank()) ? query : null;
        // 카테고리가 "전체" 혹은 빈 문자열이면 null 처리
        String safeCategory = (category != null && !category.isBlank() && !"전체".equals(category)) ? category : null;

        // [핵심] 하나의 통합 쿼리로 해결
        Page<Notice> notices = noticeRepository.searchNotices(targetIds, safeCategory, safeQuery, pageable);

        return notices.map(NoticeListResponseDto::from);
    }
}