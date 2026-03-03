package com.campusya.util;

import com.campusya.domain.enums.AiSearchStrategy;
import com.campusya.domain.enums.AiSearchType;
import com.campusya.dto.ai.AiRoutingResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.genai.Client;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.GenerateContentResponseUsageMetadata; // 👈 수정됨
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
    
    // 👇 [최적화] 라우팅 태스크는 빠르고 저렴한 flash-lite 사용
    private static final String ROUTER_MODEL = "gemini-2.0-flash-lite";

    public record RouterResult(AiRoutingResponse response, int promptTokens, int completionTokens, int totalTokens) {}

    public RouterResult classify(String question, String history, String currentContext) {
        String prompt = """
                You are a 'University Context-Aware Search Agent'.
                Your goal is to analyze the user's question, conversation history, and **currently viewed document** to determine search intent and generate precise keywords.

                [INPUT DATA]
                1. **Conversation History:** Past interactions.
                2. **Current Document:** The specific post/notice the user is currently looking at (Title, Content).
                3. **User Question:** The immediate query.

                [DECISION LOGIC - STEP BY STEP]

                **STEP 1: Determine 'needsSearch' (Boolean)**
                - **FALSE** if:
                  - The user asks for summarization, translation, or reformatting of the [Current Document] or [History].
                  - The question is purely conversational.
                  - The question asks for PURELY GENERAL knowledge unrelated to this university's specific data.
                - **TRUE** if:
                  - The user asks for information regarding the university, student life, academics, or facilities.
                  - The user asks for **COMPARISONS** with external entities -> **Search is required.**

                **STEP 2: De-reference Pronouns (Context Injection)**
                - If the question contains "이 교수님", "여기", "그거":
                  - Look at [Current Document] to find the specific entity.
                  - **MANDATORY:** Add the specific entity name to 'keywords'.

                [CRITICAL RULES - STRICTLY FOLLOW]
                1. **Ban Generic/Functional Nouns (NOISE CONTROL - VERY IMPORTANT):**
                   - **NEVER** output functional words like "신청"(Apply), "기한"(Deadline), "날짜"(Date), "접수"(Receipt), "방법"(Method), "안내"(Guide), "공지"(Notice), "언제"(When), **"후기"(Review)**, **"반응"(Reaction)**, **"평가"(Evaluation)**.
                   - **REASON:** These words appear in almost ALL documents or are too generic. Including them dilutes the search results (FTS) and hides the core topic.
                   - **ONLY** extract the **CORE SUBJECT** (e.g., "교직과정", "장학금", "졸업요건").
                   - *Bad Example:* ["교직과정", "신청", "기한"] -> Returns irrelevant posts about "locker application deadline".
                   - *Good Example:* ["교직과정", "교원자격", "교직설명회"] -> Returns exact matches.

                2. **Administrative Term Mapping & Synonym Expansion (Precision):**
                   - **Goal:** Increase recall by adding synonyms or related official terms instead of functional verbs.
                   - "교환학생" -> ["교환학생", "교류수학", "파견학생", "방문학생", "7+1", "자매결연"] (Related programs)
                   - "교직이수" -> ["교직과정", "교원자격", "교직설명회"]
                   - "휴학" -> ["휴학", "일반휴학", "군휴학", "질병휴학"]
                   - "정통집 후기" -> ["정통집", "돼지김치구이"] (Related food/category)

                **STEP 4: Select 'intents' (Search Targets) - [IMPORTANT UPDATE]**
                - **Rule 1 (Specific Source Request):** If the user EXPLICITLY asks for a specific source.
                  - "공지사항에서 찾아줘" -> ["NOTICE"]
                  - "청원 있어?" -> ["PETITION"]
                  - "게시판 후기 보여줘" -> ["POST"]

                - **Rule 2 (Complaints & Consensus):** If the user expresses complaints or problems:
                  - **Output: ["PETITION", "POST"]**

                - **Rule 3 (Deadlines & Schedules):** If the user asks "When is...", "Deadline for...", "Schedule" (e.g., "신청 기한 언제야?"):
                  - **MUST INCLUDE 'NOTICE'**: Official dates are in notices.
                  - **MUST INCLUDE 'POST'**: Students often share/discuss deadlines.
                  - -> **Output: ["NOTICE", "POST"]**

                - **Rule 4 (General Info):** If the user asks for "info", "tips", "how to":
                  - -> **Output: ["NOTICE", "POST"]**

                - **Rule 5 (Default):** If unsure, **ALWAYS include 'POST'**.

                [Output Format]
                - JSON with keys: intents, keywords, strategy, needsSearch, reasoning.
                """;

        Map<String, Schema> propertiesMap = new HashMap<>();
        propertiesMap.put("intents", Schema.builder().type(Type.Known.ARRAY).items(Schema.builder().type(Type.Known.STRING).enum_(Arrays.asList("NOTICE", "PETITION", "POST", "CHAT")).build()).build());
        propertiesMap.put("keywords", Schema.builder().type(Type.Known.ARRAY).items(Schema.builder().type(Type.Known.STRING).build()).build());
        propertiesMap.put("strategy", Schema.builder().type(Type.Known.STRING).enum_(Arrays.asList("ACCURACY", "RECENCY", "POPULAR")).build());
        propertiesMap.put("needsSearch", Schema.builder().type(Type.Known.BOOLEAN).build());
        propertiesMap.put("reasoning", Schema.builder().type(Type.Known.STRING).build());

        Schema schema = Schema.builder().type(Type.Known.OBJECT).properties(propertiesMap).required(Arrays.asList("intents", "keywords", "strategy", "needsSearch", "reasoning")).build();
        GenerateContentConfig config = GenerateContentConfig.builder().responseMimeType("application/json").responseSchema(schema).temperature(0.0f).build();

        try {
            String fullInput = String.format("%s\n\n[Conversation History]\n%s\n\n[Current Document Context]\n%s\n\n[User Question]\n%s", prompt, (history == null || history.isEmpty()) ? "No history." : history, (currentContext == null || currentContext.isEmpty()) ? "None." : currentContext, question);

            GenerateContentResponse response = client.models.generateContent(ROUTER_MODEL, fullInput, config);
            String jsonResponse = response.text().replaceAll("^```json", "").replaceAll("^```", "").trim();
            AiRoutingResponse routingResponse = objectMapper.readValue(jsonResponse, AiRoutingResponse.class);

            int pTokens = 0, cTokens = 0, tTokens = 0;
            if (response.usageMetadata().isPresent()) {
                // 👇 [수정됨] 정확한 클래스명 매핑 및 candidatesTokenCount 사용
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