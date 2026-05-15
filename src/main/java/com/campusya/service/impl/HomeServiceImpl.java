package com.campusya.service.impl;

import com.campusya.domain.board.Board;
import com.campusya.domain.board.BoardPin;
import com.campusya.domain.board.post.Post;
import com.campusya.domain.character.AiGreeting;
import com.campusya.domain.character.CampusCharacter;
import com.campusya.domain.character.Character;
import com.campusya.domain.character.CharacterImage;
import com.campusya.domain.enums.CharacterImageType;
import com.campusya.domain.user.User;
import com.campusya.dto.home.BoardHomeDto;
import com.campusya.dto.home.HomeResponseDto;
import com.campusya.dto.notice.NoticeListResponseDto;
import com.campusya.dto.user.UserResponseDto;
import com.campusya.dto.user.UserDepartmentResponseDto;
import com.campusya.repository.board.BoardPinRepository;
import com.campusya.repository.board.post.PostRepository;
import com.campusya.repository.character.AiGreetingRepository;
import com.campusya.repository.character.CampusCharacterRepository;
import com.campusya.repository.character.CharacterImageRepository;
import com.campusya.repository.character.CharacterRepository;
import com.campusya.repository.notice.NoticeRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.HomeService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class HomeServiceImpl implements HomeService {

    private final UserRepository userRepository;
    private final CharacterRepository characterRepository;
    private final CharacterImageRepository characterImageRepository;
    private final AiGreetingRepository aiGreetingRepository;
    private final NoticeRepository noticeRepository;
    private final PostRepository postRepository;
    private final BoardPinRepository boardPinRepository;
    private final CampusCharacterRepository campusCharacterRepository;
    private final SchoolServiceImpl schoolService;
    private final Executor taskExecutor;

    private final Random random = new Random();

    public HomeServiceImpl(
            UserRepository userRepository,
            CharacterRepository characterRepository,
            CharacterImageRepository characterImageRepository,
            AiGreetingRepository aiGreetingRepository,
            NoticeRepository noticeRepository,
            PostRepository postRepository,
            BoardPinRepository boardPinRepository,
            CampusCharacterRepository campusCharacterRepository,
            SchoolServiceImpl schoolService,
            @Qualifier("aiTaskExecutor") Executor taskExecutor
    ) {
        this.userRepository = userRepository;
        this.characterRepository = characterRepository;
        this.characterImageRepository = characterImageRepository;
        this.aiGreetingRepository = aiGreetingRepository;
        this.noticeRepository = noticeRepository;
        this.postRepository = postRepository;
        this.boardPinRepository = boardPinRepository;
        this.campusCharacterRepository = campusCharacterRepository;
        this.schoolService = schoolService;
        this.taskExecutor = taskExecutor;
    }

    @Override
    public HomeResponseDto getHomeInfo() {
        // [중요] 메인 스레드에서 연관관계(Campus, School)를 미리 로드하여 비동기 스레드로 전달
        User user = getCurrentUserWithInfo();
        Long campusId = user.getCampus().getId();

        // 1. 캐릭터 정보 (Parallel)
        CompletableFuture<CharacterInfoData> characterFuture = CompletableFuture.supplyAsync(() -> {
            Character character = fetchCurrentCharacter(user, campusId);
            return new CharacterInfoData(character, getAiGreeting(character));
        }, taskExecutor);

        // 2. 공지사항 (Parallel)
        CompletableFuture<List<NoticeListResponseDto>> noticesFuture = CompletableFuture.supplyAsync(() -> {
            List<Long> noticeTargetIds = schoolService.getAccessibleCampusIds(user);
            return noticeRepository.findTop5ByCampusIdInOrderByCreatedAtDesc(noticeTargetIds)
                    .stream().map(NoticeListResponseDto::from).collect(Collectors.toList());
        }, taskExecutor);

        // 3. 핀 게시판 (Parallel - FETCH JOIN 적용 메서드 호출)
        CompletableFuture<List<BoardHomeDto>> boardsFuture = CompletableFuture.supplyAsync(() -> {
            List<BoardPin> pins = boardPinRepository.findAllByUserWithBoardFetch(user);
            if (pins.isEmpty()) return Collections.emptyList();

            List<Long> boardIds = pins.stream().map(p -> p.getBoard().getId()).toList();
            List<Post> latestPosts = postRepository.findLatestPostsByBoardIds(boardIds);
            Map<Long, Post> latestPostMap = latestPosts.stream()
                    .collect(Collectors.toMap(p -> p.getBoard().getId(), p -> p, (e, r) -> e));

            return pins.stream().map(pin -> {
                Board board = pin.getBoard(); // 이미 로드됨
                return BoardHomeDto.from(board, latestPostMap.get(board.getId()), true);
            }).collect(Collectors.toList());
        }, taskExecutor);

        CompletableFuture.allOf(characterFuture, noticesFuture, boardsFuture).join();

        try {
            return HomeResponseDto.builder()
                    .userInfo(buildUserResponseDto(user, characterFuture.get().character))
                    .aiGreeting(characterFuture.get().aiGreeting)
                    .recentNotices(noticesFuture.get())
                    .boards(boardsFuture.get())
                    .build();
        } catch (Exception e) {
            throw new RuntimeException("Home data loading failed", e);
        }
    }

    private User getCurrentUserWithInfo() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmailWithCampusAndSchool(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
    }

    // --- 이하 기존 로직과 동일 (fetchCurrentCharacter, getAiGreeting, buildUserResponseDto 등) ---
    private Character fetchCurrentCharacter(User user, Long campusId) {
        if (user.getCurrentCharacterId() != null) {
            return characterRepository.findById(user.getCurrentCharacterId()).orElse(null);
        }
        return campusCharacterRepository.findAllByCampusId(campusId).stream()
                .filter(CampusCharacter::getIsDefault).map(CampusCharacter::getCharacter).findFirst()
                .orElseGet(() -> campusCharacterRepository.findAllByCampusId(campusId).isEmpty() ? null : campusCharacterRepository.findAllByCampusId(campusId).get(0).getCharacter());
    }

    private String getAiGreeting(Character character) {
        if (character == null) return "환영합니다!";
        List<AiGreeting> greetings = aiGreetingRepository.findAllByCharacterAndIsActiveTrue(character);
        return greetings.isEmpty() ? "환영합니다!" : greetings.get(random.nextInt(greetings.size())).getMessage();
    }

    private UserResponseDto buildUserResponseDto(User user, Character character) {
        String homeImageUrl = null, aiImageUrl = null, charName = null;
        if (character != null) {
            charName = character.getName();
            aiImageUrl = character.getSelectionImageUrl();
            List<CharacterImage> images = characterImageRepository.findAllByCharacterAndType(character, CharacterImageType.HOME);
            homeImageUrl = images.isEmpty() ? character.getSelectionImageUrl() : images.get(random.nextInt(images.size())).getImageUrl();
        }
        return UserResponseDto.builder()
                .nickname(user.getNickname()).email(user.getEmail()).profileImageUrl(user.getProfileImageUrl())
                .schoolName(user.getCampus().getSchool().getName()).campusName(user.getCampus().getName()).campusShortName(user.getCampus().getShortName())
                .homeCharacterImageUrl(homeImageUrl).aiCharacterImageUrl(aiImageUrl).aiCharacterName(charName)
                .userType(user.getUserType()).role(user.getRole()).grade(user.getGrade())
                .entranceYear(user.getEntranceYear()).enrollmentStatus(user.getEnrollmentStatus())
                .departments(user.getDepartments().stream().map(UserDepartmentResponseDto::from).collect(Collectors.toList()))
                .build();
    }

    private record CharacterInfoData(Character character, String aiGreeting) {}
}