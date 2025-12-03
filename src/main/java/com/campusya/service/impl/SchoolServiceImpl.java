package com.campusya.service.impl;

import com.campusya.domain.enums.CampusType;
import com.campusya.domain.school.Campus;
import com.campusya.domain.user.User; // 👈 추가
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

import java.util.ArrayList;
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
        return schoolRepository.findByNameContainingIgnoreCase(query)
                .stream()
                .map(SchoolResponseDto::from)
                .toList();
    }

    @Override
    public List<CampusResponseDto> getCampuses(Long schoolId) {
        return campusRepository.findAllBySchoolId(schoolId)
                .stream()
                // 🔹 [수정] 회원가입 시 '공통 캠퍼스'는 제외 (선택 불가)
                .filter(c -> c.getType() != CampusType.COMMON)
                .map(CampusResponseDto::from)
                .toList();
    }

    @Override
    public List<DepartmentResponseDto> getDepartments(Long campusId, String query) {
        if (query == null || query.isBlank()) {
            return departmentRepository.findAllByCampusId(campusId)
                    .stream()
                    .map(DepartmentResponseDto::from)
                    .toList();
        }
        return departmentRepository.findAllByCampusIdAndNameContainingIgnoreCase(campusId, query)
                .stream()
                .map(DepartmentResponseDto::from)
                .toList();
    }

    /**
     * 🔹 [신규] Helper: 유저가 접근 가능한 캠퍼스 ID 목록 반환
     * (내 캠퍼스 + 같은 학교의 공통 캠퍼스)
     */
    public List<Long> getAccessibleCampusIds(User user) {
        Long myCampusId = user.getCampus().getId();
        Long schoolId = user.getCampus().getSchool().getId();
        
        List<Long> ids = new ArrayList<>();
        ids.add(myCampusId);
        
        // 공통 캠퍼스 추가 (DB 조회 캐싱 권장, 일단 직접 조회)
        campusRepository.findAllBySchoolId(schoolId).stream()
                .filter(c -> c.getType() == CampusType.COMMON)
                .map(Campus::getId)
                .forEach(ids::add);
        
        return ids;
    }
}