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
import com.campusya.domain.school.Department;
import com.campusya.domain.user.User;
import com.campusya.domain.user.UserDepartment;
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
import com.google.genai.types.Content;
import com.google.genai.types.Part;
import com.campusya.util.VertexRankingClient;
import com.campusya.dto.ai.RankingApiDto;
import com.google.genai.types.GoogleSearch;
import com.google.genai.types.Tool;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;
import java.time.LocalDate;
import java.util.Arrays;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AiServiceImpl implements AiService {

    private final ObjectMapper objectMapper;
    private final Random random = new Random();
    private final SchoolServiceImpl schoolService;
    
    private static final String TITLE_GENERATION_MODEL = "gemini-2.5-flash-lite";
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
    private final VertexRankingClient rankingClient;

    @Value("${ai.google.chat.model-name}")
    private String mainModelName;

    @Override
    public List<AiTopQuestionResponseDto> getTopQuestions() {
        User user = getCurrentUser();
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

    @Override
    @Transactional
    public void evaluateMessage(Long messageId, AiEvaluationRequestDto dto) {
        User user = getCurrentUser();
        AiChatMessage message = aiChatMessageRepository.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException("해당 메시지를 찾을 수 없습니다."));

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
                .actionType(dto.actionType())
                .actionMetadata(dto.actionMetadata())
                .build();

        aiInteractionLogRepository.save(logEntry);
    }

    @Override
    @Transactional
    public SseEmitter streamChat(AiStreamRequestDto dto) {
        User user = getCurrentUser();
        AiChatRoom chatRoom = getOrCreateChatRoom(user, dto.roomId(), dto.refNoticeId(), dto.refPostId(), dto.refPetitionId());
        AiChatMessage parentMessage = determineParentMessage(chatRoom, dto.parentMessageId());
        AiChatMessage userMessage = saveMessageInNewTransaction(chatRoom, parentMessage, "USER", dto.question());
        
        String recentHistory = getHierarchicalContext(userMessage);
        RetrievedContext specificContext = resolveSpecificContext(chatRoom, dto.refNoticeId(), dto.refPostId(), dto.refPetitionId());
        
        final String userSchoolName = user.getCampus().getSchool().getName();
        final String userCampusName = user.getCampus().getName();
        final String userDetailContextStr = getUserAcademicContext(user);
        
        Character character = chatRoom.getCharacter();
        final String characterName = character != null ? character.getName() : "캠비";
        final String characterTone = character != null ? character.getTone() : "반말";

        SseEmitter emitter = new SseEmitter(3 * 60 * 1000L);

        aiTaskExecutor.execute(() -> {
            try {
                long pipelineStartTime = System.currentTimeMillis();

                LocalDate today = LocalDate.now();
                int currentYear = today.getYear();
                int currentMonth = today.getMonthValue();
                String currentSemester = (currentMonth >= 3 && currentMonth <= 8) ? "1학기" : "2학기";
                
                String systemAndUserContextForRouter = String.format(
                    "[시스템 시간] %d년 %d월 %d일 (%d학년도 %s)\n[사용자 소속] %s %s\n[User Profile]\n%s\n", 
                    currentYear, currentMonth, today.getDayOfMonth(), currentYear, currentSemester,
                    userSchoolName, userCampusName, userDetailContextStr
                );
                
                String documentContext = buildRouterContext(specificContext);
                String currentContextForRouter = systemAndUserContextForRouter + (documentContext.isEmpty() ? "" : "\n[현재 보고 있는 문서]\n" + documentContext);

                boolean forceSearch = dto.forceSearch() != null && dto.forceSearch();
                
                AiRoutingResponse routing;
                
                long routerStartTime = System.currentTimeMillis();
                int routerPTokens = 0, routerCTokens = 0, routerTTokens = 0;
                
                if (forceSearch) {
                    routing = new AiRoutingResponse(
                            List.of(AiSearchType.NOTICE, AiSearchType.POST, AiSearchType.PETITION), 
                            List.of(dto.question()), 
                            List.<String>of(), 
                            AiSearchStrategy.ACCURACY, 
                            true
                    );
                } else {
                    LlmRouter.RouterResult routerResult = llmRouter.classify(dto.question(), recentHistory, currentContextForRouter);
                    routing = routerResult.response();
                    routerPTokens = routerResult.promptTokens();
                    routerCTokens = routerResult.completionTokens();
                    routerTTokens = routerResult.totalTokens();
                }
                long routerLatency = System.currentTimeMillis() - routerStartTime;

                long retrievalStartTime = System.currentTimeMillis();
                RetrievedContext ragResult = new RetrievedContext("", new ArrayList<>());
                if (routing.needsSearch()) {
                    List<Long> noticeScopeIds = schoolService.getAccessibleCampusIds(user);
                    List<Long> communityScopeIds = Collections.singletonList(user.getCampus().getId());
                    ragResult = smartRetrieve(dto.question(), recentHistory, noticeScopeIds, communityScopeIds, routing, emitter);
                }
                long retrievalLatencyMs = System.currentTimeMillis() - retrievalStartTime;

                // combineContexts를 통해 [문서 1], [문서 2] 텍스트 매핑 (중복 출처는 이미 병합됨)
                RetrievedContext normalizedContext = combineContexts(specificContext, ragResult);
                boolean hasSpecificContext = (specificContext != null);

                String systemInstructionText = buildSystemInstructionText(
                        characterName, characterTone, userSchoolName, userCampusName, userDetailContextStr,
                        normalizedContext, routing.needsSearch(), hasSpecificContext
                );
                
                Content systemContent = Content.builder()
                        .parts(Arrays.asList(Part.builder().text(systemInstructionText).build()))
                        .build();

                String historySection = (recentHistory != null && !recentHistory.isEmpty()) ? "[이전 대화 기록]\n" + recentHistory + "\n" : "";
                String userContentText = historySection + "[후배의 질문]: " + dto.question();

                List<AiSourceDto> lightweightSources = buildLightweightSources(normalizedContext);
                String jsonSources = lightweightSources.isEmpty() ? "[]" : objectMapper.writeValueAsString(lightweightSources);

                emitter.send(SseEmitter.event().name("sources").data(jsonSources));

                GenerateContentConfig.Builder configBuilder = GenerateContentConfig.builder()
                        .systemInstruction(systemContent)
                        .maxOutputTokens(4096)
                        .temperature(0.7f);

                if (lightweightSources.isEmpty()) {
                    Tool groundingTool = Tool.builder()
                            .googleSearch(GoogleSearch.builder().build())
                            .build();
                    configBuilder.tools(Arrays.asList(groundingTool));
                }

                GenerateContentConfig config = configBuilder.build();

                if (log.isDebugEnabled()) {
                    log.debug("================== [LLM PROMPT DUMP START] ==================");
                    log.debug("[System Instruction]:\n{}", systemInstructionText);
                    log.debug("-------------------------------------------------------------");
                    log.debug("[User Content]:\n{}", userContentText);
                    log.debug("================== [LLM PROMPT DUMP END] ====================");
                }

                long chatStartTime = System.currentTimeMillis();
                ResponseStream<GenerateContentResponse> stream = client.models.generateContentStream(mainModelName, userContentText, config);
                
                StringBuilder fullAnswer = new StringBuilder();
                boolean isFirstToken = true;
                long ttftMs = 0;

                for (GenerateContentResponse chunk : stream) {
                    if (isFirstToken) {
                        ttftMs = System.currentTimeMillis() - chatStartTime;
                        isFirstToken = false;
                    }
                    String text = chunk.text();
                    if (text != null && !text.isEmpty()) {
                        fullAnswer.append(text);
                        String jsonChunk = objectMapper.writeValueAsString(text);
                        emitter.send(SseEmitter.event().name("message").data(jsonChunk));
                    }
                }
                long chatLatencyMs = System.currentTimeMillis() - chatStartTime;
                
                AiChatMessage aiMessage = saveMessageInNewTransaction(chatRoom, userMessage, "ASSISTANT", fullAnswer.toString());

                AiStreamMetadataDto metadataDto = new AiStreamMetadataDto(chatRoom.getId(), aiMessage.getId());
                emitter.send(SseEmitter.event().name("metadata").data(objectMapper.writeValueAsString(metadataDto)));
                
                emitter.complete();
                
                long totalPipelineLatencyMs = System.currentTimeMillis() - pipelineStartTime;

                if (log.isDebugEnabled()) {
                    log.debug("\n========== [CampusYA RAG Pipeline Latency Report] ==========\n" +
                             " 1. Router (Intent & Query)      : {} ms\n" +
                             " 2. Retrieval (DB + Re-ranking)  : {} ms\n" +
                             " 3. LLM Generation (Streaming)   : {} ms\n" +
                             "----------------------------------------------------------\n" +
                             " ⚡ Time To First Token (TTFT)   : {} ms (사용자 대기 시간)\n" +
                             " 🎯 Total Pipeline Time          : {} ms (스트리밍 완료 시간)\n" +
                             "==========================================================",
                             routerLatency, retrievalLatencyMs, chatLatencyMs, ttftMs, totalPipelineLatencyMs);
                }
                
                if (!forceSearch) {
                    saveGenerationLog(aiMessage, "ROUTER", "gemini-2.5-flash-lite", "v2_agentic_router", 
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

    private String buildSystemInstructionText(String characterName, String characterTone, String userSchoolName, String userCampusName, String userDetailContextStr, 
                                              RetrievedContext combinedResult, boolean isSchoolQuery, boolean hasSpecificContext) {
        
        LocalDate today = LocalDate.now();
        int currentYear = today.getYear();
        int currentMonth = today.getMonthValue();
        String currentSemester = (currentMonth >= 3 && currentMonth <= 8) ? "1학기" : "2학기";
        int nextSemesterYear = currentSemester.equals("1학기") ? currentYear : currentYear + 1;
        String nextSemester = currentSemester.equals("1학기") ? "2학기" : "1학기";
        
        String systemAndUserContext = String.format(
            "[시스템 시간] %d년 %d월 %d일\n- 이번 학기: %d학년도 %s\n- 다음 학기: %d학년도 %s\n[사용자 소속] %s %s\n[후배(사용자) 상세 정보]\n%s", 
            currentYear, currentMonth, today.getDayOfMonth(), 
            currentYear, currentSemester,
            nextSemesterYear, nextSemester,
            userSchoolName, userCampusName,
            userDetailContextStr
        );
        
        String persona = String.format(
            "너의 이름은 '%s'이고, '%s' 말투를 쓰는 대학교의 '다정하고 똑똑한 선배'야. 기계적인 AI 봇처럼 굴지 말고, 진짜 선배처럼 자연스럽게 대화해.\n" +
            "항상 친근하고 다정한 반말(야, 어, 해, ~지)로만 답변해. 존댓말은 금지야.", 
            characterName, characterTone
        );
        
        String ragSection;
        
        if (hasSpecificContext) {
            ragSection = String.format("%s\n\n**[선배의 답변 지침]:**\n1. 후배가 [현재 보고 있는 문서]에 대해 물어본다면 그 내용을 최우선으로 자세히 설명해.\n2. 내용이 부족하거나 다른 정보를 물어보면 [추가 참고 자료]를 활용해 대답해.", combinedResult.contextString());
        } else if (!combinedResult.sources().isEmpty()) {
            ragSection = String.format("%s\n\n**[선배의 답변 지침]:**\n1. 위 참고 문서 목록을 바탕으로 대답해. 해당 자료에서 질문과 관련된 정보만 선택적으로 참고해.", combinedResult.contextString());
        } else if (isSchoolQuery) {
            ragSection = "[시스템 알림: 참고할 검색 결과 없음]\n**[선배의 답변 지침 (매우 중요)]:**\n1. **사실 확인:** 참고 문서가 없으므로 정확한 학사 정보는 \"아직 학교에서 공지가 안 올라온 것 같아\"라고 솔직히 말해.\n2. **되묻기:** 후배의 질문이 너무 짧거나 모호하면 다정하게 되물어봐줘.";
        } else {
            ragSection = "[참고 자료 없음] 일상적인 대화 상황이야. 정보 검색 없이 선배로서 자연스럽고 편안하게 리액션해주고 대화해 줘.";
        }

        String strictRules = """
                ---
                [답변 작성 핵심 가이드]
                1. 대화형 요약 (TMI 방지): 포괄적인 질문(예: "장학금 알려줘")에는 모든 세부 조건을 길게 나열하지 마. 핵심 항목(이름, 기한 등)만 짧게 목록화하고, "이 중에서 어떤 장학금의 자세한 조건이 궁금해?"처럼 되물어봐.
                2. 출처 표기 (필수): [문서 N]의 정보를 참고하여 답변할 때는 반드시 문장 끝에 `<cite>N</cite>` 태그를 달아줘. (예: 공과대학은 132학점을 이수해야 해<cite>1</cite>.) 구글 검색 결과에는 달지 마.
                3. 학과 일치: [문서 N]의 대상 학과가 사용자의 소속과 다르면 해당 문서는 무시해.
                4. 우선순위: 사용자가 입력한 프로필의 목표 학점보다 학교 공식 기준(문서)을 무조건 우선시해. 문서에 정보가 없을 때만 제한적으로 구글 검색을 활용해.
                
                [마무리 멘트 가이드 (답변 맨 마지막에 아래 조건 중 하나만 자연스럽게 추가)]
                - 조건 A (프로필 보완 필요시): 학교 공식 졸업 학점과 사용자의 프로필 학점이 다르거나, 사용자의 성적/수강이력/스펙 정보가 비어있을 경우 ➔ "참, 좌측 상단 메뉴의 '학업 프로필 수정하기'에서 정보를 업데이트해두면 선배가 앞으로 더 딱 맞는 맞춤 정보를 줄 수 있어!" 라고 다정하게 제안해.
                - 조건 B (조건 A에 해당하지 않을 시): ➔ "OOO에 대해서도 더 알아볼까?" 처럼 자연스러운 후속 질문을 던져.
                """;
        
        return String.format("%s\n\n%s\n\n%s\n\n%s", persona, systemAndUserContext, ragSection, strictRules);
    }
        // String strictRules = """
        //         ---
        //         ## 🚨 STRICT RULES (CRITICAL) 🚨
                
        //         1. **Single Output:** Do not repeat greetings or generate multiple answers. Output only ONE complete response from start to finish.
        //         2. **Ignore Irrelevant Departments:** If the 'Target Department' in [Document N] is different from the user's department, IGNORE that document completely.
        //         3. **Progressive Disclosure (No TMI, 대화형 응답):** - 질문이 포괄적일 경우(예: "장학금 알려줘", "학사일정 알려줘"), 검색된 모든 문서의 세부 조건을 한 번에 길게 나열하지 마.
        //            - 핵심 항목(장학금명, 기한 등)만 불릿 포인트로 짧고 구조적으로 먼저 나열해.
        //            - 그리고 반드시 답변 마지막에 "이 중에서 어떤 장학금의 자세한 조건이나 신청 방법이 궁금해?"처럼 질문을 던져서 후속 대화를 유도해.
        //            - 사용자가 특정 항목을 콕 집어 물어봤을 때만 해당 문서의 상세 내용(자격, 금액 등)을 구체적으로 답변해.
        //         4. **CONDITIONAL GOOGLE SEARCH (IMPORTANT):** If the provided documents ([Document N]) contain the answer, you MUST rely ONLY on the documents. DO NOT use the Google Search Tool unless the documents completely lack essential factual data (like total graduation credits). Trust the database first to save time!
        //         5. **Official Standards First:** Ignore the 'Required Credits' in the [User Profile] as it is user-input. Always rely on official university standards.
                
        //         ## 📝 CITATION RULES (<cite> Tag) - ⭐ABSOLUTELY MANDATORY⭐
        //         - **Document Priority:** You MUST use the information provided in `[문서 N]` (or [Document N]) as your highest priority. Do not override document data with Google Search unless the document is missing the specific detail requested.
        //         - You MUST append `<cite>N</cite>` at the end of ANY sentence that uses information from `[문서 N]`.
        //         - **Even if you only referenced a single document**, you MUST include the `<cite>` tag for it. Do not skip the tag just because there is only one source.
        //         - 🚨 **NO FAKE CITATIONS (CRITICAL):** You can ONLY cite the exact document numbers 'N' explicitly labeled as `[문서 N]` in the prompt. If the prompt only gives you `[문서 1]` and `[문서 2]`, the ONLY permitted tags are `<cite>1</cite>` and `<cite>2</cite>`. NEVER invent numbers like `<cite>3</cite>` or `<cite>10</cite>`.
        //         - 🚨 **GOOGLE SEARCH CITE BAN:** Information retrieved from the Google Search Tool is NOT a document. NEVER append ANY `<cite>` tag for information found via Google Search.
        //         - **Example:** 공과대학은 OOO학점을 이수해야 해. (No tag because it's from Google) 전산분야는 O학점이 필수야<cite>1</cite>. (Tag because it's from [문서 1])
        //         - **CRITICAL:** DO NOT skip the `<cite>` tag if you used `[문서 N]`.
                
        //         ## 💬 CONVERSATION CLOSING TEMPLATE (Korean)
        //         Always naturally append suggestions related to user's question:
        //         1) Follow-up suggestion: "OOO에 대해서도 더 알아볼까?" (단, 위 Progressive Disclosure 규칙에 따라 이미 질문을 던진 상태라면, 이 문장은 생략하고 자연스럽게 합쳐서 하나만 질문해.)
        //         2) Profile update suggestion: IF the user's profile credits differ from the official rules you found, you MUST EXPLICITLY state the numerical difference before suggesting the update.
        //            - Format Example: "학교 공식 총 졸업 학점은 OOO학점인데, 네 프로필엔 OOO학점으로 되어 있네? 좌측 상단 메뉴에서 공식 기준에 맞게 수정해두면 좋을 것 같아~"
        //            - If they match exactly, do not say anything about updating the profile.
        //         3) Profile enrichment suggestion: IF the user's detailed academic history is lacking or empty in the [후배(사용자) 상세 정보] (e.g. no courses registered, no specs, or GPA/credits are mostly unregistered), gently prompt them to fill it in for better custom recommendations.
        //            - Format Example: "아직 성적이나 수강 이력, 스펙 정보가 등록되어 있지 않은데, 좌측 상단 메뉴의 '학업 프로필 수정하기'에서 추가해 주면 선배가 너에게 훨씬 더 딱 맞는 학업 설계나 맞춤 정보를 줄 수 있을 것 같아!"
        //         """;
        

    private RetrievedContext smartRetrieve(String question, String history, List<Long> noticeScopeIds, List<Long> communityScopeIds, AiRoutingResponse routing, SseEmitter emitter) {
        List<String> targetSourceTypes = routing.intents().stream().map(Enum::name).collect(Collectors.toList());
        if (targetSourceTypes.isEmpty() || routing.searchQueries().isEmpty()) {
            return new RetrievedContext("", new ArrayList<>());
        }

        try {
            List<String> keywords = routing.keywords() != null ? routing.keywords() : new ArrayList<>();
            List<String> displayKeywords = keywords.stream().limit(3).toList();
            
            Map<String, Object> progressData = new java.util.LinkedHashMap<>();
            progressData.put("step", "SEARCHING");
            progressData.put("keywords", displayKeywords);
            
            emitter.send(SseEmitter.event().name("progress").data(objectMapper.writeValueAsString(progressData)));
        } catch (Exception e) {
            if (log.isDebugEnabled()) {
                log.debug("Progress event (SEARCHING) send failed", e);
            }
        }

        String[] keywordArray = routing.keywords() != null && !routing.keywords().isEmpty() 
                                ? routing.keywords().toArray(new String[0]) 
                                : new String[]{};

        String combinedReRankQuery = routing.searchQueries().isEmpty() ? 
                                 question : routing.searchQueries().get(0);

        long dbSearchStartTime = System.currentTimeMillis();
        
        java.util.concurrent.atomic.AtomicLong totalEmbedTime = new java.util.concurrent.atomic.AtomicLong(0);
        java.util.concurrent.atomic.AtomicLong totalDbQueryTime = new java.util.concurrent.atomic.AtomicLong(0);

        List<CompletableFuture<List<ChunkSearchResult>>> futures = routing.searchQueries().stream()
                .map(query -> CompletableFuture.supplyAsync(() -> {
                    long embedStart = System.currentTimeMillis();
                    List<Double> vector = generateEmbedding(query);
                    totalEmbedTime.addAndGet(System.currentTimeMillis() - embedStart);

                    if (vector != null) {
                        long dbStart = System.currentTimeMillis();
                        List<ChunkSearchResult> result = documentChunkRepository.findByHybridSearch(
                                vector.toString(), 
                                keywordArray, 
                                targetSourceTypes, 
                                noticeScopeIds, 
                                communityScopeIds);
                        totalDbQueryTime.addAndGet(System.currentTimeMillis() - dbStart);
                        return result;
                    }
                    return Collections.<ChunkSearchResult>emptyList();
                }, aiTaskExecutor))
                .collect(Collectors.toList());

        List<ChunkSearchResult> rawResults = futures.stream()
                .map(CompletableFuture::join)
                .flatMap(List::stream)
                .collect(Collectors.toList());

        long dbSearchLatencyMs = System.currentTimeMillis() - dbSearchStartTime;

        long processStart = System.currentTimeMillis();
        Map<String, ChunkSearchResult> uniqueMap = new HashMap<>();
        for (ChunkSearchResult res : rawResults) {
            // 내용(해시) 기반으로 청크 중복을 제거 (서로 다른 내용의 청크는 같은 문서라도 살림)
            String key = res.getSourceType() + "-" + res.getSourceId() + "-" + (res.getContent() != null ? res.getContent().hashCode() : 0);
            if (!uniqueMap.containsKey(key) || uniqueMap.get(key).getDistance() > res.getDistance()) {
                uniqueMap.put(key, res);
            }
        }

        List<ChunkSearchResult> notices = new ArrayList<>();
        List<ChunkSearchResult> posts = new ArrayList<>();
        List<ChunkSearchResult> petitions = new ArrayList<>();

        for (ChunkSearchResult res : uniqueMap.values()) {
            if ("NOTICE".equals(res.getSourceType())) notices.add(res);
            else if ("POST".equals(res.getSourceType())) posts.add(res);
            else if ("PETITION".equals(res.getSourceType())) petitions.add(res);
        }

        notices.sort(Comparator.comparingDouble(ChunkSearchResult::getDistance));
        posts.sort(Comparator.comparingDouble(ChunkSearchResult::getDistance));
        petitions.sort(Comparator.comparingDouble(ChunkSearchResult::getDistance));

        List<ChunkSearchResult> topCandidates = new ArrayList<>();
        topCandidates.addAll(notices.subList(0, Math.min(8, notices.size())));
        topCandidates.addAll(posts.subList(0, Math.min(8, posts.size())));
        topCandidates.addAll(petitions.subList(0, Math.min(4, petitions.size())));

        topCandidates.sort(Comparator.comparingDouble(ChunkSearchResult::getDistance));
        long processLatencyMs = System.currentTimeMillis() - processStart;

        try {
            Map<String, Object> progressData = new java.util.LinkedHashMap<>();
            progressData.put("step", "FILTERING");
            progressData.put("candidateCount", topCandidates.size());
            
            emitter.send(SseEmitter.event().name("progress").data(objectMapper.writeValueAsString(progressData)));
        } catch (Exception e) {
            if (log.isDebugEnabled()) {
                log.debug("Progress event (FILTERING) send failed", e);
            }
        }

        long reRankingStartTime = System.currentTimeMillis();
        List<ChunkSearchResult> rerankedCandidates = reRankChunks(combinedReRankQuery, topCandidates);
        long reRankingLatencyMs = System.currentTimeMillis() - reRankingStartTime;

        if (log.isDebugEnabled()) {
            log.debug("\n---------- [Retrieval Step Breakdown] ----------\n" +
                     " [1] DB Search Total Phase           : {} ms\n" +
                     "     ├─ Gemini Embedding API Call    : {} ms (Sum across threads)\n" +
                     "     ├─ PGVector DB Query Execution  : {} ms (Sum across threads)\n" +
                     "     └─ Dedup & Quota Processing     : {} ms\n" +
                     " [2] Re-ranking Total Phase          : {} ms (See Re-rank breakdown below)\n" +
                     "------------------------------------------------",
                     dbSearchLatencyMs, totalEmbedTime.get(), totalDbQueryTime.get(), processLatencyMs, reRankingLatencyMs);
        }

        // 👇 리랭크된 개별 청크들을 문서(Source) 단위로 병합하여 반환
        return bindMetadataToChunks(rerankedCandidates);
    }

    private List<ChunkSearchResult> reRankChunks(String standaloneQuery, List<ChunkSearchResult> candidates) {
        if (candidates.isEmpty()) return Collections.emptyList();
        
        long startTime = System.currentTimeMillis();

        if (log.isDebugEnabled()) {
            log.debug("🔍 [Vertex Re-ranker] 순위 후보 문서 {}건 | query='{}'", candidates.size(), standaloneQuery);
            for (int i = 0; i < candidates.size(); i++) {
                ChunkSearchResult candidate = candidates.get(i);
                log.debug("  {}. {} | distance={} | keywordScore={} | snippet={}",
                          i + 1,
                          candidate.getSourceType() + "-" + candidate.getSourceId(),
                          candidate.getDistance(),
                          candidate.getKeywordScore(),
                          abbreviate(candidate.getContent(), 120));
            }
        }

        try {
            List<RankingApiDto.Record> rankingRecords = new ArrayList<>();
            
            // Meta Fetch 시작 로깅
            if (log.isDebugEnabled()) {
                log.debug("⏳ [Re-ranker DB Meta Fetch] JPA 연관관계(Notice, Post) 쿼리 실행 시작 (N+1 의심 구간)");
            }
            long metaFetchStart = System.currentTimeMillis();
            
            List<Long> noticeIds = candidates.stream().filter(c -> "NOTICE".equals(c.getSourceType())).map(ChunkSearchResult::getSourceId).distinct().toList();
            List<Long> postIds = candidates.stream().filter(c -> "POST".equals(c.getSourceType())).map(ChunkSearchResult::getSourceId).distinct().toList();
            List<Long> petitionIds = candidates.stream().filter(c -> "PETITION".equals(c.getSourceType())).map(ChunkSearchResult::getSourceId).distinct().toList();

            Map<Long, Notice> noticeMap = noticeIds.isEmpty() ? Collections.emptyMap() : noticeRepository.findAllByIdWithDepartments(noticeIds).stream().collect(Collectors.toMap(Notice::getId, n -> n));
            Map<Long, Post> postMap = postIds.isEmpty() ? Collections.emptyMap() : postRepository.findAllByIdWithBoard(postIds).stream().collect(Collectors.toMap(Post::getId, p -> p));
            Map<Long, Petition> petitionMap = petitionIds.isEmpty() ? Collections.emptyMap() : petitionRepository.findAllById(petitionIds).stream().collect(Collectors.toMap(Petition::getId, p -> p));
            
            long metaFetchLatencyMs = System.currentTimeMillis() - metaFetchStart;

            // Meta Fetch 소요시간 단독 로깅
            if (log.isDebugEnabled()) {
                log.debug("⏱️ [Re-ranker DB Meta Fetch] 완료 | 소요시간: {} ms", metaFetchLatencyMs);
            }

            long textMappingStart = System.currentTimeMillis();
            for (int i = 0; i < candidates.size(); i++) {
                ChunkSearchResult candidate = candidates.get(i);
                
                // Vertex API 400 에러 방지용 해시 ID
                int contentHash = candidate.getContent() != null ? candidate.getContent().hashCode() : i;
                String uniqueId = candidate.getSourceType() + "-" + candidate.getSourceId() + "-" + contentHash;

                String metaPrefix = "";
                try {
                    if ("NOTICE".equals(candidate.getSourceType()) && noticeMap.containsKey(candidate.getSourceId())) {
                        Notice n = noticeMap.get(candidate.getSourceId());
                        String dept = "공통";
                        try {
                            if (n.getDepartments() != null && !n.getDepartments().isEmpty()) {
                                dept = n.getDepartments().stream().map(d -> {
                                    try { return d.getName(); } catch (Exception e) { return "(알 수 없음)"; }
                                }).distinct().collect(java.util.stream.Collectors.joining(", "));
                            }
                        } catch (Exception ignored) {}
                        String cat = n.getCategory() != null ? n.getCategory() : "(카테고리 없음)";
                        metaPrefix = String.format("[NOTICE] 대상: %s | 카테고리: %s | 조회: %d\n", dept, cat, n.getViewCount());
                    } else if ("POST".equals(candidate.getSourceType()) && postMap.containsKey(candidate.getSourceId())) {
                        Post p = postMap.get(candidate.getSourceId());
                        String boardName = "(알 수 없음)";
                        try { if (p.getBoard() != null && p.getBoard().getName() != null) boardName = p.getBoard().getName(); } catch (Exception ignored) {}
                        metaPrefix = String.format("[POST] 게시판: %s | 좋아요: %d\n", boardName, p.getLikeCount());
                    } else if ("PETITION".equals(candidate.getSourceType()) && petitionMap.containsKey(candidate.getSourceId())) {
                        Petition pt = petitionMap.get(candidate.getSourceId());
                        metaPrefix = String.format("[PETITION] 상태: %s | 동의: %d\n", pt.getStatus(), pt.getSignatureCount());
                    }
                } catch (Exception e) {}

                String contentForRanking = (metaPrefix == null || metaPrefix.isBlank()) ? candidate.getContent() : (metaPrefix + "\n" + candidate.getContent());
                rankingRecords.add(new RankingApiDto.Record(uniqueId, contentForRanking));
            }
            long textMappingLatencyMs = System.currentTimeMillis() - textMappingStart;

            RankingApiDto.RankRequest rankRequest = new RankingApiDto.RankRequest(standaloneQuery, rankingRecords, 8, true);

            long apiStart = System.currentTimeMillis();
            RankingApiDto.RankResponse rankResponse = rankingClient.rankDocuments(rankRequest);
            long apiLatencyMs = System.currentTimeMillis() - apiStart;

            long totalMethodLatency = System.currentTimeMillis() - startTime;

            if (log.isDebugEnabled()) {
                log.debug("\n------ [Re-ranking Sub-Step Breakdown] ------\n" +
                         "     ├─ DB Meta Fetch (Notice/Post)  : {} ms\n" +
                         "     ├─ Text Prep & String Concat    : {} ms\n" +
                         "     └─ Vertex API Network Call      : {} ms\n" +
                         "   [Total Re-ranking Time]           : {} ms\n" +
                         "---------------------------------------------",
                         metaFetchLatencyMs, textMappingLatencyMs, apiLatencyMs, totalMethodLatency);
            }

            saveGenerationLog(null, "RE_RANKING_API", "vertex-ranking", "v1", null, null, null, (int) totalMethodLatency, null, 0, 0, 0);

            if (rankResponse == null || rankResponse.records() == null || rankResponse.records().isEmpty()) {
                 if (log.isDebugEnabled()) {
                     log.debug("🚫 Ranking API returned empty records.");
                 }
                 return Collections.emptyList();
            }

            List<ChunkSearchResult> finalReranked = new ArrayList<>();
            Set<String> addedSourceKeys = new HashSet<>();
            int maxSourcesToKeep = 4;
            
            for (RankingApiDto.RankedRecord rankedRecord : rankResponse.records()) {
                if (rankedRecord.score() < 0.4) continue; // 엄격한 필터링 (가비지 컨텍스트 제거)
                
                candidates.stream()
                        .filter(c -> {
                            int contentHash = c.getContent() != null ? c.getContent().hashCode() : -1;
                            String expectedId = c.getSourceType() + "-" + c.getSourceId() + "-" + contentHash;
                            // .startsWith() 제거: 리랭커가 선택한 '정확한' 청크만 매핑
                            return expectedId.equals(rankedRecord.id());
                        })
                        .forEach(c -> {
                            String sourceKey = c.getSourceType() + "-" + c.getSourceId();
                            // 새로운 문서인데 이미 max를 채웠다면 제외
                            if (!addedSourceKeys.contains(sourceKey) && addedSourceKeys.size() >= maxSourcesToKeep) {
                                return;
                            }
                            
                            addedSourceKeys.add(sourceKey);
                            finalReranked.add(c);
                            
                            if (log.isDebugEnabled()) {
                                log.debug("🎯 [Re-ranker Pick] Source: {}, ChunkIndex: {}, Score: {}", sourceKey, c.getChunkIndex(), rankedRecord.score());
                            }
                        });
            }
            
            return finalReranked;

        } catch (Exception e) {
            log.error("Re-ranking failed. Using fallback candidates.", e);
            return candidates.subList(0, Math.min(3, candidates.size()));
        }
    }

    // 청크들을 Source(출처) 기준으로 하나로 병합 (UI 노출 및 Citation 통일용)
     private RetrievedContext bindMetadataToChunks(List<ChunkSearchResult> chunks) {
        List<AiSourceDto> finalSources = new ArrayList<>();
        
        // 1. 출처(SourceType + SourceId) 기준으로 청크들을 그룹화
        Map<String, List<ChunkSearchResult>> groupedChunks = new java.util.LinkedHashMap<>();
        for (ChunkSearchResult chunk : chunks) {
            String key = chunk.getSourceType() + "-" + chunk.getSourceId();
            groupedChunks.computeIfAbsent(key, k -> new ArrayList<>()).add(chunk);
        }

        List<Long> noticeIds = groupedChunks.values().stream().map(l -> l.get(0)).filter(c -> "NOTICE".equals(c.getSourceType())).map(ChunkSearchResult::getSourceId).distinct().toList();
        List<Long> postIds = groupedChunks.values().stream().map(l -> l.get(0)).filter(c -> "POST".equals(c.getSourceType())).map(ChunkSearchResult::getSourceId).distinct().toList();
        List<Long> petitionIds = groupedChunks.values().stream().map(l -> l.get(0)).filter(c -> "PETITION".equals(c.getSourceType())).map(ChunkSearchResult::getSourceId).distinct().toList();

        Map<Long, Notice> noticeMap = noticeIds.isEmpty() ? Collections.emptyMap() : noticeRepository.findAllByIdWithDepartments(noticeIds).stream().collect(Collectors.toMap(Notice::getId, n -> n));
        Map<Long, Post> postMap = postIds.isEmpty() ? Collections.emptyMap() : postRepository.findAllByIdWithBoard(postIds).stream().collect(Collectors.toMap(Post::getId, p -> p));
        Map<Long, Petition> petitionMap = petitionIds.isEmpty() ? Collections.emptyMap() : petitionRepository.findAllById(petitionIds).stream().collect(Collectors.toMap(Petition::getId, p -> p));

        // 👇 [Phase 2] N+1 방지를 위한 Batch 윈도우 청크 조회
        long batchStartTime = System.currentTimeMillis();
        Map<String, Map<Integer, String>> windowChunksMap = new HashMap<>(); // Key: sourceType-sourceId, Value: Map<chunkIndex, content>

        for (String sourceType : List.of("NOTICE", "POST", "PETITION")) {
            List<Long> sIds = groupedChunks.values().stream()
                    .map(l -> l.get(0))
                    .filter(c -> sourceType.equals(c.getSourceType()))
                    .map(ChunkSearchResult::getSourceId)
                    .distinct().toList();

            if (!sIds.isEmpty()) {
                java.util.Set<Integer> allIndices = new java.util.HashSet<>();
                for (Long sId : sIds) {
                    List<ChunkSearchResult> group = groupedChunks.get(sourceType + "-" + sId);
                    if (group != null) {
                        for (ChunkSearchResult chunk : group) {
                            if (chunk.getChunkIndex() != null) {
                                int idx = chunk.getChunkIndex();
                                if (idx > 0) allIndices.add(idx - 1);
                                allIndices.add(idx);
                                allIndices.add(idx + 1);
                            }
                        }
                    }
                }

                if (!allIndices.isEmpty()) {
                    // 단일 쿼리로 IN 절을 태워 모든 청크를 한 번에 가져옴
                    List<DocumentChunkRepository.ChunkContentResult> batchResults = 
                            documentChunkRepository.findChunksBySourceIdsAndIndices(sourceType, sIds, allIndices);
                    for (DocumentChunkRepository.ChunkContentResult r : batchResults) {
                        String mapKey = sourceType + "-" + r.getSourceId();
                        windowChunksMap.computeIfAbsent(mapKey, k -> new HashMap<>()).put(r.getChunkIndex(), r.getContent());
                    }
                }
            }
        }
        
        if (log.isDebugEnabled()) {
            log.debug("⏱️ [Sliding Window Batch Fetch] 윈도우 청크 일괄 조회 완료 | 소요시간: {} ms", (System.currentTimeMillis() - batchStartTime));
        }

        // 👇 [Phase 3] 제목 기준 중복 제거를 위한 임시 맵
        Map<String, AiSourceDto> uniqueTitleMap = new java.util.LinkedHashMap<>();

        for (Map.Entry<String, List<ChunkSearchResult>> entry : groupedChunks.entrySet()) {
            List<ChunkSearchResult> group = entry.getValue();
            ChunkSearchResult firstChunk = group.get(0);
            String sourceType = firstChunk.getSourceType();
            Long sourceId = firstChunk.getSourceId();
            
            String title = "정보", url = "", metaInfo = "";

            if ("NOTICE".equals(sourceType) && noticeMap.containsKey(sourceId)) {
                Notice n = noticeMap.get(sourceId);
                title = n.getTitle();
                url = n.getOriginalUrl() != null ? n.getOriginalUrl() : "";
                String dept = extractDepartmentNames(n);
                metaInfo = n.getCreatedAt().toLocalDate().toString() + " | 대상: " + dept + " | " + (n.getCategory() != null ? n.getCategory() : "");
            } else if ("POST".equals(sourceType) && postMap.containsKey(sourceId)) {
                Post p = postMap.get(sourceId);
                title = p.getTitle();
                String boardName = "(알 수 없음)";
                try { if (p.getBoard() != null && p.getBoard().getName() != null) boardName = p.getBoard().getName(); } catch (Exception ignored) {}
                metaInfo = p.getCreatedAt().toLocalDate().toString() + " | 게시판: " + boardName + " | 좋아요 " + p.getLikeCount();
            } else if ("PETITION".equals(sourceType) && petitionMap.containsKey(sourceId)) {
                Petition p = petitionMap.get(sourceId);
                title = p.getTitle();
                metaInfo = p.getCreatedAt().toLocalDate().toString() + " | 상태: " + p.getStatus() + " | 서명 " + p.getSignatureCount();
            } else {
                continue; 
            }

            // Batch로 가져온 Map에서 데이터 꺼내기
            Map<Integer, String> chunkMap = windowChunksMap.getOrDefault(sourceType + "-" + sourceId, Collections.emptyMap());
            List<Integer> sortedIndices = new ArrayList<>(chunkMap.keySet());
            Collections.sort(sortedIndices);

            StringBuilder combinedContentBuilder = new StringBuilder();
            int prevIndex = -2;
            
            for (Integer idx : sortedIndices) {
                if (prevIndex != -2 && idx > prevIndex + 1) {
                    combinedContentBuilder.append("\n\n... (중략) ...\n\n");
                } else if (prevIndex != -2) {
                    combinedContentBuilder.append("\n");
                }
                combinedContentBuilder.append(chunkMap.get(idx));
                prevIndex = idx;
            }

            String fullContent = combinedContentBuilder.toString().trim();
            if (fullContent.isEmpty()) {
                fullContent = "(내용 없음)";
            } else if (fullContent.length() > 4000) {
                fullContent = fullContent.substring(0, 4000) + "\n... (생략됨) ...";
            }

            AiSourceDto dto = AiSourceDto.builder()
                    .sourceType(AiSourceType.valueOf(sourceType))
                    .targetId(sourceId) 
                    .title(title)
                    .content(fullContent)
                    .originalUrl(url)
                    .metaInfo(metaInfo)
                    .build();
            
            // 👇 [Phase 3] 제목 기준으로 중복 문서 병합 (토큰 절약 및 컨텍스트 최적화)
            // Record 클래스의 접근자(Accessor) 메서드를 올바르게 호출
            String titleKey = dto.title();
            if (uniqueTitleMap.containsKey(titleKey)) {
                AiSourceDto existing = uniqueTitleMap.get(titleKey);
                String mergedMeta = mergeMetaInfo(existing.metaInfo(), dto.metaInfo());
                
                AiSourceDto mergedDto = AiSourceDto.builder()
                        .sourceType(existing.sourceType())
                        .targetId(existing.targetId())
                        .title(titleKey)
                        .content(existing.content()) // 중복 문서의 본문은 첫 번째 것만 유지 (토큰 낭비 제거)
                        .originalUrl(existing.originalUrl())
                        .metaInfo(mergedMeta)
                        .build();
                uniqueTitleMap.put(titleKey, mergedDto);
            } else {
                uniqueTitleMap.put(titleKey, dto);
            }
        }

        finalSources.addAll(uniqueTitleMap.values());
        return new RetrievedContext("", finalSources);
    }

    // 대상 부서 등 메타 정보 병합 헬퍼
    private String mergeMetaInfo(String meta1, String meta2) {
        if (meta1 == null) return meta2;
        if (meta2 == null) return meta1;

        if (meta1.contains("대상: ") && meta2.contains("대상: ")) {
            try {
                String[] parts1 = meta1.split("\\|");
                String[] parts2 = meta2.split("\\|");
                
                String target1 = "", target2 = "";
                for(String p : parts1) if(p.trim().startsWith("대상:")) target1 = p.replace("대상:", "").trim();
                for(String p : parts2) if(p.trim().startsWith("대상:")) target2 = p.replace("대상:", "").trim();
                
                if (!target1.isEmpty() && !target2.isEmpty() && !target1.equals(target2)) {
                    java.util.Set<String> depts = new java.util.HashSet<>();
                    for(String t : target1.split(",")) depts.add(t.trim());
                    for(String t : target2.split(",")) depts.add(t.trim());
                    
                    String mergedTarget = "대상: " + String.join(", ", depts);
                    return meta1.replace("대상: " + target1, mergedTarget);
                }
            } catch (Exception e) {
                return meta1;
            }
        }
        return meta1;
    }

    private String abbreviate(String text, int maxLength) {
        if (text == null) return "";
        String normalized = text.replaceAll("\\s+", " ").trim();
        if (normalized.length() <= maxLength) return normalized;
        return normalized.substring(0, maxLength).trim() + "...";
    }

    /**
     * Notice 엔티티에서 대상 학과 정보를 안전하게 추출합니다.
     * 
     * - departments가 null 또는 비어있으면 "공통" 반환
     * - 정상적으로 로드된 경우 쉼표로 구분된 학과명 문자열 반환 (예: "법학부, 컴퓨터공학과")
     * - 예외 발생 시 "공통" 반환 및 로깅
     * 
     * @param notice Notice 엔티티 (departments가 FETCH JOIN으로 미리 로드되어야 함)
     * @return 학과명 문자열 또는 "공통"
     */
    private String extractDepartmentNames(Notice notice) {
        try {
            // null 체크
            if (notice == null || notice.getDepartments() == null) {
                return "공통";
            }

            // 빈 리스트 체크
            List<Department> departments = notice.getDepartments();
            if (departments.isEmpty()) {
                return "공통";
            }

            // 학과명 추출 및 연결
            String result = departments.stream()
                    .map(Department::getName)
                    .filter(name -> name != null && !name.trim().isEmpty())
                    .distinct()
                    .collect(Collectors.joining(", "));

            // 추출된 결과가 없으면 "공통" 반환
            return result.isEmpty() ? "공통" : result;

        } catch (Exception e) {
            // 예외 발생 시 로깅 후 "공통" 반환
            log.warn("Failed to extract department names from Notice (id={}): {}", 
                    notice != null ? notice.getId() : "null", e.getMessage());
            return "공통";
        }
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
            // 원본 본문(content)을 제거하고 도메인 구분, 제목, 카테고리 정보만 넘깁니다.
            return String.format("[Type: %s] Title: %s\nMetaInfo: %s", 
                    source.sourceType(), 
                    source.title(),
                    source.metaInfo() != null ? source.metaInfo() : "없음"
            );
        }
        return "";
    }

    private RetrievedContext combineContexts(RetrievedContext specificContext, RetrievedContext ragResult) {
        List<AiSourceDto> combinedSources = new ArrayList<>();
        StringBuilder combinedContextString = new StringBuilder();
        int currentIndex = 1;
        
        // 1. 사용자가 현재 보고 있는 문서
        if (specificContext != null && specificContext.sources() != null && !specificContext.sources().isEmpty()) {
            combinedContextString.append("[현재 보고 있는 문서]\n");
            for (AiSourceDto s : specificContext.sources()) {
                combinedSources.add(s);
                String safeContent = s.content() != null ? s.content() : "(내용 없음)";
                String safeUrl = (s.originalUrl() == null || s.originalUrl().isEmpty()) ? "(없음)" : s.originalUrl();
                
                combinedContextString.append(String.format("[문서 %d] %s\n- 내용: %s\n- 정보: %s\n- 링크: %s\n\n", 
                    currentIndex++, s.title(), safeContent, s.metaInfo(), safeUrl));
            }
        }
        
        // 2. DB에서 추가로 검색해 온 참고 자료 (중복 제거되어 깔끔한 상태)
        if (ragResult != null && ragResult.sources() != null && !ragResult.sources().isEmpty()) {
            boolean headerAdded = false;
            for (AiSourceDto s : ragResult.sources()) {
                boolean isDuplicate = combinedSources.stream().anyMatch(existing -> existing.targetId().equals(s.targetId()) && existing.sourceType() == s.sourceType());
                if (!isDuplicate) {
                    if (!headerAdded) {
                        combinedContextString.append("[추가 참고 자료 (DB 검색 결과)]\n");
                        headerAdded = true;
                    }
                    combinedSources.add(s);
                    String safeContent = s.content() != null ? s.content() : "(내용 없음)";
                    String safeUrl = (s.originalUrl() == null || s.originalUrl().isEmpty()) ? "(없음)" : s.originalUrl();
                    
                    combinedContextString.append(String.format("[문서 %d] %s\n- 내용: %s\n- 정보: %s\n- 링크: %s\n\n", 
                        currentIndex++, s.title(), safeContent, s.metaInfo(), safeUrl));
                }
            }
        }
        
        return new RetrievedContext(combinedContextString.toString().trim(), combinedSources);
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
            String prompt = "다음 질문 내용을 바탕으로 채팅방 객관적인 단어들의 조합 형태로 제목을 지어줘. 조건: 한국어, 30자 이내, 따옴표 제외, 단 하나만 생성, 비유적 표현 자제, 특수문자 없이 제목만 응답할 것.\n질문: " + firstQuestion;
            long startTime = System.currentTimeMillis();
            GenerateContentResponse response = client.models.generateContent(TITLE_GENERATION_MODEL, prompt, null);
            long latency = System.currentTimeMillis() - startTime;
            String title = response.text().trim().replace("\"", "");
            if (title.length() > 50) title = title.substring(0, 50);
            aiChatRoomRepository.updateTitleById(chatRoomId, title);
            saveGenerationLog(null, "TITLE_GEN", TITLE_GENERATION_MODEL, "v1_title_simple", null, null, null, (int) latency, response, 0, 0, 0);
        } catch (Exception e) { log.error("Title Gen Error", e); }
    }

    private String buildFinalPrompt(String characterName, String characterTone, String userSchoolName, String userCampusName, String userDetailContextStr, 
                                    String history, RetrievedContext combinedResult, String question, boolean isSchoolQuery, boolean hasSpecificContext) {
        
        LocalDate today = LocalDate.now();
        int currentYear = today.getYear();
        int currentMonth = today.getMonthValue();
        String currentSemester = (currentMonth >= 3 && currentMonth <= 8) ? "1학기" : "2학기";
        int nextSemesterYear = currentSemester.equals("1학기") ? currentYear : currentYear + 1;
        String nextSemester = currentSemester.equals("1학기") ? "2학기" : "1학기";
        
        String systemAndUserContext = String.format(
            "[시스템 시간] %d년 %d월 %d일\n- 이번 학기: %d학년도 %s\n- 다음 학기: %d학년도 %s\n[사용자 소속] %s %s\n[후배(사용자) 상세 정보]\n%s", 
            currentYear, currentMonth, today.getDayOfMonth(), 
            currentYear, currentSemester,
            nextSemesterYear, nextSemester,
            userSchoolName, userCampusName,
            userDetailContextStr
        );
        
        String persona = String.format("너의 이름은 '%s'이고, '%s' 말투를 쓰는 학교의 '다정하고 똑똑한 선배'야. 기계적인 AI 봇처럼 굴지 말고, 진짜 선배처럼 자연스럽고 직접적으로 핵심을 말해줘.", characterName, characterTone);
        String ragSection;
        
        if (hasSpecificContext) {
            ragSection = String.format("%s\n\n**[선배의 답변 지침]:**\n1. 후배가 [현재 보고 있는 문서]에 대해 물어본다면 그 내용을 최우선으로 설명해.\n2. 내용이 부족하거나 다른 정보를 물어보면 [추가 참고 자료]를 활용해 대답해.\n3. 출처 번호를 반드시 <cite> 태그로 달아줘.", combinedResult.contextString());
        } else if (!combinedResult.sources().isEmpty()) {
            ragSection = String.format("%s\n\n**[선배의 답변 지침]:**\n1. 위 [추가 참고 자료 (DB 검색 결과)]를 바탕으로 정확히 대답해. 해당 자료에서 필요한 정보만 선택적으로 참고해. \n2. 출처 번호를 반드시 <cite> 태그로 달아줘.", combinedResult.contextString());
        } else if (isSchoolQuery) {
            ragSection = "[시스템 알림: 참고할 검색 결과 없음]\n**[선배의 답변 지침 (매우 중요)]:**\n1. **추측 금지:** 검색 결과가 없으므로 학사 일정 등 정확한 정보는 \"아직 공지가 안 올라온 것 같아\"라고 솔직히 말해.\n2. **편향 금지:** 질문과 상관없는 이야기를 지어내지 마.\n3. **되묻기:** 후배의 질문이 너무 짧거나 모호하면 다정하게 되물어봐.";
        } else {
            ragSection = "[참고 자료 없음] 일상적인 대화 상황이야. 정보 검색 없이 선배로서 자연스럽고 편안하게 리액션해주고 대화해 줘.";
        }
        
        String historySection = (history != null && !history.isEmpty()) ? "[이전 대화 기록]\n" + history : "";
        
        return String.format("%s\n\n%s\n\n%s\n\n%s\n\n[후배의 질문]: %s", persona, systemAndUserContext, ragSection, historySection, question);
    }

    private String getUserAcademicContext(User user) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("- 이름: %s\n", user.getNickname()));
        sb.append(String.format("- 소속: %s %s\n", user.getCampus().getSchool().getName(), user.getCampus().getName()));
        sb.append(String.format("- 신분: %s\n", getUserStatusDescription(user))); 
        if (user.getEntranceYear() != null) {
            sb.append(String.format("- 입학년도: %d년\n", user.getEntranceYear()));
        }
        
        // 👇 [수정] '졸업 요건'이라는 단어를 제거하고 '본인 설정 목표(공식 아님)'으로 강제합니다.
        if (user.getTotalCredits() > 0) {
            sb.append("- [학업 성취도]\n");
            sb.append(String.format("  - 총 평점: %.2f / 4.5\n", user.getTotalGpa()));
            sb.append(String.format("  - 전공 평점: %.2f / 4.5\n", user.getMajorGpa()));
            sb.append(String.format("  - 총 이수학점: %d학점 / 요구 학점(사용자가 직접 입력): %d학점 (학교 공식 기준 아님, 맹신하면 안됨.)\n", user.getTotalCredits(), user.getRequiredTotalCredits()));
            sb.append(String.format("  - 전공 이수학점: %d학점 / 요구 학점(사용자가 직접 입력): %d학점 (학교 공식 기준 아님, 맹신하면 안됨.)\n", user.getMajorCredits(), user.getRequiredMajorCredits()));
        } else {
            sb.append("- [학업 성취도]\n");
            sb.append(String.format("  - 본인 설정 목표: 총 %d학점, 전공 %d학점 (학교 공식 졸업요건과 다를 수 있음)\n", user.getRequiredTotalCredits(), user.getRequiredMajorCredits()));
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
        List<UserDepartment> departments = user.getDepartments();
        if (departments != null && !departments.isEmpty()) {
            sb.append("- [학과 정보]\n");
            for (UserDepartment ud : departments) {
                String deptName = (ud.getDepartment() != null) ? ud.getDepartment().getName() : "(알 수 없음)";
                String majorType = "UNKNOWN";
                if (ud.getId() != null && ud.getId().getMajorType() != null) {
                    majorType = ud.getId().getMajorType().name();
                }
                sb.append(String.format("  - %s (%s)\n", deptName, majorType));
            }
        }
        return sb.toString();
    }

    private RetrievedContext fetchSpecificContext(Long noticeId, Long postId, Long petitionId) {
        List<AiSourceDto> sources = new ArrayList<>();
        // 👇 [수정] 텍스트 결합은 combineContexts에서 일괄 처리하므로, 여기서는 소스 객체만 담아서 보냅니다.
        if (noticeId != null) {
            noticeRepository.findById(noticeId).ifPresent(notice -> sources.add(AiSourceDto.from(notice, true)));
        }
        if (postId != null) {
            postRepository.findById(postId).ifPresent(post -> sources.add(AiSourceDto.from(post, true)));
        }
        if (petitionId != null) {
            petitionRepository.findById(petitionId).ifPresent(petition -> sources.add(AiSourceDto.from(petition, true)));
        }
        return new RetrievedContext("", sources);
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

    // 학생회 청원 리포트용 동의 의견 요약 로직
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW) 
    public String summarizePetitionSignatures(String combinedSignatures, String petitionTitle, String petitionContent) {
        if (combinedSignatures == null || combinedSignatures.isBlank()) {
            return "제출된 서술형 의견이 없습니다.";
        }

        // 프롬프트 엔지니어링: 제목과 본문을 맥락 참고용으로 제공하되, 출력에는 그대로 쓰지 않도록 명시
        String prompt = """
            당신은 대학교 학생회 소속의 수석 데이터 분석가입니다.
            아래 제공된 데이터는 특정 학내 청원에 동의한 학생들이 남긴 의견들과 그 중복 개수입니다.

            청원 제목과 본문은 모두 맥락(상황, 대상, 요구사항 등)을 이해하기 위한 참고용으로만 제공됩니다.
            제목이나 본문에서 사용된 문장이나 표현을 그대로 재사용하거나 인용해서는 안 됩니다.

            지시사항:
            - 오직 '동의 의견들'에 기반하여 객관적이고 중립적인 요약을 작성하세요.
            - 청원 제목과 본문은 참조용으로만 사용하고, 출력에 제목/본문 문장을 포함하지 마세요.
            - 공격적이거나 감정적인 어투, 비하·모욕적 표현을 사용하지 마세요. 공격적 표현은 중립적이고 완곡한 어휘로 대체해서 정리하세요.
            - 불필요한 서론·결론·인사말을 쓰지 말고, 핵심 쟁점과 반복적으로 등장한 관점을 간결하게 정리하세요. 항목은 하이픈(-) 또는 짧은 문장으로 구분해 정돈된 형태로 제시하세요.
            - 마크다운, 강조문자, 코드 블록 등은 절대 사용하지 마세요. 오직 일반 평문과 하이픈을 사용하세요.
            - 가능하면 다수의 의견에서 반복된 키워드나 논점(예: 안전, 행정처리, 절차적 문제 등)을 중심으로 요약하되, 주관적 해석은 최소화하세요.

            [청원 제목]
            %s

            [청원 본문]
            %s

            [청원 동의 의견 데이터]
            %s
            """.formatted(petitionTitle == null ? "" : petitionTitle,
                          petitionContent == null ? "" : petitionContent,
                          combinedSignatures);

        long startTime = System.currentTimeMillis();
        try {
            // 빠른 응답을 위해 flash-lite 모델 사용 (단발성 GenerateContent)
            // Temperature를 낮춰서 환각(Hallucination) 방지 및 일관된 요약 유도
            var config = GenerateContentConfig.builder()
                    .temperature(0.3f)
                    .maxOutputTokens(1024)
                    .build();

            var response = client.models.generateContent(TITLE_GENERATION_MODEL, prompt, config);
            long latency = System.currentTimeMillis() - startTime;
            
            // 시스템 토큰 사용량 로깅
            saveGenerationLog(null, "PETITION_SUMMARY", TITLE_GENERATION_MODEL, "v1_petition_summary", 
                              java.math.BigDecimal.valueOf(0.3), null, null, (int) latency, response, 0, 0, 0);

            return response.text() != null ? response.text().trim() : "요약에 실패했습니다.";
            
        } catch (Exception e) {
            log.error("AI Petition Summary Error", e);
            return "AI 요약 처리 중 오류가 발생하여 의견을 요약할 수 없습니다.";
        }
    }
}