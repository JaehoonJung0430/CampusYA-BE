// src/main/java/com/campusya/service/impl/HomeServiceImpl.java
package com.campusya.service.impl;

import com.campusya.domain.board.post.Post;
import com.campusya.domain.character.AiGreeting;
import com.campusya.domain.character.CampusCharacter; // 👈 [신규]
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
import com.campusya.repository.character.CampusCharacterRepository; // 👈 [신규]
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
    private final CampusCharacterRepository campusCharacterRepository; // 👈 [신규] 주입

    private final Random random = new Random();

    @Override
    public HomeResponseDto getHomeInfo() {
        User user = getCurrentUser();
        Long campusId = user.getCampus().getId();

        // 1. 캐릭터 결정 로직 (AiServiceImpl과 동일하게 맞춤)
        Character character = null;

        // 1-1. 유저가 선택한 캐릭터가 있는지 확인
        if (user.getCurrentCharacterId() != null) {
            character = characterRepository.findById(user.getCurrentCharacterId()).orElse(null);
        }

        // 1-2. 없다면 캠퍼스의 기본(Default) 캐릭터 조회
        if (character == null) {
            List<CampusCharacter> characters = campusCharacterRepository.findAllByCampusId(campusId);
            
            character = characters.stream()
                    .filter(CampusCharacter::getIsDefault) // 👈 [수정] CampusCharacter의 메서드 사용
                    .map(CampusCharacter::getCharacter)
                    .findFirst()
                    .orElse(null);
            
            // 1-3. 기본도 없으면 아무거나 하나 선택
            if (character == null && !characters.isEmpty()) {
                character = characters.get(0).getCharacter();
            }
        }

        // 2. 캐릭터 정보를 바탕으로 UserResponseDto 생성
        UserResponseDto userInfo = buildUserResponseDto(user, character);

        // 3. 캐릭터 정보를 바탕으로 AI 인사말 조회 (랜덤)
        String aiGreeting = getAiGreeting(character);

        // 4. 최신 공지사항 5개 조회
        List<NoticeListResponseDto> recentNotices = noticeRepository.findTop5ByCampusIdOrderByCreatedAtDesc(campusId)
                .stream()
                .map(NoticeListResponseDto::from)
                .collect(Collectors.toList());

        // 5. 게시판 목록 + 최신 글 1개
        List<BoardHomeDto> boards = boardRepository.findAllByCampusIdOrderByIdAsc(campusId)
                .stream()
                .map(board -> {
                    Post latestPost = postRepository.findTopByBoardAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(board)
                            .orElse(null);
                    return BoardHomeDto.from(board, latestPost);
                })
                .collect(Collectors.toList());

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

    private UserResponseDto buildUserResponseDto(User user, Character character) {
        String homeImageUrl = null;
        String aiImageUrl = null;
        String characterName = null;

        if (character != null) {
            characterName = character.getName();
            
            // [수정] HOME 이미지는 여러 개일 수 있으므로 랜덤 선택 (없으면 null)
            List<CharacterImage> homeImages = characterImageRepository.findAllByCharacterAndType(character, CharacterImageType.HOME);
            if (!homeImages.isEmpty()) {
                homeImageUrl = homeImages.get(random.nextInt(homeImages.size())).getImageUrl();
            }

            // [수정] AI 이미지는 대표 이미지 하나만 쓰거나, 얘도 랜덤 (보통 채팅방 프사는 고정이 좋으므로 첫 번째 사용)
            List<CharacterImage> aiImages = characterImageRepository.findAllByCharacterAndType(character, CharacterImageType.AI);
            if (!aiImages.isEmpty()) {
                aiImageUrl = aiImages.get(0).getImageUrl(); // AI 프사는 고정 (첫 번째)
            }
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

    private String getAiGreeting(Character character) {
        if (character == null) {
            return "환영합니다!";
        }

        List<AiGreeting> greetings = aiGreetingRepository.findAllByCharacterAndIsActiveTrue(character);
        
        if (greetings.isEmpty()) {
            return "환영합니다!";
        }
        
        return greetings.get(random.nextInt(greetings.size())).getMessage();
    }
}