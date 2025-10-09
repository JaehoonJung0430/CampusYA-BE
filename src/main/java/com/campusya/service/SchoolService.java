package com.campusya.service;

import com.campusya.dto.school.CampusResponseDto;
import com.campusya.dto.school.DepartmentResponseDto;
import com.campusya.dto.school.SchoolResponseDto;

import java.util.List;

public interface SchoolService {

    List<SchoolResponseDto> searchSchools(String query);

    List<CampusResponseDto> getCampuses(Long schoolId);

    List<DepartmentResponseDto> getDepartments(Long campusId, String query);
}