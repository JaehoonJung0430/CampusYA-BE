package com.campusya.util;

import com.campusya.domain.enums.AiSearchStrategy;
import com.campusya.domain.enums.AiSearchType;
import com.campusya.dto.ai.AiRoutingResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.genai.Client;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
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

    // [모델명] 2.0 Flash (Lite 대신 일반 Flash 권장 - 더 똑똑함)
    private static final String ROUTER_MODEL = "gemini-2.0-flash-lite"; 

    public AiRoutingResponse classify(String question) {
        String prompt = """
                You are an expert 'Semantic Search Router' for a university AI assistant (CampusYA).
                Your goal is to analyze the user's question and generate optimal search parameters for the database.

                [Search Targets (intents)]
                - NOTICE: Official school announcements (Academic, Scholarship, Exchange, Events).
                - PETITION: Student complaints, suggestions, facility issues.
                - POST: Student community posts (Reviews, Tips, Lost&Found, Questions).
                - CHAT: ONLY for casual greetings (e.g., "Hi", "Hello") or self-introductions.

                [Logic Rules]
                1. **Keyword Expansion (CRITICAL):**
                   - You MUST expand the user's query into synonyms and related terms used in university contexts.
                   - Example: "교환학생" -> ["교환학생", "교환", "파견", "국제교류", "방문학생", "유학"]
                   - Example: "장학금" -> ["장학금", "장학", "국가장학금", "성적우수"]
                   - Example: "학식" -> ["학식", "식당", "메뉴", "밥"]
                2. **Community Search:**
                   - If the user is asking for information, opinions, or tips, INCLUDE 'POST' in intents.
                   - Community posts often contain practical details not found in official notices.
                3. **Stop Words:**
                   - Remove Korean particles (e.g., -은, -는, -이, -가, -을, -를).
                4. **Chat vs Search:**
                   - If the question implies ANY need for information (e.g., "When is...", "How to...", "Tell me about..."), set 'needsSearch' to TRUE and do NOT include 'CHAT'.
                   - Only set 'needsSearch' to FALSE for pure phatic expressions.

                [Output Format]
                - JSON format with keys: intents (Array), keywords (Array), strategy (Enum), needsSearch (Boolean), reasoning (String).
                """;

        // Schema 정의 (Map 방식 - SDK 1.28.0 준수)
        Map<String, Schema> propertiesMap = new HashMap<>();

        propertiesMap.put("intents", Schema.builder()
                .type(Type.Known.ARRAY)
                .items(Schema.builder()
                        .type(Type.Known.STRING)
                        .enum_(Arrays.asList("NOTICE", "PETITION", "POST", "CHAT"))
                        .build())
                .build());

        propertiesMap.put("keywords", Schema.builder()
                .type(Type.Known.ARRAY)
                .items(Schema.builder().type(Type.Known.STRING).build())
                .build());

        propertiesMap.put("strategy", Schema.builder()
                .type(Type.Known.STRING)
                .enum_(Arrays.asList("ACCURACY", "RECENCY", "POPULAR"))
                .build());

        propertiesMap.put("needsSearch", Schema.builder()
                .type(Type.Known.BOOLEAN)
                .build());

        propertiesMap.put("reasoning", Schema.builder()
                .type(Type.Known.STRING)
                .build());

        Schema schema = Schema.builder()
                .type(Type.Known.OBJECT)
                .properties(propertiesMap)
                .required(Arrays.asList("intents", "keywords", "strategy", "needsSearch", "reasoning"))
                .build();

        GenerateContentConfig config = GenerateContentConfig.builder()
                .responseMimeType("application/json")
                .responseSchema(schema)
                .temperature(0.0f) // 분석용이므로 0.0 유지
                .build();

        try {
            GenerateContentResponse response = client.models.generateContent(
                    ROUTER_MODEL,
                    prompt + "\n\nUser Question: " + question,
                    config
            );

            String jsonResponse = response.text();
            log.info("Router AI Raw Response: {}", jsonResponse);

            if (jsonResponse.startsWith("```")) {
                jsonResponse = jsonResponse.replaceAll("^```json", "").replaceAll("^```", "").trim();
            }

            return objectMapper.readValue(jsonResponse, AiRoutingResponse.class);

        } catch (Exception e) {
            log.error("Router AI Error: {}", e.getMessage());
            // 에러 시 기본값: 검색 수행, 키워드는 원본 질문으로 (안전장치)
            return new AiRoutingResponse(
                    List.of(AiSearchType.NOTICE, AiSearchType.POST), 
                    List.of(question.split(" ")), 
                    AiSearchStrategy.ACCURACY, 
                    true, 
                    "Error fallback: " + e.getMessage()
            );
        }
    }
}