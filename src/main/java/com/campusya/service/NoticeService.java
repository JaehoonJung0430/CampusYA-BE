package com.campusya.service;

import com.campusya.dto.notice.NoticeDetailResponseDto;
import com.campusya.dto.notice.NoticeListResponseDto;
import com.campusya.dto.scrap.ScrapResponseDto; // 👈 변경
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface NoticeService {
    Page<NoticeListResponseDto> getNotices(String query, Pageable pageable);
    NoticeDetailResponseDto getNoticeDetail(Long noticeId);
    ScrapResponseDto toggleNoticeScrap(Long noticeId); // 👈 변경
}