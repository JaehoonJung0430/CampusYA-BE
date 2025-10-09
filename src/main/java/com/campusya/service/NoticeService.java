package com.campusya.service;

import com.campusya.dto.notice.NoticeDetailResponseDto;
import com.campusya.dto.notice.NoticeListResponseDto;

import java.util.List;

public interface NoticeService {
    List<NoticeListResponseDto> getNotices();
    NoticeDetailResponseDto getNoticeDetail(Long noticeId);
}