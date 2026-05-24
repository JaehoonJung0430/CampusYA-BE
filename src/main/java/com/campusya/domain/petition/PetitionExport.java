package com.campusya.domain.petition;

import com.campusya.domain.common.BaseEntity;
import com.campusya.domain.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 청원 리포트 추출(Export) 이력을 관리하는 엔티티입니다.
 * 보안을 위해 ZIP 비밀번호는 반드시 암호화되어 저장되어야 합니다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // 지연 로딩(Lazy Loading) 프록시 생성을 위한 기본 생성자
public class PetitionExport extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "petition_export_id")
    private Long id;

    // 하나의 청원이 여러 번 추출될 수 있으므로 N:1 관계로 설정합니다.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "petition_id", nullable = false)
    private Petition petition;

    // 추출을 요청한 관리자/학생회 계정
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requested_by_user_id", nullable = false)
    private User requestedByUser;

    // R2(S3) 스토리지 내의 파일 경로 (예: export/[CampusYA]_청원리포트_...zip)
    @Column(name = "s3_key", nullable = false, length = 1024)
    private String s3Key;

    // 대칭키(AES)로 암호화된 ZIP 파일의 비밀번호
    @Column(name = "encrypted_zip_password", nullable = false, columnDefinition = "TEXT")
    private String encryptedZipPassword;

    // 추출 요청 시점의 이메일 (이후 유저가 탈퇴하거나 이메일이 변경되어도 감사(Audit) 로그로 남기기 위한 스냅샷)
    @Column(name = "requester_email", nullable = false)
    private String requesterEmail;

    // 파일 다운로드 및 접근 만료 일시 (보통 S3 Presigned URL 만료시간과 동일하게 가져갑니다)
    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Builder
    public PetitionExport(Petition petition, User requestedByUser, String s3Key, 
                          String encryptedZipPassword, String requesterEmail, LocalDateTime expiresAt) {
        this.petition = petition;
        this.requestedByUser = requestedByUser;
        this.s3Key = s3Key;
        this.encryptedZipPassword = encryptedZipPassword;
        this.requesterEmail = requesterEmail;
        this.expiresAt = expiresAt;
    }
}