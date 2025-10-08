package com.campusya.domain.user;

import com.campusya.domain.school.Department;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * User와 Department 사이의 다대다 관계를 매핑하는 조인 테이블 엔티티입니다.
 * 한 명의 사용자는 여러 학과를 가질 수 있고, 하나의 학과는 여러 사용자에게 속할 수 있습니다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "user_department")
public class UserDepartment {

    @EmbeddedId
    private UserDepartmentId id;

    // UserDepartmentId의 userId 필드를 User 엔티티의 기본 키와 매핑합니다.
    @MapsId("userId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    // UserDepartmentId의 departmentId 필드를 Department 엔티티의 기본 키와 매핑합니다.
    @MapsId("departmentId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    @Builder
    public UserDepartment(User user, Department department, UserDepartmentId id) {
        this.user = user;
        this.department = department;
        this.id = id;
    }
}