package com.campusya.service;

import com.campusya.dto.notice.NoticeDetailResponseDto;
import com.campusya.dto.notice.NoticeListResponseDto;
import com.campusya.dto.school.DepartmentResponseDto;
import com.campusya.dto.scrap.ScrapResponseDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;

public interface NoticeService {
    NoticeDetailResponseDto getNoticeDetail(Long noticeId);
    ScrapResponseDto toggleNoticeScrap(Long noticeId);
    
    // [Sprint 3] Task 4: 공지사항용 학과 목록 조회 (정렬됨)
    List<DepartmentResponseDto> getNoticeDepartments();

    List<String> getNoticeCategories(Long departmentId);
    Page<NoticeListResponseDto> getNotices(Long departmentId, List<String> categories, String query, Pageable pageable);
}