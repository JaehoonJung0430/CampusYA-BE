package com.campusya.service.impl;

import com.campusya.domain.board.Board;
import com.campusya.domain.board.post.Post;
import com.campusya.domain.character.AiGreeting;
import com.campusya.domain.character.CampusCharacter;
import com.campusya.domain.character.Character;
import com.campusya.domain.character.CharacterImage;
import com.campusya.domain.enums.CharacterImageType;
import com.campusya.domain.notice.Notice;
import com.campusya.domain.user.User;
import com.campusya.dto.home.BoardHomeDto;
import com.campusya.dto.home.HomeResponseDto;
import com.campusya.dto.notice.NoticeListResponseDto;
import com.campusya.dto.user.UserResponseDto;
import com.campusya.repository.board.BoardRepository;
import com.campusya.repository.board.post.PostRepository;
import com.campusya.repository.character.AiGreetingRepository;
import com.campusya.repository.character.CampusCharacterRepository;
import com.campusya.repository.character.CharacterImageRepository;
import com.campusya.repository.character.CharacterRepository;
import com.campusya.repository.notice.NoticeRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.HomeService;
import com.campusya.service.impl.SchoolServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.campusya.dto.user.UserDepartmentResponseDto;

import java.util.List;
import java.util.Map;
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
    private final CampusCharacterRepository campusCharacterRepository;
    private final SchoolServiceImpl schoolService;

    private final Random random = new Random();

    @Override
    public HomeResponseDto getHomeInfo() {
        User user = getCurrentUser();
        Long campusId = user.getCampus().getId();

        // 1. 캐릭터 결정 로직
        Character character = null;
        if (user.getCurrentCharacterId() != null) {
            character = characterRepository.findById(user.getCurrentCharacterId()).orElse(null);
        }
        if (character == null) {
            List<CampusCharacter> characters = campusCharacterRepository.findAllByCampusId(campusId);
            character = characters.stream()
                    .filter(CampusCharacter::getIsDefault)
                    .map(CampusCharacter::getCharacter)
                    .findFirst()
                    .orElseGet(() -> characters.isEmpty() ? null : characters.get(0).getCharacter());
        }

        // 2. UserResponseDto 생성
        UserResponseDto userInfo = buildUserResponseDto(user, character);

        // 3. AI 인사말 조회
        String aiGreeting = getAiGreeting(character);

        // 4. 최신 공지사항 5개 조회 (공통 캠퍼스 포함)
        List<Long> noticeTargetIds = schoolService.getAccessibleCampusIds(user);
        List<NoticeListResponseDto> recentNotices = noticeRepository.findTop5ByCampusIdInOrderByCreatedAtDesc(noticeTargetIds)
                .stream()
                .map(NoticeListResponseDto::from)
                .collect(Collectors.toList());

        // 5. [성능 최적화] 게시판 목록 + 최신 글 1개 (N+1 문제 해결)
        // 5-1. 게시판 목록 조회
        List<Board> boards = boardRepository.findAllByCampusIdOrderByIdAsc(campusId);
        
        // 5-2. 게시판 ID 목록 추출
        List<Long> boardIds = boards.stream().map(Board::getId).toList();

        // 5-3. 최신글 일괄 조회 (쿼리 1번)
        List<Post> latestPosts = postRepository.findLatestPostsByBoardIds(boardIds);

        // 5-4. 조회된 글을 Map으로 변환 (Key: BoardId, Value: Post)
        Map<Long, Post> latestPostMap = latestPosts.stream()
                .collect(Collectors.toMap(
                        post -> post.getBoard().getId(),
                        post -> post,
                        (existing, replacement) -> existing
                ));

        // 5-5. 메모리 상에서 매핑하여 DTO 생성
        List<BoardHomeDto> boardDtos = boards.stream()
                .map(board -> {
                    Post latestPost = latestPostMap.get(board.getId());
                    return BoardHomeDto.from(board, latestPost);
                })
                .collect(Collectors.toList());

        return HomeResponseDto.builder()
                .userInfo(userInfo)
                .aiGreeting(aiGreeting)
                .recentNotices(recentNotices)
                .boards(boardDtos)
                .build();
    }

    // ... (Helper Methods 기존 유지) ...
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
            
            // HOME 이미지는 랜덤
            List<CharacterImage> homeImages = characterImageRepository.findAllByCharacterAndType(character, CharacterImageType.HOME);
            if (!homeImages.isEmpty()) {
                homeImageUrl = homeImages.get(random.nextInt(homeImages.size())).getImageUrl();
            } else {
                homeImageUrl = character.getSelectionImageUrl();
            }

            // AI 이미지는 대표 이미지
            aiImageUrl = character.getSelectionImageUrl();
        }

        // 🔹 [추가] 학과 정보 매핑 로직
        List<UserDepartmentResponseDto> departmentDtos = user.getDepartments().stream()
                .map(UserDepartmentResponseDto::from)
                .collect(Collectors.toList());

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
                .departments(departmentDtos) // 👈 [핵심] 여기에 추가된 리스트를 넣어줘야 함!
                .build();
    }

    private String getAiGreeting(Character character) {
        if (character == null) return "환영합니다!";
        List<AiGreeting> greetings = aiGreetingRepository.findAllByCharacterAndIsActiveTrue(character);
        if (greetings.isEmpty()) return "환영합니다!";
        return greetings.get(random.nextInt(greetings.size())).getMessage();
    }
}