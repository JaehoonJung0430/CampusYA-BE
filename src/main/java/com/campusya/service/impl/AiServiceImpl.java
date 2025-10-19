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
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Transactional
public class AiServiceImpl implements AiService {

    private final UserRepository userRepository;
    private final PostRepository postRepository;
    private final NoticeRepository noticeRepository;
    private final AiHistoryRepository aiHistoryRepository;
    private final AiUsageLogRepository aiUsageLogRepository;
    private final CharacterRepository characterRepository;
    private final RestTemplate restTemplate; // 👈 RestTemplate 주입

    @Value("${ai.google.api-key}")
    private String apiKey;

    @Value("${ai.google.chat.model-name}")
    private String modelName;

    @Override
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

        // --- 👇 RestTemplate을 사용한 직접 HTTP 요청 로직 ---
        String apiUrl = "https://generativelanguage.googleapis.com/v1beta/models/" + modelName + ":generateContent?key=" + apiKey;

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        // 공식 문서와 블로그 글에서 본 요청 본문(body) 구조
        Map<String, Object> requestBody = Map.of(
            "contents", List.of(Map.of(
                "parts", List.of(Map.of("text", finalPrompt))
            ))
        );

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);

        // Map 타입으로 JSON 응답을 받음
        Map<String, Object> responseBody = restTemplate.postForObject(apiUrl, entity, Map.class);
        String answer = extractAnswerFromResponse(responseBody);
        // --- 로직 종료 ---

        AiHistory savedHistory = saveAiHistory(user, dto.question(), answer);
        logTokenUsage(user, savedHistory, finalPrompt, answer);

        return AiAskResponseDto.builder()
                .aiHistoryId(savedHistory.getId())
                .answer(answer)
                .build();
    }

    // JSON 응답에서 안전하게 텍스트를 추출하는 헬퍼 메소드
    private String extractAnswerFromResponse(Map<String, Object> responseBody) {
        if (responseBody == null) {
            return "AI 응답을 받지 못했습니다.";
        }
        try {
            List<Map<String, Object>> candidates = (List<Map<String, Object>>) responseBody.get("candidates");
            if (candidates == null || candidates.isEmpty()) {
                // 안전 모드 등에 의해 답변이 거부된 경우
                return "AI가 답변 생성을 거부했습니다. 질문을 수정하여 다시 시도해주세요. (Safety Block)";
            }
            Map<String, Object> content = (Map<String, Object>) candidates.get(0).get("content");
            List<Map<String, Object>> parts = (List<Map<String, Object>>) content.get("parts");
            return (String) parts.get(0).get("text");
        } catch (Exception e) {
            return "AI 응답을 처리하는 중 오류가 발생했습니다: " + responseBody;
        }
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
                "항상 '%s'님을 존중하며 선배처럼 친절하게 답변해줘.",
                character.getName(), character.getPersonality(), character.getTone(),
                user.getNickname(), user.getNickname(), user.getCampus().getName(),
                (LocalDate.now().getYear() - user.getEntranceYear() + 1), user.getNickname()
        );
        if (context.isEmpty()) {
            return personalInfo + "\n\n---\n\n" + question;
        }
        return personalInfo + "\n\n" +
                "반드시 아래 [참고 자료]에 있는 내용만을 바탕으로, 자료에 근거하여 답변해야 해. " +
                "자료에 없는 내용은 모른다고 솔직하게 말해줘.\n\n" +
                "[참고 자료]\n" + context + "\n\n---\n\n[질문]\n" + question;
    }
    private AiHistory saveAiHistory(User user, String question, String answer) {
        AiHistory history = AiHistory.builder().user(user).question(question).answer(answer).build();
        return aiHistoryRepository.save(history);
    }
    private void logTokenUsage(User user, AiHistory history, String prompt, String answer) {
        int promptTokens = prompt.length() / 2;
        int completionTokens = answer.length() / 2;
        AiUsageLog usageLog = AiUsageLog.builder().user(user).aiHistory(history).promptTokens(promptTokens)
                .completionTokens(completionTokens).totalTokens(promptTokens + completionTokens).build();
        aiUsageLogRepository.save(usageLog);
    }
}