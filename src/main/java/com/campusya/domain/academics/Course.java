package com.campusya.domain.academics;

import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.enums.Grade;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "course")
public class Course extends BaseEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "course_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "semester_id", nullable = false)
    private Semester semester;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private Integer credit;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Grade grade;

    private boolean isMajor;

    @Builder
    public Course(Semester semester, String name, Integer credit, Grade grade, boolean isMajor) {
        this.semester = semester;
        this.name = name;
        this.credit = credit;
        this.grade = grade;
        this.isMajor = isMajor;
    }

    public void update(String name, Integer credit, Grade grade, boolean isMajor) {
        this.name = name;
        this.credit = credit;
        this.grade = grade;
        this.isMajor = isMajor;
    }
}