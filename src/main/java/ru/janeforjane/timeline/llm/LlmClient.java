package ru.janeforjane.timeline.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import ru.janeforjane.timeline.controller.dto.Branch;
import ru.janeforjane.timeline.llm.dto.ChatCompletionResponse;
import ru.janeforjane.timeline.llm.dto.LlmBranchesResponse;

@Component
public class LlmClient {

    private static final Logger log = LoggerFactory.getLogger(LlmClient.class);

    private static final String SYSTEM_PROMPT =
            "Ты — генератор дерева последствий для приложения «карта временной линии». "
                    + "Пользователь даёт одно решение и уровень дерева (0, 1, 2 или 3). "
                    + "Верни СТРОГО JSON-объект без пояснений, ровно с двумя ветками-последствиями: "
                    + "{\"branches\":[{\"consequence\":\"...\",\"next_dilemma\":\"...\"},"
                    + "{\"consequence\":\"...\",\"next_dilemma\":\"...\"}]}. "
                    + "Если уровень 3 — вместо поля next_dilemma верни поле final_summary (итог ветки). "
                    + "Никакого текста вне JSON.";

    private final LlmProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final SimpleClientHttpRequestFactory requestFactory;

    public LlmClient(LlmProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.requestFactory = new SimpleClientHttpRequestFactory();
        this.requestFactory.setConnectTimeout(properties.connectTimeout());
        this.requestFactory.setReadTimeout(properties.timeout());
        this.restClient =
                RestClient.builder()
                        .baseUrl(properties.baseUrl())
                        .requestFactory(this.requestFactory)
                        .build();
    }

    public List<Branch> generate(String decision, int level) {
        log.info("LLM call: decision provided, level={}", level);
        try {
            String raw =
                    restClient
                            .post()
                            .uri("/chat/completions")
                            .header("Authorization", "Bearer " + properties.apiKey())
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(buildChatRequest(decision, level))
                            .retrieve()
                            .body(String.class);
            return parseBranches(raw);
        } catch (LlmUnavailableException e) {
            throw e;
        } catch (Exception e) {
            log.warn("LLM недоступна: {}", e.getMessage());
            throw new LlmUnavailableException("LLM недоступна", e);
        }
    }

    List<Branch> parseBranches(String raw) {
        try {
            ChatCompletionResponse envelope =
                    objectMapper.readValue(raw, ChatCompletionResponse.class);
            String content = envelope.choices().get(0).message().content();
            LlmBranchesResponse parsed = objectMapper.readValue(content, LlmBranchesResponse.class);
            return parsed.branches();
        } catch (Exception e) {
            throw new LlmUnavailableException("Не удалось распарсить ответ LLM", e);
        }
    }

    public OptionalInt getRemainingQuota() {
        try {
            String body =
                    restClient
                            .get()
                            .uri("/limits")
                            .header("Authorization", "Bearer " + properties.apiKey())
                            .retrieve()
                            .body(String.class);
            return parseRemainingQuota(body);
        } catch (Exception e) {
            log.warn("Не удалось получить квоту LLM: {}", e.getMessage());
            return OptionalInt.empty();
        }
    }

    SimpleClientHttpRequestFactory requestFactory() {
        return requestFactory;
    }

    private OptionalInt parseRemainingQuota(String body) {
        try {
            JsonNode root = objectMapper.readTree(body);
            for (String key :
                    List.of(
                            "remaining",
                            "remaining_requests",
                            "requests_remaining",
                            "quota_remaining")) {
                JsonNode node = root.get(key);
                if (node != null && node.isInt()) {
                    return OptionalInt.of(node.intValue());
                }
            }
            return OptionalInt.empty();
        } catch (Exception e) {
            return OptionalInt.empty();
        }
    }

    private String buildChatRequest(String decision, int level) {
        try {
            Map<String, Object> request = new LinkedHashMap<>();
            request.put("model", properties.model());
            request.put(
                    "messages",
                    List.of(
                            Map.of("role", "system", "content", SYSTEM_PROMPT),
                            Map.of(
                                    "role",
                                    "user",
                                    "content",
                                    "Решение: " + decision + "\nУровень: " + level)));
            request.put("response_format", Map.of("type", "json_object"));
            return objectMapper.writeValueAsString(request);
        } catch (Exception e) {
            throw new LlmUnavailableException("Не удалось собрать запрос к LLM", e);
        }
    }
}
