package com.campusya.util;

import com.campusya.domain.enums.AiSearchStrategy;
import com.campusya.domain.enums.AiSearchType;
import com.campusya.dto.ai.AiRoutingResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.genai.Client;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.GenerateContentResponseUsageMetadata;
import com.google.genai.types.Schema;
import com.google.genai.types.Type;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

@Slf4j
@Component
@RequiredArgsConstructor
public class LlmRouter {

    private final Client client;
    private final ObjectMapper objectMapper;
    private static final String ROUTER_MODEL = "gemini-2.0-flash-lite";

    public record RouterResult(AiRoutingResponse response, int promptTokens, int completionTokens, int totalTokens) {}

    public RouterResult classify(String question, String history, String currentContext) {
        String prompt = """
                You are a 'University Agentic Search Router'.
                Your goal is to analyze the user's question, conversation history, and currently viewed document to determine search intent and generate PRECISE SUB-QUERIES for a Vector DB.

                [INPUT DATA]
                1. **Conversation History:** Past interactions.
                2. **Current Document:** The specific post/notice the user is currently looking at.
                3. **User Question:** The immediate query.

                [DECISION LOGIC - STEP BY STEP]

                **STEP 1: Determine 'needsSearch' (Boolean)**
                - **FALSE** if: The question is purely conversational, or asks for summarization of [Current Document].
                - **TRUE** if: The user asks for ANY official, community, or factual information regarding the university.

                **STEP 2: Select 'intents' (Search Targets)**
                - Rule 1: Specific request ("공지에서 찾아줘" -> NOTICE, "청원 볼래" -> PETITION).
                - Rule 2: Complaints/Problems -> [PETITION, POST]
                - Rule 3: Deadlines/Schedules/Rules -> [NOTICE, POST]
                - Rule 4: Default/Unsure -> [POST]

                **STEP 3: Generate Agentic Sub-queries ('searchQueries') - 🔴 [NEW & CRITICAL]**
                - DO NOT extract single words. Generate 1 to 3 independent, natural language search queries to fully cover the user's intent.
                - Substitute pronouns ("이 교수님", "여기") with specific names from the [Current Document].
                - Remove functional/action verbs ("알려줘", "방법", "안내", "언제") as they pollute Vector Search.
                - *Bad Example:* ["장학금", "신청"]
                - *Good Example:* ["교내 장학금 신청 자격", "국가 장학금 소득분위 기준"]
                - *Good Example 2:* ["홍길동 교수님 데이터베이스 평가", "정통집 돼지김치구이 후기"]
                - Output these queries in the 'searchQueries' array.

                [Output Format]
                - JSON with keys: intents, searchQueries, strategy, needsSearch, reasoning.
                """;

        Map<String, Schema> propertiesMap = new HashMap<>();
        propertiesMap.put("intents", Schema.builder().type(Type.Known.ARRAY).items(Schema.builder().type(Type.Known.STRING).enum_(Arrays.asList("NOTICE", "PETITION", "POST", "CHAT")).build()).build());
        propertiesMap.put("searchQueries", Schema.builder().type(Type.Known.ARRAY).items(Schema.builder().type(Type.Known.STRING).build()).build());
        propertiesMap.put("strategy", Schema.builder().type(Type.Known.STRING).enum_(Arrays.asList("ACCURACY", "RECENCY", "POPULAR")).build());
        propertiesMap.put("needsSearch", Schema.builder().type(Type.Known.BOOLEAN).build());
        propertiesMap.put("reasoning", Schema.builder().type(Type.Known.STRING).build());

        Schema schema = Schema.builder().type(Type.Known.OBJECT).properties(propertiesMap).required(Arrays.asList("intents", "searchQueries", "strategy", "needsSearch", "reasoning")).build();
        GenerateContentConfig config = GenerateContentConfig.builder().responseMimeType("application/json").responseSchema(schema).temperature(0.0f).build();

        try {
            String fullInput = String.format("%s\n\n[Conversation History]\n%s\n\n[Current Document Context]\n%s\n\n[User Question]\n%s", prompt, (history == null || history.isEmpty()) ? "No history." : history, (currentContext == null || currentContext.isEmpty()) ? "None." : currentContext, question);

            GenerateContentResponse response = client.models.generateContent(ROUTER_MODEL, fullInput, config);
            String jsonResponse = response.text().replaceAll("^```json", "").replaceAll("^```", "").trim();
            AiRoutingResponse routingResponse = objectMapper.readValue(jsonResponse, AiRoutingResponse.class);

            // TODO: [운영 배포 시 주석 처리] AI가 찢어낸 서브 쿼리(searchQueries)가 잘 나오는지 확인하기 위한 디버깅 로그
            log.info("🎯 [Agentic Router Result] Parsed JSON: {}", jsonResponse);

            int pTokens = 0, cTokens = 0, tTokens = 0;
            if (response.usageMetadata().isPresent()) {
                GenerateContentResponseUsageMetadata meta = response.usageMetadata().get();
                pTokens = meta.promptTokenCount().orElse(0);
                cTokens = meta.candidatesTokenCount().orElse(0);
                tTokens = meta.totalTokenCount().orElse(0);
            }

            return new RouterResult(routingResponse, pTokens, cTokens, tTokens);

        } catch (Exception e) {
            log.error("Router AI Error: {}", e.getMessage());
            return new RouterResult(
                new AiRoutingResponse(List.of(AiSearchType.NOTICE, AiSearchType.POST), List.of(question), AiSearchStrategy.ACCURACY, true, "Error"),
                0, 0, 0
            );
        }
    }
}