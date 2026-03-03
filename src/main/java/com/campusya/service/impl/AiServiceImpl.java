package com.campusya.service.impl;

import com.campusya.domain.ai.AiChatMessage;
import com.campusya.domain.ai.AiChatRoom;
import com.campusya.domain.ai.AiGenerationLog;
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
import com.campusya.repository.ai.AiGenerationLogRepository;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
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
    private static final String CURRENT_PROMPT_VERSION = "v2.0_tree_context";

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
    private final AiGenerationLogRepository aiGenerationLogRepository;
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

    /**
     * 👇 [Gemini 스타일 개편]
     * 방의 모든 메시지가 아니라, 가장 최근 메시지부터 부모를 타고 올라간 '하나의 활성 대화 줄기'만 반환합니다.
     * 과거의 분기(Branch)는 사용자에게 보이지 않습니다.
     */
    @Override
    public Page<AiChatMessageResponseDto> getChatMessages(Long roomId, Pageable pageable) {
        User user = getCurrentUser();
        AiChatRoom chatRoom = aiChatRoomRepository.findById(roomId).orElseThrow(() -> new IllegalArgumentException("채팅방을 찾을 수 없습니다."));
        if (!chatRoom.getUser().getId().equals(user.getId())) throw new AccessDeniedException("본인의 채팅방만 조회할 수 있습니다.");
        
        // 1. 이 방의 가장 최신 메시지(Leaf Node) 찾기
        Optional<AiChatMessage> latestMessageOpt = aiChatMessageRepository.findFirstByChatRoomOrderByCreatedAtDesc(chatRoom);
        
        if (latestMessageOpt.isEmpty()) {
             return Page.empty(pageable);
        }

        // 👇 [수정됨] 투 스텝 조회를 통해 HQL 문법 에러 회피 및 성능 최적화
        // Step 1: 경로를 타고 올라가며 해당 가지(Branch)의 ID들만 추출
        List<Long> activePathIds = aiChatMessageRepository.findActivePathIdsByLatestMessageId(latestMessageOpt.get().getId());

        // Step 2: 찾은 ID로 Fetch Join 엔티티 조회 (시간 역순 정렬)
        List<AiChatMessage> activePath = aiChatMessageRepository.findMessagesWithLogsByIds(activePathIds);

        // 3. DTO 변환
        List<AiChatMessageResponseDto> dtoList = activePath.stream().map(msg -> {
            List<AiSourceDto> sourceList = new ArrayList<>();
            
            if (msg.getGenerationLogs() != null && !msg.getGenerationLogs().isEmpty()) {
                msg.getGenerationLogs().stream()
                    .filter(log -> "CHAT".equals(log.getTaskType()) && log.getRetrievedSources() != null)
                    .findFirst()
                    .ifPresent(chatLog -> {
                        try {
                            sourceList.addAll(objectMapper.readValue(
                                    chatLog.getRetrievedSources(),
                                    new com.fasterxml.jackson.core.type.TypeReference<List<AiSourceDto>>() {}
                            ));
                        } catch (Exception e) {
                            log.warn("출처 목록 JSON 파싱 실패 (messageId: {})", msg.getId(), e);
                        }
                    });
            }

            return AiChatMessageResponseDto.builder()
                    .chatRoomId(chatRoom.getId())
                    .messageId(msg.getId())
                    .parentMessageId(msg.getParentMessage() != null ? msg.getParentMessage().getId() : null)
                    .role(msg.getRole())
                    .content(msg.getContent())
                    .sources(sourceList)
                    .createdAt(msg.getCreatedAt())
                    .build();
        }).collect(Collectors.toList());

        // 메모리 상에서 페이징 처리
        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), dtoList.size());
        
        if (start > dtoList.size()) {
             return new org.springframework.data.domain.PageImpl<>(new ArrayList<>(), pageable, dtoList.size());
        }
        
        return new org.springframework.data.domain.PageImpl<>(dtoList.subList(start, end), pageable, dtoList.size());
    }

    @Override
    public AiChatRoomDetailResponseDto getChatRoomDetail(Long roomId) {
        User user = getCurrentUser();
        AiChatRoom chatRoom = aiChatRoomRepository.findById(roomId).orElseThrow(() -> new IllegalArgumentException("채팅방을 찾을 수 없습니다."));
        if (!chatRoom.getUser().getId().equals(user.getId())) throw new AccessDeniedException("본인의 채팅방만 조회할 수 있습니다.");
        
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
        AiChatRoom chatRoom = aiChatRoomRepository.findById(roomId).orElseThrow(() -> new IllegalArgumentException("채팅방을 찾을 수 없습니다."));
        if (!chatRoom.getUser().getId().equals(user.getId())) throw new AccessDeniedException("권한이 없습니다.");
        chatRoom.togglePin();
    }

    @Override
    @Transactional
    public void updateChatRoomTitle(Long roomId, String newTitle) {
        if (newTitle == null || newTitle.trim().isEmpty()) throw new IllegalArgumentException("제목은 비어있을 수 없습니다.");
        User user = getCurrentUser();
        AiChatRoom chatRoom = aiChatRoomRepository.findById(roomId).orElseThrow(() -> new IllegalArgumentException("채팅방을 찾을 수 없습니다."));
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
        User user = getCurrentUser();
        AiChatRoom chatRoom = getOrCreateChatRoom(user, dto);
        
        AiChatMessage parentMessage = determineParentMessage(chatRoom, dto.parentMessageId());
        AiChatMessage userMessage = saveMessageInNewTransaction(chatRoom, parentMessage, "USER", dto.question());
        String recentHistory = getHierarchicalContext(userMessage);

        RetrievedContext specificContext = resolveSpecificContext(chatRoom, dto);
        String currentDocumentTextForRouter = buildRouterContext(specificContext);
        boolean forceSearch = dto.forceSearch() != null && dto.forceSearch();
        
        AiRoutingResponse routing;
        long routerStartTime = System.currentTimeMillis();
        int routerPTokens = 0, routerCTokens = 0, routerTTokens = 0;
        
        if (forceSearch) {
            routing = new AiRoutingResponse(List.of(AiSearchType.NOTICE, AiSearchType.POST, AiSearchType.PETITION), List.of(dto.question().split(" ")), AiSearchStrategy.ACCURACY, true, "Force search");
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
            ragResult = smartRetrieve(dto.question(), noticeScopeIds, communityScopeIds, routing);
        }

        RetrievedContext finalContext = combineContexts(specificContext, ragResult);
        boolean hasSpecificContext = (specificContext != null);
        String finalPrompt = buildFinalPrompt(user, chatRoom, recentHistory, finalContext, dto.question(), routing.needsSearch(), hasSpecificContext);
        
        List<AiSourceDto> lightweightSources = buildLightweightSources(finalContext);

        String answer;
        GenerateContentResponse response;
        long chatStartTime = System.currentTimeMillis();
        
        try {
            GenerateContentConfig config = GenerateContentConfig.builder().maxOutputTokens(4096).temperature(0.7f).build();
            response = client.models.generateContent(mainModelName, finalPrompt, config);
            answer = response.text();
        } catch (Exception e) {
            log.error("AI Error", e);
            throw new RuntimeException("AI 답변 생성 실패", e);
        }
        long chatLatencyMs = System.currentTimeMillis() - chatStartTime;

        String jsonSources = null;
        try { 
            if (!lightweightSources.isEmpty()) jsonSources = objectMapper.writeValueAsString(lightweightSources); 
        } catch (Exception ignored) {}

        AiChatMessage aiMessage = saveMessageInNewTransaction(chatRoom, userMessage, "ASSISTANT", answer);
        chatRoom.updateLastMessage(answer.length() > 50 ? answer.substring(0, 50) + "..." : answer);

        // 👇 [수정됨] 온도(Temperature) 파라미터를 BigDecimal로 전달
        if (!forceSearch) {
            saveGenerationLog(aiMessage, "ROUTER", "gemini-2.0-flash-lite", "v1_router", 
                              BigDecimal.ZERO, null, null, (int) routerLatency, null, 
                              routerPTokens, routerCTokens, routerTTokens);
        }
        
        saveGenerationLog(aiMessage, "CHAT", mainModelName, CURRENT_PROMPT_VERSION, 
                          BigDecimal.valueOf(0.7), routing.strategy().name(), jsonSources, 
                          (int) chatLatencyMs, response, 0, 0, 0);

        if ("새로운 대화".equals(chatRoom.getTitle())) {
            Long roomId = chatRoom.getId();
            String firstQ = dto.question();
            CompletableFuture.runAsync(() -> generateAndSaveTitle(roomId, firstQ), aiTaskExecutor);
        }
        
        return AiAskResponseDto.from(aiMessage, lightweightSources);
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
            AiChatMessage parent = aiChatMessageRepository.findById(parentMessageId)
                    .orElseThrow(() -> new IllegalArgumentException("지정된 부모 메시지를 찾을 수 없습니다."));
            if (!parent.getChatRoom().getId().equals(room.getId())) {
                throw new IllegalArgumentException("부모 메시지가 현재 채팅방에 속해있지 않습니다.");
            }
            return parent;
        }
        return aiChatMessageRepository.findFirstByChatRoomOrderByCreatedAtDesc(room).orElse(null);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public AiChatMessage saveMessageInNewTransaction(AiChatRoom room, AiChatMessage parent, String role, String content) {
        return aiChatMessageRepository.save(
            AiChatMessage.builder()
                .chatRoom(room)
                .parentMessage(parent)
                .role(role)
                .content(content)
                .build()
        );
    }

    /**
     * 👇 [수정됨] 파라미터 타입을 BigDecimal로 변경
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveGenerationLog(AiChatMessage message, String taskType, String modelVersion, String promptVersion,
                                  BigDecimal temperature, String ragStrategy, String jsonSources, 
                                  Integer latencyMs, GenerateContentResponse response, 
                                  int manualPTokens, int manualCTokens, int manualTTokens) {
        
        int pTokens = manualPTokens;
        int cTokens = manualCTokens;
        int tTokens = manualTTokens;

        if (response != null && response.usageMetadata().isPresent()) {
            GenerateContentResponseUsageMetadata meta = response.usageMetadata().get();
            pTokens = meta.promptTokenCount().orElse(0);
            cTokens = meta.candidatesTokenCount().orElse(0);
            tTokens = meta.totalTokenCount().orElse(0);
        }

        AiGenerationLog logEntity = AiGenerationLog.builder()
                .message(message)
                .taskType(taskType)
                .modelProvider("google")
                .modelVersion(modelVersion)
                .promptVersion(promptVersion)
                .temperature(temperature) // BigDecimal 값 매핑
                .ragStrategy(ragStrategy)
                .retrievedSources(jsonSources)
                .latencyMs(latencyMs)
                .promptTokens(pTokens)
                .completionTokens(cTokens)
                .totalTokens(tTokens)
                .build();
                
        aiGenerationLogRepository.save(logEntity);
    }

    private RetrievedContext resolveSpecificContext(AiChatRoom chatRoom, AiAskRequestDto dto) {
        if (dto.refNoticeId() != null || dto.refPostId() != null || dto.refPetitionId() != null) {
            return fetchSpecificContext(dto.refNoticeId(), dto.refPostId(), dto.refPetitionId());
        } else if (chatRoom.getSourceType() != null && chatRoom.getSourceId() != null) {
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
            .map(s -> AiSourceDto.builder()
                .sourceType(s.sourceType())
                .targetId(s.targetId())
                .title(s.title())
                .content(null)
                .originalUrl(s.originalUrl())
                .metaInfo(s.metaInfo())
                .build())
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

            // 👇 [수정됨] BigDecimal null 허용
            saveGenerationLog(null, "TITLE_GEN", TITLE_GENERATION_MODEL, "v1_title_simple", null, null, null, (int) latency, response, 0, 0, 0);

        } catch (Exception e) {
            log.error("Title Gen Error", e);
        }
    }

    // ==============================================================================
    // 👇 이하 원본 로직 유지 영역 (기존 RAG 조회 로직 100% 동일)
    // ==============================================================================

    private RetrievedContext smartRetrieve(String question, List<Long> noticeIds, List<Long> communityIds, AiRoutingResponse routing) {
        List<Double> questionVector = generateEmbedding(question);
        String vectorStr = (questionVector != null) ? questionVector.toString() : null;

        String keywordQuery = routing.keywords().stream()
                .map(k -> k.trim().split("\\s+"))
                .flatMap(Arrays::stream)
                .filter(k -> !k.isBlank())
                .distinct()
                .collect(Collectors.joining(" | "));

        List<CompletableFuture<List<ScoredContent>>> futures = new ArrayList<>();

        if (routing.intents().contains(AiSearchType.NOTICE)) {
            futures.add(CompletableFuture.supplyAsync(() -> {
                List<ScoredContent> list = new ArrayList<>();
                noticeRepository.findByKeywordFTS(keywordQuery, noticeIds).forEach(n -> 
                    list.add(new ScoredContent(AiSourceDto.from(n), calculateNoticeScore(routing.strategy(), 1.0, n.getCreatedAt().toLocalDate()), "NOTICE"))); 
                
                if (vectorStr != null) {
                    List<VectorSearchResult> results = noticeRepository.findByVectorSimilarity(vectorStr, noticeIds);
                    List<Long> ids = results.stream().map(VectorSearchResult::getId).toList();
                    if(!ids.isEmpty()) {
                        Map<Long, Notice> entityMap = noticeRepository.findAllById(ids).stream().collect(Collectors.toMap(Notice::getId, n -> n));
                        for(VectorSearchResult res : results) {
                            Notice n = entityMap.get(res.getId());
                            if(n != null) {
                                double similarity = 1.0 - res.getDistance();
                                if(similarity < 0.35) continue; 
                                list.add(new ScoredContent(AiSourceDto.from(n), calculateNoticeScore(routing.strategy(), similarity, n.getCreatedAt().toLocalDate()), "NOTICE"));
                            }
                        }
                    }
                }
                return list;
            }, aiTaskExecutor));
        }

        if (routing.intents().contains(AiSearchType.POST)) {
            futures.add(CompletableFuture.supplyAsync(() -> {
                List<ScoredContent> list = new ArrayList<>();
                postRepository.findByKeywordFTS(keywordQuery, communityIds).forEach(p -> 
                    list.add(new ScoredContent(AiSourceDto.from(p), calculateScore(routing.strategy(), 0.8, p.getLikeCount(), p.getCreatedAt().toLocalDate()), "POST")));
                
                if (vectorStr != null) {
                    List<VectorSearchResult> results = postRepository.findByVectorSimilarity(vectorStr, communityIds);
                    List<Long> ids = results.stream().map(VectorSearchResult::getId).toList();
                    if(!ids.isEmpty()) {
                        Map<Long, Post> entityMap = postRepository.findAllById(ids).stream().collect(Collectors.toMap(Post::getId, p -> p));
                        for(VectorSearchResult res : results) {
                            Post p = entityMap.get(res.getId());
                            if(p != null) {
                                double similarity = 1.0 - res.getDistance();
                                if(similarity < 0.35) continue;
                                list.add(new ScoredContent(AiSourceDto.from(p), calculateScore(routing.strategy(), similarity, p.getLikeCount(), p.getCreatedAt().toLocalDate()), "POST"));
                            }
                        }
                    }
                }
                return list;
            }, aiTaskExecutor));
        }

        if (routing.intents().contains(AiSearchType.PETITION)) {
            futures.add(CompletableFuture.supplyAsync(() -> {
                List<ScoredContent> list = new ArrayList<>();
                petitionRepository.findByKeywordFTS(keywordQuery, communityIds).forEach(p ->
                      list.add(new ScoredContent(AiSourceDto.from(p), calculatePetitionScore(routing.strategy(), 1.0, p.getCreatedAt().toLocalDate()), "PETITION")));
                
                if (vectorStr != null) {
                    List<VectorSearchResult> results = petitionRepository.findByVectorSimilarity(vectorStr, communityIds);
                    List<Long> ids = results.stream().map(VectorSearchResult::getId).toList();
                    if(!ids.isEmpty()) {
                        Map<Long, Petition> entityMap = petitionRepository.findAllById(ids).stream().collect(Collectors.toMap(Petition::getId, p -> p));
                        for(VectorSearchResult res : results) {
                            Petition p = entityMap.get(res.getId());
                            if(p != null) {
                                double similarity = 1.0 - res.getDistance();
                                if(similarity < 0.35) continue;
                                list.add(new ScoredContent(AiSourceDto.from(p), calculatePetitionScore(routing.strategy(), similarity, p.getCreatedAt().toLocalDate()), "PETITION"));
                            }
                        }
                    }
                }
                return list;
            }, aiTaskExecutor));
        }

        List<ScoredContent> allCandidates = futures.stream()
                .map(CompletableFuture::join)
                .flatMap(List::stream)
                .collect(Collectors.toList());

        double MIN_SCORE_THRESHOLD = 0.5; 

        List<AiSourceDto> finalSources = allCandidates.stream()
                .distinct()
                .filter(c -> c.score() > MIN_SCORE_THRESHOLD)
                .sorted(Comparator.comparingDouble(ScoredContent::score).reversed())
                .limit(4)
                .map(ScoredContent::content)
                .filter(distinctByKey(s -> s.sourceType() + "-" + s.targetId()))
                .collect(Collectors.toList());

        String contextStr = finalSources.stream()
                .map(s -> String.format("[%s] %s\n- 내용: %s\n- 정보: %s\n- 링크: %s", 
                        s.sourceType(), s.title(), s.content(), s.metaInfo(), 
                        (s.originalUrl() != null ? s.originalUrl() : "(링크 없음)")))
                .collect(Collectors.joining("\n\n"));
            
        return new RetrievedContext(contextStr, finalSources);
    }
    
    public static <T> java.util.function.Predicate<T> distinctByKey(java.util.function.Function<? super T, ?> keyExtractor) {
        Set<Object> seen = java.util.concurrent.ConcurrentHashMap.newKeySet();
        return t -> seen.add(keyExtractor.apply(t));
    }

    private String buildFinalPrompt(User user, AiChatRoom room, String history, RetrievedContext ragResult, String question, boolean isSchoolQuery, boolean hasSpecificContext) {
        Character c = room.getCharacter();
        String userDetailContext = getUserAcademicContext(user); 

        String persona = String.format(
            "너의 이름은 '%s'이고, '%s' 말투를 사용하는 %s야. " +
            "너는 %s의 AI 캠퍼스 도우미로서, 학생들에게 친절하고 명확하게 정보를 제공해야 해.",
            c.getName(), c.getTone(), c.getPersonality(),
            user.getCampus().getSchool().getName()
        );

        String userContext = String.format("[사용자 정보]\n%s", userDetailContext);

        String ragSection;
        if (hasSpecificContext) {
            ragSection = String.format(
                    "[참고 자료]\n%s\n**[중요 지침]:**\n1. 사용자가 **현재 보고 있는 문서**를 최우선으로 참고해.\n2. 문서 내용만으로 답변이 부족하다면, 너의 **사전 지식(General Knowledge)**을 적극적으로 활용해서 설명을 보충해.\n3. 사용자가 '이 공지', '이 글', '여기' 등으로 지칭하면 무조건 **[사용자가 보고 있는 문서]**를 의미하는 것으로 간주해.\n4. 만약 **[추가 검색 결과]**가 있다면, 이를 활용해서 답변을 확장해.\n5. 질문이 문서 내용과 무관하면 솔직하게 모른다고 해.", ragResult.contextString());
        } else if (isSchoolQuery && !ragResult.sources().isEmpty()) {
            ragSection = String.format(
                    "[검색된 자료]\n%s\n**[답변 지침 (매우 중요)]:**\n1. **Core Fact(핵심 사실):** 학교 규정, 일정, 자격 요건 등 '공식 정보'는 반드시 위 **[검색된 자료]**에 기반해서 정확히 답변해.\n2. **Knowledge Integration(지식 통합):** 검색된 자료가 부족하거나 너무 단편적이라면, 너의 **[사전 지식]**을 적극적으로 결합해서 풍성하게 답변해.\n3. **Source Distinction(출처 구분):** 공식 데이터와 너의 배경지식을 명확히 구분해서 말해.\n4. 자료의 출처(공지, 게시글 등)를 언급하며 신뢰도를 높여줘.", ragResult.contextString());
        } else if (isSchoolQuery && ragResult.sources().isEmpty()) {
            ragSection = String.format("[시스템 알림]\n사용자의 질문에 대해 DB를 검색했으나 관련된 공식 학교 데이터(공지, 게시글 등)를 찾지 못했어.\n**[답변 지침]:**\n1. **적극적 답변:** 검색 결과가 없더라도 **'모른다'고 끝내지 마.** 너의 방대한 **사전 지식(General Knowledge)**을 총동원해서 최대한 자세히 답변해.\n2. **맛집/생활 정보:** 식당, 카페, 지역 정보, 대학 생활 팁 등은 검색 결과가 없어도 너의 지식만으로 충분히 훌륭한 답변이 가능해.\n3. **학교 규정 예외:** 단, 학사 일정이나 졸업 요건 같은 '정확한 학교 공식 정보'가 필요한 질문에 대해서만 '공지사항에서 찾을 수 없다'고 솔직히 말하고, 일반적인 대학교의 통상적인 절차를 안내해 줘.\n4. **페르소나 유지:** '%s'로서 친근하고 도움이 되는 태도를 유지해.", c.getName());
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
    public List<Double> generateEmbedding(String text) {
        if (text == null || text.trim().isEmpty()) return null;
        try {
            var response = client.models.embedContent(EMBEDDING_MODEL, text, null);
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
    public AiChatRoomCheckResponseDto checkChatRoomBySource(AiSourceType sourceType, Long sourceId) {
        User user = getCurrentUser();
        return aiChatRoomRepository.findByUserAndSourceTypeAndSourceId(user, sourceType, sourceId)
                .map(room -> AiChatRoomCheckResponseDto.found(room.getId()))
                .orElseGet(AiChatRoomCheckResponseDto::notFound);
    }

    private double calculateNoticeScore(AiSearchStrategy strategy, double similarity, LocalDate date) {
        double adjustedSimWeight = strategy.getSimWeight() + strategy.getPopWeight();
        double recencyScore = 1.0 / (1.0 + (ChronoUnit.DAYS.between(date, LocalDate.now()) / 30.0));
        return (similarity * adjustedSimWeight) + (recencyScore * strategy.getRecWeight()) + 0.25;
    }

    private double calculatePetitionScore(AiSearchStrategy strategy, double similarity, LocalDate date) {
        double adjustedSimWeight = strategy.getSimWeight() + strategy.getPopWeight();
        double recencyScore = 1.0 / (1.0 + (ChronoUnit.DAYS.between(date, LocalDate.now()) / 30.0));
        return (similarity * adjustedSimWeight) + (recencyScore * strategy.getRecWeight()) + 0.2;
    }

    private double calculateScore(AiSearchStrategy strategy, double similarity, double popularity, LocalDate date) {
        double recencyScore = 1.0 / (1.0 + (ChronoUnit.DAYS.between(date, LocalDate.now()) / 30.0));
        return (similarity * strategy.getSimWeight()) + (Math.log1p(popularity) * strategy.getPopWeight()) + (recencyScore * strategy.getRecWeight());
    }

    private String getUserStatusDescription(User user) {
        return user.getUserType() == UserType.UNDERGRAD && user.getEnrollmentStatus() == EnrollmentStatus.ENROLLED 
                ? user.getGrade() + "학년" : "학생";
    }

    private User getCurrentUser() {
        return userRepository.findByEmail(SecurityContextHolder.getContext().getAuthentication().getName()).orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    private AiChatRoom getOrCreateChatRoom(User user, AiAskRequestDto dto) {
        if (dto.roomId() != null) {
            AiChatRoom room = aiChatRoomRepository.findById(dto.roomId())
                    .orElseThrow(() -> new IllegalArgumentException("채팅방을 찾을 수 없습니다."));
            if (!room.getUser().getId().equals(user.getId())) throw new AccessDeniedException("권한 없음");
            return room;
        }

        AiSourceType sourceType = null;
        Long sourceId = null;
        String initialTitle = "새로운 대화";

        if (dto.refNoticeId() != null) {
            sourceType = AiSourceType.NOTICE;
            sourceId = dto.refNoticeId();
            initialTitle = noticeRepository.findById(sourceId).map(Notice::getTitle).orElse("공지사항 질문");
        } else if (dto.refPostId() != null) {
            sourceType = AiSourceType.POST;
            sourceId = dto.refPostId();
            initialTitle = postRepository.findById(sourceId).map(Post::getTitle).orElse("게시글 질문");
        } else if (dto.refPetitionId() != null) {
            sourceType = AiSourceType.PETITION;
            sourceId = dto.refPetitionId();
            initialTitle = petitionRepository.findById(sourceId).map(Petition::getTitle).orElse("청원 질문");
        }

        if (initialTitle != null && initialTitle.length() > 50) {
            initialTitle = initialTitle.substring(0, 50);
        }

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
}