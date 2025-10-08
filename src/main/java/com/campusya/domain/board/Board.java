package com.campusya.domain.board;

import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.school.Campus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 게시판(시험 정보, 맛집 등)의 정보를 정의하는 엔티티입니다.
 * 각 게시판은 특정 캠퍼스에 소속됩니다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Board extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "board_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campus_id", nullable = false)
    private Campus campus;

    @Column(nullable = false)
    private String name;

    private String description;

    @Builder
    public Board(Campus campus, String name, String description) {
        this.campus = campus;
        this.name = name;
        this.description = description;
    }
}