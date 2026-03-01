package com.campusya.service;

import com.campusya.dto.academics.AcademicsDtos.*;

public interface AcademicsService {
    // 조회
    AcademicsResponseDto getAcademics();

    // 과목 관리
    AcademicsUpdateResponseDto createCourse(Long semesterId, CourseCreateRequestDto dto);
    AcademicsUpdateResponseDto updateCourse(Long courseId, CourseUpdateRequestDto dto);
    AcademicsUpdateResponseDto deleteCourse(Long courseId);

    // 스펙 관리
    UserSpecResponseDto createUserSpec(UserSpecCreateRequestDto dto);
    void deleteUserSpec(Long specId);

    // 학기 초기화
    AcademicsUpdateResponseDto resetSemester(Long semesterId);

    // 요구 학점 관리
    AcademicsUpdateResponseDto updateGraduationRequirements(RequirementUpdateRequestDto dto);
}