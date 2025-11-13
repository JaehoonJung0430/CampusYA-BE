package com.campusya.service.impl;

// 👇 --- 모든 필수 import 구문 --- 👇
import com.campusya.domain.ai.AiHistory;
import com.campusya.domain.ai.AiUsageLog;
import com.campusya.domain.board.post.Post;
import com.campusya.domain.character.Character;
import com.campusya.domain.character.AiGreeting; // 👈 [신규]
import com.campusya.domain.character.CharacterImage; // 👈 [신규]
import com.campusya.domain.enums.CharacterImageType; // 👈 [신규]
import com.campusya.domain.notice.Notice;
import com.campusya.domain.user.User;
import com.campusya.dto.ai.AiAskRequestDto;
import com.campusya.dto.ai.AiAskResponseDto;
import com.campusya.dto.ai.AiHistoryResponseDto;
import com.campusya.dto.ai.AiSourceDto;
import com.campusya.dto.ai.RandomGreetingResponseDto; // 👈 [신규]
import com.campusya.repository.ai.AiHistoryRepository;
import com.campusya.repository.ai.AiUsageLogRepository;
import com.campusya.repository.board.post.PostRepository;
import com.campusya.repository.character.AiGreetingRepository; // 👈 [신규]
import com.campusya.repository.character.CharacterImageRepository; // 👈 [신규]
import com.campusya.repository.character.CharacterRepository;
import com.campusya.repository.notice.NoticeRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.AiService;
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
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.campusya.domain.enums.UserType;
import com.campusya.domain.enums.EnrollmentStatus;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Random; // 👈 [신규]
import java.util.stream.Collectors;
import java.util.stream.Stream;
// 👆 --- 모든 필수 import 구문 --- 👆

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AiServiceImpl implements AiService {

    private static final Logger log = LoggerFactory.getLogger(AiServiceImpl.class);
    private final ObjectMapper objectMapper;
    private final Random random = new Random();

    private static final int POST_SCORE_THRESHOLD = 3;
    private static final int NOTICE_SCORE_THRESHOLD = 2;

    @Builder
    private record RetrievedContext(String contextString, List<AiSourceDto> sources) {
        public RetrievedContext {
            if (contextString == null) contextString = "";
            if (sources == null) sources = new ArrayList<>();
        }
    }
    
    private record ScoredContent<T>(T content, long score) {}

    private final UserRepository userRepository;
    private final PostRepository postRepository;
    private final NoticeRepository noticeRepository;
    private final AiHistoryRepository aiHistoryRepository;
    private final AiUsageLogRepository aiUsageLogRepository;
    private final CharacterRepository characterRepository;
    private final AiGreetingRepository aiGreetingRepository;
    private final CharacterImageRepository characterImageRepository;
    private final Client geminiClient;

    @Value("${ai.google.chat.model-name}")
    private String modelName;

    @Transactional
    @Override
    public AiAskResponseDto askAi(AiAskRequestDto dto) {
        User user = getCurrentUser();
        Character character = characterRepository.findFirstByCampusIdOrderByIdAsc(user.getCampus().getId())
                .orElseThrow(() -> new IllegalStateException("해당 캠퍼스의 캐릭터 정보를 찾을 수 없습니다."));

        checkTokenLimit(user);
        String recentHistory = getRecentHistory(user);
        
        RetrievedContext ragResult = RetrievedContext.builder().build();
        if (dto.searchInternalData() != null && dto.searchInternalData()) {
            ragResult = retrieveAndRankContext(dto.question(), user.getCampus().getId());
        }

        String finalPrompt = buildFinalPrompt(user, character, recentHistory, ragResult.contextString(), dto.question());

        GenerateContentConfig generationConfig = GenerateContentConfig.builder()
                .maxOutputTokens(4096)
                .build();

        GenerateContentResponse response = geminiClient.models.generateContent(modelName, finalPrompt, generationConfig);
        String answer = response.text();

        // 
        // 👈 [수정] saveAiHistory 호출 시 RAG 결과(sources)도 함께 전달
        AiHistory savedHistory = saveAiHistory(user, dto.question(), answer, ragResult.sources());
        //
        
        logTokenUsage(user, savedHistory, response.usageMetadata().orElse(null));

        return AiAskResponseDto.builder()
                .aiHistoryId(savedHistory.getId())
                .answer(answer)
                .sources(ragResult.sources())
                .build();
    }

    @Override
    public Page<AiHistoryResponseDto> getAiHistory(Pageable pageable) {
        User user = getCurrentUser();
        return aiHistoryRepository.findAllByUserOrderByCreatedAtDesc(user, pageable)
                // 
                // 👈 [수정] from 메서드에 objectMapper를 전달하여 JSON을 파싱하도록 함
                .map(history -> AiHistoryResponseDto.from(history, objectMapper));
                //
    }
    
    /**
     * [신규] Task 2: 랜덤 인사말 및 홈 캐릭터 이미지 조회
     */
    @Override
    public RandomGreetingResponseDto getRandomGreeting() {
        User user = getCurrentUser();
        Character character = characterRepository.findFirstByCampusIdOrderByIdAsc(user.getCampus().getId())
                .orElse(null);

        String greeting;
        String imageUrl;
        String defaultGreeting = "환영합니다! 오늘은 어떤 걸 도와드릴까요?";
        String defaultImage = User.DEFAULT_PROFILE_IMAGE_URL;

        if (character == null) {
            // Case 1: 캠퍼스에 캐릭터가 배정되지 않음
            greeting = defaultGreeting;
            imageUrl = defaultImage;
        } else {
            // Case 2: 캐릭터가 있음 -> 랜덤 인사말 조회
            List<AiGreeting> greetings = aiGreetingRepository.findAllByCharacterAndIsActiveTrue(character);
            if (greetings.isEmpty()) {
                greeting = defaultGreeting;
            } else {
                greeting = greetings.get(random.nextInt(greetings.size())).getMessage();
            }

            // Case 3: 캐릭터가 있음 -> 랜덤 'HOME' 이미지 조회
            List<CharacterImage> images = characterImageRepository.findAllByCharacterAndType(character, CharacterImageType.HOME);
            if (images.isEmpty()) {
                imageUrl = defaultImage;
            } else {
                imageUrl = images.get(random.nextInt(images.size())).getImageUrl();
            }
        }

        return RandomGreetingResponseDto.builder()
                .aiGreeting(greeting)
                .homeCharacterImageUrl(imageUrl)
                .build();
    }
    
    // --- (Helper Methods) ---

    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email).orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
    }

    private void checkTokenLimit(User user) {
        Integer usedTokens = aiUsageLogRepository.findTotalTokensUsedTodayByUser(user, LocalDate.now());
        usedTokens = (usedTokens == null) ? 0 : usedTokens;
        if (usedTokens >= user.getDailyTokenLimit()) {
            throw new IllegalStateException("일일 토큰 사용량을 모두 소진했습니다. 내일 다시 시도해주세요.");
        }
    }

    // 👇 [수정] retrieveAndRankContext 메소드 (campusId 파라미터 추가)
    private RetrievedContext retrieveAndRankContext(String question, Long campusId) {
        List<String> keywords = Arrays.asList(question.toLowerCase().split("\\s+"));
        String ftsQuery = String.join(" | ", keywords); 

        // 👇 [수정] FTS 쿼리 헬퍼 메소드 호출부를 단순화합니다.
        List<Post> posts = postRepository.findByKeywordFTS(ftsQuery, campusId);
        List<Notice> notices = noticeRepository.findByKeywordFTS(ftsQuery, campusId);

        // 3. 관련도 필터링 및 정렬
        List<Post> rankedPosts = posts.stream()
                .map(post -> {
                    String fullText = (post.getTitle() + " " + post.getContent()).toLowerCase();
                    long score = keywords.stream().mapToLong(keyword -> countOccurrences(fullText, keyword)).sum();
                    return new ScoredContent<>(post, score);
                })
                .filter(scored -> scored.score() >= POST_SCORE_THRESHOLD)
                .sorted(
                    Comparator.comparing((ScoredContent<Post> p) -> p.content().getLikeCount()).reversed()
                              .thenComparingLong(ScoredContent::score).reversed()
                )
                .limit(3)
                .map(ScoredContent::content)
                .toList();

        List<Notice> rankedNotices = notices.stream()
                .map(notice -> {
                    String fullText = (notice.getTitle() + " " + notice.getSummary()).toLowerCase();
                    long score = keywords.stream().mapToLong(keyword -> countOccurrences(fullText, keyword)).sum();
                    return new ScoredContent<>(notice, score);
                })
                .filter(scored -> scored.score() >= NOTICE_SCORE_THRESHOLD)
                .sorted(
                    Comparator.comparingLong((ScoredContent<Notice> n) -> n.score()).reversed()
                              .thenComparing(n -> n.content().getCreatedAt()).reversed()
                )
                .limit(2)
                .map(ScoredContent::content)
                .toList();

        // 4. 프롬프트 생성
        String postContext = rankedPosts.stream()
                .map(p -> "게시글 제목: " + p.getTitle() + "\n내용: " + p.getContent())
                .collect(Collectors.joining("\n\n"));
        String noticeContext = rankedNotices.stream()
                .map(n -> "공지사항 제목: " + n.getTitle() + "\n내용: " + n.getSummary())
                .collect(Collectors.joining("\n\n"));

        String contextString = Stream.of(postContext, noticeContext).filter(s -> !s.isEmpty()).collect(Collectors.joining("\n\n---\n\n"));

        // 5. 출처 생성
        List<AiSourceDto> sources = new ArrayList<>();
        rankedPosts.forEach(post -> sources.add(AiSourceDto.from(post)));
        rankedNotices.forEach(notice -> sources.add(AiSourceDto.from(notice)));
        
        return new RetrievedContext(contextString, sources);
    }

    private long countOccurrences(String text, String keyword) {
        long count = 0;
        if (keyword == null || keyword.isEmpty() || text == null || text.isEmpty()) {
            return 0;
        }
        int index = text.indexOf(keyword);
        while (index != -1) {
            count++;
            index = text.indexOf(keyword, index + keyword.length());
        }
        return count;
    }

    private String getRecentHistory(User user) {
        List<AiHistory> historyList = aiHistoryRepository.findTop3ByUserOrderByIdDesc(user);
        Collections.reverse(historyList);
        
        StringBuilder historyBuilder = new StringBuilder();
        historyList.forEach(history -> {
            historyBuilder.append("사용자: ").append(history.getQuestion()).append("\n");
            historyBuilder.append("AI: ").append(history.getAnswer()).append("\n");
        });
        return historyBuilder.toString();
    }

    /**
     * AI에게 전달할 최종 프롬프트를 구성합니다.
     */
    private String buildFinalPrompt(User user, Character character, String recentHistory, String context, String question) {
        
        // 1. 사용자의 현재 상태를 동적으로 생성 (e.g., "3학년 재학 중이셔", "교수님이셔")
        String userStatus = getUserStatusDescription(user); 

        // 2. AI 페르소나, 사용자 정보, 임무를 명확히 분리
        String personalInfo = String.format(
                "[AI 페르소나]\n" +
                "너의 이름은 '%s'이고, '%s' 말투를 사용하는 %s. " +
                "항상 대학교 동기처럼 친절하고 명확하게 답변해줘.\n\n" +
                "[사용자 정보]\n" +
                "너는 지금 '%s'님과 대화하고 있어. " +
                "'%s'님은 %s %s 소속이고, %s.",
                character.getName(), character.getTone(), character.getPersonality(),
                user.getNickname(),
                user.getNickname(),
                user.getCampus().getSchool().getName(),
                user.getCampus().getName(),
                userStatus // 👈 "3학년 재학 중이셔" 등이 여기에 적용됨
        );

        String historyContext = "";
        if (recentHistory != null && !recentHistory.isEmpty()) {
            historyContext = "\n\n[이전 대화 기록]\n" + recentHistory;
        }

        String ragContext;
        if (context != null && !context.isEmpty()) {
            // [수정] 1. RAG (searchInternalData=true)
            // 자료에 없어도 일반 지식으로 답변하도록 규칙 변경
            ragContext = "\n\n[참고 자료 및 규칙]\n" +
                         "**최대한 아래 [참고 자료]를 바탕으로** 답변해줘. " +
                         "만약 자료에 내용이 없다면, 너의 일반 지식을 사용해서 답변해도 좋아.\n" +
                         "자료를 참고해서 답변한 경우에는, 답변 마지막에 **반드시 [출처] 태그를 사용**해서 참고한 자료의 제목을 명시해줘.\n\n" +
                         "[참고 자료]\n" + context;
        } else {
            // [수정] 2. 일반 대화 (searchInternalData=false)
            // 참고 자료가 없을 때 (일반 대화 시)의 규칙
            ragContext = "\n\n[규칙]\n" +
                         "너의 일반 지식을 바탕으로 자유롭게 답변해줘.";
        }

        return personalInfo +
               historyContext +
               ragContext +
               "\n\n---\n\n" +
               "[질문]\n" + question;
    }

    /**
     * [신규] 사용자의 타입과 학적 상태에 따라 AI에게 전달할 '상태 설명'을 동적으로 생성합니다.
     * (e.g., "3학년 재학 중이셔", "졸업생이셔", "교수님이셔")
     */
    private String getUserStatusDescription(User user) {
        UserType type = user.getUserType();
        EnrollmentStatus status = user.getEnrollmentStatus(); // Null 가능
        Integer grade = user.getGrade(); // Null 가능

        switch (type) {
            case PROFESSOR:
                return "교수님이셔.";
            case STAFF:
                return "교직원이셔.";
            case ETC:
                return "관계자분이셔.";

            case UNDERGRAD:
            case GRAD:
                // 학생 또는 대학원생
                if (status == null) {
                    return "학생이셔."; // (데이터 규칙상 이 경우는 없어야 하지만, 방어 코드)
                }
                
                switch (status) {
                    case GRADUATED:
                        return "졸업생이셔."; // (grade는 null)
                    case DROPPED_OUT:
                        return "자퇴생이셔."; // (grade는 null)
                    case ENROLLED:
                        return String.format("%d학년 재학 중이셔.", grade); 
                    case LEAVE_OF_ABSENCE:
                        return String.format("%d학년 휴학 중이셔.", grade);
                    case MILITARY_LEAVE:
                        return String.format("%d학년 군휴학 중이셔.", grade);
                    default:
                        return "학생이셔.";
                }

            default:
                return "사용자셔.";
        }
    }
    
    /**
     * [수정] AiHistory 저장 시 RAG 출처(sources) 목록을 JSON 문자열로 직렬화하여 함께 저장
     */
    private AiHistory saveAiHistory(User user, String question, String answer, List<AiSourceDto> sources) {
        String jsonSources = null;
        if (sources != null && !sources.isEmpty()) {
            try {
                // 👈 [신규] List<AiSourceDto>를 JSON 문자열로 변환
                jsonSources = objectMapper.writeValueAsString(sources);
            } catch (Exception e) {
                // 👈 [신규] 직렬화 실패 시 에러 로깅 (DB에는 null로 저장됨)
                log.error("AiHistory 'sources' JSON 직렬화 실패 (User: {}): {}", user.getId(), e.getMessage());
            }
        }
        
        AiHistory history = AiHistory.builder()
                .user(user)
                .question(question)
                .answer(answer)
                .sources(jsonSources) // 👈 [신규] JSON 문자열 저장
                .build();
        return aiHistoryRepository.save(history);
    }

    private void logTokenUsage(User user, AiHistory history, GenerateContentResponseUsageMetadata usageMetadata) {
        int promptTokens = 0;
        int completionTokens = 0;
        int totalTokens = 0;

        if (usageMetadata != null) {
            promptTokens = usageMetadata.promptTokenCount().orElse(0);
            completionTokens = usageMetadata.candidatesTokenCount().orElse(0);
            totalTokens = usageMetadata.totalTokenCount().orElse(0);
        }

        AiUsageLog usageLog = AiUsageLog.builder()
                .user(user).aiHistory(history).promptTokens(promptTokens)
                .completionTokens(completionTokens).totalTokens(totalTokens).build();
        aiUsageLogRepository.save(usageLog);
    }
}