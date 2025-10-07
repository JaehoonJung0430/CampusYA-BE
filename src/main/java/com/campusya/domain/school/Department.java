package com.campusya.domain.school;

import com.campusya.domain.common.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 학과 정보를 나타내는 엔티티입니다.
 * 특정 Campus에 소속됩니다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Department extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "department_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campus_id", nullable = false)
    private Campus campus;

    @Column(nullable = false)
    private String name;

    // 주전공으로 선택 가능한 학과인지 여부를 나타냅니다. (ex. 연계/융합 전공은 false)
    @Column(nullable = false)
    private Boolean isPrimaryAvailable;

    @Builder
    public Department(Campus campus, String name, Boolean isPrimaryAvailable) {
        this.campus = campus;
        this.name = name;
        this.isPrimaryAvailable = isPrimaryAvailable;
    }
}