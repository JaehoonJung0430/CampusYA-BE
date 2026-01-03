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

    private static final String ROUTER_MODEL = "gemini-2.0-flash"; 

    // [수정] history 파라미터 추가
    public AiRoutingResponse classify(String question, String history) {
        String prompt = """
                You are an expert 'Context-Aware Semantic Search Router'.
                Your goal is to generate **comprehensive search keywords** for a database query.

                [Logic Rules - CRITICAL]
                1. **Aggressive Keyword Expansion (TOP PRIORITY):**
                   - **Do NOT just extract nouns from the question.**
                   - You MUST generate related **administrative terms, synonyms, and categories** that might appear in official documents.
                   - The goal is to find the document even if the user uses slang or partial terms.
                   
                   **[Examples of Mandatory Expansion]**
                   - Input: "교환학생" 
                     -> Output Keywords: ["교환학생", "교환", "방문학생", "방문", "파견", "국제교류", "자매결연", "유학", "교류", "교류학생"]
                   - Input: "휴학 하고싶어" 
                     -> Output Keywords: ["휴학", "일반휴학", "군휴학", "질병휴학", "학적", "변동"]
                   - Input: "장학금 뭐 있어?" 
                     -> Output Keywords: ["장학금", "장학", "국가장학금", "성적우수", "가계곤란", "근로", "봉사"]

                2. **Context Awareness:**
                   - If the user uses pronouns (e.g., "그거", "거기"), refer to the [Conversation History] to find the original topic and add its synonyms.

                3. **Stop Words:**
                   - Remove meaningless particles (은, 는, 이, 가, 을, 를, 하, 고, 싶, 어).

                4. **Community Search:**
                   - If 'needsSearch' is TRUE, ALWAYS include 'POST' in 'intents' to check student reviews.

                [Output Format]
                - JSON with keys: intents, keywords, strategy, needsSearch, reasoning.
                """;

        // Schema 정의 (기존과 동일)
        Map<String, Schema> propertiesMap = new HashMap<>();
        propertiesMap.put("intents", Schema.builder().type(Type.Known.ARRAY).items(Schema.builder().type(Type.Known.STRING).enum_(Arrays.asList("NOTICE", "PETITION", "POST", "CHAT")).build()).build());
        propertiesMap.put("keywords", Schema.builder().type(Type.Known.ARRAY).items(Schema.builder().type(Type.Known.STRING).build()).build());
        propertiesMap.put("strategy", Schema.builder().type(Type.Known.STRING).enum_(Arrays.asList("ACCURACY", "RECENCY", "POPULAR")).build());
        propertiesMap.put("needsSearch", Schema.builder().type(Type.Known.BOOLEAN).build());
        propertiesMap.put("reasoning", Schema.builder().type(Type.Known.STRING).build());

        Schema schema = Schema.builder()
                .type(Type.Known.OBJECT)
                .properties(propertiesMap)
                .required(Arrays.asList("intents", "keywords", "strategy", "needsSearch", "reasoning"))
                .build();

        GenerateContentConfig config = GenerateContentConfig.builder()
                .responseMimeType("application/json")
                .responseSchema(schema)
                .temperature(0.0f)
                .build();

        try {
            // [수정] 히스토리를 포함하여 질문 구성
            String fullInput = String.format(
                "%s\n\n[Conversation History]\n%s\n\n[Current User Question]\n%s",
                prompt, 
                (history == null || history.isEmpty()) ? "No history." : history, 
                question
            );

            GenerateContentResponse response = client.models.generateContent(
                    ROUTER_MODEL,
                    fullInput,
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