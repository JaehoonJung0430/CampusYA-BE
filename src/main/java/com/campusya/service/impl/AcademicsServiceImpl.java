package com.campusya.service.impl;

import com.campusya.domain.academics.Course;
import com.campusya.domain.academics.Semester;
import com.campusya.domain.academics.UserSpec;
import com.campusya.domain.enums.Grade;
import com.campusya.domain.user.User;
import com.campusya.dto.academics.AcademicsDtos.*;
import com.campusya.repository.academics.CourseRepository;
import com.campusya.repository.academics.SemesterRepository;
import com.campusya.repository.academics.UserSpecRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.AcademicsService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class AcademicsServiceImpl implements AcademicsService {

    private final UserRepository userRepository;
    private final SemesterRepository semesterRepository;
    private final CourseRepository courseRepository;
    private final UserSpecRepository userSpecRepository;

    @Override
    @Transactional(readOnly = true)
    public AcademicsResponseDto getAcademics() {
        User user = getCurrentUser();
        
        // 1. 학기 조회 및 정렬 (ETC 학기 맨 뒤로)
        List<Semester> semesters = semesterRepository.findAllByUserWithCourses(user);
        
        // [수정] 백엔드 정렬 로직 추가: Grade가 0(ETC)이면 999로 취급하여 맨 뒤로 보냄
        List<SemesterResponseDto> sortedSemesters = semesters.stream()
                .sorted(Comparator.comparingInt((Semester s) -> s.getGrade() == 0 ? 999 : s.getGrade())
                        .thenComparing(Semester::getTerm))
                .map(SemesterResponseDto::from)
                .collect(Collectors.toList());

        // 2. 스펙 조회
        List<UserSpec> specs = userSpecRepository.findAllByUserOrderByDateDesc(user);

        return AcademicsResponseDto.of(user, sortedSemesters, specs.stream().map(UserSpecResponseDto::from).toList());
    }

    // ... createCourse, updateCourse, deleteCourse, createUserSpec, deleteUserSpec 등 기존 로직 유지 ...
    @Override
    public AcademicsUpdateResponseDto createCourse(Long semesterId, CourseCreateRequestDto dto) {
        User user = getCurrentUser();
        Semester semester = semesterRepository.findById(semesterId)
                .orElseThrow(() -> new IllegalArgumentException("학기 정보를 찾을 수 없습니다."));
        
        if (!semester.getUser().getId().equals(user.getId())) {
            throw new IllegalArgumentException("본인의 학기 정보만 수정할 수 있습니다.");
        }

        Course course = Course.builder()
                .semester(semester)
                .name(dto.name())
                .credit(dto.credit())
                .grade(dto.grade())
                .isMajor(dto.isMajor())
                .build();
        
        courseRepository.save(course);
        semester.getCourses().add(course);

        updateSemesterStats(semester);
        updateUserStats(user);

        return buildUpdateResponse(course.getId(), user, semester);
    }

    @Override
    public AcademicsUpdateResponseDto updateCourse(Long courseId, CourseUpdateRequestDto dto) {
        User user = getCurrentUser();
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new IllegalArgumentException("과목을 찾을 수 없습니다."));
        
        if (!course.getSemester().getUser().getId().equals(user.getId())) {
            throw new IllegalArgumentException("권한이 없습니다.");
        }

        course.update(dto.name(), dto.credit(), dto.grade(), dto.isMajor());
        
        Semester semester = course.getSemester();
        updateSemesterStats(semester);
        updateUserStats(user);

        return buildUpdateResponse(course.getId(), user, semester);
    }

    @Override
    public AcademicsUpdateResponseDto deleteCourse(Long courseId) {
        User user = getCurrentUser();
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new IllegalArgumentException("과목을 찾을 수 없습니다."));

        if (!course.getSemester().getUser().getId().equals(user.getId())) {
            throw new IllegalArgumentException("권한이 없습니다.");
        }

        Semester semester = course.getSemester();
        semester.getCourses().remove(course);
        courseRepository.delete(course);

        updateSemesterStats(semester);
        updateUserStats(user);

        return buildUpdateResponse(null, user, semester);
    }

    @Override
    public UserSpecResponseDto createUserSpec(UserSpecCreateRequestDto dto) {
        User user = getCurrentUser();
        UserSpec spec = UserSpec.builder()
                .user(user)
                .name(dto.name())
                .date(dto.date())
                .build();
        userSpecRepository.save(spec);
        return UserSpecResponseDto.from(spec);
    }

    @Override
    public void deleteUserSpec(Long specId) {
        User user = getCurrentUser();
        UserSpec spec = userSpecRepository.findById(specId)
                .orElseThrow(() -> new IllegalArgumentException("스펙을 찾을 수 없습니다."));
        
        if (!spec.getUser().getId().equals(user.getId())) {
            throw new IllegalArgumentException("권한이 없습니다.");
        }
        userSpecRepository.delete(spec);
    }

    @Override
    public AcademicsUpdateResponseDto resetSemester(Long semesterId) {
        User user = getCurrentUser();
        Semester semester = semesterRepository.findById(semesterId)
                .orElseThrow(() -> new IllegalArgumentException("학기 정보를 찾을 수 없습니다."));

        if (!semester.getUser().getId().equals(user.getId())) {
            throw new IllegalArgumentException("권한이 없습니다.");
        }

        // 해당 학기의 과목만 전체 삭제 (학기 객체는 유지)
        semester.getCourses().clear();
        semester.updateStats(0.0, 0.0, 0, 0);
        
        updateUserStats(user); // 유저 전체 통계 재계산

        return buildUpdateResponse(null, user, semester);
    }

    @Override
    public AcademicsUpdateResponseDto updateGraduationRequirements(RequirementUpdateRequestDto dto) {
        User user = getCurrentUser();
        
        Integer newTotal = dto.requiredTotalCredits() != null ? dto.requiredTotalCredits() : user.getRequiredTotalCredits();
        Integer newMajor = dto.requiredMajorCredits() != null ? dto.requiredMajorCredits() : user.getRequiredMajorCredits();
        
        user.updateGraduationRequirements(newTotal, newMajor);
        
        // 요구 학점만 변경될 때는 학기(semester) 정보가 연관되지 않으므로 null을 전달합니다.
        return buildUpdateResponse(null, user, null);
    }

    // --- Private Helpers ---

    private void updateSemesterStats(Semester semester) {
        List<Course> courses = semester.getCourses();
        StatsResult total = calculateStats(courses, false);
        StatsResult major = calculateStats(courses, true);
        semester.updateStats(total.gpa, major.gpa, total.credits, major.credits);
    }

    private void updateUserStats(User user) {
        List<Semester> allSemesters = semesterRepository.findAllByUserWithCourses(user);
        List<Course> allCourses = allSemesters.stream()
                .flatMap(s -> s.getCourses().stream())
                .toList();

        StatsResult total = calculateStats(allCourses, false);
        StatsResult major = calculateStats(allCourses, true);
        user.updateAcademicStats(total.gpa, major.gpa, total.credits, major.credits);
    }

    private record StatsResult(double gpa, int credits) {}

    private StatsResult calculateStats(List<Course> courses, boolean onlyMajor) {
        double totalScoreSum = 0.0;
        int calcCreditSum = 0;
        int earnedCreditSum = 0;

        for (Course c : courses) {
            if (onlyMajor && !c.isMajor()) continue;
            Grade g = c.getGrade();
            if (g.isCreditAcknowledged()) earnedCreditSum += c.getCredit();
            if (g.isCalculationIncluded()) {
                totalScoreSum += (c.getCredit() * g.getScore());
                calcCreditSum += c.getCredit();
            }
        }

        double gpa = (calcCreditSum > 0) ? (totalScoreSum / calcCreditSum) : 0.0;
        gpa = Math.round(gpa * 100.0) / 100.0;

        return new StatsResult(gpa, earnedCreditSum);
    }

    private AcademicsUpdateResponseDto buildUpdateResponse(Long id, User user, Semester semester) {
        return AcademicsUpdateResponseDto.builder()
                .id(id)
                .updatedSummary(new AcademicSummaryDto(
                        user.getTotalGpa(), user.getMajorGpa(),
                        user.getTotalCredits(), user.getMajorCredits(),
                        user.getRequiredTotalCredits(), user.getRequiredMajorCredits()))
                .updatedSemester(semester != null ? SemesterSummaryDto.from(semester) : null)
                .build();
    }

    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));
    }
}