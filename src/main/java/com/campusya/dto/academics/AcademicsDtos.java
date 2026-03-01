package com.campusya.dto.academics;

import com.campusya.domain.academics.Course;
import com.campusya.domain.academics.Semester;
import com.campusya.domain.academics.UserSpec;
import com.campusya.domain.enums.Grade;
import com.campusya.domain.user.User;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.LocalDate;
import java.util.List;

public class AcademicsDtos {

    // --- [Response] 메인 조회 (GET /users/me/academics) ---
    @Builder
    public record AcademicsResponseDto(
            AcademicSummaryDto summary,
            List<SemesterResponseDto> semesters,
            List<UserSpecResponseDto> specs
    ) {
        public static AcademicsResponseDto of(User user, List<SemesterResponseDto> semesters, List<UserSpecResponseDto> specs) {
            return AcademicsResponseDto.builder()
                    .summary(new AcademicSummaryDto(
                            user.getTotalGpa(),
                            user.getMajorGpa(),
                            user.getTotalCredits(),
                            user.getMajorCredits(),
                            // 유저 엔티티에서 요구 학점 정보를 가져와 요약(Summary)에 포함시킵니다.
                            user.getRequiredTotalCredits(),
                            user.getRequiredMajorCredits()
                    ))
                    .semesters(semesters)
                    .specs(specs)
                    .build();
        }
    }

    /**
     * 프론트엔드가 요구 학점을 화면에 렌더링하고 
     * 달성률(%)을 계산할 수 있도록 필드를 추가했습니다.
     */
    @Builder
    public record AcademicSummaryDto(
            @Schema(description = "현재 총 평점") Double totalGpa,
            @Schema(description = "현재 전공 평점") Double majorGpa,
            @Schema(description = "현재 총 취득 학점") Integer totalCredits,
            @Schema(description = "현재 전공 취득 학점") Integer majorCredits,
            
            // 프론트엔드 달성률 계산용 졸업 요구 학점
            @Schema(description = "졸업을 위한 목표 총 이수학점 (기본 132)", example = "132")
            Integer requiredTotalCredits,
            
            @Schema(description = "졸업을 위한 목표 전공 이수학점 (기본 50)", example = "50")
            Integer requiredMajorCredits
    ) {}

    @Builder
    public record SemesterResponseDto(
            Long semesterId,
            Integer grade,
            String term,
            boolean isOutside,
            Double semesterGpa,
            Double semesterMajorGpa,
            Integer semesterCredits,
            Integer semesterMajorCredits,
            List<CourseResponseDto> courses
    ) {
        public static SemesterResponseDto from(Semester semester) {
            return SemesterResponseDto.builder()
                    .semesterId(semester.getId())
                    .grade(semester.getGrade())
                    .term(semester.getTerm())
                    .isOutside(semester.isOutside())
                    .semesterGpa(semester.getSemesterGpa())
                    .semesterMajorGpa(semester.getSemesterMajorGpa())
                    .semesterCredits(semester.getSemesterCredits())
                    .semesterMajorCredits(semester.getSemesterMajorCredits())
                    .courses(semester.getCourses().stream()
                            .map(CourseResponseDto::from)
                            .toList())
                    .build();
        }
    }

    @Builder
    public record CourseResponseDto(
            Long courseId,
            String name,
            Integer credit,
            Grade grade,
            boolean isMajor
    ) {
        public static CourseResponseDto from(Course course) {
            return CourseResponseDto.builder()
                    .courseId(course.getId())
                    .name(course.getName())
                    .credit(course.getCredit())
                    .grade(course.getGrade())
                    .isMajor(course.isMajor())
                    .build();
        }
    }

    @Builder
    public record UserSpecResponseDto(
            Long specId,
            String name,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
            LocalDate date
    ) {
        public static UserSpecResponseDto from(UserSpec spec) {
            return UserSpecResponseDto.builder()
                    .specId(spec.getId())
                    .name(spec.getName())
                    .date(spec.getDate())
                    .build();
        }
    }

    // --- [Response] 변경 후 통계 응답 (POST/PATCH/DELETE) ---
    @Builder
    public record AcademicsUpdateResponseDto(
            Long id, // 생성된 courseId or specId (삭제 시 null)
            AcademicSummaryDto updatedSummary,
            SemesterSummaryDto updatedSemester // 스펙 변경 시에는 null
    ) {}

    @Builder
    public record SemesterSummaryDto(
            Double semesterGpa,
            Double semesterMajorGpa,
            Integer semesterCredits,
            Integer semesterMajorCredits
    ) {
        public static SemesterSummaryDto from(Semester semester) {
            return SemesterSummaryDto.builder()
                    .semesterGpa(semester.getSemesterGpa())
                    .semesterMajorGpa(semester.getSemesterMajorGpa())
                    .semesterCredits(semester.getSemesterCredits())
                    .semesterMajorCredits(semester.getSemesterMajorCredits())
                    .build();
        }
    }

    // --- [Request] 요청 DTO ---
    
    /**
     * 사용자가 본인의 졸업 요구 학점을 직접 변경할 때 사용하는 DTO입니다.
     * 복수전공, 편입 등 학사 변동에 따라 개인화된 목표 설정이 가능합니다.
     */
    @Builder
    public record RequirementUpdateRequestDto(
            @Schema(description = "변경할 졸업 총 요구 학점 (null이면 변경 안 함)", example = "132")
            Integer requiredTotalCredits,

            @Schema(description = "변경할 졸업 전공 요구 학점 (null이면 변경 안 함)", example = "50")
            Integer requiredMajorCredits
    ) {}

    public record CourseCreateRequestDto(
            String name,
            Integer credit,
            Grade grade,
            boolean isMajor
    ) {}

    public record CourseUpdateRequestDto(
            String name,
            Integer credit,
            Grade grade,
            Boolean isMajor
    ) {}

    public record UserSpecCreateRequestDto(
            String name,
            LocalDate date
    ) {}
}