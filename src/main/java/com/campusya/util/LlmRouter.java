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

    public AiRoutingResponse classify(String question, String history) {
        // [프롬프트 수정] : "교류" 같은 노이즈는 막되, "교류학생" 같은 유효 키워드는 적극 허용
        String prompt = """
                You are a 'University Administrative Term Mapper'.
                Your goal is to convert user questions into **precise official administrative terms** and **commonly used compound synonyms** for database search.

                [CRITICAL RULES - STRICTLY FOLLOW]
                1. **Ban Single/Generic Nouns (NOISE CONTROL):**
                   - NEVER output single generic nouns like "교류"(Exchange), "방문"(Visit), "신청"(Apply), "학생"(Student), "과정"(Process).
                   - **REASON:** searching for "교류" brings up irrelevant results like "학점교류(졸업요건)".
                   - **EXCEPTION:** If the word itself is a specific official term (e.g., "휴학", "복학", "전과"), keep it.

                2. **Maximize Compound Nouns (EXPANSION STRATEGY):**
                   - Generate as many **related compound nouns** as possible.
                   - "교환학생" -> ["교환학생", "교류학생", "교류수학", "파견학생", "방문학생", "국제교류", "자매결연", "수학안내", "7+1"]
                   - "교직이수" -> ["교직과정", "교직이수", "교원자격", "교직설명회", "교직복수전공"]
                   - "휴학" -> ["휴학", "일반휴학", "군휴학", "질병휴학", "가사휴학", "휴학신청"]
                   - "장학금" -> ["장학금", "국가장학금", "성적장학금", "근로장학", "장학생", "가계곤란"]

                3. **Context Awareness:**
                   - If the question contains pronouns (e.g., "그거", "거기"), refer to the [Conversation History] to identify the specific administrative topic.

                4. **Search Intent:**
                   - If the question requires factual data (dates, requirements, notices), set 'needsSearch' to TRUE.
                   - If 'needsSearch' is TRUE, include 'NOTICE' (official) and 'POST' (student reviews).

                [Output Format]
                - JSON with keys: intents, keywords, strategy, needsSearch, reasoning.
                """;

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
                    List.of(question), 
                    AiSearchStrategy.ACCURACY, 
                    true, 
                    "Error fallback: " + e.getMessage()
            );
        }
    }
}