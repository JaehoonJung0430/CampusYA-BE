package com.campusya.service.impl;

import com.campusya.domain.ai.AiChatMessage;
import com.campusya.domain.ai.AiChatRoom;
import com.campusya.domain.ai.AiUsageLog;
import com.campusya.domain.board.post.Post;
import com.campusya.domain.character.AiGreeting;
import com.campusya.domain.character.CampusCharacter;
import com.campusya.domain.character.Character;
import com.campusya.domain.character.CharacterImage;
import com.campusya.domain.enums.*;
import com.campusya.domain.notice.Notice;
import com.campusya.domain.user.User;
import com.campusya.dto.ai.*;
import com.campusya.repository.ai.*;
import com.campusya.repository.board.post.PostRepository;
import com.campusya.repository.character.*;
import com.campusya.repository.notice.NoticeRepository;
import com.campusya.repository.petition.PetitionRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.AiService;
import com.campusya.util.LlmRouter;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.genai.types.GenerateContentResponseUsageMetadata;

// [README 기준 Imports]
import com.google.genai.Client;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;

import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AiServiceImpl implements AiService {

    private static final Logger log = LoggerFactory.getLogger(AiServiceImpl.class);
    private final ObjectMapper objectMapper;
    private final Random random = new Random();

    // Vertex AI 모델명 (Flash lite 2.0)
    private static final String TITLE_GENERATION_MODEL = "gemini-2.0-flash-lite";
    private static final String SUMMARY_MODEL = "gemini-2.0-flash-lite";

    @Builder
    private record RetrievedContext(String contextString, List<AiSourceDto> sources) {
        public RetrievedContext {
            if (contextString == null) contextString = "";
            if (sources == null) sources = new ArrayList<>();
        }
    }

    private record ScoredContent(AiSourceDto content, double score, String type) {}

    private final UserRepository userRepository;
    private final PostRepository postRepository;
    private final NoticeRepository noticeRepository;
    private final PetitionRepository petitionRepository;
    private final AiChatRoomRepository aiChatRoomRepository;
    private final AiChatMessageRepository aiChatMessageRepository;
    private final AiUsageLogRepository aiUsageLogRepository;
    private final CharacterRepository characterRepository;
    private final AiGreetingRepository aiGreetingRepository;
    private final CharacterImageRepository characterImageRepository;
    private final CampusCharacterRepository campusCharacterRepository;
    private final Client client;
    private final LlmRouter llmRouter;

    @Value("${ai.google.chat.model-name}")
    private String mainModelName;

    // --- [1] 채팅방 관리 ---
    @Override
    public Page<AiChatRoomResponseDto> getMyChatRooms(Pageable pageable) {
        User user = getCurrentUser();
        return aiChatRoomRepository.findAllByUserOrderByUpdatedAtDesc(user, pageable)
                .map(AiChatRoomResponseDto::from);
    }

    @Override
    public Page<AiChatMessageResponseDto> getChatMessages(Long roomId, Pageable pageable) {
        User user = getCurrentUser();
        AiChatRoom chatRoom = aiChatRoomRepository.findById(roomId)
                .orElseThrow(() -> new IllegalArgumentException("채팅방을 찾을 수 없습니다."));

        if (!chatRoom.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("본인의 채팅방만 조회할 수 있습니다.");
        }
        return aiChatMessageRepository.findAllByChatRoomOrderByCreatedAtDesc(chatRoom, pageable)
                .map(msg -> AiChatMessageResponseDto.from(msg, objectMapper));
    }

    // --- [2] 채팅 로직 (Vertex AI 적용) ---
    @Override
    @Transactional
    public AiChatMessageResponseDto chat(AiAskRequestDto dto) {
        User user = getCurrentUser();
        AiChatRoom chatRoom;

        if (dto.roomId() == null) {
            Character character = null;
            if (user.getCurrentCharacterId() != null) character = characterRepository.findById(user.getCurrentCharacterId()).orElse(null);
            if (character == null) {
                List<CampusCharacter> chars = campusCharacterRepository.findAllByCampusId(user.getCampus().getId());
                character = chars.stream().filter(CampusCharacter::getIsDefault).map(CampusCharacter::getCharacter).findFirst().orElseGet(() -> chars.isEmpty() ? null : chars.get(0).getCharacter());
            }
            chatRoom = AiChatRoom.builder().user(user).character(character).title("새로운 대화").build();
            aiChatRoomRepository.save(chatRoom);
        } else {
            chatRoom = aiChatRoomRepository.findById(dto.roomId()).orElseThrow(() -> new IllegalArgumentException("채팅방 없음"));
            if (!chatRoom.getUser().getId().equals(user.getId())) throw new AccessDeniedException("권한 없음");
        }

        // 2. 질문 저장
        saveMessage(chatRoom, "USER", dto.question(), null);

        // [중요] 라우팅 전에 히스토리를 먼저 가져옴 (맥락 파악용)
        String recentHistory = getRecentContext(chatRoom);

        // [변경] 라우터에 히스토리 함께 전달 ("그거 알려줘" 해결)
        AiRoutingResponse routing = llmRouter.classify(dto.question(), recentHistory);
        
        RetrievedContext ragResult = routing.needsSearch() ? 
                smartRetrieve(dto.question(), user.getCampus().getId(), routing) : new RetrievedContext(null, List.of());

        String finalPrompt = buildFinalPrompt(user, chatRoom, recentHistory, ragResult.contextString(), dto.question());

        // 5. 답변 생성 (기존 동일)
        String answer;
        GenerateContentResponse response;
        try {
            GenerateContentConfig config = GenerateContentConfig.builder()
                    .maxOutputTokens(4096)
                    .temperature(0.7f)
                    .build();
            response = client.models.generateContent(mainModelName, finalPrompt, config);
            answer = response.text();
        } catch (Exception e) {
            log.error("AI Error", e);
            throw new RuntimeException("AI 답변 생성 실패", e);
        }

        // 6. 저장 및 후처리
        String jsonSources = null;
        try {
            if (!ragResult.sources().isEmpty()) jsonSources = objectMapper.writeValueAsString(ragResult.sources());
        } catch (Exception e) {}
        
        AiChatMessage savedAnswer = saveMessage(chatRoom, "ASSISTANT", answer, jsonSources);

        // [추가] Last Message 업데이트 (목록 미리보기용, 100자 제한)
        String preview = answer.length() > 100 ? answer.substring(0, 100) : answer;
        chatRoom.updateLastMessage(preview);

        // [추가] 비동기 작업들 (제목 생성, 요약 업데이트)
        if ("새로운 대화".equals(chatRoom.getTitle())) {
            CompletableFuture.runAsync(() -> generateAndSaveTitle(chatRoom.getId(), dto.question()));
        }
        // 요약 업데이트 (비동기)
        CompletableFuture.runAsync(() -> generateSummaryAsync(chatRoom.getId(), recentHistory, dto.question(), answer));

        logTokenUsage(user, chatRoom, response);

        return AiChatMessageResponseDto.from(savedAnswer, objectMapper);
    }

    // [신규] 비동기 요약 생성 메서드
    private void generateSummaryAsync(Long chatRoomId, String oldSummary, String question, String answer) {
        try {
            Thread.sleep(500); // 트랜잭션 충돌 방지용 짧은 대기
            
            String prompt = String.format(
                "Update the conversation summary based on the new turn.\n" +
                "[Old Summary]: %s\n" +
                "[User]: %s\n" +
                "[AI]: %s\n\n" +
                "Output a concise summary of the entire conversation context in Korean (under 200 chars).",
                (oldSummary == null ? "None" : oldSummary), question, answer
            );

            GenerateContentResponse response = client.models.generateContent(SUMMARY_MODEL, prompt, null);
            String newSummary = response.text().trim();

            aiChatRoomRepository.findById(chatRoomId).ifPresent(room -> {
                room.updateSummary(newSummary);
                aiChatRoomRepository.save(room);
            });
        } catch (Exception e) {
            log.error("Summary Gen Error", e);
        }
    }

    private void generateAndSaveTitle(Long chatRoomId, String firstQuestion) {
        try {
            Thread.sleep(1000);
            String prompt = "Summarize into a noun title under 15 chars: " + firstQuestion;
            GenerateContentResponse response = client.models.generateContent(TITLE_GENERATION_MODEL, prompt, null);
            String title = response.text().trim().replace("\"", "");
            
            aiChatRoomRepository.findById(chatRoomId).ifPresent(room -> {
                room.updateTitle(title);
                aiChatRoomRepository.save(room);
            });
        } catch (Exception e) {
            log.error("Title Gen Error", e);
        }
    }

    private void updateChatRoomTitle(Long chatRoomId, String title) {
        // 트랜잭션 처리를 위해 별도 서비스 메서드로 분리하거나, 여기서 Repository 호출
        aiChatRoomRepository.findById(chatRoomId).ifPresent(room -> {
            room.updateTitle(title);
            aiChatRoomRepository.save(room);
        });
    }

    private void logTokenUsage(User user, AiChatRoom room, GenerateContentResponse response) {
        // response.usageMetadata()는 Optional을 반환함 (에러 로그 기반 확인)
        response.usageMetadata().ifPresent(metadata -> {
            // 내부 메서드들도 Optional<Integer> 반환 (Javadoc 기준)
            int p = metadata.promptTokenCount().orElse(0);
            int c = metadata.candidatesTokenCount().orElse(0);
            int t = metadata.totalTokenCount().orElse(0);

            AiUsageLog usageLog = AiUsageLog.builder()
                    .user(user)
                    .chatRoom(room)
                    .promptTokens(p)
                    .completionTokens(c)
                    .totalTokens(t)
                    .usageDate(LocalDate.now())
                    .build();
            
            aiUsageLogRepository.save(usageLog);
        });
    }

    // --- [3] RAG 및 유틸리티 (기존 로직 유지) ---
    private RetrievedContext smartRetrieve(String question, Long campusId, AiRoutingResponse routing) {
        List<ScoredContent> candidates = new ArrayList<>();
        String keywordQuery = String.join(" | ", routing.keywords());

        if (routing.intents().contains(AiSearchType.NOTICE)) {
            List<Notice> notices = noticeRepository.findByKeywordFTS(keywordQuery, campusId);
            for (Notice n : notices) {
                double score = calculateScore(routing.strategy(), 1.0, n.getViewCount() + n.getScrapCount() * 2, n.getCreatedAt().toLocalDate());
                candidates.add(new ScoredContent(AiSourceDto.from(n), score, "NOTICE"));
            }
        }
        if (routing.intents().contains(AiSearchType.POST)) {
            List<Post> posts = postRepository.findByKeywordFTS(keywordQuery, campusId);
            for (Post p : posts) {
                double score = calculateScore(routing.strategy(), 0.8, p.getViewCount() + p.getLikeCount() + p.getScrapCount() * 2, p.getCreatedAt().toLocalDate());
                candidates.add(new ScoredContent(AiSourceDto.from(p), score, "POST"));
            }
        }

        List<AiSourceDto> finalSources = candidates.stream()
                .sorted(Comparator.comparingDouble(ScoredContent::score).reversed())
                .limit(4)
                .map(ScoredContent::content)
                .collect(Collectors.toList());

        String contextStr = finalSources.stream()
                .map(s -> String.format("[%s] %s (링크: %s)", s.sourceType(), s.title(), s.originalUrl()))
                .collect(Collectors.joining("\n\n"));

        return new RetrievedContext(contextStr, finalSources);
    }

    private double calculateScore(AiSearchStrategy strategy, double similarity, double popularity, LocalDate date) {
        double recencyScore = 1.0 / (1.0 + (ChronoUnit.DAYS.between(date, LocalDate.now()) / 30.0));
        return (similarity * strategy.getSimWeight()) + (Math.log1p(popularity) * strategy.getPopWeight()) + (recencyScore * strategy.getRecWeight());
    }

    private AiChatMessage saveMessage(AiChatRoom room, String role, String content, String sources) {
        return aiChatMessageRepository.save(AiChatMessage.builder().chatRoom(room).role(role).content(content).sources(sources).build());
    }

    private String getRecentContext(AiChatRoom room) {
        List<AiChatMessage> messages = aiChatMessageRepository.findTop4ByChatRoomOrderByCreatedAtDesc(room);
        Collections.reverse(messages);
        StringBuilder sb = new StringBuilder();
        if (room.getSummary() != null) sb.append("[요약] ").append(room.getSummary()).append("\n\n");
        for (AiChatMessage msg : messages) {
            sb.append(msg.getRole().equals("USER") ? "User: " : "AI: ").append(msg.getContent()).append("\n");
        }
        return sb.toString();
    }

    @Override
    public RandomGreetingResponseDto getRandomGreeting() {
        User user = getCurrentUser();
        Long campusId = user.getCampus().getId();
        Character character = null;

        if (user.getCurrentCharacterId() != null) {
            character = characterRepository.findById(user.getCurrentCharacterId()).orElse(null);
        }
        if (character == null) {
            List<CampusCharacter> characters = campusCharacterRepository.findAllByCampusId(campusId);
            character = characters.stream().filter(CampusCharacter::getIsDefault).map(CampusCharacter::getCharacter).findFirst()
                    .orElseGet(() -> characters.isEmpty() ? null : characters.get(0).getCharacter());
        }

        String greeting = "환영합니다!", imageUrl = User.DEFAULT_PROFILE_IMAGE_URL;
        if (character != null) {
            List<AiGreeting> greetings = aiGreetingRepository.findAllByCharacterAndIsActiveTrue(character);
            if (!greetings.isEmpty()) greeting = greetings.get(random.nextInt(greetings.size())).getMessage();
            List<CharacterImage> images = characterImageRepository.findAllByCharacterAndType(character, CharacterImageType.HOME);
            if (!images.isEmpty()) imageUrl = images.get(random.nextInt(images.size())).getImageUrl();
        }
        return RandomGreetingResponseDto.builder().aiGreeting(greeting).homeCharacterImageUrl(imageUrl).build();
    }

    private String buildFinalPrompt(User user, AiChatRoom room, String history, String context, String question) {
        Character character = room.getCharacter(); 
        String userStatus = getUserStatusDescription(user); 

        // 1. 페르소나 정의 (상세)
        String persona = String.format(
                "너의 이름은 '%s'이고, '%s' 말투를 사용하는 %s야. " +
                "너는 %s의 AI 캠퍼스 도우미로서, 학생들에게 친절하고 명확하게 정보를 제공해야 해. " +
                "딱딱한 기계음이 아니라, 실제 학교 선배나 조교처럼 자연스럽게 대화해줘.",
                character.getName(), character.getTone(), character.getPersonality(),
                user.getCampus().getSchool().getName()
        );

        // 2. 사용자 컨텍스트 (상세)
        String userContext = String.format(
                "[사용자 정보]\n" +
                "- 이름: %s\n" +
                "- 소속: %s %s\n" +
                "- 신분: %s\n" +
                "사용자가 질문을 하면 이 정보를 바탕으로 개인화된 답변을 해줘. (예: 4학년이면 졸업 요건 강조)",
                user.getNickname(),
                user.getCampus().getSchool().getName(),
                user.getCampus().getName(),
                userStatus
        );

        // 3. RAG 컨텍스트 (핵심)
        String ragSection;
        if (context != null && !context.isEmpty()) {
            ragSection = String.format(
                    "[검색된 참고 자료 (RAG Context)]\n" +
                    "사용자 질문과 관련된 학교 공지사항이나 커뮤니티 글을 찾았어. 아래 내용을 바탕으로 답변해줘.\n" +
                    "---------------------\n" +
                    "%s\n" +
                    "---------------------\n" +
                    "**답변 규칙:**\n" +
                    "1. 참고 자료의 내용을 우선적으로 활용해서 답변해줘.\n" +
                    "2. 자료 내용을 인용할 때는 [출처]를 명확히 밝혀줘. (예: '...라고 공지사항에 나와있어.')\n" +
                    "3. 자료에 없는 내용은 '찾아보았지만 관련 공지가 없어. 추가로 확인해볼게'라고 솔직하게 말해줘.",
                    context
            );
        } else {
            ragSection = "[참고 자료 없음]\n" +
                         "관련된 공지사항이나 게시글을 찾지 못했어. " +
                         "너의 일반적인 지식을 활용해서 답변하되, '학교 공식 규정은 학과 사무실에 문의하는 게 정확해'라고 덧붙여줘.";
        }

        // 4. 대화 히스토리
        String historySection = "";
        if (history != null && !history.isEmpty()) {
            historySection = "[이전 대화 기록]\n" + history;
        }

        // 5. 최종 조립
        return String.format(
                "%s\n\n%s\n\n%s\n\n%s\n\n" +
                "이제 아래 사용자 질문에 답변해줘.\n" +
                "[질문]: %s",
                persona, userContext, ragSection, historySection, question
        );
    }

    private String getUserStatusDescription(User user) {
        return user.getUserType() == UserType.UNDERGRAD && user.getEnrollmentStatus() == EnrollmentStatus.ENROLLED 
                ? user.getGrade() + "학년" : "학생";
    }

    private User getCurrentUser() {
        return userRepository.findByEmail(SecurityContextHolder.getContext().getAuthentication().getName())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
    }
}