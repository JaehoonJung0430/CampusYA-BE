package com.campusya.service;

import com.campusya.dto.notice.NoticeDetailResponseDto;
import com.campusya.dto.notice.NoticeListResponseDto;
import com.campusya.dto.scrap.ScrapResponseDto; // 👈 변경
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;

public interface NoticeService {
    NoticeDetailResponseDto getNoticeDetail(Long noticeId);
    ScrapResponseDto toggleNoticeScrap(Long noticeId); // 👈 변경

    // 카테고리 목록 조회
    List<String> getNoticeCategories();

    // 공지사항 조회 (category 파라미터 추가)
    Page<NoticeListResponseDto> getNotices(String category, String query, Pageable pageable);
}