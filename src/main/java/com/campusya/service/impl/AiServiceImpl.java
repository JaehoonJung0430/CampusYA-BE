package com.campusya.service.impl;

// 👇 --- 모든 필수 import 구문 --- 👇
import com.campusya.domain.ai.AiHistory;
import com.campusya.domain.ai.AiUsageLog;
import com.campusya.domain.board.post.Post;
import com.campusya.domain.character.Character;
import com.campusya.domain.notice.Notice;
import com.campusya.domain.user.User;
import com.campusya.dto.ai.AiAskRequestDto;
import com.campusya.dto.ai.AiAskResponseDto;
import com.campusya.dto.ai.AiHistoryResponseDto;
import com.campusya.dto.ai.AiSourceDto;
import com.campusya.repository.ai.AiHistoryRepository;
import com.campusya.repository.ai.AiUsageLogRepository;
import com.campusya.repository.board.post.PostRepository;
import com.campusya.repository.character.CharacterRepository;
import com.campusya.repository.notice.NoticeRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.AiService;
import com.google.genai.Client;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.GenerateContentResponseUsageMetadata;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
// 👆 --- 모든 필수 import 구문 --- 👆

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AiServiceImpl implements AiService {

    // [추가] 관련도 점수 최소 기준
    private static final int RELEVANCE_SCORE_THRESHOLD = 3; // 👈 사용자님이 요청하신 3점으로 설정

    // [추가] RAG 검색 결과를 담을 내부 레코드
    @Builder
    private record RetrievedContext(String contextString, List<AiSourceDto> sources) {
        public RetrievedContext {
            if (contextString == null) contextString = "";
            if (sources == null) sources = new ArrayList<>();
        }
    }

    // [추가] 관련도 점수를 매기기 위한 임시 내부 레코드
    private record ScoredContent<T>(T content, long score) {}

    private final UserRepository userRepository;
    private final PostRepository postRepository;
    private final NoticeRepository noticeRepository;
    private final AiHistoryRepository aiHistoryRepository;
    private final AiUsageLogRepository aiUsageLogRepository;
    private final CharacterRepository characterRepository;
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
        
        // [수정] new가 아닌 builder()를 사용하도록 수정
        RetrievedContext ragResult = RetrievedContext.builder().build(); // 빈 객체로 초기화

        if (dto.searchInternalData() != null && dto.searchInternalData()) {
            ragResult = retrieveAndRankContext(dto.question());
        }

        String finalPrompt = buildFinalPrompt(user, character, recentHistory, ragResult.contextString(), dto.question());

        GenerateContentConfig generationConfig = GenerateContentConfig.builder()
                .maxOutputTokens(4096)
                .build();

        GenerateContentResponse response = geminiClient.models.generateContent(modelName, finalPrompt, generationConfig);
        String answer = response.text();

        AiHistory savedHistory = saveAiHistory(user, dto.question(), answer);
        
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
                .map(AiHistoryResponseDto::from);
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

    private RetrievedContext retrieveAndRankContext(String question) {
        
        // 1. [추가] 현재 사용자의 캠퍼스 ID를 가져옵니다.
        User user = getCurrentUser();
        Long campusId = user.getCampus().getId();

        List<String> keywords = Arrays.asList(question.toLowerCase().split("\\s+"));
        String ftsQuery = String.join(" | ", keywords); 

        // 2. [수정] FTS 쿼리 시 'campusId'를 함께 전달합니다.
        List<Post> posts = postRepository.findByKeywordFTS(ftsQuery, campusId);
        List<Notice> notices = noticeRepository.findByKeywordFTS(ftsQuery, campusId);

        // 3. [수정] "관련도 점수"를 '총 키워드 등장 횟수'로 변경
        List<Post> rankedPosts = posts.stream()
                .map(post -> {
                    String fullText = (post.getTitle() + " " + post.getContent()).toLowerCase();
                    // 👇 [수정] "총 등장 횟수"를 계산합니다.
                    long score = keywords.stream()
                                    .mapToLong(keyword -> countOccurrences(fullText, keyword))
                                    .sum();
                    return new ScoredContent<>(post, score);
                })
                .filter(scored -> scored.score() >= RELEVANCE_SCORE_THRESHOLD) // 1. 최소 관련도 1점 이상 필터링
                .sorted(
                    Comparator.comparing((ScoredContent<Post> p) -> p.content().getLikeCount()).reversed() // 2. 좋아요 순서가 1순위
                              .thenComparingLong(ScoredContent::score).reversed() // 3. 관련도 점수가 2순위
                )
                .limit(3)
                .map(ScoredContent::content)
                .toList();

        // (Notice 로직도 동일하게 수정)
        List<Notice> rankedNotices = notices.stream()
                .map(notice -> {
                    String fullText = (notice.getTitle() + " " + notice.getContent()).toLowerCase();
                    long score = keywords.stream()
                                    .mapToLong(keyword -> countOccurrences(fullText, keyword))
                                    .sum();
                    return new ScoredContent<>(notice, score);
                })
                .filter(scored -> scored.score() >= RELEVANCE_SCORE_THRESHOLD)
                .sorted(
                    Comparator.comparingLong((ScoredContent<Notice> n) -> n.score()).reversed() // 공지사항은 관련도 1순위
                              .thenComparing(n -> n.content().getCreatedAt()).reversed() // 최신순 2순위
                )
                .limit(2)
                .map(ScoredContent::content)
                .toList();

        // 4. 프롬프트에 넣을 텍스트 생성 (이하 동일)
        String postContext = rankedPosts.stream()
                .map(p -> "게시글 제목: " + p.getTitle() + "\n내용: " + p.getContent())
                .collect(Collectors.joining("\n\n"));
        String noticeContext = rankedNotices.stream()
                .map(n -> "공지사항 제목: " + n.getTitle() + "\n내용: " + n.getContent())
                .collect(Collectors.joining("\n\n"));

        String contextString = Stream.of(postContext, noticeContext)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.joining("\n\n---\n\n"));

        // 5. DTO로 변환할 출처 목록 생성 (이하 동일)
        List<AiSourceDto> sources = new ArrayList<>();
        rankedPosts.forEach(post -> sources.add(AiSourceDto.from(post)));
        rankedNotices.forEach(notice -> sources.add(AiSourceDto.from(notice)));
        
        return new RetrievedContext(contextString, sources);
    }

    // 👇 [추가] 텍스트에서 키워드 등장 횟수를 세는 헬퍼 메소드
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

    private String buildFinalPrompt(User user, Character character, String recentHistory, String context, String question) {
        String personalInfo = String.format(
                "너의 이름은 '%s'이고, %s. 말투는 '%s'를 사용해야 해. " +
                "너는 지금 '%s'님과 대화하고 있어. '%s'님은 %s %s %d학년 학생이야. " +
                "항상 '%s'님을 존중하며 대학교 동기처럼 친절하게 답변해줘.",
                character.getName(), character.getPersonality(), character.getTone(),
                user.getNickname(),
                user.getNickname(),
                user.getCampus().getSchool().getName(), 
                user.getCampus().getName(),
                user.getGrade(), 
                user.getNickname()
        );

        String historyContext = "";
        if (!recentHistory.isEmpty()) {
            historyContext = "[이전 대화 기록]\n" + recentHistory + "\n\n";
        }

        String ragContext = "";
        if (!context.isEmpty()) {
            ragContext = "반드시 아래 [참고 자료]에 있는 내용만을 바탕으로, 자료에 근거하여 답변해야 해. 너가 가지고 있는 지식을 첨가해도 되는데 정확한 정보만을 첨가해줘." +
                         "자료에 없는 내용은 모른다고 솔직하게 말해줘. 필요한 자료가 있으면 직접 요청해줘.\n\n" +
                         "[참고 자료]\n" + context + "\n\n";
        }

        return personalInfo + "\n\n" +
               historyContext +
               ragContext +
               "---\n\n" +
               "[질문]\n" + question;
    }
    
    private AiHistory saveAiHistory(User user, String question, String answer) {
        AiHistory history = AiHistory.builder().user(user).question(question).answer(answer).build();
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