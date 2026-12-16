package ru.janeforjane.timeline.llm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.lang.reflect.Field;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import ru.janeforjane.timeline.controller.dto.Branch;

class LlmClientTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private LlmClient client() {
        LlmProperties props =
                new LlmProperties(
                        "key",
                        "https://api.neuraldeep.ru/v1",
                        "qwen3.6-35b-a3b",
                        Duration.ofSeconds(30),
                        Duration.ofSeconds(5),
                        50);
        return new LlmClient(props, MAPPER);
    }

    private static String envelope(String content) throws Exception {
        return "{\"choices\":[{\"message\":{\"content\":"
                + MAPPER.writeValueAsString(content)
                + "}}]}";
    }

    @Test
    void should_parse_branches_with_snake_case_when_content_valid() throws Exception {
        LlmClient client = client();
        String raw = envelope("{\"branches\":[{\"consequence\":\"A\",\"next_dilemma\":\"B\"}]}");

        List<Branch> branches = client.parseBranches(raw);

        assertEquals(1, branches.size());
        assertEquals("A", branches.get(0).consequence());
        assertEquals("B", branches.get(0).nextDilemma());
    }

    @Test
    void should_parse_final_summary_when_level_three_branch() throws Exception {
        LlmClient client = client();
        String raw =
                envelope(
                        "{\"branches\":[{\"consequence\":\"Итог\",\"final_summary\":\"Финальный итог\"}]}");

        List<Branch> branches = client.parseBranches(raw);

        assertEquals(1, branches.size());
        assertEquals("Итог", branches.get(0).consequence());
        assertEquals("Финальный итог", branches.get(0).finalSummary());
        assertNull(branches.get(0).nextDilemma());
    }

    @Test
    void should_ignore_reasoning_content_when_present() throws Exception {
        LlmClient client = client();
        String raw =
                "{\"choices\":[{\"message\":{\"reasoning_content\":\"думаю...\",\"content\":"
                        + MAPPER.writeValueAsString("{\"branches\":[{\"consequence\":\"A\"}]}")
                        + "}}]}";

        List<Branch> branches = client.parseBranches(raw);

        assertEquals("A", branches.get(0).consequence());
    }

    @Test
    void should_throw_llm_unavailable_when_content_unparsable() throws Exception {
        LlmClient client = client();

        assertThrows(
                LlmUnavailableException.class, () -> client.parseBranches(envelope("not json")));
    }

    @Test
    void should_configure_timeouts_when_client_built() throws Exception {
        LlmClient client = client();

        SimpleClientHttpRequestFactory factory = client.requestFactory();
        assertTrue(readTimeoutMillis(factory) > 0);
        assertTrue(connectTimeoutMillis(factory) > 0);
    }

    private static int readTimeoutMillis(SimpleClientHttpRequestFactory factory) throws Exception {
        Field field = SimpleClientHttpRequestFactory.class.getDeclaredField("readTimeout");
        field.setAccessible(true);
        return (int) field.get(factory);
    }

    private static int connectTimeoutMillis(SimpleClientHttpRequestFactory factory)
            throws Exception {
        Field field = SimpleClientHttpRequestFactory.class.getDeclaredField("connectTimeout");
        field.setAccessible(true);
        return (int) field.get(factory);
    }
}
