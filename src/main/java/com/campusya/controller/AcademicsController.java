package com.campusya.controller;

import com.campusya.dto.academics.AcademicsDtos.*;
import com.campusya.service.AcademicsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Academics", description = "학업 성취도(성적) 및 스펙 관리 API")
@RestController
@RequestMapping("/users/me/academics")
@RequiredArgsConstructor
public class AcademicsController {

    private final AcademicsService academicsService;

    @Operation(summary = "학기 및 성적/스펙 전체 조회", description = """
        내 학업 관리 탭 진입 시 호출하는 API입니다.
        
        **[응답 구조]**
        1. **summary**: 전체 평점, 전공 평점, 총 이수학점 요약 정보입니다.
        2. **semesters**: 1-1학기부터 6-2학기까지 학년/학기 순으로 정렬되며, **기타 학기(ETC)는 맨 마지막**에 위치합니다.
           - 각 학기(`semesterId`) 안에 수강 과목(`courses`) 리스트가 들어있습니다.
        3. **specs**: 등록된 스펙 목록입니다.
        """)
    @GetMapping
    public ResponseEntity<AcademicsResponseDto> getAcademics() {
        return ResponseEntity.ok(academicsService.getAcademics());
    }

    @Operation(summary = "과목 추가 (성적 입력)", description = """
        특정 학기(`semesterId`)에 새로운 과목을 추가합니다.
        응답으로 갱신된 전체 통계와 해당 학기 통계를 반환하므로, 프론트엔드 상태를 즉시 업데이트해주세요.
        """)
    @PostMapping("/semesters/{semesterId}/courses")
    public ResponseEntity<AcademicsUpdateResponseDto> createCourse(
            @PathVariable Long semesterId,
            @RequestBody CourseCreateRequestDto dto) {
        return ResponseEntity.ok(academicsService.createCourse(semesterId, dto));
    }

    @Operation(summary = "과목 수정", description = "등록된 과목 정보를 수정하고 통계를 재계산합니다.")
    @PatchMapping("/courses/{courseId}")
    public ResponseEntity<AcademicsUpdateResponseDto> updateCourse(
            @PathVariable Long courseId,
            @RequestBody CourseUpdateRequestDto dto) {
        return ResponseEntity.ok(academicsService.updateCourse(courseId, dto));
    }

    @Operation(summary = "과목 삭제", description = "등록된 과목을 삭제하고 통계를 재계산합니다.")
    @DeleteMapping("/courses/{courseId}")
    public ResponseEntity<AcademicsUpdateResponseDto> deleteCourse(@PathVariable Long courseId) {
        return ResponseEntity.ok(academicsService.deleteCourse(courseId));
    }

    @Operation(summary = "스펙 추가", description = "새로운 스펙을 등록합니다.")
    @PostMapping("/specs")
    public ResponseEntity<UserSpecResponseDto> createUserSpec(@RequestBody UserSpecCreateRequestDto dto) {
        return ResponseEntity.ok(academicsService.createUserSpec(dto));
    }

    @Operation(summary = "스펙 삭제", description = "등록된 스펙을 삭제합니다.")
    @DeleteMapping("/specs/{specId}")
    public ResponseEntity<Void> deleteUserSpec(@PathVariable Long specId) {
        academicsService.deleteUserSpec(specId);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "학기별 수업 정보 초기화", description = """
        특정 학기(`semesterId`)에 등록된 **모든 수업 정보를 삭제**하고,
        해당 학기의 평점/학점 통계를 0으로 초기화합니다. (유저 전체 통계도 갱신됩니다)
        
        - 해당 학기(`semesterId`) 객체 자체는 삭제되지 않고 내부 데이터만 비워집니다.
        - 다른 학기 정보나 스펙은 유지됩니다.
        """)
    @DeleteMapping("/semesters/{semesterId}/reset")
    public ResponseEntity<AcademicsUpdateResponseDto> resetSemester(@PathVariable Long semesterId) {
        return ResponseEntity.ok(academicsService.resetSemester(semesterId));
    }

    @Operation(
        summary = "졸업 요구 학점 수정", 
        description = """
            사용자 개인의 졸업 요구 총 이수학점 및 전공 이수학점을 수정합니다.
            
            **[참고: 부분 수정 지원]**
            두 가지 학점 중 변경하고 싶은 항목만 전송하면 됩니다.
            보내지 않은 항목(또는 `null`로 보낸 항목)은 기존에 설정된 값이 그대로 유지됩니다.
            """
    )
    @PatchMapping("/requirements")
    public ResponseEntity<AcademicsUpdateResponseDto> updateGraduationRequirements(@RequestBody RequirementUpdateRequestDto dto) {
        return ResponseEntity.ok(academicsService.updateGraduationRequirements(dto));
    }
}