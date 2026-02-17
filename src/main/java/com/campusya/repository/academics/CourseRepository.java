package com.campusya.repository.academics;

import com.campusya.domain.academics.Course;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseRepository extends JpaRepository<Course, Long> {
}