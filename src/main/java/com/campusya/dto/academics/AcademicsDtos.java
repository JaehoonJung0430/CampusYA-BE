package com.campusya.dto.academics;

import com.campusya.domain.academics.Course;
import com.campusya.domain.academics.Semester;
import com.campusya.domain.academics.UserSpec;
import com.campusya.domain.enums.Grade;
import com.campusya.domain.user.User;
import com.fasterxml.jackson.annotation.JsonFormat;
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
                            user.getMajorCredits()
                    ))
                    .semesters(semesters)
                    .specs(specs)
                    .build();
        }
    }

    @Builder
    public record AcademicSummaryDto(
            Double totalGpa,
            Double majorGpa,
            Integer totalCredits,
            Integer majorCredits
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