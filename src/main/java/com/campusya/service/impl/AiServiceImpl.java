package com.campusya.service.impl;

import com.campusya.domain.ai.AiHistory;
import com.campusya.domain.ai.AiUsageLog;
import com.campusya.domain.board.post.Post;
import com.campusya.domain.character.Character;
import com.campusya.domain.notice.Notice;
import com.campusya.domain.user.User;
import com.campusya.dto.ai.AiAskRequestDto;
import com.campusya.dto.ai.AiAskResponseDto;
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
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.campusya.dto.ai.AiHistoryResponseDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AiServiceImpl implements AiService {

    private final UserRepository userRepository;
    private final PostRepository postRepository;
    private final NoticeRepository noticeRepository;
    private final AiHistoryRepository aiHistoryRepository;
    private final AiUsageLogRepository aiUsageLogRepository;
    private final CharacterRepository characterRepository;
    private final Client geminiClient;

    @Value("${ai.google.chat.model-name}")
    private String modelName;

    @Override
    @Transactional
    public AiAskResponseDto askAi(AiAskRequestDto dto) {
        User user = getCurrentUser();
        Character character = characterRepository.findFirstByCampusIdOrderByIdAsc(user.getCampus().getId())
                .orElseThrow(() -> new IllegalStateException("해당 캠퍼스의 캐릭터 정보를 찾을 수 없습니다."));

        checkTokenLimit(user);

        String context = "";
        if (dto.searchInternalData() != null && dto.searchInternalData()) {
            context = retrieveAndRankContext(dto.question());
        }

        String finalPrompt = buildFinalPrompt(user, character, context, dto.question());

        GenerateContentConfig generationConfig = GenerateContentConfig.builder()
                .maxOutputTokens(4096)
                .build();

        GenerateContentResponse response = geminiClient.models.generateContent(modelName, finalPrompt, generationConfig);
        String answer = response.text();

        AiHistory savedHistory = saveAiHistory(user, dto.question(), answer);

        // Optional에서 내용물을 꺼내서 전달합니다. 없으면 null을 전달합니다.
        logTokenUsage(user, savedHistory, response.usageMetadata().orElse(null));

        return AiAskResponseDto.builder()
                .aiHistoryId(savedHistory.getId())
                .answer(answer)
                .build();
    }

    @Override
    public Page<AiHistoryResponseDto> getAiHistory(Pageable pageable) {
        // 1. 현재 로그인한 사용자 정보 조회
        User user = getCurrentUser();

        // 2. Repository를 사용해 DB에서 AI 대화 이력 페이지를 조회
        return aiHistoryRepository.findAllByUserOrderByCreatedAtDesc(user, pageable)
                .map(AiHistoryResponseDto::from); // 각 AiHistory를 AiHistoryResponseDto로 변환
    }

    // --- (Helper Methods) ---

    // logTokenUsage 메소드의 파라미터 타입을 정확한 클래스 이름으로 맞춥니다.
    private void logTokenUsage(User user, AiHistory history, GenerateContentResponseUsageMetadata usageMetadata) {
        int promptTokens = 0;
        int completionTokens = 0;
        int totalTokens = 0;

        if (usageMetadata != null) {
            // 👇 [최종 수정] Optional<Integer>에서 값을 꺼내고, 없으면 0을 사용합니다.
            // get...() 접두사가 없는 올바른 메소드 이름을 사용합니다.
            promptTokens = usageMetadata.promptTokenCount().orElse(0);
            completionTokens = usageMetadata.candidatesTokenCount().orElse(0);
            totalTokens = usageMetadata.totalTokenCount().orElse(0);
        }

        AiUsageLog usageLog = AiUsageLog.builder()
                .user(user).aiHistory(history).promptTokens(promptTokens)
                .completionTokens(completionTokens).totalTokens(totalTokens).build();
        aiUsageLogRepository.save(usageLog);
    }
    
    // --- (이하 다른 Helper Methods는 이전과 동일) ---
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
    private String retrieveAndRankContext(String question) {
        List<Post> posts = postRepository.findByKeyword(question);
        List<Notice> notices = noticeRepository.findByKeyword(question);
        String postContext = posts.stream()
                .sorted(Comparator.comparing(Post::getLikeCount).thenComparing(Post::getCreatedAt).reversed())
                .limit(3).map(p -> "게시글 제목: " + p.getTitle() + "\n내용: " + p.getContent())
                .collect(Collectors.joining("\n\n"));
        String noticeContext = notices.stream()
                .sorted(Comparator.comparing(Notice::getCreatedAt).reversed())
                .limit(2).map(n -> "공지사항 제목: " + n.getTitle() + "\n내용: " + n.getContent())
                .collect(Collectors.joining("\n\n"));
        return Stream.of(postContext, noticeContext).filter(s -> !s.isEmpty()).collect(Collectors.joining("\n\n---\n\n"));
    }
    private String buildFinalPrompt(User user, Character character, String context, String question) {
        String personalInfo = String.format(
                "너의 이름은 '%s'이고, %s. 말투는 '%s'를 사용해야 해. " +
                "너는 지금 '%s'님과 대화하고 있어. '%s'님은 %s %d학년 학생이야. " +
                "항상 '%s'님을 존중하며 대학 동기처럼 친절하게 답변해줘.",
                character.getName(), character.getPersonality(), character.getTone(),
                user.getNickname(), user.getNickname(), user.getCampus().getName(),
                user.getGrade(), user.getNickname()
        );
        if (context.isEmpty()) {
            return personalInfo + "\n\n---\n\n" + question;
        }
        return personalInfo + "\n\n" +
                "반드시 아래 [참고 자료]에 있는 내용만을 바탕으로, 자료에 근거하여 답변해야 해. " +
                "자료에 없는 내용은 모른다고 솔직하게 말해줘.필요한 범위나 자료는 직접 요청해도 돼.\n\n" +
                "[참고 자료]\n" + context + "\n\n---\n\n[질문]\n" + question;
    }
    private AiHistory saveAiHistory(User user, String question, String answer) {
        AiHistory history = AiHistory.builder().user(user).question(question).answer(answer).build();
        return aiHistoryRepository.save(history);
    }
}