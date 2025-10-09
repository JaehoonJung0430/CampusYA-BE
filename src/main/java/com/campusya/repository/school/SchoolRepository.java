package com.campusya.repository.school;

import com.campusya.domain.school.School;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface SchoolRepository extends JpaRepository<School, Long> {
    // 이름에 특정 문자열을 포함하는 학교 목록을 대소문자 구분 없이 검색
    List<School> findByNameContainingIgnoreCase(String name);
}