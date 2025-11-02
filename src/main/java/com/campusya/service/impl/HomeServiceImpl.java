package com.campusya.service.impl;

import com.campusya.domain.character.AiGreeting; // 👈 이 줄로 변경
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

    // 홈 화면을 구성하기 위해 필요한 모든 Repository를 주입받습니다.
    private final UserRepository userRepository;
    private final CharacterRepository characterRepository;
    private final CharacterImageRepository characterImageRepository;
    private final AiGreetingRepository aiGreetingRepository;
    private final NoticeRepository noticeRepository;
    private final BoardRepository boardRepository; 
    private final PostRepository postRepository;

    @Override
    public HomeResponseDto getHomeInfo() {
        // 1. 사용자 정보 및 캐릭터 정보 조회
        User user = getCurrentUser();
        UserResponseDto userInfo = buildUserResponseDto(user);

        // 2. AI 인사말 조회 (랜덤 1개)
        String aiGreeting = getAiGreeting();

        // 3. 최신 공지사항 5개 조회 (사용자 캠퍼스 기준)
        List<NoticeListResponseDto> recentNotices = noticeRepository.findTop5ByCampusIdOrderByCreatedAtDesc(user.getCampus().getId())
                .stream()
                .map(NoticeListResponseDto::from)
                .collect(Collectors.toList());

        // 4. 게시판 목록 + 각 게시판의 최신 글 1개 조회
        // TODO: N+1 쿼리 문제입니다. MVP 이후 JPQL fetch join으로 최적화 필요.
        List<BoardHomeDto> boards = boardRepository.findAllByCampusIdOrderByIdAsc(user.getCampus().getId())
                .stream()
                .map(board -> {
                    // 숨김/삭제되지 않은 최신 글을 조회하도록 
                    Post latestPost = postRepository.findTopByBoardAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(board)
                            .orElse(null);
                    return BoardHomeDto.from(board, latestPost);
                })
                .collect(Collectors.toList());

        // 5. 모든 정보를 조합하여 최종 응답 반환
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

    private UserResponseDto buildUserResponseDto(User user) {
        Character character = characterRepository.findFirstByCampusIdOrderByIdAsc(user.getCampus().getId())
                .orElse(null);

        String homeImageUrl = null;
        String aiImageUrl = null;
        String characterName = null;

        if (character != null) {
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

    private String getAiGreeting() {
        List<AiGreeting> greetings = aiGreetingRepository.findAllByIsActiveTrue();
        if (greetings.isEmpty()) {
            return "환영합니다!"; // 기본 인사말
        }
        // 활성화된 인사말 중 하나를 랜덤으로 선택
        return greetings.get(new Random().nextInt(greetings.size())).getMessage();
    }
}