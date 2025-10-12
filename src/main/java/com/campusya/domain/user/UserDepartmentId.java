package com.campusya.domain.user;

import com.campusya.domain.enums.MajorType;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * UserDepartment 엔티티의 복합 기본 키(Composite Primary Key)를 정의하는 클래스입니다.
 * @Embeddable: 이 클래스가 다른 엔티티에 포함될 수 있음을 나타냅니다.
 * Serializable: JPA 복합 키 클래스는 직렬화가 가능해야 합니다.
 */
@Embeddable
@Getter
@EqualsAndHashCode
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserDepartmentId implements Serializable {

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "department_id")
    private Long departmentId;

    // 사용자의 전공 유형(주전공, 복수전공 등)도 키의 일부로 포함하여,
    // 한 사용자가 같은 학과를 다른 전공 유형으로 여러 번 가질 수 있게 합니다.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MajorType majorType;

    @Builder
    public UserDepartmentId(Long userId, Long departmentId, MajorType majorType) {
        this.userId = userId;
        this.departmentId = departmentId;
        this.majorType = majorType;
    }
}