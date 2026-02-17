package com.campusya.repository.academics;

import com.campusya.domain.academics.Semester;
import com.campusya.domain.user.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SemesterRepository extends JpaRepository<Semester, Long> {

    // [Fix] 컴파일 에러 해결: 단순 조회 메서드 추가
    List<Semester> findAllByUser(User user);

    // 유저의 모든 학기를 학년-학기 순으로 정렬하여 조회
    // 0학년(ETC)은 가장 마지막에 오도록 정렬
    List<Semester> findAllByUserOrderByGradeAscTermAsc(User user);

    Optional<Semester> findByUserAndGradeAndTerm(User user, Integer grade, String term);
    
    // 특정 유저의 학기 데이터 존재 여부 (초기화 로직용)
    boolean existsByUser(User user);

    // [성능 최적화] N+1 방지: 유저의 학기와 과목을 한 번에 가져옴
    @Query("SELECT DISTINCT s FROM Semester s LEFT JOIN FETCH s.courses WHERE s.user = :user ORDER BY s.grade ASC, s.term ASC")
    List<Semester> findAllByUserWithCourses(@Param("user") User user);
}