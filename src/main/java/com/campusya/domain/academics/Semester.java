package com.campusya.domain.academics;

import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "semester", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"user_id", "grade", "term"})
})
public class Semester extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "semester_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private Integer grade; // 1~6, 0(ETC)

    @Column(nullable = false)
    private String term; // "1", "2"

    private boolean isOutside;

    // --- 해당 학기 요약 정보 (캐싱) ---
    private Double semesterGpa = 0.0;
    private Double semesterMajorGpa = 0.0;
    private Integer semesterCredits = 0;
    private Integer semesterMajorCredits = 0;

    @OneToMany(mappedBy = "semester", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Course> courses = new ArrayList<>();

    @Builder
    public Semester(User user, Integer grade, String term, boolean isOutside) {
        this.user = user;
        this.grade = grade;
        this.term = term;
        this.isOutside = isOutside;
    }

    public void updateStats(Double gpa, Double majorGpa, Integer credits, Integer majorCredits) {
        this.semesterGpa = gpa;
        this.semesterMajorGpa = majorGpa;
        this.semesterCredits = credits;
        this.semesterMajorCredits = majorCredits;
    }
}