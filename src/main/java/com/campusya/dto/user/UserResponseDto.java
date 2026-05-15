package com.campusya.dto.user;

import com.campusya.domain.enums.EnrollmentStatus;
import com.campusya.domain.enums.Role;
import com.campusya.domain.enums.UserType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.util.List;

@Builder
public record UserResponseDto(
        @Schema(description = "사용자 닉네임", example = "캠비")
        String nickname,
        
        @Schema(description = "사용자 이메일 (로그인 ID)", example = "test@g.hongik.ac.kr")
        String email,
        
        @Schema(description = "사용자 프로필 이미지 URL", example = "https://example.com/profile.png")
        String profileImageUrl,
        
        @Schema(description = "학교 이름", example = "홍익대학교")
        String schoolName,
        
        @Schema(description = "캠퍼스 이름", example = "서울캠퍼스")
        String campusName,
        
        @Schema(description = "캠퍼스 약어 (게시판 UI 타이틀 예: 홍대 꿀팁)", example = "홍대")
        String campusShortName,
        
        @Schema(description = "홈 화면 캐릭터 이미지 URL")
        String homeCharacterImageUrl,
        
        @Schema(description = "AI 채팅 화면 캐릭터 이미지 URL")
        String aiCharacterImageUrl,
        
        @Schema(description = "AI 캐릭터 이름", example = "와우")
        String aiCharacterName,
        
        @Schema(description = "사용자 권한 (USER, STUDENT_COUNCIL, ADMIN)")
        Role role,

        @Schema(description = "사용자 구분", example = "UNDERGRAD")
        UserType userType,
        
        @Schema(description = "입학년도", example = "2023")
        Integer entranceYear,
        
        @Schema(description = "현재 학년", example = "2")
        Integer grade,
        
        @Schema(description = "재학 상태", example = "ENROLLED")
        EnrollmentStatus enrollmentStatus,
        
        @Schema(description = "등록된 학과 목록")
        List<UserDepartmentResponseDto> departments,

        @Schema(description = "모바일 학생증 이미지 URL (3분 만료 Presigned URL). 미등록 시 null 반환.")
        String studentIdImageUrl
) {
}