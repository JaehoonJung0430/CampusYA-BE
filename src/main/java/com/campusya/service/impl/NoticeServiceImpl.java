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

import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NoticeServiceImpl implements NoticeService {

    private final NoticeRepository noticeRepository;
    private final UserRepository userRepository;

    @Override
    public List<NoticeListResponseDto> getNotices() {
        // 1. 현재 로그인한 사용자의 이메일(ID) 가져오기
        String email = SecurityContextHolder.getContext().getAuthentication().getName();

        // 2. 이메일로 User 엔티티 조회
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        // 3. 사용자의 campusId를 사용하여 해당 캠퍼스의 공지사항만 조회
        Long campusId = user.getCampus().getId();
        return noticeRepository.findAllByCampusIdOrderByCreatedAtDesc(campusId)
                .stream()
                .map(NoticeListResponseDto::from)
                .toList();
    }

    @Override
    public NoticeDetailResponseDto getNoticeDetail(Long noticeId) {
        Notice notice = noticeRepository.findById(noticeId)
                .orElseThrow(() -> new IllegalArgumentException("해당 공지사항을 찾을 수 없습니다."));
        return NoticeDetailResponseDto.from(notice);
    }
}