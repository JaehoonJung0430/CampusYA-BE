package com.campusya.service.impl;

import com.campusya.domain.ai.AiChatMessage;
import com.campusya.domain.ai.AiChatRoom;
import com.campusya.domain.ai.AiUsageLog;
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
import com.campusya.dto.ai.*;
import com.campusya.repository.ai.AiChatMessageRepository;
import com.campusya.repository.ai.AiChatRoomRepository;
import com.campusya.repository.ai.AiUsageLogRepository;
import com.campusya.repository.board.post.PostRepository;
import com.campusya.repository.character.AiGreetingRepository;
import com.campusya.repository.character.CampusCharacterRepository;
import com.campusya.repository.character.CharacterImageRepository;
import com.campusya.repository.character.CharacterRepository;
import com.campusya.repository.notice.NoticeRepository;
import com.campusya.repository.petition.PetitionRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.AiService;
import com.campusya.util.LlmRouter;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.genai.Client;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
import java.util.concurrent.Executor;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AiServiceImpl implements AiService {

    // ... (필드 변수들은 동일하므로 생략하지 않고 전체 컨텍스트 유지를 위해 필요하지만, 너무 기니 핵심 수정 메서드 위주로 반영) ...
    private final ObjectMapper objectMapper;
    private final Random random = new Random();
    private final SchoolServiceImpl schoolService;
    private static final String TITLE_GENERATION_MODEL = "gemini-2.0-flash-lite";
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
    private final Executor aiTaskExecutor;

    @Value("${ai.google.chat.model-name}")
    private String mainModelName;

    // ... (기존 조회/Chat 관련 메서드들은 변경사항 없음, smartRetrieve만 대폭 수정) ...

    @Override
    public Page<AiChatRoomResponseDto> getMyChatRooms(Pageable pageable) {
        User user = getCurrentUser();
        return aiChatRoomRepository.findAllByUserOrderByIsPinnedDescUpdatedAtDesc(user, pageable)
                .map(AiChatRoomResponseDto::from);
    }

    @Override
    public Page<AiChatMessageResponseDto> getChatMessages(Long roomId, Pageable pageable) {
        User user = getCurrentUser();
        AiChatRoom chatRoom = aiChatRoomRepository.findById(roomId)
                .orElseThrow(() -> new IllegalArgumentException("채팅방을 찾을 수 없습니다."));
        if (!chatRoom.getUser().getId().equals(user.getId())) throw new AccessDeniedException("본인의 채팅방만 조회할 수 있습니다.");
        return aiChatMessageRepository.findAllByChatRoomOrderByCreatedAtDesc(chatRoom, pageable)
                .map(msg -> AiChatMessageResponseDto.from(msg, objectMapper));
    }

    @Override
    public AiChatRoomDetailResponseDto getChatRoomDetail(Long roomId) {
        User user = getCurrentUser();
        AiChatRoom chatRoom = aiChatRoomRepository.findById(roomId)
                .orElseThrow(() -> new IllegalArgumentException("채팅방을 찾을 수 없습니다."));
        if (!chatRoom.getUser().getId().equals(user.getId())) throw new AccessDeniedException("본인의 채팅방만 조회할 수 있습니다.");
        return AiChatRoomDetailResponseDto.from(chatRoom);
    }

    @Override
    @Transactional
    public void toggleChatRoomPin(Long roomId) {
        User user = getCurrentUser();
        AiChatRoom chatRoom = aiChatRoomRepository.findById(roomId)
                .orElseThrow(() -> new IllegalArgumentException("채팅방을 찾을 수 없습니다."));
        if (!chatRoom.getUser().getId().equals(user.getId())) throw new AccessDeniedException("권한이 없습니다.");
        chatRoom.togglePin();
    }

    @Override
    @Transactional
    public void updateChatRoomTitle(Long roomId, String newTitle) {
        if (newTitle == null || newTitle.trim().isEmpty()) throw new IllegalArgumentException("제목은 비어있을 수 없습니다.");
        User user = getCurrentUser();
        AiChatRoom chatRoom = aiChatRoomRepository.findById(roomId)
                .orElseThrow(() -> new IllegalArgumentException("채팅방을 찾을 수 없습니다."));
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
        String recentHistory = getRecentContext(chatRoom);
        saveMessage(chatRoom, "USER", dto.question(), null);

        RetrievedContext specificContext = null;
        String expansionKeyword = ""; 
        if (dto.refNoticeId() != null || dto.refPostId() != null || dto.refPetitionId() != null) {
            specificContext = fetchSpecificContext(dto.refNoticeId(), dto.refPostId(), dto.refPetitionId());
            if (!specificContext.sources().isEmpty()) expansionKeyword = specificContext.sources().get(0).title();
        } else if (chatRoom.getSourceType() != null && chatRoom.getSourceId() != null) {
            if (chatRoom.getSourceType() == AiSourceType.NOTICE) specificContext = fetchSpecificContext(chatRoom.getSourceId(), null, null);
            else if (chatRoom.getSourceType() == AiSourceType.POST) specificContext = fetchSpecificContext(null, chatRoom.getSourceId(), null);
            else if (chatRoom.getSourceType() == AiSourceType.PETITION) specificContext = fetchSpecificContext(null, null, chatRoom.getSourceId());
            if (specificContext != null && !specificContext.sources().isEmpty()) expansionKeyword = specificContext.sources().get(0).title();
        }

        boolean forceSearch = dto.forceSearch() != null && dto.forceSearch();
        AiRoutingResponse routing;
        if (forceSearch) routing = new AiRoutingResponse(List.of(AiSearchType.NOTICE, AiSearchType.POST, AiSearchType.PETITION), List.of(dto.question().split(" ")), AiSearchStrategy.ACCURACY, true, "Force search");
        else routing = llmRouter.classify(dto.question(), recentHistory);
        
        RetrievedContext ragResult = new RetrievedContext("", new ArrayList<>());
        if (routing.needsSearch()) {
            String queryForSearch = dto.question();
            if (!expansionKeyword.isEmpty()) queryForSearch += " " + expansionKeyword;
            List<Long> noticeScopeIds = schoolService.getAccessibleCampusIds(user);
            List<Long> communityScopeIds = Collections.singletonList(user.getCampus().getId());
            ragResult = smartRetrieve(queryForSearch, noticeScopeIds, communityScopeIds, routing);
        }

        String combinedContextString = "";
        List<AiSourceDto> combinedSources = new ArrayList<>();
        if (specificContext != null) {
            combinedContextString += "[사용자가 보고 있는 문서 (최우선 참조)]\n" + specificContext.contextString() + "\n\n";
            combinedSources.addAll(specificContext.sources());
        }
        if (!ragResult.sources().isEmpty()) {
            combinedContextString += "[추가 검색 결과]\n" + ragResult.contextString();
            for (AiSourceDto s : ragResult.sources()) {
                boolean isDuplicate = combinedSources.stream().anyMatch(existing -> existing.targetId().equals(s.targetId()) && existing.sourceType() == s.sourceType());
                if (!isDuplicate) combinedSources.add(s);
            }
        }
        
        RetrievedContext finalContext = new RetrievedContext(combinedContextString, combinedSources);
        boolean hasSpecificContext = (specificContext != null);
        String finalPrompt = buildFinalPrompt(user, chatRoom, recentHistory, finalContext, dto.question(), routing.needsSearch(), hasSpecificContext);
        
        List<AiSourceDto> lightweightSources = finalContext.sources().stream()
            .map(s -> AiSourceDto.builder()
                .sourceType(s.sourceType())
                .targetId(s.targetId())
                .title(s.title())
                .content(null)
                .originalUrl(s.originalUrl())
                .metaInfo(s.metaInfo())
                .build())
            .collect(Collectors.toList());

        String answer;
        GenerateContentResponse response;
        try {
            GenerateContentConfig config = GenerateContentConfig.builder().maxOutputTokens(4096).temperature(0.7f).build();
            response = client.models.generateContent(mainModelName, finalPrompt, config);
            answer = response.text();
        } catch (Exception e) {
            log.error("AI Error", e);
            throw new RuntimeException("AI 답변 생성 실패", e);
        }

        String jsonSources = null;
        try { if (!lightweightSources.isEmpty()) jsonSources = objectMapper.writeValueAsString(lightweightSources); } catch (Exception e) {}
        AiChatMessage savedAnswer = saveMessage(chatRoom, "ASSISTANT", answer, jsonSources);

        if ("새로운 대화".equals(chatRoom.getTitle())) {
            Long roomId = chatRoom.getId();
            String firstQ = dto.question();
            CompletableFuture.runAsync(() -> generateAndSaveTitle(roomId, firstQ), aiTaskExecutor);
        }
        
        Long roomId = chatRoom.getId();
        String q = dto.question();
        String a = answer;
        String oldSummary = chatRoom.getSummary(); 
        CompletableFuture.runAsync(() -> generateSummaryAsync(roomId, oldSummary, q, a), aiTaskExecutor);

        chatRoom.updateLastMessage(answer.length() > 100 ? answer.substring(0, 100) : answer);
        logTokenUsage(user, chatRoom, response);

        return AiAskResponseDto.from(savedAnswer, lightweightSources);
    }

    // --- [Core Logic] Smart Retrieve 수정 ---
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

        // 1. 공지사항 검색 (NOTICE) - [수정] 공지사항 전용 스코어링 적용
        if (routing.intents().contains(AiSearchType.NOTICE)) {
            futures.add(CompletableFuture.supplyAsync(() -> {
                List<ScoredContent> list = new ArrayList<>();
                // 1-1. 키워드 검색
                noticeRepository.findByKeywordFTS(keywordQuery, noticeIds).forEach(n -> 
                    // 공지사항은 인기도(ViewCount) 무시 -> calculateNoticeScore 사용
                    list.add(new ScoredContent(AiSourceDto.from(n), calculateNoticeScore(routing.strategy(), 1.0, n.getCreatedAt().toLocalDate()), "NOTICE"))); 
                
                // 1-2. 벡터 검색
                if (vectorStr != null) {
                    List<VectorSearchResult> results = noticeRepository.findByVectorSimilarity(vectorStr, noticeIds);
                    List<Long> ids = results.stream().map(VectorSearchResult::getId).toList();
                    if(!ids.isEmpty()) {
                        Map<Long, Notice> entityMap = noticeRepository.findAllById(ids).stream().collect(Collectors.toMap(Notice::getId, n -> n));
                        for(VectorSearchResult res : results) {
                            Notice n = entityMap.get(res.getId());
                            if(n != null) {
                                double similarity = 1.0 - res.getDistance();
                                // 🛑 [Cut-off] 유사도 기준 완화 (0.5 -> 0.35)
                                if(similarity < 0.35) continue;
                                
                                // 공지사항은 인기도(ViewCount) 무시 -> calculateNoticeScore 사용
                                list.add(new ScoredContent(AiSourceDto.from(n), calculateNoticeScore(routing.strategy(), similarity, n.getCreatedAt().toLocalDate()), "NOTICE"));
                            }
                        }
                    }
                }
                return list;
            }, aiTaskExecutor));
        }

        // 2. 게시글 검색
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
                                // 🛑 [Cut-off] 유사도 기준 완화 (0.5 -> 0.35)
                                if(similarity < 0.35) continue;
                                list.add(new ScoredContent(AiSourceDto.from(p), calculateScore(routing.strategy(), similarity, p.getLikeCount(), p.getCreatedAt().toLocalDate()), "POST"));
                            }
                        }
                    }
                }
                return list;
            }, aiTaskExecutor));
        }

        // 3. 청원 검색
        if (routing.intents().contains(AiSearchType.PETITION)) {
            futures.add(CompletableFuture.supplyAsync(() -> {
                List<ScoredContent> list = new ArrayList<>();
                petitionRepository.findByKeywordFTS(keywordQuery, communityIds).forEach(p ->
                     list.add(new ScoredContent(AiSourceDto.from(p), calculateScore(routing.strategy(), 1.2, p.getSignatureCount(), p.getCreatedAt().toLocalDate()), "PETITION")));
                
                if (vectorStr != null) {
                    List<VectorSearchResult> results = petitionRepository.findByVectorSimilarity(vectorStr, communityIds);
                    List<Long> ids = results.stream().map(VectorSearchResult::getId).toList();
                    if(!ids.isEmpty()) {
                        Map<Long, Petition> entityMap = petitionRepository.findAllById(ids).stream().collect(Collectors.toMap(Petition::getId, p -> p));
                        for(VectorSearchResult res : results) {
                            Petition p = entityMap.get(res.getId());
                            if(p != null) {
                                double similarity = 1.0 - res.getDistance();
                                // 🛑 [Cut-off] 유사도 기준 완화 (0.5 -> 0.35)
                                if(similarity < 0.35) continue;
                                list.add(new ScoredContent(AiSourceDto.from(p), calculateScore(routing.strategy(), similarity, p.getSignatureCount(), p.getCreatedAt().toLocalDate()), "PETITION"));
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

        // 🛑 [Threshold] 기준 완화 (0.6 -> 0.5)
        double MIN_SCORE_THRESHOLD = 0.7; 

        List<AiSourceDto> finalSources = allCandidates.stream()
                .distinct() // ScoredContent record equals() 주의 (Content 기반)
                .filter(c -> c.score() > MIN_SCORE_THRESHOLD)
                // 점수 내림차순 정렬
                .sorted(Comparator.comparingDouble(ScoredContent::score).reversed())
                .limit(4)
                .map(ScoredContent::content)
                // DTO 중복 제거 (TargetId + Type)
                .filter(distinctByKey(s -> s.sourceType() + "-" + s.targetId()))
                .collect(Collectors.toList());

        String contextStr = finalSources.stream()
                .map(s -> String.format("[%s] %s\n- 내용: %s\n- 정보: %s\n- 링크: %s", 
                        s.sourceType(), s.title(), s.content(), s.metaInfo(), 
                        (s.originalUrl() != null ? s.originalUrl() : "(링크 없음)")))
                .collect(Collectors.joining("\n\n"));
            
        return new RetrievedContext(contextStr, finalSources);
    }
    
    // 중복 제거용 유틸
    public static <T> java.util.function.Predicate<T> distinctByKey(java.util.function.Function<? super T, ?> keyExtractor) {
        Set<Object> seen = java.util.concurrent.ConcurrentHashMap.newKeySet();
        return t -> seen.add(keyExtractor.apply(t));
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

        // [Fix] DB Column limit(50) enforcement (DB Error: 22001 방지)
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

    private String buildFinalPrompt(User user, AiChatRoom room, String history, RetrievedContext ragResult, String question, boolean isSchoolQuery, boolean hasSpecificContext) {
        Character c = room.getCharacter();
        String userStatus = getUserStatusDescription(user); 

        String persona = String.format(
                "너의 이름은 '%s'이고, '%s' 말투를 사용하는 %s야. " +
                "너는 %s의 AI 캠퍼스 도우미로서, 학생들에게 친절하고 명확하게 정보를 제공해야 해.",
                c.getName(), c.getTone(), c.getPersonality(),
                user.getCampus().getSchool().getName()
        );

        String userContext = String.format(
                "[사용자 정보]\n- 이름: %s\n- 소속: %s %s\n- 신분: %s",
                user.getNickname(), user.getCampus().getSchool().getName(), user.getCampus().getName(), userStatus
        );

        String ragSection;
        if (hasSpecificContext) {
            ragSection = String.format(
                    "[참고 자료]\n%s\n" +
                    "**[중요 지침]:**\n" +
                    "1. 사용자가 **현재 보고 있는 문서**를 최우선으로 참고해.\n" +
                    "2. 사용자가 '이 공지', '이 글', '여기' 등으로 지칭하면 무조건 **[사용자가 보고 있는 문서]**를 의미하는 것으로 간주해.\n" +
                    "3. 만약 **[추가 검색 결과]**가 있다면, 이를 활용해서 답변을 확장해.\n" +
                    "4. **Value Add(부가 설명):** 자료의 내용만으로 설명이 딱딱하거나 부족할 경우, 너의 **[사전 지식(General Knowledge)]**을 활용해서 친절하게 부연 설명을 덧붙여도 좋아.\n" +
                    "5. 질문이 문서 내용과 무관하면 솔직하게 모른다고 해.", 
                    ragResult.contextString());
        } else if (isSchoolQuery && !ragResult.sources().isEmpty()) {
            ragSection = String.format(
                    "[검색된 자료]\n%s\n" +
                    "**[답변 지침 (매우 중요)]:**\n" +
                    "1. **Core Fact(핵심 사실):** 질문에 대한 정답(일정, 자격요건, 규정 등)은 반드시 위 **[검색된 자료]**에 기반해서 답변해. 자료에 없는 내용을 사실인 것처럼 꾸며내지 마.\n" +
                    "2. **Value Add(부가 설명):** 자료의 내용만으로 설명이 딱딱하거나 부족할 경우, 너의 **[사전 지식(General Knowledge)]**을 활용해서 친절하게 부연 설명을 덧붙여도 좋아.\n" +
                    "3. **Source Distinction(출처 구분):** 공식 데이터와 너의 배경지식을 명확히 구분해서 말해. (예: '공지사항에 따르면 ~입니다. 추가로 팁을 드리자면 ~')\n" +
                    "4. 자료의 출처(공지, 게시글 등)를 언급하며 신뢰도를 높여줘.", 
                    ragResult.contextString());
        } else if (isSchoolQuery && ragResult.sources().isEmpty()) {
            ragSection = String.format("[시스템 알림]\n" +
                         "사용자의 질문에 대해 DB를 검색했으나 관련된 공식 학교 데이터(공지, 게시글 등)를 찾지 못했어.\n" +
                         "**[답변 지침]:**\n" +
                         "1. 질문이 **학교 규정, 마감일, 필수 요건** 등 '정확한 학사 정보'를 요구하는 경우: '학교 공식 데이터에 관련 정보가 없다'고 솔직하게 말해.\n" +
                         "2. 질문이 **일반적인 정보**(예: 타 대학과의 등록금 비교, 일반적인 대학 생활 팁, 위치 정보 등)라면: **너의 사전 학습된 지식(General Knowledge)을 활용해서 답변해.**\n" +
                         "3. 단, 너의 지식을 사용할 때는 반드시 **'학교 공식 공지사항에는 나와있지 않지만, 일반적인 정보에 따르면...'** 또는 **'외부 정보에 의하면...'**과 같은 단서를 붙여서 오해를 방지해.\n" +
                         "4. 페르소나(%s)를 유지하며 친절하게 답변해.", c.getName());
        } else {
            ragSection = "[참고 자료 없음] 일상 대화 모드로 답변해. DB 검색을 수행하지 않았어.";
        }

        String historySection = (history != null && !history.isEmpty()) ? "[이전 대화 기록]\n" + history : "";

        return String.format(
                "%s\n\n%s\n\n%s\n\n%s\n\n[질문]: %s",
                persona, userContext, ragSection, historySection, question
        );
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

    // [New] 공지사항 전용 점수 계산 (인기도 무시, 가산점 부여)
    private double calculateNoticeScore(AiSearchStrategy strategy, double similarity, LocalDate date) {
        // 인기도 가중치를 유사도 가중치로 흡수하여 계산 (조회수 0이어도 유사도 높으면 장땡)
        double adjustedSimWeight = strategy.getSimWeight() + strategy.getPopWeight();
        double recencyScore = 1.0 / (1.0 + (ChronoUnit.DAYS.between(date, LocalDate.now()) / 30.0));
        
        // +0.25 보너스 점수: 공지사항이 검색 결과에 더 잘 포함되도록 상향 (0.1 -> 0.25)
        return (similarity * adjustedSimWeight) + (recencyScore * strategy.getRecWeight()) + 0.4;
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

    @Transactional
    protected void generateAndSaveTitle(Long chatRoomId, String firstQuestion) {
        try {
            Thread.sleep(2000);
            AiChatRoom room = aiChatRoomRepository.findById(chatRoomId).orElse(null);
            if (room == null || !"새로운 대화".equals(room.getTitle())) return;
            String prompt = "다음 질문 내용을 바탕으로 채팅방 제목을 지어줘. 조건: 한국어, 15자 이내 명사형, 따옴표 제외. 부가적인 말 없이 제목만을 도출할 것.\n질문: " + firstQuestion;
            GenerateContentResponse response = client.models.generateContent(TITLE_GENERATION_MODEL, prompt, null);
            String title = response.text().trim().replace("\"", "");
            
            // [Fix] 생성된 제목도 안전하게 50자로 제한
            if (title.length() > 50) title = title.substring(0, 50);
            
            aiChatRoomRepository.updateTitleById(chatRoomId, title);
        } catch (Exception e) {
            log.error("Title Gen Error", e);
        }
    }

    @Transactional
    protected void generateSummaryAsync(Long chatRoomId, String oldSummary, String question, String answer) {
        try {
            Thread.sleep(2000);
            String prompt = String.format("Update summary.\n[Old]: %s\n[User]: %s\n[AI]: %s\nOutput Korean summary (under 200 chars).", 
                    (oldSummary == null ? "None" : oldSummary), question, answer);
            GenerateContentResponse response = client.models.generateContent(SUMMARY_MODEL, prompt, null);
            String newSummary = response.text().trim();
            aiChatRoomRepository.updateSummaryById(chatRoomId, newSummary);
        } catch (Exception e) {
            log.error("Summary Gen Error", e);
        }
    }

    private void logTokenUsage(User user, AiChatRoom room, GenerateContentResponse response) {
        response.usageMetadata().ifPresent(metadata -> {
            int p = metadata.promptTokenCount().orElse(0);
            int c = metadata.candidatesTokenCount().orElse(0);
            int t = metadata.totalTokenCount().orElse(0);
            aiUsageLogRepository.save(AiUsageLog.builder().user(user).chatRoom(room).promptTokens(p).completionTokens(c).totalTokens(t).usageDate(LocalDate.now()).build());
        });
    }

    private String getUserStatusDescription(User user) {
        return user.getUserType() == UserType.UNDERGRAD && user.getEnrollmentStatus() == EnrollmentStatus.ENROLLED 
                ? user.getGrade() + "학년" : "학생";
    }

    private User getCurrentUser() {
        return userRepository.findByEmail(SecurityContextHolder.getContext().getAuthentication().getName()).orElseThrow(() -> new IllegalArgumentException("User not found"));
    }
}