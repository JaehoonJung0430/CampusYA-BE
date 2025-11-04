package com.campusya.domain.notice;

import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.school.Campus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * 학교 공지사항을 나타내는 엔티티입니다.
 * 각 공지사항은 특정 캠퍼스에 종속됩니다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
public class Notice extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "notice_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campus_id", nullable = false)
    private Campus campus;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, length = 1000) // 👈 [수정] @Lob -> @Column(length = 1000)
    private String summary; // 👈 [수정] content -> summary

    @Column(nullable = false, unique = true)
    private String originalUrl; // 👈 이 필드는 이미 있습니다. (아주 잘 설계해두셨습니다!)

    @CreatedDate
    @Column(updatable = false)
    private LocalDateTime createdAt; // 👈 [게시일] 필드

    @LastModifiedDate
    private LocalDateTime updatedAt;

    @Builder
    public Notice(Campus campus, String title, String summary, String originalUrl) { // 👈 [수정]
        this.campus = campus;
        this.title = title;
        this.summary = summary; // 👈 [수정]
        this.originalUrl = originalUrl;
    }
}