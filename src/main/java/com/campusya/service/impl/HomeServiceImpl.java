// src/main/java/com/campusya/service/impl/HomeServiceImpl.java
package com.campusya.service.impl;

import com.campusya.domain.character.AiGreeting; 
import com.campusya.domain.board.Board;
import com.campusya.domain.board.post.Post;
import com.campusya.domain.character.Character;
import com.campusya.domain.character.CharacterImage;
import com.campusya.domain.enums.CharacterImageType;
import com.campusya.domain.user.User;
import com.campusya.dto.home.BoardHomeDto;
import com.campusya.dto.home.HomeResponseDto;
import com.campusya.dto.notice.NoticeListResponseDto;
import com.campusya.dto.user.UserDepartmentResponseDto;
import com.campusya.dto.user.UserResponseDto;
import com.campusya.repository.board.BoardRepository;
import com.campusya.repository.board.post.PostRepository;
import com.campusya.repository.character.AiGreetingRepository;
import com.campusya.repository.character.CharacterImageRepository;
import com.campusya.repository.character.CharacterRepository;
import com.campusya.repository.notice.NoticeRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.HomeService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HomeServiceImpl implements HomeService {

    private final UserRepository userRepository;
    private final CharacterRepository characterRepository;
    private final CharacterImageRepository characterImageRepository;
    private final AiGreetingRepository aiGreetingRepository;
    private final NoticeRepository noticeRepository;
    private final BoardRepository boardRepository; 
    private final PostRepository postRepository;

    @Override
    public HomeResponseDto getHomeInfo() {
        // 1. 사용자 정보 조회
        User user = getCurrentUser();
        
        // 👈 [수정] 캐릭터를 '먼저' 조회합니다 (유저의 캠퍼스 ID 기준)
        Character character = characterRepository.findFirstByCampusIdOrderByIdAsc(user.getCampus().getId())
                .orElse(null);

        // 2. 캐릭터 정보를 바탕으로 UserResponseDto 생성
        UserResponseDto userInfo = buildUserResponseDto(user, character);

        // 3. 👈 [수정] 캐릭터 정보를 바탕으로 AI 인사말 조회
        String aiGreeting = getAiGreeting(character);

        // 4. 최신 공지사항 5개 조회 (사용자 캠퍼스 기준)
        List<NoticeListResponseDto> recentNotices = noticeRepository.findTop5ByCampusIdOrderByCreatedAtDesc(user.getCampus().getId())
                .stream()
                .map(NoticeListResponseDto::from)
                .collect(Collectors.toList());

        // 5. 게시판 목록 + 각 게시판의 최신 글 1개 조회 (사용자 캠퍼스 기준)
        List<BoardHomeDto> boards = boardRepository.findAllByCampusIdOrderByIdAsc(user.getCampus().getId())
                .stream()
                .map(board -> {
                    Post latestPost = postRepository.findTopByBoardAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(board)
                            .orElse(null);
                    return BoardHomeDto.from(board, latestPost);
                })
                .collect(Collectors.toList());

        // 6. 모든 정보를 조합하여 최종 응답 반환
        return HomeResponseDto.builder()
                .userInfo(userInfo)
                .aiGreeting(aiGreeting)
                .recentNotices(recentNotices)
                .boards(boards)
                .build();
    }

    // --- Helper Methods ---

    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
    }

    // 👈 [수정] Character를 파라미터로 받도록 변경
    private UserResponseDto buildUserResponseDto(User user, Character character) {
        
        String homeImageUrl = null;
        String aiImageUrl = null;
        String characterName = null;

        if (character != null) { // 👈 [수정] 파라미터로 받은 character 사용
            characterName = character.getName();
            homeImageUrl = characterImageRepository.findFirstByCharacterAndTypeOrderByIdAsc(character, CharacterImageType.HOME)
                    .map(CharacterImage::getImageUrl)
                    .orElse(null);
            aiImageUrl = characterImageRepository.findFirstByCharacterAndTypeOrderByIdAsc(character, CharacterImageType.AI)
                    .map(CharacterImage::getImageUrl)
                    .orElse(null);
        }

        return UserResponseDto.builder()
                .nickname(user.getNickname())
                .email(user.getEmail())
                .profileImageUrl(user.getProfileImageUrl())
                .schoolName(user.getCampus().getSchool().getName())
                .campusName(user.getCampus().getName())
                .homeCharacterImageUrl(homeImageUrl)
                .aiCharacterImageUrl(aiImageUrl)
                .aiCharacterName(characterName)
                .userType(user.getUserType())
                .grade(user.getGrade())
                .entranceYear(user.getEntranceYear())
                .enrollmentStatus(user.getEnrollmentStatus())
                .departments(user.getDepartments().stream()
                        .map(UserDepartmentResponseDto::from)
                        .collect(Collectors.toList()))
                .build();
    }

    // 👈 [수정] Character를 파라미터로 받고, 로직 변경
    private String getAiGreeting(Character character) {
        // 1. 유저의 캠퍼스에 캐릭터가 배정되지 않은 경우
        if (character == null) {
            return "환영합니다!"; // 기본 인사말
        }

        // 2. 캐릭터에 속한 활성화된 인사말 조회
        List<AiGreeting> greetings = aiGreetingRepository.findAllByCharacterAndIsActiveTrue(character);
        
        // 3. 캐릭터는 있으나, 인사말이 등록되지 않은 경우
        if (greetings.isEmpty()) {
            return "환영합니다!"; // 기본 인사말
        }
        
        // 4. 활성화된 인사말 중 하나를 랜덤으로 선택
        return greetings.get(new Random().nextInt(greetings.size())).getMessage();
    }
}