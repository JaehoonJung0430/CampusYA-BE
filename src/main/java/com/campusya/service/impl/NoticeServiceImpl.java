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

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NoticeServiceImpl implements NoticeService {

    private final NoticeRepository noticeRepository;
    private final NoticeScrapRepository noticeScrapRepository; // 👈 변경
    private final UserRepository userRepository;

    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
    }

    @Override
    public Page<NoticeListResponseDto> getNotices(String query, Pageable pageable) {
        User user = getCurrentUser();
        Long campusId = user.getCampus().getId();

        Page<Notice> notices;
        if (query == null || query.isBlank()) {
            // 👇 [수정] 변경된 메서드 호출
            notices = noticeRepository.findAllByCampusId(campusId, pageable);
        } else {
            // 👇 [수정] 변경된 메서드 호출
            notices = noticeRepository.findAllByCampusIdAndTitleContainingIgnoreCase(campusId, query, pageable);
        }

        return notices.map(NoticeListResponseDto::from);
    }

    @Override
    @Transactional
    public NoticeDetailResponseDto getNoticeDetail(Long noticeId) {
        User user = getCurrentUser();
        Notice notice = noticeRepository.findById(noticeId)
                .orElseThrow(() -> new IllegalArgumentException("해당 공지사항을 찾을 수 없습니다."));

        if (!notice.getCampus().getId().equals(user.getCampus().getId())) {
            throw new AccessDeniedException("타 캠퍼스의 공지사항은 조회할 수 없습니다.");
        }

        noticeRepository.incrementViewCount(noticeId);
        notice = noticeRepository.findById(noticeId).orElseThrow();

        boolean isScrapped = noticeScrapRepository.existsByNoticeAndUser(notice, user); // 👈 변경

        return NoticeDetailResponseDto.from(notice, isScrapped);
    }

    @Override
    @Transactional
    public ScrapResponseDto toggleNoticeScrap(Long noticeId) {
        User user = getCurrentUser();
        Notice notice = noticeRepository.findById(noticeId)
                .orElseThrow(() -> new IllegalArgumentException("해당 공지사항을 찾을 수 없습니다."));

        if (!notice.getCampus().getId().equals(user.getCampus().getId())) {
            throw new AccessDeniedException("타 캠퍼스의 공지사항은 스크랩할 수 없습니다.");
        }

        Optional<NoticeScrap> existingScrap = noticeScrapRepository.findByNoticeAndUser(notice, user);
        boolean isScrapped;

        if (existingScrap.isPresent()) {
            noticeScrapRepository.delete(existingScrap.get());
            noticeScrapRepository.flush(); // 👈 [핵심] flush 추가
            noticeRepository.decrementScrapCount(noticeId);
            isScrapped = false;
        } else {
            NoticeScrap newScrap = NoticeScrap.builder().notice(notice).user(user).build();
            noticeScrapRepository.save(newScrap);
            noticeScrapRepository.flush(); // 👈 [핵심] flush 추가
            noticeRepository.incrementScrapCount(noticeId);
            isScrapped = true;
        }
        
        Notice updatedNotice = noticeRepository.findById(noticeId).orElse(notice);

        return ScrapResponseDto.builder()
                .scrapCount(updatedNotice.getScrapCount())
                .isScrapped(isScrapped)
                .build();
    }
}