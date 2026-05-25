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
                - Our Internal DB contains: 1) Official Notices, 2) Community Posts (Free board, Department board, Restaurant board, etc.), 3) Student Petitions.
                - **TRUE** (SEARCH REQUIRED): 
                  - Queries about school rules, graduation, schedules, scholarships, or campus facilities.
                  - Queries asking for local campus information (e.g., "학교 주변 맛집 추천해 줘").
                  - Queries explicitly asking about specific classes, professors, or assignments.
                  - Queries asking for student opinions or recent hot topics in the community.
                - **FALSE** (DO NOT SEARCH DB): 
                  - Pure general/external knowledge WITHOUT campus context (e.g., "내일 서울 날씨", "파이썬 for문 작성법").
                  - Simple greetings or requests to summarize the [Current Document].
                
                **STEP 2: Select 'intents' (Search Targets)**
                - 🚨 BASIC RULE: For ANY factual questions (graduation, rules, tips), you MUST ALWAYS select BOTH [NOTICE, POST].
                - EXCEPTION 1: If the user explicitly asks for "공지사항", select ONLY [NOTICE].
                - EXCEPTION 2: If the user expresses complaints or asks about petitions, select ALL [NOTICE, POST, PETITION].
                - EXCEPTION 3: If the user asks for restaurant recommendations or community opinions, select ONLY [POST].
                
                **STEP 3: Generate 'searchQueries' (Contextual Query Rewriting - CRITICAL)**
                - DO NOT use the user's raw input if it contains pronouns (it, that, he) or implicit references (like "what about my department?").
                - You MUST read the [Conversation History] and [Current Document Context] to resolve any ambiguities.
                - 🚨 **NO SCHOOL NAME RULE:** DO NOT include the school/university name in searchQueries. Our database is already automatically scoped to the user's campus.
                - 🚨 **PERSONALIZATION RULE:** If the user asks about graduation requirements (졸업요건), curriculum (수강신청), or major-specific scholarships, you **MUST** include the user's College and Department (e.g., "컴퓨터공학과") from their profile.
                - Generate 1 to 3 HIGHLY PRECISE, standalone natural language queries.
                - Example 1: 
                  - History: "What are the requirements for scholarships?"
                  - User Query: "Are there any specific to my major?"
                  - Output searchQueries: ["컴퓨터공학과 전공 장학금 신청 요건 및 종류"]
                - Example 2: 
                  - User Profile: "공과대학 컴퓨터공학과"
                  - User Query: "졸업요건 어떻게 채워?"
                  - Output searchQueries: ["컴퓨터공학과 졸업요건 및 이수학점 안내"]
                
                **STEP 4: Extract 'keywords' (For Exact/GIN Match - EXTREMELY STRICT)**
                - 🚨 DO NOT extract common generic verbs/nouns like "신청", "기간", "기한", "방법", "학기", "정보", "관련". These words dilute the GIN index accuracy.
                - 🚨 **NO SCHOOL NAME RULE:** DO NOT include the school name in keywords.
                - 🚨 **DEPARTMENT INCLUSION:** If the query is major-specific (like graduation), you MUST include the department name (e.g., "컴퓨터공학과", "공과대학") as a keyword.
                - Extract ONLY 2 to 5 highly specific Domain Nouns or their Synonyms.
                - Actively EXPAND with university-specific synonyms.
                - If needsSearch is false, set this to an empty array [].
                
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

            // 👇 [신규 추가] 라우터 시작 로깅 (DEBUG 레벨로 설정하여 배포 시 자동 숨김 처리)
            if (log.isDebugEnabled()) {
                log.debug("🚦 [LlmRouter] 질문 라우팅 시작 | Question: {}", question);
            }

            GenerateContentResponse response = client.models.generateContent(ROUTER_MODEL, fullInput, config);
            String jsonResponse = response.text().replaceAll("^```json", "").replaceAll("^```", "").trim();
            AiRoutingResponse routingResponse = objectMapper.readValue(jsonResponse, AiRoutingResponse.class);

            // 👇 [신규 추가] AI가 어떤 검색 쿼리와 키워드를 뽑았는지 상세 로깅
            if (log.isDebugEnabled()) {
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