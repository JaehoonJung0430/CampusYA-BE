package com.campusya.service.impl;

import com.campusya.domain.enums.MajorType;
import com.campusya.domain.notice.Notice;
import com.campusya.domain.notice.NoticeScrap;
import com.campusya.domain.school.Department;
import com.campusya.domain.user.User;
import com.campusya.domain.user.UserDepartment;
import com.campusya.dto.school.DepartmentResponseDto;
import com.campusya.dto.scrap.ScrapResponseDto;
import com.campusya.dto.notice.NoticeDetailResponseDto;
import com.campusya.dto.notice.NoticeListResponseDto;
import com.campusya.repository.notice.NoticeScrapRepository;
import com.campusya.repository.notice.NoticeRepository;
import com.campusya.repository.school.DepartmentRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.NoticeService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.Authentication;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NoticeServiceImpl implements NoticeService {

    private final NoticeRepository noticeRepository;
    private final NoticeScrapRepository noticeScrapRepository;
    private final DepartmentRepository departmentRepository;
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

    // [Sprint 3] Task 4: 공지사항용 학과 목록 조회 (정렬 로직 포함)
    @Override
    public List<DepartmentResponseDto> getNoticeDepartments() {
        User user = getCurrentUser();
        Long campusId = user.getCampus().getId();

        // 1. 캠퍼스의 모든 학과 조회
        List<Department> allDepartments = departmentRepository.findAllByCampusId(campusId);

        // 2. 유저의 학과 정보 조회 (주전공, 복수전공 등 식별 위함)
        List<UserDepartment> myDepartments = user.getDepartments();
        
        // 주전공 ID 찾기
        Set<Long> primaryMajorIds = myDepartments.stream()
                .filter(ud -> ud.getId().getMajorType() == MajorType.PRIMARY)
                .map(ud -> ud.getDepartment().getId())
                .collect(Collectors.toSet());

        // 부/복수전공 등 기타 전공 ID 찾기
        Set<Long> otherMajorIds = myDepartments.stream()
                .filter(ud -> ud.getId().getMajorType() != MajorType.PRIMARY)
                .map(ud -> ud.getDepartment().getId())
                .collect(Collectors.toSet());

        // 3. 정렬 로직 (Comparator)
        // [Fix] 컴파일러 타입 추론 오류 해결: Comparator<Department> 명시적 선언 및 comparingInt 사용
        Comparator<Department> deptComparator = Comparator.comparingInt(d -> {
            if (primaryMajorIds.contains(d.getId())) return 0; // 내 주전공 (최우선)
            if (otherMajorIds.contains(d.getId())) return 1;   // 내 기타 전공
            return 2;                                          // 나머지
        });
        
        allDepartments.sort(deptComparator.thenComparing(Department::getName));

        // 4. DTO 변환
        List<DepartmentResponseDto> responseList = new ArrayList<>();
        
        // 5. "전체 공지" 옵션을 리스트 최상단(0번 인덱스)에 추가
        responseList.add(DepartmentResponseDto.all());
        
        // 나머지 학과 추가
        responseList.addAll(allDepartments.stream()
                .map(DepartmentResponseDto::from)
                .toList());

        return responseList;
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
        List<String> safeCategories = (categories == null || categories.isEmpty() || categories.contains("전체")) 
                                      ? null : categories;

        Page<Notice> notices = noticeRepository.searchNotices(targetIds, departmentId, safeCategories, safeQuery, pageable);

        return notices.map(NoticeListResponseDto::from);
    }

    // =========================================================================
    // [V2] 로그인/비로그인 통합을 위한 Optional User 추출 헬퍼 메서드
    // =========================================================================
    private Optional<User> getOptionalCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        // 인증 객체가 없거나, 인증되지 않았거나, 스프링 시큐리티 기본 "anonymousUser"인 경우 empty 반환
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return Optional.empty();
        }
        return userRepository.findByEmail(auth.getName());
    }

    // =========================================================================
    // [V2] 학과 목록 조회 (비로그인: 가나다순 / 로그인: 내 전공 최상단 정렬)
    // =========================================================================
    @Override
    public List<DepartmentResponseDto> getNoticeDepartmentsV2(Long campusId) {
        // 1. 캠퍼스의 모든 학과 조회
        List<Department> allDepartments = departmentRepository.findAllByCampusId(campusId);
        Optional<User> optionalUser = getOptionalCurrentUser();

        // 2. 로그인 여부에 따른 정렬 분기
        if (optionalUser.isPresent()) {
            User user = optionalUser.get();
            List<UserDepartment> myDepartments = user.getDepartments();
            
            Set<Long> primaryMajorIds = myDepartments.stream()
                    .filter(ud -> ud.getId().getMajorType() == MajorType.PRIMARY)
                    .map(ud -> ud.getDepartment().getId())
                    .collect(Collectors.toSet());

            Set<Long> otherMajorIds = myDepartments.stream()
                    .filter(ud -> ud.getId().getMajorType() != MajorType.PRIMARY)
                    .map(ud -> ud.getDepartment().getId())
                    .collect(Collectors.toSet());

            Comparator<Department> deptComparator = Comparator.comparingInt(d -> {
                if (primaryMajorIds.contains(d.getId())) return 0;
                if (otherMajorIds.contains(d.getId())) return 1;
                return 2;
            });
            
            allDepartments.sort(deptComparator.thenComparing(Department::getName));
        } else {
            // 비로그인 상태일 경우 그냥 가나다순 정렬
            allDepartments.sort(Comparator.comparing(Department::getName));
        }

        // 3. DTO 변환 및 "전체 공지" 추가
        List<DepartmentResponseDto> responseList = new ArrayList<>();
        responseList.add(DepartmentResponseDto.all());
        responseList.addAll(allDepartments.stream().map(DepartmentResponseDto::from).toList());

        return responseList;
    }

    // =========================================================================
    // [V2] 카테고리 목록 조회
    // =========================================================================
    @Override
    public List<String> getNoticeCategoriesV2(Long campusId, Long departmentId) {
        // 유저 소속 캠퍼스가 아닌, Path로 넘어온 campusId를 직접 List로 감싸서 조회
        return noticeRepository.findDistinctCategories(List.of(campusId), departmentId);
    }

    // =========================================================================
    // [V2] 공지사항 목록 조회 (List 조회는 V1/V2 모두 개인화 필드가 없으므로 campusId만 교체)
    // =========================================================================
    @Override
    public Page<NoticeListResponseDto> getNoticesV2(Long campusId, Long departmentId, List<String> categories, String query, Pageable pageable) {
        String safeQuery = (query != null && !query.isBlank()) ? query : null;
        List<String> safeCategories = (categories == null || categories.isEmpty() || categories.contains("전체")) 
                                      ? null : categories;

        // Path로 넘어온 campusId 기반으로 검색
        Page<Notice> notices = noticeRepository.searchNotices(List.of(campusId), departmentId, safeCategories, safeQuery, pageable);

        return notices.map(NoticeListResponseDto::from);
    }

    // =========================================================================
    // [V2] 공지사항 상세 조회 (비로그인: isScrapped = false 처리)
    // =========================================================================
    @Override
    @Transactional
    public NoticeDetailResponseDto getNoticeDetailV2(Long campusId, Long noticeId) {
        Notice notice = noticeRepository.findById(noticeId)
                .orElseThrow(() -> new IllegalArgumentException("해당 공지사항을 찾을 수 없습니다."));

        // 캠퍼스 검증 (외부인이 다른 캠퍼스 ID를 넣고 찍어보지 못하도록)
        if (!notice.getCampus().getId().equals(campusId)) {
            throw new AccessDeniedException("해당 캠퍼스의 공지사항이 아닙니다.");
        }

        noticeRepository.incrementViewCount(noticeId);
        Notice updatedNotice = noticeRepository.findById(noticeId).orElseThrow();

        // 로그인 여부에 따른 스크랩 여부 판별
        boolean isScrapped = false;
        Optional<User> optionalUser = getOptionalCurrentUser();
        if (optionalUser.isPresent()) {
            isScrapped = noticeScrapRepository.existsByNoticeAndUser(updatedNotice, optionalUser.get());
        }

        return NoticeDetailResponseDto.from(updatedNotice, isScrapped);
    }
}