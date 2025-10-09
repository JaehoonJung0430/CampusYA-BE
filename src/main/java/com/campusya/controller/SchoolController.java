package com.campusya.controller;

import com.campusya.dto.school.CampusResponseDto;
import com.campusya.dto.school.DepartmentResponseDto;
import com.campusya.dto.school.SchoolResponseDto;
import com.campusya.service.SchoolService; // Service 임포트
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import org.springframework.web.bind.annotation.RequestParam;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/schools")
public class SchoolController {

    // final 필드로 Service를 선언하고, @RequiredArgsConstructor가 자동으로 주입해줍니다.
    private final SchoolService schoolService;

    @GetMapping
    public ResponseEntity<List<SchoolResponseDto>> searchSchools(@RequestParam String query) {
        List<SchoolResponseDto> schools = schoolService.searchSchools(query);
        return ResponseEntity.ok(schools);
    }

    @GetMapping("/{schoolId}/campuses")
    public ResponseEntity<List<CampusResponseDto>> getCampuses(@PathVariable Long schoolId) {
        List<CampusResponseDto> campuses = schoolService.getCampuses(schoolId);
        return ResponseEntity.ok(campuses);
    }

    @GetMapping("/campuses/{campusId}/departments")
    public ResponseEntity<List<DepartmentResponseDto>> getDepartments(
            @PathVariable Long campusId,
            @RequestParam(required = false) String query // 'query' 파라미터를 선택적으로 받도록 추가
    ) {
        List<DepartmentResponseDto> departments = schoolService.getDepartments(campusId, query); // service에 query 전달
        return ResponseEntity.ok(departments);
    }
}