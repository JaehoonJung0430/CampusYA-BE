package com.campusya.domain.petition;

import com.campusya.domain.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
@Table(uniqueConstraints = {
        @UniqueConstraint(columnNames = {"petition_id", "user_id"})
})
public class Signature {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "signature_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "petition_id", nullable = false)
    private Petition petition;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 500)
    private String message;

    // 👇 [추가] 공개 여부 필드
    @Column(nullable = false)
    @ColumnDefault("true") // 기본값은 공개
    private Boolean isPublic;

    @CreatedDate
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "signer_student_id_image_url")
    private String signerStudentIdImageUrl;

    @Builder
    public Signature(Petition petition, User user, String message, Boolean isPublic, String signerStudentIdImageUrl) {
        this.petition = petition;
        this.user = user;
        this.message = message;
        // null이 들어오면 기본값 true(공개)로 설정
        this.isPublic = (isPublic != null) ? isPublic : true;
        this.signerStudentIdImageUrl = signerStudentIdImageUrl;
    }
}