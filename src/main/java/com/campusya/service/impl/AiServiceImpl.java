package com.campusya.service.impl;

import com.campusya.domain.ai.AiChatMessage;
import com.campusya.domain.ai.AiChatRoom;
import com.campusya.domain.ai.AiUsageLog;
import com.campusya.domain.character.CampusCharacter;
import com.campusya.domain.character.Character;
import com.campusya.domain.character.AiGreeting;
import com.campusya.domain.character.CharacterImage;
import com.campusya.domain.enums.*;
import com.campusya.domain.notice.Notice;
import com.campusya.domain.board.post.Post;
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

import com.google.genai.Client;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.GenerateContentResponseUsageMetadata;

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

    // 2.0 Flash Lite (Router, Title용)
    private static final String TITLE_GENERATION_MODEL = "gemini-2.0-flash-lite";
    // 요약용 모델
    private static final String SUMMARY_MODEL = "gemini-2.0-flash-lite";
    private static final String EMBEDDING_MODEL = "gemini-embedding-001";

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
        // 핀 고정 우선 정렬
        return aiChatRoomRepository.findAllByUserOrderByIsPinnedDescUpdatedAtDesc(user, pageable)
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

    @Override
    public AiChatRoomDetailResponseDto getChatRoomDetail(Long roomId) {
        User user = getCurrentUser();
        AiChatRoom chatRoom = aiChatRoomRepository.findById(roomId)
                .orElseThrow(() -> new IllegalArgumentException("채팅방을 찾을 수 없습니다."));

        if (!chatRoom.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("본인의 채팅방만 조회할 수 있습니다.");
        }
        return AiChatRoomDetailResponseDto.from(chatRoom);
    }

    @Override
    @Transactional
    public void toggleChatRoomPin(Long roomId) {
        User user = getCurrentUser();
        AiChatRoom chatRoom = aiChatRoomRepository.findById(roomId)
                .orElseThrow(() -> new IllegalArgumentException("채팅방을 찾을 수 없습니다."));

        if (!chatRoom.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("권한이 없습니다.");
        }
        chatRoom.togglePin();
    }

    @Override
    @Transactional
    public void updateChatRoomTitle(Long roomId, String newTitle) {
        if (newTitle == null || newTitle.trim().isEmpty()) {
            throw new IllegalArgumentException("제목은 비어있을 수 없습니다.");
        }
        User user = getCurrentUser();
        AiChatRoom chatRoom = aiChatRoomRepository.findById(roomId)
                .orElseThrow(() -> new IllegalArgumentException("채팅방을 찾을 수 없습니다."));

        if (!chatRoom.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("권한이 없습니다.");
        }
        chatRoom.updateTitle(newTitle);
    }

    // --- [2] 채팅 로직 ---
    @Override
    @Transactional
    public AiChatMessageResponseDto chat(AiAskRequestDto dto) {
        User user = getCurrentUser();
        AiChatRoom chatRoom;

        if (dto.roomId() == null) {
            Character character = null;
            if (user.getCurrentCharacterId() != null) {
                character = characterRepository.findById(user.getCurrentCharacterId()).orElse(null);
            }
            if (character == null) {
                List<CampusCharacter> chars = campusCharacterRepository.findAllByCampusId(user.getCampus().getId());
                character = chars.stream()
                        .filter(CampusCharacter::getIsDefault)
                        .map(CampusCharacter::getCharacter)
                        .findFirst()
                        .orElseGet(() -> chars.isEmpty() ? null : chars.get(0).getCharacter());
            }
            chatRoom = AiChatRoom.builder().user(user).character(character).title("새로운 대화").build();
            aiChatRoomRepository.save(chatRoom);
        } else {
            chatRoom = aiChatRoomRepository.findById(dto.roomId()).orElseThrow(() -> new IllegalArgumentException("채팅방 없음"));
            if (!chatRoom.getUser().getId().equals(user.getId())) throw new AccessDeniedException("권한 없음");
        }

        saveMessage(chatRoom, "USER", dto.question(), null);

        // 1. 히스토리 먼저 조회 (라우터용)
        String recentHistory = getRecentContext(chatRoom);

        // 2. 라우팅 (히스토리 포함)
        AiRoutingResponse routing = llmRouter.classify(dto.question(), recentHistory);
        RetrievedContext ragResult = routing.needsSearch() ? 
                smartRetrieve(dto.question(), user.getCampus().getId(), routing) : new RetrievedContext(null, List.of());

        // 3. 프롬프트 생성
        String finalPrompt = buildFinalPrompt(user, chatRoom, recentHistory, ragResult.contextString(), dto.question());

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

        String jsonSources = null;
        try {
            if (!ragResult.sources().isEmpty()) jsonSources = objectMapper.writeValueAsString(ragResult.sources());
        } catch (Exception e) {}
        
        AiChatMessage savedAnswer = saveMessage(chatRoom, "ASSISTANT", answer, jsonSources);

        // [비동기 작업]
        // 1. 제목 생성 (첫 대화일 때만)
        if ("새로운 대화".equals(chatRoom.getTitle())) {
            Long roomId = chatRoom.getId();
            String firstQ = dto.question();
            CompletableFuture.runAsync(() -> generateAndSaveTitle(roomId, firstQ));
        }
        
        // 2. 요약 업데이트 (항상)
        Long roomId = chatRoom.getId();
        String q = dto.question();
        String a = answer;
        String oldSummary = chatRoom.getSummary(); 
        CompletableFuture.runAsync(() -> generateSummaryAsync(roomId, oldSummary, q, a));

        // 3. 미리보기 업데이트
        String preview = answer.length() > 100 ? answer.substring(0, 100) : answer;
        chatRoom.updateLastMessage(preview);

        logTokenUsage(user, chatRoom, response);

        return AiChatMessageResponseDto.from(savedAnswer, objectMapper);
    }

    // [제목 자동 생성] - 한국어 강제 & 충돌 방지 적용
    private void generateAndSaveTitle(Long chatRoomId, String firstQuestion) {
        try {
            Thread.sleep(1000); 

            AiChatRoom room = aiChatRoomRepository.findById(chatRoomId).orElse(null);
            if (room == null) return;

            // 충돌 방지: 사용자가 이미 제목을 바꿨다면 AI는 빠진다.
            if (!"새로운 대화".equals(room.getTitle())) {
                return;
            }

            String prompt = "다음 질문 내용을 바탕으로 채팅방 제목을 지어줘. " +
                            "조건: 1. 한국어로 작성할 것. 2. 15자 이내의 명사형으로 끝날 것. 3. 따옴표 없이 텍스트만 출력할 것.\n" +
                            "질문: " + firstQuestion;
            
            GenerateContentResponse response = client.models.generateContent(TITLE_GENERATION_MODEL, prompt, null);
            String title = response.text().trim().replace("\"", "");
            
            if ("새로운 대화".equals(room.getTitle())) {
                room.updateTitle(title);
                aiChatRoomRepository.save(room);
            }
        } catch (Exception e) {
            log.error("Title Gen Error", e);
        }
    }

    // [요약 자동 생성]
    private void generateSummaryAsync(Long chatRoomId, String oldSummary, String question, String answer) {
        try {
            Thread.sleep(500); 
            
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

    private void logTokenUsage(User user, AiChatRoom room, GenerateContentResponse response) {
        response.usageMetadata().ifPresent(metadata -> {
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

    @Override
    public List<Double> generateEmbedding(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        try {
            // SDK 호출
            var response = client.models.embedContent(EMBEDDING_MODEL, text, null);
            
            // 1. 응답에 embeddings 리스트가 있는지 확인
            if (response.embeddings().isPresent() && !response.embeddings().get().isEmpty()) {
                
                // 2. 첫 번째 ContentEmbedding 객체 가져오기
                var firstEmbedding = response.embeddings().get().get(0);
                
                // 3. [에러 수정] values()가 Optional을 반환하므로 orElse(null) 등으로 처리해야 함
                List<Float> floatList = firstEmbedding.values().orElse(null);
                
                if (floatList == null) {
                    return null;
                }

                // 4. Float -> Double 변환
                return floatList.stream()
                        .map(Float::doubleValue)
                        .collect(Collectors.toList());
            }
            return null;

        } catch (Exception e) {
            log.error("Embedding Generation Failed: {}", e.getMessage());
            return null;
        }
    }

    private RetrievedContext smartRetrieve(String question, Long campusId, AiRoutingResponse routing) {
        // 1. 질문을 벡터로 변환
        List<Double> questionVector = generateEmbedding(question);
        String vectorStr = (questionVector != null) ? questionVector.toString() : null;

        List<ScoredContent> candidates = new ArrayList<>();
        
        // 키워드 전처리 (공백 쪼개기)
        String keywordQuery = routing.keywords().stream()
                .map(k -> k.trim().split("\\s+"))
                .flatMap(Arrays::stream)
                .filter(k -> !k.isBlank())
                .distinct()
                .collect(Collectors.joining(" | "));

        // --- [1] 데이터 수집 및 점수 계산 ---
        
        // A. 공지사항 (Notice)
        if (routing.intents().contains(AiSearchType.NOTICE)) {
            // 키워드 검색
            noticeRepository.findByKeywordFTS(keywordQuery, campusId).forEach(n -> 
                candidates.add(new ScoredContent(AiSourceDto.from(n), 
                    calculateScore(routing.strategy(), 1.0, n.getViewCount(), n.getCreatedAt().toLocalDate()), "NOTICE")));
            
            // 벡터 검색 (가중치 2.0)
            if (vectorStr != null) {
                noticeRepository.findByVectorSimilarity(vectorStr, campusId).forEach(n -> 
                    candidates.add(new ScoredContent(AiSourceDto.from(n), 
                        calculateScore(routing.strategy(), 2.0, n.getViewCount(), n.getCreatedAt().toLocalDate()), "NOTICE")));
            }
        }

        // B. 게시글 (Post)
        if (routing.intents().contains(AiSearchType.POST)) {
            // 키워드 검색
            postRepository.findByKeywordFTS(keywordQuery, campusId).forEach(p -> 
                candidates.add(new ScoredContent(AiSourceDto.from(p), 
                    calculateScore(routing.strategy(), 0.8, p.getLikeCount(), p.getCreatedAt().toLocalDate()), "POST")));
            
            // 벡터 검색 (가중치 1.5)
            if (vectorStr != null) {
                postRepository.findByVectorSimilarity(vectorStr, campusId).forEach(p -> 
                    candidates.add(new ScoredContent(AiSourceDto.from(p), 
                        calculateScore(routing.strategy(), 1.5, p.getLikeCount(), p.getCreatedAt().toLocalDate()), "POST")));
            }
        }
        
        // C. 청원 (Petition)
        if (routing.intents().contains(AiSearchType.PETITION)) {
            // 1. 키워드 검색 (FTS)
            petitionRepository.findByKeywordFTS(keywordQuery, campusId).forEach(p ->
                 candidates.add(new ScoredContent(AiSourceDto.from(p), 
                     calculateScore(routing.strategy(), 1.2, p.getSignatureCount(), p.getCreatedAt().toLocalDate()), "PETITION")));
             
            // 2. 벡터 검색 (Vector Similarity)
            if (vectorStr != null) {
                petitionRepository.findByVectorSimilarity(vectorStr, campusId).forEach(p ->
                    candidates.add(new ScoredContent(AiSourceDto.from(p), 
                        calculateScore(routing.strategy(), 1.8, p.getSignatureCount(), p.getCreatedAt().toLocalDate()), "PETITION"))); // 벡터 가중치 1.8
            }
        }

        // --- [2] 필터링 및 정렬 (핵심 품질 관리) ---
        
        // 최소 점수 (Threshold): 이 점수보다 낮으면 "관련 없음"으로 간주하고 버림
        // 데이터가 적을 땐 0.2~0.5, 많아지면 1.0 이상으로 상향 조정 권장
        double MIN_SCORE_THRESHOLD = 0.3; 

        List<AiSourceDto> finalSources = candidates.stream()
                .distinct() // ScoredContent Record의 equals/hashCode에 의존 (같은 ID면 중복 제거됨)
                .filter(c -> c.score() > MIN_SCORE_THRESHOLD) // 👈 쓰레기 데이터 제거
                .sorted(Comparator.comparingDouble(ScoredContent::score).reversed())
                .limit(4) // 상위 4개만 채택
                .map(ScoredContent::content)
                .distinct() // DTO 기준 중복 제거 (혹시 모를 중복 방지)
                .collect(Collectors.toList());

        // --- [3] 프롬프트 주입용 텍스트 생성 ---
        // 이제 복잡한 함수 없이 스트림으로 깔끔하게 처리
        String contextStr = finalSources.stream()
                .map(s -> String.format("[%s] %s\n- 정보: %s\n- 링크: %s", 
                        s.sourceType(), 
                        s.title(), 
                        s.metaInfo(), // 👈 DTO에서 미리 만든 예쁜 정보를 그대로 사용
                        (s.originalUrl() != null ? s.originalUrl() : "(링크 없음)")
                ))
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
        for (AiChatMessage msg : messages) sb.append(msg.getRole().equals("USER") ? "User: " : "AI: ").append(msg.getContent()).append("\n");
        return sb.toString();
    }
    
    @Override
    public RandomGreetingResponseDto getRandomGreeting() {
        User user = getCurrentUser();
        Long campusId = user.getCampus().getId();
        Character character = null;
        if (user.getCurrentCharacterId() != null) character = characterRepository.findById(user.getCurrentCharacterId()).orElse(null);
        if (character == null) {
            List<CampusCharacter> chars = campusCharacterRepository.findAllByCampusId(campusId);
            character = chars.stream().filter(CampusCharacter::getIsDefault).map(CampusCharacter::getCharacter).findFirst().orElseGet(() -> chars.isEmpty() ? null : chars.get(0).getCharacter());
        }
        String greeting = "환영합니다!", imageUrl = User.DEFAULT_PROFILE_IMAGE_URL;
        if (character != null) {
            List<AiGreeting> greetings = aiGreetingRepository.findAllByCharacterAndIsActiveTrue(character);
            if (!greetings.isEmpty()) greeting = greetings.get(random.nextInt(greetings.size())).getMessage();
            List<CharacterImage> images = characterImageRepository.findAllByCharacterAndType(character, CharacterImageType.HOME);
            if (!images.isEmpty()) imageUrl = images.get(random.nextInt(images.size())).getImageUrl();
            else imageUrl = character.getSelectionImageUrl();
        }
        return RandomGreetingResponseDto.builder().aiGreeting(greeting).homeCharacterImageUrl(imageUrl).build();
    }
    
    private String buildFinalPrompt(User user, AiChatRoom room, String history, String context, String question) {
        Character c = room.getCharacter();
        String userStatus = getUserStatusDescription(user); 

        String persona = String.format(
                "너의 이름은 '%s'이고, '%s' 말투를 사용하는 %s야. " +
                "너는 %s의 AI 캠퍼스 도우미로서, 학생들에게 친절하고 명확하게 정보를 제공해야 해. " +
                "딱딱한 기계음이 아니라, 실제 학교 선배나 조교처럼 자연스럽게 대화해줘.",
                c.getName(), c.getTone(), c.getPersonality(),
                user.getCampus().getSchool().getName()
        );

        String userContext = String.format(
                "[사용자 정보]\n" +
                "- 이름: %s\n" +
                "- 소속: %s %s\n" +
                "- 신분: %s\n" +
                "사용자가 질문을 하면 이 정보를 바탕으로 개인화된 답변을 해줘.",
                user.getNickname(),
                user.getCampus().getSchool().getName(),
                user.getCampus().getName(),
                userStatus
        );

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
                         "너의 일반적인 지식을 활용해서 답변해줘.";
        }

        String historySection = "";
        if (history != null && !history.isEmpty()) {
            historySection = "[이전 대화 기록]\n" + history;
        }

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
        return userRepository.findByEmail(SecurityContextHolder.getContext().getAuthentication().getName()).orElseThrow(() -> new IllegalArgumentException("User not found"));
    }
}