package com.campusya.controller;

import com.campusya.domain.enums.MajorType;
import com.campusya.dto.school.CampusResponseDto;
import com.campusya.dto.school.DepartmentResponseDto;
import com.campusya.dto.school.SchoolResponseDto;
import com.campusya.service.SchoolService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "School", description = "학교/캠퍼스/학과 정보 조회 API")
@RestController
@RequiredArgsConstructor
public class SchoolController {

    private final SchoolService schoolService;

    @Operation(summary = "학교 이름 검색", description = "회원가입 시, 키워드(query)를 포함하는 학교 목록을 조회합니다.")
    @ApiResponse(responseCode = "200", description = "검색 성공")
    @GetMapping("/schools")
    public ResponseEntity<List<SchoolResponseDto>> searchSchools(
            @RequestParam String query // 👈 파라미터 이름을 'name'에서 'query'로 수정
    ) {
        // 👇 호출하는 메소드 이름을 'searchSchools'로 수정
        return ResponseEntity.ok(schoolService.searchSchools(query));
    }

    @Operation(summary = "캠퍼스 목록 조회", description = "특정 학교(schoolId)에 속한 모든 캠퍼스 목록을 조회합니다.")
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @GetMapping("/schools/{schoolId}/campuses")
    public ResponseEntity<List<CampusResponseDto>> getCampusesBySchool(
            @PathVariable Long schoolId
    ) {
        // 👇 호출하는 메소드 이름을 'getCampuses'로 수정
        return ResponseEntity.ok(schoolService.getCampuses(schoolId));
    }

    @Operation(summary = "학과 목록 조회", description = "특정 캠퍼스(campusId)에 속한 모든 학과 목록을 조회합니다. `query` 파라미터로 학과 이름 검색이 가능합니다.")
    @Parameter(name = "query", description = "검색할 학과 이름 키워드 (선택 사항)", example = "컴퓨터")
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @GetMapping("/campuses/{campusId}/departments")
    public ResponseEntity<List<DepartmentResponseDto>> getDepartmentsByCampus(
            @PathVariable Long campusId,
            @RequestParam(required = false) String query // 👈 파라미터를 'MajorType'에서 'String query'로 수정
    ) {
        // 👇 호출하는 메소드 이름을 'getDepartments'로 수정
        return ResponseEntity.ok(schoolService.getDepartments(campusId, query));
    }
}