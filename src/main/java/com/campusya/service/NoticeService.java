package com.campusya.service;

import com.campusya.dto.notice.NoticeDetailResponseDto;
import com.campusya.dto.notice.NoticeListResponseDto;
import com.campusya.dto.scrap.ScrapResponseDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;

public interface NoticeService {
    NoticeDetailResponseDto getNoticeDetail(Long noticeId);
    ScrapResponseDto toggleNoticeScrap(Long noticeId);

    List<String> getNoticeCategories(Long departmentId);

    // [Sprint 3] categories(다중 선택) 파라미터 수정
    Page<NoticeListResponseDto> getNotices(Long departmentId, List<String> categories, String query, Pageable pageable);
}