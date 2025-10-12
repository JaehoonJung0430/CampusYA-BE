package com.campusya.repository.school;

import com.campusya.domain.school.Campus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface CampusRepository extends JpaRepository<Campus, Long> {
    // 특정 학교 ID에 속한 모든 캠퍼스를 검색
    List<Campus> findAllBySchoolId(Long schoolId);
}