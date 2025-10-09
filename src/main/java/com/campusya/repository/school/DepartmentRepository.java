package com.campusya.repository.school;

import com.campusya.domain.school.Department;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface DepartmentRepository extends JpaRepository<Department, Long> {
    // 특정 캠퍼스 ID에 속한 모든 학과를 검색
    List<Department> findAllByCampusId(Long campusId);

    // 특정 캠퍼스 내에서 이름에 특정 문자열을 포함하는 학과를 검색
    List<Department> findAllByCampusIdAndNameContainingIgnoreCase(Long campusId, String name);
}