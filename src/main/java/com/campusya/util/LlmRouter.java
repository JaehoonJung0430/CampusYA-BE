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

    private static final String ROUTER_MODEL = "gemini-2.0-flash-lite";

    public AiRoutingResponse classify(String question) {
        String prompt = """
                You are the 'Intent Classifier'.
                Analyze the user's question and determine the search strategy.
                
                [Output Rules]
                - JSON format with keys: intents, keywords, strategy, needsSearch, reasoning.
                """;

        // [수정] Schema.Builder의 properties(Map<String, Schema>) 사용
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

        // Schema 생성
        Schema schema = Schema.builder()
                .type(Type.Known.OBJECT)
                .properties(propertiesMap) // [핵심] Map 주입
                .required(Arrays.asList("intents", "keywords", "strategy", "needsSearch", "reasoning"))
                .build();

        GenerateContentConfig config = GenerateContentConfig.builder()
                .responseMimeType("application/json")
                .responseSchema(schema)
                .temperature(0.0f)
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
            return new AiRoutingResponse(List.of(AiSearchType.CHAT), List.of(), AiSearchStrategy.ACCURACY, false, "Error: " + e.getMessage());
        }
    }
}