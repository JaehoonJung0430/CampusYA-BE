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
                You are a 'University Agentic Search Router' (Orchestrator).
                Your ultimate goal is to determine if the user's input requires invoking the Vector Search Tool.
                
                [DECISION LOGIC - STRICT RULES]
                
                **STEP 1: Determine 'needsSearch' (CRITICAL)**
                - **FALSE** (DO NOT SEARCH) if the user input is:
                  1. A simple greeting, pleasantry, or emotional outburst (e.g., "안녕", "고마워", "어쩌라고", "아오", "배고파").
                  2. A purely conversational statement not asking for specific university facts.
                  3. A request to summarize the [Current Document] without needing external data.
                - **TRUE** (SEARCH REQUIRED) ONLY if the user explicitly asks for official rules, schedules, community posts, or specific factual information.
                
                **STEP 2: Select 'intents' (Search Targets)**
                - If needsSearch is false, set intents to ["CHAT"].
                - If needsSearch is true:
                  - Rules/Schedules/Notices -> [NOTICE, POST]
                  - Complaints/Opinions -> [PETITION, POST]
                  - Default/General Info -> [POST]
                
                **STEP 3: Generate 'searchQueries'**
                - If needsSearch is false, set this to an empty array [].
                - If needsSearch is true, generate 1 to 5 HIGHLY PRECISE, natural language queries for Vector DB.
                - Substitute ambiguous pronouns based on [Current Document].
                - DO NOT generate abstract queries like "무슨 일이 있었는지". Use concrete nouns.
                - Expand key domain terms with synonyms and related expressions when generating searchQueries.
                (e.g., "교환학생" → "방문학생", "자매대학", "Outbound")
                - Include multiple variations across queries to improve recall.
                
                [Output Format]
                Must be a valid JSON matching the provided schema.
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
            // 에러 발생 시, 환각 검색을 막기 위해 안전하게 검색을 끄고(needsSearch=false) CHAT 모드로 폴백
            return new RouterResult(
                new AiRoutingResponse(List.of(AiSearchType.CHAT), List.of(), AiSearchStrategy.ACCURACY, false, "Fallback due to error"),
                0, 0, 0
            );
        }
    }
}