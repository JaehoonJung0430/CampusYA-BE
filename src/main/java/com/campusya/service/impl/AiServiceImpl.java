package com.campusya.service.impl;

import com.campusya.domain.ai.AiChatMessage;
import com.campusya.domain.ai.AiChatRoom;
import com.campusya.domain.ai.AiEvaluation;
import com.campusya.domain.ai.AiGenerationLog;
import com.campusya.domain.ai.AiInteractionLog;
import com.campusya.domain.board.post.Post;
import com.campusya.domain.character.AiGreeting;
import com.campusya.domain.character.CampusCharacter;
import com.campusya.domain.character.Character;
import com.campusya.domain.character.CharacterImage;
import com.campusya.domain.enums.AiSearchStrategy;
import com.campusya.domain.enums.AiSearchType;
import com.campusya.domain.enums.AiSourceType;
import com.campusya.domain.enums.CharacterImageType;
import com.campusya.domain.enums.EnrollmentStatus;
import com.campusya.domain.enums.UserType;
import com.campusya.domain.notice.Notice;
import com.campusya.domain.petition.Petition;
import com.campusya.domain.user.User;
import com.campusya.domain.academics.UserSpec;
import com.campusya.domain.academics.Course;
import com.campusya.domain.academics.Semester;
import com.campusya.dto.ai.*;
import com.campusya.repository.ai.AiChatMessageRepository;
import com.campusya.repository.ai.AiChatRoomRepository;
import com.campusya.repository.ai.AiEvaluationRepository;
import com.campusya.repository.ai.AiGenerationLogRepository;
import com.campusya.repository.ai.AiInteractionLogRepository;
import com.campusya.repository.ai.DocumentChunkRepository;
import com.campusya.repository.ai.AiTopQuestionRepository;
import com.campusya.repository.board.post.PostRepository;
import com.campusya.repository.character.AiGreetingRepository;
import com.campusya.repository.character.CampusCharacterRepository;
import com.campusya.repository.character.CharacterImageRepository;
import com.campusya.repository.character.CharacterRepository;
import com.campusya.repository.notice.NoticeRepository;
import com.campusya.repository.petition.PetitionRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.repository.academics.UserSpecRepository;
import com.campusya.repository.academics.SemesterRepository;
import com.campusya.service.AiService;
import com.campusya.util.LlmRouter;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.genai.Client;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.GenerateContentResponseUsageMetadata;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import com.google.genai.ResponseStream;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AiServiceImpl implements AiService {

    private final ObjectMapper objectMapper;
    private final Random random = new Random();
    private final SchoolServiceImpl schoolService;
    
    private static final String TITLE_GENERATION_MODEL = "gemini-2.0-flash-lite";
    private static final String EMBEDDING_MODEL = "gemini-embedding-001";
    private static final String CURRENT_PROMPT_VERSION = "v2.2_rag_rerank_with_history";

    @Builder
    private record RetrievedContext(String contextString, List<AiSourceDto> sources) {
        public RetrievedContext {
            if (contextString == null) contextString = "";
            if (sources == null) sources = new ArrayList<>();
        }
    }

    private final UserRepository userRepository;
    private final PostRepository postRepository;
    private final NoticeRepository noticeRepository;
    private final PetitionRepository petitionRepository;
    private final DocumentChunkRepository documentChunkRepository;
    private final AiChatRoomRepository aiChatRoomRepository;
    private final AiChatMessageRepository aiChatMessageRepository;
    private final AiGenerationLogRepository aiGenerationLogRepository;
    // 👇 신규 주입
    private final AiEvaluationRepository aiEvaluationRepository;
    private final AiInteractionLogRepository aiInteractionLogRepository;
    private final AiTopQuestionRepository aiTopQuestionRepository;
    
    private final CharacterRepository characterRepository;
    private final AiGreetingRepository aiGreetingRepository;
    private final CharacterImageRepository characterImageRepository;
    private final CampusCharacterRepository campusCharacterRepository;
    private final SemesterRepository semesterRepository;
    private final UserSpecRepository userSpecRepository;
    private final Client client;
    private final LlmRouter llmRouter;
    private final Executor aiTaskExecutor;

    @Value("${ai.google.chat.model-name}")
    private String mainModelName;

    @Override
    public List<AiTopQuestionResponseDto> getTopQuestions() {
        User user = getCurrentUser(); // 기존에 있던 유저 조회 메서드 활용
        Long campusId = user.getCampus().getId();

        return aiTopQuestionRepository.findTop3ByCampusIdAndIsActiveTrueOrderByDisplayOrderAsc(campusId)
                .stream()
                .map(q -> AiTopQuestionResponseDto.builder()
                        .topQuestionId(q.getId())
                        .question(q.getQuestion())
                        .build())
                .toList();
    }

    @Override
    public Page<AiChatRoomResponseDto> getMyChatRooms(Pageable pageable) {
        User user = getCurrentUser();
        return aiChatRoomRepository.findAllByUserOrderByIsPinnedDescUpdatedAtDesc(user, pageable)
                .map(room -> {
                    String lastMessage = room.getLastMessageContent() != null ? room.getLastMessageContent() : "대화 내용이 없습니다.";
                    return AiChatRoomResponseDto.builder()
                            .chatRoomId(room.getId())
                            .title(room.getTitle())
                            .characterName(room.getCharacter().getName())
                            .characterProfileImageUrl(room.getCharacter().getSelectionImageUrl())
                            .lastMessage(lastMessage)
                            .isPinned(room.getIsPinned())
                            .updatedAt(room.getUpdatedAt())
                            .build();
                });
    }

    @Override
    public Page<AiChatMessageResponseDto> getChatMessages(Long roomId, Pageable pageable) {
        User user = getCurrentUser();
        AiChatRoom chatRoom = aiChatRoomRepository.findById(roomId).orElseThrow(() -> new IllegalArgumentException("채팅방을 찾을 수 없습니다."));
        if (!chatRoom.getUser().getId().equals(user.getId())) throw new AccessDeniedException("본인의 채팅방만 조회할 수 있습니다.");
        
        Optional<AiChatMessage> latestMessageOpt = aiChatMessageRepository.findFirstByChatRoomOrderByCreatedAtDesc(chatRoom);
        if (latestMessageOpt.isEmpty()) return Page.empty(pageable);

        List<Long> activePathIds = aiChatMessageRepository.findActivePathIdsByLatestMessageId(latestMessageOpt.get().getId());
        List<AiChatMessage> activePath = aiChatMessageRepository.findMessagesWithLogsByIds(activePathIds);

        // 👇 [버그 픽스 반영] user 객체 대신 명확하게 user.getId()를 넘기도록 수정
        List<Long> messageIds = activePath.stream().map(AiChatMessage::getId).toList();
        List<AiEvaluation> evaluations = aiEvaluationRepository.findByMessageIdInAndUserId(messageIds, user.getId());
        Map<Long, AiEvaluation> evalMap = evaluations.stream().collect(Collectors.toMap(e -> e.getMessage().getId(), e -> e));

        List<AiChatMessageResponseDto> dtoList = activePath.stream().map(msg -> {
            List<AiSourceDto> sourceList = new ArrayList<>();
            if (msg.getGenerationLogs() != null && !msg.getGenerationLogs().isEmpty()) {
                msg.getGenerationLogs().stream()
                    .filter(log -> "CHAT".equals(log.getTaskType()) && log.getRetrievedSources() != null)
                    .findFirst()
                    .ifPresent(chatLog -> {
                        try {
                            sourceList.addAll(objectMapper.readValue(chatLog.getRetrievedSources(), new com.fasterxml.jackson.core.type.TypeReference<List<AiSourceDto>>() {}));
                        } catch (Exception e) {}
                    });
            }
            
            AiEvaluation myEval = evalMap.get(msg.getId());

            return AiChatMessageResponseDto.builder()
                    .chatRoomId(chatRoom.getId())
                    .messageId(msg.getId())
                    .parentMessageId(msg.getParentMessage() != null ? msg.getParentMessage().getId() : null)
                    .role(msg.getRole())
                    .content(msg.getContent())
                    .sources(sourceList)
                    .createdAt(msg.getCreatedAt())
                    .isLiked(myEval != null ? myEval.getIsLiked() : null)
                    .reasonCode(myEval != null ? myEval.getReasonCode() : null)
                    .build();
        }).collect(Collectors.toList());

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), dtoList.size());
        if (start > dtoList.size()) return new org.springframework.data.domain.PageImpl<>(new ArrayList<>(), pageable, dtoList.size());
        return new org.springframework.data.domain.PageImpl<>(dtoList.subList(start, end), pageable, dtoList.size());
    }

    @Override
    public AiChatRoomDetailResponseDto getChatRoomDetail(Long roomId) {
        User user = getCurrentUser();
        AiChatRoom chatRoom = aiChatRoomRepository.findById(roomId).orElseThrow(() -> new IllegalArgumentException("채팅방을 찾을 수 없습니다."));
        if (!chatRoom.getUser().getId().equals(user.getId())) throw new AccessDeniedException("권한이 없습니다.");
        return AiChatRoomDetailResponseDto.builder()
                .chatRoomId(chatRoom.getId())
                .title(chatRoom.getTitle())
                .isPinned(chatRoom.getIsPinned())
                .characterId(chatRoom.getCharacter().getId())
                .characterName(chatRoom.getCharacter().getName())
                .characterImageUrl(chatRoom.getCharacter().getSelectionImageUrl())
                .sourceType(chatRoom.getSourceType())
                .sourceId(chatRoom.getSourceId())
                .build();
    }

    @Override
    @Transactional
    public void toggleChatRoomPin(Long roomId) {
        User user = getCurrentUser();
        AiChatRoom chatRoom = aiChatRoomRepository.findById(roomId).orElseThrow();
        if (!chatRoom.getUser().getId().equals(user.getId())) throw new AccessDeniedException("권한이 없습니다.");
        chatRoom.togglePin();
    }

    @Override
    @Transactional
    public void updateChatRoomTitle(Long roomId, String newTitle) {
        User user = getCurrentUser();
        AiChatRoom chatRoom = aiChatRoomRepository.findById(roomId).orElseThrow();
        if (!chatRoom.getUser().getId().equals(user.getId())) throw new AccessDeniedException("권한이 없습니다.");
        chatRoom.updateTitle(newTitle);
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

    @Override
    @Transactional
    public AiAskResponseDto chat(AiAskRequestDto dto) {
        throw new UnsupportedOperationException("V1 Chat API는 더 이상 지원하지 않습니다. V2 스트리밍(streamChat)을 이용하세요.");
    }

    // =========================================================================
    // 👇 신규 추가 (평가 및 로깅 비즈니스 로직)
    // =========================================================================
    
    @Override
    @Transactional
    public void evaluateMessage(Long messageId, AiEvaluationRequestDto dto) {
        User user = getCurrentUser();
        AiChatMessage message = aiChatMessageRepository.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException("해당 메시지를 찾을 수 없습니다."));

        // [수정됨] objectMapper 직렬화 로직 삭제. 바로 객체(dto.userContext())를 전달합니다.
        Optional<AiEvaluation> existingEval = aiEvaluationRepository.findByMessageAndUser(message, user);

        if (existingEval.isPresent()) {
            existingEval.get().updateEvaluation(dto.isLiked(), dto.reasonCode(), dto.comment(), dto.userContext());
        } else {
            AiEvaluation newEval = AiEvaluation.builder()
                    .message(message)
                    .user(user)
                    .isLiked(dto.isLiked())
                    .reasonCode(dto.reasonCode())
                    .comment(dto.comment())
                    .userContext(dto.userContext())
                    .build();
            aiEvaluationRepository.save(newEval);
        }
    }

    @Override
    @Transactional
    public void cancelEvaluation(Long messageId) {
        User user = getCurrentUser();
        AiChatMessage message = aiChatMessageRepository.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException("해당 메시지를 찾을 수 없습니다."));
        
        // 평가 내역 삭제 (토글 Off)
        aiEvaluationRepository.findByMessageAndUser(message, user)
                .ifPresent(aiEvaluationRepository::delete);
    }

    @Override
    @Transactional
    public void logInteraction(Long messageId, AiInteractionLogRequestDto dto) {
        User user = getCurrentUser();
        AiChatMessage message = aiChatMessageRepository.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException("해당 메시지를 찾을 수 없습니다."));

        AiInteractionLog logEntry = AiInteractionLog.builder()
                .message(message)
                .user(user)
                .actionType(dto.actionType()) // String -> AiInteractionType Enum 적용
                .actionMetadata(dto.actionMetadata())
                .build();

        aiInteractionLogRepository.save(logEntry);
    }
    // =========================================================================

    @Override
    @Transactional
    public SseEmitter streamChat(AiStreamRequestDto dto) {
        User user = getCurrentUser();
        AiChatRoom chatRoom = getOrCreateChatRoom(user, dto.roomId(), dto.refNoticeId(), dto.refPostId(), dto.refPetitionId());
        AiChatMessage parentMessage = determineParentMessage(chatRoom, dto.parentMessageId());
        AiChatMessage userMessage = saveMessageInNewTransaction(chatRoom, parentMessage, "USER", dto.question());
        
        String recentHistory = getHierarchicalContext(userMessage);
        RetrievedContext specificContext = resolveSpecificContext(chatRoom, dto.refNoticeId(), dto.refPostId(), dto.refPetitionId());
        
        SseEmitter emitter = new SseEmitter(3 * 60 * 1000L);

        aiTaskExecutor.execute(() -> {
            try {
                String currentDocumentTextForRouter = buildRouterContext(specificContext);
                boolean forceSearch = dto.forceSearch() != null && dto.forceSearch();
                
                AiRoutingResponse routing;
                long routerStartTime = System.currentTimeMillis();
                int routerPTokens = 0, routerCTokens = 0, routerTTokens = 0;
                
                if (forceSearch) {
                    routing = new AiRoutingResponse(List.of(AiSearchType.NOTICE, AiSearchType.POST, AiSearchType.PETITION), List.of(dto.question()), AiSearchStrategy.ACCURACY, true, "Force search");
                } else {
                    LlmRouter.RouterResult routerResult = llmRouter.classify(dto.question(), recentHistory, currentDocumentTextForRouter);
                    routing = routerResult.response();
                    routerPTokens = routerResult.promptTokens();
                    routerCTokens = routerResult.completionTokens();
                    routerTTokens = routerResult.totalTokens();
                }
                long routerLatency = System.currentTimeMillis() - routerStartTime;

                RetrievedContext ragResult = new RetrievedContext("", new ArrayList<>());
                if (routing.needsSearch()) {
                    List<Long> noticeScopeIds = schoolService.getAccessibleCampusIds(user);
                    List<Long> communityScopeIds = Collections.singletonList(user.getCampus().getId());
                    // 멀티턴 문맥(history)을 주입하여 라우팅 및 리랭킹 수행
                    ragResult = smartRetrieve(dto.question(), recentHistory, noticeScopeIds, communityScopeIds, routing);
                }

                RetrievedContext rawFinalContext = combineContexts(specificContext, ragResult);

                // Phase 1: ID 정규화 
                List<AiSourceDto> normalizedSources = new ArrayList<>();
                long temporaryId = 1L;
                for (AiSourceDto source : rawFinalContext.sources()) {
                    normalizedSources.add(AiSourceDto.builder()
                            .sourceType(source.sourceType())
                            .targetId(temporaryId++)
                            .title(source.title())
                            .content(source.content())
                            .originalUrl(source.originalUrl())
                            .metaInfo(source.metaInfo())
                            .build());
                }
                RetrievedContext normalizedContext = new RetrievedContext(rawFinalContext.contextString(), normalizedSources);

                boolean hasSpecificContext = (specificContext != null);
                String basePrompt = buildFinalPrompt(user, chatRoom, recentHistory, normalizedContext, dto.question(), routing.needsSearch(), hasSpecificContext);
                
                // 환각 방지를 위해 엄격한 출처(Citation) 룰 적용
                String finalPrompt = basePrompt + """
                        \n\n<규칙 (매우 중요)>
                        1. 출처 표기 (Citation): 답변 작성 시 **[검색된 자료]**에 있는 내용을 인용했다면, 반드시 해당 문장 끝에 <cite>문서번호</cite> 형태로 태그를 다세요.
                            - ❌ 절대 금지: [검색된 자료]에 제공되지 않은 번호(예: 자료가 1~4번뿐인데 <cite>5</cite>를 쓰는 행위)는 환각이므로 **절대 창작하지 마세요.**
                            - ❌ 복수 표기 자제: 가급적 한 문장에는 가장 핵심이 되는 출처 1개만 <cite>2</cite> 형식으로 다세요. (부득이한 경우에만 <cite>1, 2</cite> 허용)
                            - 오직 제공된 데이터의 '숫자(targetId)'만 태그 안에 넣으세요.
                        2. 개인화 안내: 만약 질문에 답하기 위한 사용자의 '학업 정보(학점 등)'가 부족하다면, 답변 맨 마지막에 "좌측 상단 메뉴 -> 학업 프로필 등록하기를 통해 정보를 작성해주시면 더 정확한 답변이 가능합니다."라는 뉘앙스의 문구를 추가하세요.
                        """;

                List<AiSourceDto> lightweightSources = buildLightweightSources(normalizedContext);
                String jsonSources = lightweightSources.isEmpty() ? "[]" : objectMapper.writeValueAsString(lightweightSources);

                emitter.send(SseEmitter.event().name("sources").data(jsonSources));

                GenerateContentConfig config = GenerateContentConfig.builder()
                        .maxOutputTokens(4096)
                        .temperature(0.7f)
                        .build();

                long chatStartTime = System.currentTimeMillis();
                ResponseStream<GenerateContentResponse> stream = client.models.generateContentStream(mainModelName, finalPrompt, config);
                
                StringBuilder fullAnswer = new StringBuilder();

                for (GenerateContentResponse chunk : stream) {
                    String text = chunk.text();
                    if (text != null && !text.isEmpty()) {
                        fullAnswer.append(text);
                        String jsonChunk = objectMapper.writeValueAsString(text);
                        emitter.send(SseEmitter.event().name("message").data(jsonChunk));
                    }
                }
                long chatLatencyMs = System.currentTimeMillis() - chatStartTime;
                
                // 트랜잭션을 태워서 메시지를 DB에 안전하게 먼저 저장합니다.
                AiChatMessage aiMessage = saveMessageInNewTransaction(chatRoom, userMessage, "ASSISTANT", fullAnswer.toString());

                // 👇 [신규 추가] 프론트엔드에게 생성된 messageId를 전달하여 👎 버튼 렌더링을 돕습니다.
                AiStreamMetadataDto metadataDto = new AiStreamMetadataDto(chatRoom.getId(), aiMessage.getId());
                emitter.send(SseEmitter.event().name("metadata").data(objectMapper.writeValueAsString(metadataDto)));
                
                // 메타데이터 전송 후 스트리밍을 정상 종료합니다.
                emitter.complete();
                
                if (!forceSearch) {
                    saveGenerationLog(aiMessage, "ROUTER", "gemini-2.0-flash-lite", "v2_agentic_router", 
                                      BigDecimal.ZERO, null, null, (int) routerLatency, null, 
                                      routerPTokens, routerCTokens, routerTTokens);
                }
                
                saveGenerationLog(aiMessage, "CHAT", mainModelName, CURRENT_PROMPT_VERSION, 
                                  BigDecimal.valueOf(0.7), routing.strategy().name(), jsonSources, 
                                  (int) chatLatencyMs, null, 0, 0, 0);

                if ("새로운 대화".equals(chatRoom.getTitle())) {
                    generateAndSaveTitle(chatRoom.getId(), dto.question());
                }

            } catch (IOException e) {
                log.warn("사용자 연결 끊김 (SSE 닫힘)", e);
                emitter.completeWithError(e);
            } catch (Exception e) {
                log.error("AI Streaming Error", e);
                emitter.completeWithError(e);
            }
        });

        return emitter;
    }

    private RetrievedContext smartRetrieve(String question, String history, List<Long> noticeScopeIds, List<Long> communityScopeIds, AiRoutingResponse routing) {
        List<String> targetSourceTypes = routing.intents().stream().map(Enum::name).collect(Collectors.toList());
        if (targetSourceTypes.isEmpty() || routing.searchQueries().isEmpty()) {
            return new RetrievedContext("", new ArrayList<>());
        }

        List<CompletableFuture<List<ChunkSearchResult>>> futures = routing.searchQueries().stream()
                .map(query -> CompletableFuture.supplyAsync(() -> {
                    List<Double> vector = generateEmbedding(query);
                    if (vector != null) {
                        return documentChunkRepository.findByVectorSimilarity(
                                vector.toString(), targetSourceTypes, noticeScopeIds, communityScopeIds, 15);
                    }
                    return Collections.<ChunkSearchResult>emptyList();
                }, aiTaskExecutor))
                .collect(Collectors.toList());

        List<ChunkSearchResult> rawResults = futures.stream()
                .map(CompletableFuture::join)
                .flatMap(List::stream)
                .collect(Collectors.toList());

        Map<String, ChunkSearchResult> uniqueCandidates = new HashMap<>();
        for (ChunkSearchResult res : rawResults) {
            String key = res.getSourceType() + "-" + res.getSourceId() + "-" + res.getContent().hashCode();
            if (!uniqueCandidates.containsKey(key) || uniqueCandidates.get(key).getDistance() > res.getDistance()) {
                uniqueCandidates.put(key, res);
            }
        }

        List<ChunkSearchResult> sortedCandidates = uniqueCandidates.values().stream()
                .filter(c -> c.getDistance() < 0.65)
                .sorted(Comparator.comparingDouble(ChunkSearchResult::getDistance))
                .collect(Collectors.toList());

        int limit = Math.min(20, sortedCandidates.size());
        List<ChunkSearchResult> topCandidates = sortedCandidates.subList(0, limit);
        
        List<ChunkSearchResult> rerankedCandidates = reRankChunks(question, history, topCandidates);

        return bindMetadataToChunks(rerankedCandidates);
    }

    private List<ChunkSearchResult> reRankChunks(String question, String history, List<ChunkSearchResult> candidates) {
        if (candidates.isEmpty()) return Collections.emptyList();
        if (candidates.size() <= 3) return candidates;

        StringBuilder prompt = new StringBuilder("You are an expert Re-ranking Agent. Rate the relevance of each candidate chunk to the user's question, considering the conversation history.\n");
        
        if (history != null && !history.isBlank() && !history.equals("No history.")) {
            prompt.append("[Conversation History]\n").append(history).append("\n\n");
        }
        
        prompt.append("[User Question]\n").append(question).append("\n\n[Candidate Chunks]\n");
        for (int i = 0; i < candidates.size(); i++) {
            prompt.append(String.format("[ID: %d] %s\n", i, candidates.get(i).getContent().replace("\n", " ")));
        }
        prompt.append("\n[Task]\nReturn ONLY a comma-separated list of the IDs of the most relevant chunks, in descending order of relevance. Do not include irrelevant IDs. Max 6 IDs. Example: 2,0,5,1");

        long startTime = System.currentTimeMillis();
        try {
            var response = client.models.generateContent(TITLE_GENERATION_MODEL, prompt.toString(), GenerateContentConfig.builder().temperature(0.0f).build());
            long latency = System.currentTimeMillis() - startTime;
            
            saveGenerationLog(null, "RE_RANKING", TITLE_GENERATION_MODEL, "v2_rerank_with_history", 
                              BigDecimal.ZERO, null, null, (int) latency, response, 0, 0, 0);

            String text = response.text().trim();
            List<ChunkSearchResult> reranked = new ArrayList<>();
            String[] ids = text.split(",");
            for (String idStr : ids) {
                try {
                    int id = Integer.parseInt(idStr.trim());
                    if (id >= 0 && id < candidates.size()) {
                        reranked.add(candidates.get(id));
                    }
                } catch (Exception ignored) {}
            }
            return reranked.isEmpty() ? candidates.subList(0, Math.min(6, candidates.size())) : reranked;
        } catch (Exception e) {
            log.warn("Re-ranking failed, returning original sorted candidates.", e);
            return candidates.subList(0, Math.min(6, candidates.size()));
        }
    }

    private RetrievedContext bindMetadataToChunks(List<ChunkSearchResult> chunks) {
        List<AiSourceDto> finalSources = new ArrayList<>();
        StringBuilder contextBuilder = new StringBuilder();

        List<Long> noticeIds = chunks.stream().filter(c -> "NOTICE".equals(c.getSourceType())).map(ChunkSearchResult::getSourceId).distinct().toList();
        List<Long> postIds = chunks.stream().filter(c -> "POST".equals(c.getSourceType())).map(ChunkSearchResult::getSourceId).distinct().toList();
        List<Long> petitionIds = chunks.stream().filter(c -> "PETITION".equals(c.getSourceType())).map(ChunkSearchResult::getSourceId).distinct().toList();

        Map<Long, Notice> noticeMap = noticeIds.isEmpty() ? Collections.emptyMap() : noticeRepository.findAllById(noticeIds).stream().collect(Collectors.toMap(Notice::getId, n -> n));
        Map<Long, Post> postMap = postIds.isEmpty() ? Collections.emptyMap() : postRepository.findAllById(postIds).stream().collect(Collectors.toMap(Post::getId, p -> p));
        Map<Long, Petition> petitionMap = petitionIds.isEmpty() ? Collections.emptyMap() : petitionRepository.findAllById(petitionIds).stream().collect(Collectors.toMap(Petition::getId, p -> p));

        for (ChunkSearchResult chunk : chunks) {
            String title = "정보", url = "", metaInfo = "";

            if ("NOTICE".equals(chunk.getSourceType()) && noticeMap.containsKey(chunk.getSourceId())) {
                Notice n = noticeMap.get(chunk.getSourceId());
                title = n.getTitle();
                url = n.getOriginalUrl() != null ? n.getOriginalUrl() : "";
                metaInfo = n.getCreatedAt().toLocalDate().toString() + " | " + n.getCategory();
            } else if ("POST".equals(chunk.getSourceType()) && postMap.containsKey(chunk.getSourceId())) {
                Post p = postMap.get(chunk.getSourceId());
                title = p.getTitle();
                metaInfo = p.getCreatedAt().toLocalDate().toString() + " | 좋아요 " + p.getLikeCount();
            } else if ("PETITION".equals(chunk.getSourceType()) && petitionMap.containsKey(chunk.getSourceId())) {
                Petition p = petitionMap.get(chunk.getSourceId());
                title = p.getTitle();
                metaInfo = p.getCreatedAt().toLocalDate().toString() + " | 서명 " + p.getSignatureCount();
            } else {
                continue; 
            }

            AiSourceDto dto = AiSourceDto.builder()
                    .sourceType(AiSourceType.valueOf(chunk.getSourceType()))
                    .targetId(chunk.getSourceId()) 
                    .title(title)
                    .content(chunk.getContent())
                    .originalUrl(url)
                    .metaInfo(metaInfo)
                    .build();
            
            finalSources.add(dto);
            contextBuilder.append(String.format("[%s] %s\n- 내용: %s\n- 정보: %s\n- 링크: %s\n\n", 
                dto.sourceType(), dto.title(), dto.content(), dto.metaInfo(), dto.originalUrl().isEmpty() ? "(없음)" : dto.originalUrl()));
        }

        return new RetrievedContext(contextBuilder.toString().trim(), finalSources);
    }

    @Override
    public List<Double> generateEmbedding(String text) {
        if (text == null || text.trim().isEmpty()) return null;
        long startTime = System.currentTimeMillis();
        try {
            var config = com.google.genai.types.EmbedContentConfig.builder()
                            .outputDimensionality(768).build();
            String safeText = text.length() > 9000 ? text.substring(0, 9000) : text;
            var response = client.models.embedContent(EMBEDDING_MODEL, safeText, config);
            long latency = System.currentTimeMillis() - startTime;
            
            saveGenerationLog(null, "EMBEDDING", EMBEDDING_MODEL, "v1_embedding", 
                              null, null, null, (int) latency, null, 0, 0, 0);

            if (response.embeddings().isPresent() && !response.embeddings().get().isEmpty()) {
                var firstEmbedding = response.embeddings().get().get(0);
                List<Float> floatList = firstEmbedding.values().orElse(null);
                if (floatList == null) return null;
                return floatList.stream().map(Float::doubleValue).collect(Collectors.toList());
            }
            return null;
        } catch (Exception e) {
            log.error("Embedding Generation Failed: {}", e.getMessage());
            return null;
        }
    }

    @Override
    public List<String> chunkText(String text, int maxChunkSize) {
        if (text == null || text.isBlank()) return Collections.emptyList();
        String[] paragraphs = text.split("\n\n+");
        List<String> chunks = new ArrayList<>();
        StringBuilder currentChunk = new StringBuilder();

        for (String p : paragraphs) {
            p = p.trim();
            if (p.isEmpty()) continue;
            if (currentChunk.length() + p.length() + 2 <= maxChunkSize) {
                currentChunk.append(p).append("\n\n");
            } else {
                if (currentChunk.length() > 0) chunks.add(currentChunk.toString().trim());
                if (p.length() > maxChunkSize) {
                    for (int i = 0; i < p.length(); i += maxChunkSize) {
                        chunks.add(p.substring(i, Math.min(i + maxChunkSize, p.length())));
                    }
                    currentChunk.setLength(0);
                } else {
                    currentChunk.setLength(0);
                    currentChunk.append(p).append("\n\n");
                }
            }
        }
        if (currentChunk.length() > 0) chunks.add(currentChunk.toString().trim());
        return chunks;
    }

    private AiChatRoom getOrCreateChatRoom(User user, Long roomId, Long refNoticeId, Long refPostId, Long refPetitionId) {
        if (roomId != null) {
            AiChatRoom room = aiChatRoomRepository.findById(roomId).orElseThrow(() -> new IllegalArgumentException("채팅방을 찾을 수 없습니다."));
            if (!room.getUser().getId().equals(user.getId())) throw new AccessDeniedException("권한 없음");
            return room;
        }
        AiSourceType sourceType = null;
        Long sourceId = null;
        String initialTitle = "새로운 대화";

        if (refNoticeId != null) { sourceType = AiSourceType.NOTICE; sourceId = refNoticeId; initialTitle = noticeRepository.findById(sourceId).map(Notice::getTitle).orElse("공지사항 질문"); } 
        else if (refPostId != null) { sourceType = AiSourceType.POST; sourceId = refPostId; initialTitle = postRepository.findById(sourceId).map(Post::getTitle).orElse("게시글 질문"); } 
        else if (refPetitionId != null) { sourceType = AiSourceType.PETITION; sourceId = refPetitionId; initialTitle = petitionRepository.findById(sourceId).map(Petition::getTitle).orElse("청원 질문"); }

        if (initialTitle != null && initialTitle.length() > 50) initialTitle = initialTitle.substring(0, 50);

        if (sourceType != null && sourceId != null) {
            Optional<AiChatRoom> existingRoom = aiChatRoomRepository.findByUserAndSourceTypeAndSourceId(user, sourceType, sourceId);
            if (existingRoom.isPresent()) return existingRoom.get();
        }

        Character character = null;
        if (user.getCurrentCharacterId() != null) character = characterRepository.findById(user.getCurrentCharacterId()).orElse(null);
        if (character == null) {
            List<CampusCharacter> chars = campusCharacterRepository.findAllByCampusId(user.getCampus().getId());
            character = chars.stream().filter(CampusCharacter::getIsDefault).map(CampusCharacter::getCharacter).findFirst().orElseGet(() -> chars.isEmpty() ? null : chars.get(0).getCharacter());
        }

        AiChatRoom newRoom = AiChatRoom.builder().user(user).character(character).title(initialTitle).sourceType(sourceType).sourceId(sourceId).build();
        return aiChatRoomRepository.save(newRoom);
    }

    private String getHierarchicalContext(AiChatMessage targetMessage) {
        List<AiChatMessage> ancestors = aiChatMessageRepository.findAncestorsByMessageId(targetMessage.getId(), 5);
        Collections.reverse(ancestors);
        StringBuilder sb = new StringBuilder();
        for (AiChatMessage msg : ancestors) {
            if (msg.getId().equals(targetMessage.getId())) continue;
            sb.append(msg.getRole().equals("USER") ? "User: " : "AI: ").append(msg.getContent()).append("\n");
        }
        return sb.toString();
    }

    private AiChatMessage determineParentMessage(AiChatRoom room, Long parentMessageId) {
        if (parentMessageId != null) {
            AiChatMessage parent = aiChatMessageRepository.findById(parentMessageId).orElseThrow(() -> new IllegalArgumentException("지정된 부모 메시지를 찾을 수 없습니다."));
            if (!parent.getChatRoom().getId().equals(room.getId())) throw new IllegalArgumentException("부모 메시지가 현재 채팅방에 속해있지 않습니다.");
            return parent;
        }
        return aiChatMessageRepository.findFirstByChatRoomOrderByCreatedAtDesc(room).orElse(null);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public AiChatMessage saveMessageInNewTransaction(AiChatRoom room, AiChatMessage parent, String role, String content) {
        return aiChatMessageRepository.save(AiChatMessage.builder().chatRoom(room).parentMessage(parent).role(role).content(content).build());
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveGenerationLog(AiChatMessage message, String taskType, String modelVersion, String promptVersion,
                                  BigDecimal temperature, String ragStrategy, String jsonSources, 
                                  Integer latencyMs, GenerateContentResponse response, 
                                  int manualPTokens, int manualCTokens, int manualTTokens) {
        int pTokens = manualPTokens, cTokens = manualCTokens, tTokens = manualTTokens;
        if (response != null && response.usageMetadata().isPresent()) {
            GenerateContentResponseUsageMetadata meta = response.usageMetadata().get();
            pTokens = meta.promptTokenCount().orElse(0); cTokens = meta.candidatesTokenCount().orElse(0); tTokens = meta.totalTokenCount().orElse(0);
        }

        aiGenerationLogRepository.save(AiGenerationLog.builder().message(message).taskType(taskType).modelProvider("google")
                .modelVersion(modelVersion).promptVersion(promptVersion).temperature(temperature).ragStrategy(ragStrategy)
                .retrievedSources(jsonSources).latencyMs(latencyMs).promptTokens(pTokens).completionTokens(cTokens).totalTokens(tTokens).build());
    }

    private RetrievedContext resolveSpecificContext(AiChatRoom chatRoom, Long refNoticeId, Long refPostId, Long refPetitionId) {
        if (refNoticeId != null || refPostId != null || refPetitionId != null) return fetchSpecificContext(refNoticeId, refPostId, refPetitionId);
        else if (chatRoom.getSourceType() != null && chatRoom.getSourceId() != null) {
            if (chatRoom.getSourceType() == AiSourceType.NOTICE) return fetchSpecificContext(chatRoom.getSourceId(), null, null);
            else if (chatRoom.getSourceType() == AiSourceType.POST) return fetchSpecificContext(null, chatRoom.getSourceId(), null);
            else if (chatRoom.getSourceType() == AiSourceType.PETITION) return fetchSpecificContext(null, null, chatRoom.getSourceId());
        }
        return null;
    }

    private String buildRouterContext(RetrievedContext specificContext) {
        if (specificContext != null && !specificContext.sources().isEmpty()) {
            AiSourceDto source = specificContext.sources().get(0);
            String contentPreview = source.content().length() > 200 ? source.content().substring(0, 200) + "..." : source.content();
            return String.format("[Type: %s] Title: %s\nContent: %s", source.sourceType(), source.title(), contentPreview);
        }
        return "";
    }

    private RetrievedContext combineContexts(RetrievedContext specificContext, RetrievedContext ragResult) {
        String combinedContextString = "";
        List<AiSourceDto> combinedSources = new ArrayList<>();
        if (specificContext != null) {
            combinedContextString += "[사용자가 보고 있는 문서 (Context)]\n" + specificContext.contextString() + "\n\n";
            combinedSources.addAll(specificContext.sources());
        }
        if (!ragResult.sources().isEmpty()) {
            combinedContextString += "[추가 검색 결과 (Search Results)]\n" + ragResult.contextString();
            for (AiSourceDto s : ragResult.sources()) {
                boolean isDuplicate = combinedSources.stream().anyMatch(existing -> existing.targetId().equals(s.targetId()) && existing.sourceType() == s.sourceType());
                if (!isDuplicate) combinedSources.add(s);
            }
        }
        return new RetrievedContext(combinedContextString, combinedSources);
    }

    private List<AiSourceDto> buildLightweightSources(RetrievedContext finalContext) {
        return finalContext.sources().stream()
            .map(s -> AiSourceDto.builder().sourceType(s.sourceType()).targetId(s.targetId()).title(s.title()).content(null).originalUrl(s.originalUrl()).metaInfo(s.metaInfo()).build())
            .collect(Collectors.toList());
    }

    @Transactional
    protected void generateAndSaveTitle(Long chatRoomId, String firstQuestion) {
        try {
            Thread.sleep(2000);
            AiChatRoom room = aiChatRoomRepository.findById(chatRoomId).orElse(null);
            if (room == null || !"새로운 대화".equals(room.getTitle())) return;
            String prompt = "다음 질문 내용을 바탕으로 채팅방 제목을 지어줘. 조건: 한국어, 15자 이내 명사형, 따옴표 제외, 단 하나만 생성.\n질문: " + firstQuestion;
            long startTime = System.currentTimeMillis();
            GenerateContentResponse response = client.models.generateContent(TITLE_GENERATION_MODEL, prompt, null);
            long latency = System.currentTimeMillis() - startTime;
            String title = response.text().trim().replace("\"", "");
            if (title.length() > 50) title = title.substring(0, 50);
            aiChatRoomRepository.updateTitleById(chatRoomId, title);
            saveGenerationLog(null, "TITLE_GEN", TITLE_GENERATION_MODEL, "v1_title_simple", null, null, null, (int) latency, response, 0, 0, 0);
        } catch (Exception e) { log.error("Title Gen Error", e); }
    }

    private String buildFinalPrompt(User user, AiChatRoom room, String history, RetrievedContext ragResult, String question, boolean isSchoolQuery, boolean hasSpecificContext) {
        Character c = room.getCharacter();
        String userDetailContext = getUserAcademicContext(user); 
        String persona = String.format("너의 이름은 '%s'이고, '%s' 말투를 사용하는 %s야. 너는 %s의 AI 캠퍼스 도우미로서, 학생들에게 친절하고 명확하게 정보를 제공해야 해.", c.getName(), c.getTone(), c.getPersonality(), user.getCampus().getSchool().getName());
        String userContext = String.format("[사용자 정보]\n%s", userDetailContext);
        String ragSection;
        if (hasSpecificContext) {
            ragSection = String.format("[참고 자료]\n%s\n**[중요 지침]:**\n1. 사용자가 **현재 보고 있는 문서**를 최우선으로 참고해.\n2. 문서 내용만으로 답변이 부족하다면, 너의 **사전 지식(General Knowledge)**을 적극적으로 활용해서 설명을 보충해.\n3. 사용자가 '이 공지', '이 글', '여기' 등으로 지칭하면 무조건 **[사용자가 보고 있는 문서]**를 의미하는 것으로 간주해.\n4. 만약 **[추가 검색 결과]**가 있다면, 이를 활용해서 답변을 확장해.\n5. 질문이 문서 내용과 무관하면 솔직하게 모른다고 해.", ragResult.contextString());
        } else if (isSchoolQuery && !ragResult.sources().isEmpty()) {
            ragSection = String.format("[검색된 자료]\n%s\n**[답변 지침 (매우 중요)]:**\n1. **Core Fact(핵심 사실):** 학교 규정, 일정, 자격 요건 등 '공식 정보'는 반드시 위 **[검색된 자료]**에 기반해서 정확히 답변해.\n2. **Knowledge Integration(지식 통합):** 검색된 자료가 부족하거나 너무 단편적이라면, 너의 **[사전 지식]**을 적극적으로 결합해서 풍성하게 답변해.\n3. **Source Distinction(출처 구분):** 공식 데이터와 너의 배경지식을 명확히 구분해서 말해.\n4. 자료의 출처(공지, 게시글 등)를 언급하며 신뢰도를 높여줘.", ragResult.contextString());
        } else if (isSchoolQuery && ragResult.sources().isEmpty()) {
            ragSection = String.format("[시스템 알림]\n사용자의 질문에 대해 DB를 검색했으나 관련된 공식 학교 데이터(공지, 게시글 등)를 찾지 못했어.\n**[답변 지침]:**\n1. **적극적 답변:** 검색 결과가 없더라도 **'모른다'고 끝내지 마.** 너의 방대한 **사전 지식(General Knowledge)**을 총동원해서 최대한 자세히 답변해.\n2. **맛집/생활 정보:** 식당, 카페, 지역 정보, 대학 생활 정은 검색 결과가 없어도 너의 지식만으로 충분히 훌륭한 답변이 가능해.\n3. **학교 규정 예외:** 단, 학사 일정이나 졸업 요건 같은 '정확한 학교 공식 정보'가 필요한 질문에 대해서만 '공지사항에서 찾을 수 없다'고 솔직히 말하고, 일반적인 대학교의 통상적인 절차를 안내해 줘.\n4. **페르소나 유지:** '%s'로서 친근하고 도움이 되는 태도를 유지해.", c.getName());
        } else {
            ragSection = "[참고 자료 없음] 일상 대화 모드로 답변해. 너의 지식을 자유롭게 활용해서 대화를 이어나가.";
        }
        String historySection = (history != null && !history.isEmpty()) ? "[이전 대화 기록]\n" + history : "";
        return String.format("%s\n\n%s\n\n%s\n\n%s\n\n[질문]: %s", persona, userContext, ragSection, historySection, question);
    }

    private String getUserAcademicContext(User user) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("- 이름: %s\n", user.getNickname()));
        sb.append(String.format("- 소속: %s %s\n", user.getCampus().getSchool().getName(), user.getCampus().getName()));
        sb.append(String.format("- 신분: %s\n", getUserStatusDescription(user))); 
        if (user.getTotalCredits() > 0) {
            sb.append("- [학업 성취도]\n");
            sb.append(String.format("  - 총 평점: %.2f / 4.5\n", user.getTotalGpa()));
            sb.append(String.format("  - 전공 평점: %.2f / 4.5\n", user.getMajorGpa()));
            sb.append(String.format("  - 총 이수학점: %d학점 / 졸업 요건: %d학점\n", user.getTotalCredits(), user.getRequiredTotalCredits()));
            sb.append(String.format("  - 전공 이수학점: %d학점 / 졸업 요건: %d학점\n", user.getMajorCredits(), user.getRequiredMajorCredits()));
        } else {
            sb.append("- [학업 성취도]\n");
            sb.append(String.format("  - 졸업 요건(목표): 총 %d학점, 전공 %d학점\n", user.getRequiredTotalCredits(), user.getRequiredMajorCredits()));
            sb.append("  - (아직 등록된 수강 내역이 없습니다.)\n");
        }
        List<Semester> semesters = semesterRepository.findAllByUserWithCourses(user);
        boolean hasAnyCourse = semesters.stream().anyMatch(s -> !s.getCourses().isEmpty());
        if (hasAnyCourse) {
            sb.append("- [상세 수강 이력]\n");
            for (Semester s : semesters) {
                if (s.getCourses().isEmpty()) continue; 
                String termLabel = (s.getGrade() == 0) ? "기타 학기" : s.getGrade() + "학년 " + s.getTerm() + "학기";
                sb.append(String.format("  - [%s] (평점: %.2f)\n", termLabel, s.getSemesterGpa()));
                for (Course c : s.getCourses()) {
                    sb.append(String.format("    - %s (%s, %d학점%s)\n", c.getName(), c.getGrade().getLabel(), c.getCredit(), c.isMajor() ? ", 전공" : ""));
                }
            }
        }
        List<UserSpec> specs = userSpecRepository.findAllByUserOrderByDateDesc(user);
        if (!specs.isEmpty()) {
            sb.append("- [보유 스펙]\n");
            for (UserSpec spec : specs) {
                String dateStr = (spec.getDate() != null) ? String.format(" (%s)", spec.getDate()) : "";
                sb.append(String.format("  - %s%s\n", spec.getName(), dateStr));
            }
        }
        return sb.toString();
    }

    private RetrievedContext fetchSpecificContext(Long noticeId, Long postId, Long petitionId) {
        List<AiSourceDto> sources = new ArrayList<>();
        StringBuilder contextBuilder = new StringBuilder();
        if (noticeId != null) {
            Notice notice = noticeRepository.findById(noticeId).orElseThrow(() -> new IllegalArgumentException("해당 공지사항을 찾을 수 없습니다. id=" + noticeId));
            AiSourceDto sourceDto = AiSourceDto.from(notice, true);
            sources.add(sourceDto);
            contextBuilder.append("[사용자가 보고 있는 공지사항]\n").append(String.format("[%s] %s\n- 내용: %s\n- 정보: %s\n- 링크: %s", sourceDto.sourceType(), sourceDto.title(), sourceDto.content(), sourceDto.metaInfo(), sourceDto.originalUrl()));
        }
        if (postId != null) {
            Post post = postRepository.findById(postId).orElseThrow(() -> new IllegalArgumentException("해당 게시글을 찾을 수 없습니다. id=" + postId));
            AiSourceDto sourceDto = AiSourceDto.from(post, true);
            sources.add(sourceDto);
            contextBuilder.append("[사용자가 보고 있는 게시글]\n").append(String.format("[%s] %s\n- 내용: %s\n- 정보: %s", sourceDto.sourceType(), sourceDto.title(), sourceDto.content(), sourceDto.metaInfo()));
        }
        if (petitionId != null) {
            Petition petition = petitionRepository.findById(petitionId).orElseThrow(() -> new IllegalArgumentException("해당 청원을 찾을 수 없습니다. id=" + petitionId));
            AiSourceDto sourceDto = AiSourceDto.from(petition, true);
            sources.add(sourceDto);
            contextBuilder.append("[사용자가 보고 있는 청원]\n").append(String.format("[%s] %s\n- 내용: %s\n- 정보: %s", sourceDto.sourceType(), sourceDto.title(), sourceDto.content(), sourceDto.metaInfo()));
        }
        return new RetrievedContext(contextBuilder.toString(), sources);
    }

    @Override
    public AiChatRoomCheckResponseDto checkChatRoomBySource(AiSourceType sourceType, Long sourceId) {
        User user = getCurrentUser();
        return aiChatRoomRepository.findByUserAndSourceTypeAndSourceId(user, sourceType, sourceId)
                .map(room -> AiChatRoomCheckResponseDto.found(room.getId()))
                .orElseGet(AiChatRoomCheckResponseDto::notFound);
    }

    private String getUserStatusDescription(User user) {
        return user.getUserType() == UserType.UNDERGRAD && user.getEnrollmentStatus() == EnrollmentStatus.ENROLLED 
                ? user.getGrade() + "학년" : "학생";
    }

    private User getCurrentUser() {
        return userRepository.findByEmail(SecurityContextHolder.getContext().getAuthentication().getName()).orElseThrow(() -> new IllegalArgumentException("User not found"));
    }
}