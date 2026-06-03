// src/main/java/com/campusya/service/UserService.java
package com.campusya.service;

import com.campusya.dto.board.PostListResponseDto;
import com.campusya.dto.comment.CommentResponseDto;
import com.campusya.dto.notice.NoticeListResponseDto; 
import com.campusya.dto.petition.PetitionResponseDto;
import com.campusya.dto.user.PasswordUpdateRequestDto;
import com.campusya.dto.user.UserResponseDto;
import com.campusya.dto.user.UserUpdateRequestDto;
import com.campusya.dto.character.CharacterUpdateRequestDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;
import com.campusya.dto.term.TermConsentToggleResponseDto;
import com.campusya.dto.term.TermConsentToggleResponseDto;
import com.campusya.dto.term.TermConsentResponseDto;
import com.campusya.domain.enums.PetitionSortType;
import java.util.List;

import java.io.IOException;

public interface UserService {

    UserResponseDto getMyInfo();

    void updateMyInfo(UserUpdateRequestDto dto);

    void deleteMyAccount();

    Page<PostListResponseDto> getMyPosts(Pageable pageable);

    Page<CommentResponseDto> getMyComments(Pageable pageable);

    Page<PostListResponseDto> getMyLikedPosts(Pageable pageable);

    Page<CommentResponseDto> getMyLikedComments(Pageable pageable);

    void updateProfileImage(MultipartFile imageFile) throws IOException;

    void updateStudentIdImage(MultipartFile imageFile) throws IOException;

    void updatePassword(PasswordUpdateRequestDto dto);

    // 내가 스크랩한 공지사항 목록
    Page<NoticeListResponseDto> getMyScrappedNotices(Pageable pageable);

    Page<PostListResponseDto> getMyScrappedPosts(Pageable pageable);

    Page<PetitionResponseDto> getMyPetitions(Pageable pageable);
    Page<PetitionResponseDto> getMySignedPetitions(Pageable pageable, PetitionSortType sortType);

    void updateMyCharacter(CharacterUpdateRequestDto dto);

    TermConsentToggleResponseDto toggleTermConsent(String email, Long termId, String ipAddress, String userAgent);

    // 내 약관 동의 상태 목록 조회
    List<TermConsentResponseDto> getMyTermConsents(String email);
}