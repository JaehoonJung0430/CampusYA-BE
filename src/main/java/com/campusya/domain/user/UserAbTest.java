package com.campusya.domain.user;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

/**
 * 유저 A/B 테스트 할당 정보 (독립된 테이블로 관리)
 */
@Entity
@Getter
@Table(uniqueConstraints = {
    @UniqueConstraint(columnNames = {"user_id", "experimentName"})
})
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
public class UserAbTest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String experimentName;

    @Column(nullable = false)
    private String assignedGroup;

    @CreatedDate
    private LocalDateTime assignedAt;

    @Builder
    public UserAbTest(User user, String experimentName, String assignedGroup) {
        this.user = user;
        this.experimentName = experimentName;
        this.assignedGroup = assignedGroup;
    }
}