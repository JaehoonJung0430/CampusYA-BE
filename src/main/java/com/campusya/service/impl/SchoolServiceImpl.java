package com.campusya.service.impl;

import com.campusya.dto.school.CampusResponseDto;
import com.campusya.dto.school.DepartmentResponseDto;
import com.campusya.dto.school.SchoolResponseDto;
import com.campusya.repository.school.CampusRepository;
import com.campusya.repository.school.DepartmentRepository;
import com.campusya.repository.school.SchoolRepository;
import com.campusya.service.SchoolService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SchoolServiceImpl implements SchoolService {

    private final SchoolRepository schoolRepository;
    private final CampusRepository campusRepository;
    private final DepartmentRepository departmentRepository;

    @Override
    public List<SchoolResponseDto> searchSchools(String query) {
        // Repository를 사용해 DB에서 School 엔티티 목록을 조회
        return schoolRepository.findByNameContainingIgnoreCase(query)
                .stream() // 조회 결과를 스트림으로 변환
                .map(SchoolResponseDto::from) // 각 School 엔티티를 SchoolResponseDto로 변환
                .toList(); // 결과를 다시 List로 수집
    }

    @Override
    public List<CampusResponseDto> getCampuses(Long schoolId) {
        return campusRepository.findAllBySchoolId(schoolId)
                .stream()
                .map(CampusResponseDto::from)
                .toList();
    }

    @Override
    public List<DepartmentResponseDto> getDepartments(Long campusId, String query) {
        // query가 null이거나 비어있으면, 기존처럼 모든 학과를 반환
        if (query == null || query.isBlank()) {
            return departmentRepository.findAllByCampusId(campusId)
                    .stream()
                    .map(DepartmentResponseDto::from)
                    .toList();
        }
        // query가 있으면, 해당 캠퍼스 내에서 학과 이름으로 검색
        return departmentRepository.findAllByCampusIdAndNameContainingIgnoreCase(campusId, query)
                .stream()
                .map(DepartmentResponseDto::from)
                .toList();
    }
}