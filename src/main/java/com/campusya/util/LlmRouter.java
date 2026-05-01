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
                
                **STEP 1: Determine 'needsSearch' (CRITICAL)**
                - **FALSE** (DO NOT SEARCH) if the user input is a simple greeting or a request to summarize the [Current Document] without needing external data.
                - **TRUE** (SEARCH REQUIRED) ONLY if the user explicitly asks for official rules, schedules, community posts, or specific factual information.
                
                **STEP 2: Select 'intents' (Search Targets)**
                - 🚨 BASIC RULE: For ANY factual questions (scholarships, schedules, rules, tips), you MUST ALWAYS select BOTH [NOTICE, POST]. Do not select just one.
                - EXCEPTION 1: If the user explicitly asks for "공지사항" or "official notices", select ONLY [NOTICE].
                - EXCEPTION 2: If the user expresses complaints, suggests improvements, or asks about campus issues/petitions, you MUST select ALL [NOTICE, POST, PETITION].
                
                **STEP 3: Generate 'searchQueries' (For Vector/Semantic Search)**
                - Generate 1 to 3 HIGHLY PRECISE, natural language queries for Vector DB.
                
                **STEP 4: Extract 'keywords' (For Exact/GIN Match - EXTREMELY STRICT)**
                - 🚨 DO NOT extract common generic verbs/nouns like "신청", "기간", "기한", "방법", "학기", "정보", "관련". These words dilute the GIN index accuracy.
                - Extract ONLY 2 to 5 highly specific Domain Nouns or their Synonyms.
                - Actively EXPAND with university-specific synonyms.
                - (Example: If user asks about "교환학생", you MUST include ["교환학생", "자매대학", "파견", "outbound", "교류학생", "Inbound"]).
                - If the user asks about "장학금", include ["장학금", "장학생"].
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
        propertiesMap.put("reasoning", Schema.builder().type(Type.Known.STRING).build());

        Schema schema = Schema.builder().type(Type.Known.OBJECT).properties(propertiesMap)
                .required(Arrays.asList("intents", "searchQueries", "keywords", "strategy", "needsSearch", "reasoning")).build();
        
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
                log.debug("🎯 [LlmRouter] 라우팅 결과:\n - 검색필요(needsSearch): {}\n - 대상(intents): {}\n - Vector검색어: {}\n - GIN키워드: {}\n - 판단이유: {}", 
                        routingResponse.needsSearch(), routingResponse.intents(), routingResponse.searchQueries(), routingResponse.keywords(), routingResponse.reasoning());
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
                new AiRoutingResponse(List.of(AiSearchType.CHAT), List.of(), List.of(), AiSearchStrategy.ACCURACY, false, "Fallback due to error"),
                0, 0, 0
            );
        }
    }
}