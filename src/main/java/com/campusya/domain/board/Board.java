package com.campusya.domain.board;

import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.enums.BoardType; // 👈 추가
import com.campusya.domain.school.Campus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode; // 👈 추가
import org.hibernate.type.SqlTypes; // 👈 추가

import java.util.List;
import java.util.Map;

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

    // 👇 [신규] 게시판 타입 (자동 핀 로직용)
    @Enumerated(EnumType.STRING)
    private BoardType type;

    // 👇 [신규] 타겟 ID (학과명 '컴퓨터공학과' 또는 학년 '1' 등 저장)
    private String targetId;

    // 👇 [신규] 입력 폼 템플릿 (JSONB)
    // 별도 라이브러리 없이 Hibernate 6 기능 사용
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<Map<String, Object>> inputTemplate;

    @Builder
    public Board(Campus campus, String name, String description, BoardType type, String targetId, List<Map<String, Object>> inputTemplate) {
        this.campus = campus;
        this.name = name;
        this.description = description;
        this.type = (type != null) ? type : BoardType.GENERAL; // 기본값
        this.targetId = targetId;
        this.inputTemplate = inputTemplate;
    }
}