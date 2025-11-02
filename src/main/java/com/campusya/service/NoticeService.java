package com.campusya.service;

import com.campusya.dto.notice.NoticeDetailResponseDto;
import com.campusya.dto.notice.NoticeListResponseDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface NoticeService {
    Page<NoticeListResponseDto> getNotices(String query, Pageable pageable);
    NoticeDetailResponseDto getNoticeDetail(Long noticeId);
}