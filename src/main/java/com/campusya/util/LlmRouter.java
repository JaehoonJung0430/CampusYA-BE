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
    private static final String ROUTER_MODEL = "gemini-2.5-flash-lite";

    public record RouterResult(AiRoutingResponse response, int promptTokens, int completionTokens, int totalTokens) {}

    public RouterResult classify(String question, String history, String currentContext) {
        String prompt = """
                You are a 'University Agentic Search Router' (Orchestrator).
                Your ultimate goal is to determine if the user's input requires invoking the Vector Search Tool.
                
                [DECISION LOGIC - STRICT RULES]
                
                **STEP 1: Determine 'needsSearch' (CRITICAL for DB Search)**
                - Our Internal DB contains: 1) Official Notices, 2) Community Posts, 3) Student Petitions.
                - **TRUE** (SEARCH REQUIRED): 
                  - Queries about school rules, graduation, schedules, scholarships, campus facilities.
                  - Local campus information (e.g., "학교 주변 맛집 추천해 줘").
                  - Specific classes, professors, assignments, student opinions, or hot topics.
                - **FALSE** (DO NOT SEARCH DB): 
                  - Pure general/external knowledge WITHOUT campus context (e.g., "내일 날씨", "파이썬 for문 작성법").
                  - Simple greetings or requests to summarize the [Current Document Context].
                
                **STEP 2: Select 'intents' (Search Targets)**
                - Default for every questions (graduation, rules, tips): Select BOTH [NOTICE, POST].  ** Don't select only [POST]. ** 
                - Specific Target: If user asks for "청원/불만", select ALL [NOTICE, POST, PETITION].
                
                **STEP 3: Generate 'searchQueries' (Contextual Query Rewriting - CRITICAL)**
                - Resolve ambiguities using [Conversation History] and [Current Document Context].
                - **PERSONALIZATION RULE:** For graduation, courses, or major-specific queries, you MUST prepend the user's Department (e.g., "컴퓨터공학과") from their profile.
                - Generate EXACTLY 1 HIGHLY PRECISE, standalone natural language query and put it in the array.
                - Example: User Profile "공과대학 컴퓨터공학과" + User Query "졸업요건 알려줘" -> Output: ["컴퓨터공학과 졸업요건 및 이수학점 기준"]
                
                **STEP 4: Extract 'keywords' (For Exact/GIN Match - EXTREMELY STRICT)**
                - Extract ONLY 2 to 5 highly specific Domain Nouns.
                - Exclude generic words like "신청", "기간", "방법" and the school name to ensure index accuracy.
                - MUST include the department name (e.g., "컴퓨터공학과") if the query is major-specific.
                - If needsSearch is false, return an empty array [].
                
                [Output Format]
                Must be a valid JSON matching the provided schema.
                """;

        Map<String, Schema> propertiesMap = new HashMap<>();
        propertiesMap.put("intents", Schema.builder().type(Type.Known.ARRAY).items(Schema.builder().type(Type.Known.STRING).enum_(Arrays.asList("NOTICE", "PETITION", "POST", "CHAT")).build()).build());
        propertiesMap.put("searchQueries", Schema.builder().type(Type.Known.ARRAY).items(Schema.builder().type(Type.Known.STRING).build()).build());
        propertiesMap.put("keywords", Schema.builder().type(Type.Known.ARRAY).items(Schema.builder().type(Type.Known.STRING).build()).build());
        propertiesMap.put("strategy", Schema.builder().type(Type.Known.STRING).enum_(Arrays.asList("ACCURACY", "RECENCY", "POPULAR")).build());
        propertiesMap.put("needsSearch", Schema.builder().type(Type.Known.BOOLEAN).build());

        Schema schema = Schema.builder().type(Type.Known.OBJECT).properties(propertiesMap)
                .required(Arrays.asList("intents", "searchQueries", "keywords", "strategy", "needsSearch")).build();
                
        GenerateContentConfig config = GenerateContentConfig.builder().responseMimeType("application/json").responseSchema(schema).temperature(0.0f).build();

        try {
            String fullInput = String.format("%s\n\n[Conversation History]\n%s\n\n[Current Document Context]\n%s\n\n[User Question]\n%s", prompt, (history == null || history.isEmpty()) ? "No history." : history, (currentContext == null || currentContext.isEmpty()) ? "None." : currentContext, question);

            // 라우터 시작 로깅
            if (log.isDebugEnabled()) {
                log.debug("🚦 [LlmRouter] 질문 라우팅 시작 | Question: {}", question);
            }

            // 네트워크 호출 시간 측정
            long apiCallStart = System.currentTimeMillis();
            GenerateContentResponse response = client.models.generateContent(ROUTER_MODEL, fullInput, config);
            long apiCallLatency = System.currentTimeMillis() - apiCallStart;

            // JSON 파싱 및 직렬화 오버헤드 측정
            long parseStart = System.currentTimeMillis();
            String jsonResponse = response.text().replaceAll("^```json", "").replaceAll("^```", "").trim();
            AiRoutingResponse routingResponse = objectMapper.readValue(jsonResponse, AiRoutingResponse.class);
            long parseLatency = System.currentTimeMillis() - parseStart;

            if (log.isDebugEnabled()) {
                log.debug("⏱️ [LlmRouter Latency 분리 측정] Gemini API Network: {} ms | JSON Parsing Overhead: {} ms", apiCallLatency, parseLatency);
                
                log.debug("🎯 [LlmRouter] 라우팅 결과:\n - 검색필요(needsSearch): {}\n - 대상(intents): {}\n - Vector검색어: {}\n - GIN키워드: {}", 
                        routingResponse.needsSearch(), routingResponse.intents(), routingResponse.searchQueries(), routingResponse.keywords());
            }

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
                new AiRoutingResponse(List.of(AiSearchType.CHAT), List.<String>of(), List.<String>of(), AiSearchStrategy.ACCURACY, false),
                0, 0, 0
            );
        }
    }
}