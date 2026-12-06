package ru.janeforjane.timeline.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;
import ru.janeforjane.timeline.controller.dto.Branch;
import ru.janeforjane.timeline.controller.dto.DecisionResponse;
import ru.janeforjane.timeline.llm.LlmClient;
import ru.janeforjane.timeline.llm.LlmProperties;
import ru.janeforjane.timeline.llm.LlmUnavailableException;

class DecisionServiceTest {

    private static final List<Branch> TWO_BRANCHES =
            List.of(
                    new Branch("Ветка A", "Дилемма A", null),
                    new Branch("Ветка B", "Дилемма B", null));

    private LlmProperties props(int sessionLimit) {
        return new LlmProperties(
                "key",
                "https://api.neuraldeep.ru/v1",
                "qwen3.6-35b-a3b",
                Duration.ofSeconds(30),
                Duration.ofSeconds(5),
                sessionLimit);
    }

    @Test
    void should_return_fallback_branches_when_llm_unavailable() {
        LlmClient llmClient = mock(LlmClient.class);
        when(llmClient.generate(anyString(), anyInt()))
                .thenThrow(new LlmUnavailableException("down", new RuntimeException("down")));
        DecisionService service = new DecisionService(llmClient, props(50));

        DecisionResponse response = service.generateBranches("Переехать", 0);

        assertTrue(response.template());
        assertEquals(2, response.branches().size());
    }

    @Test
    void should_return_cached_branches_when_same_node_and_level() {
        LlmClient llmClient = mock(LlmClient.class);
        when(llmClient.generate(anyString(), anyInt())).thenReturn(TWO_BRANCHES);
        DecisionService service = new DecisionService(llmClient, props(50));

        service.generateBranches("X", 1);
        service.generateBranches("X", 1);

        verify(llmClient, times(1)).generate(anyString(), anyInt());
    }

    @Test
    void should_call_llm_when_level_differs() {
        LlmClient llmClient = mock(LlmClient.class);
        when(llmClient.generate(anyString(), anyInt())).thenReturn(TWO_BRANCHES);
        DecisionService service = new DecisionService(llmClient, props(50));

        service.generateBranches("X", 1);
        service.generateBranches("X", 2);

        verify(llmClient, times(2)).generate(anyString(), anyInt());
    }

    @Test
    void should_throw_limit_exceeded_when_session_limit_reached() {
        LlmClient llmClient = mock(LlmClient.class);
        when(llmClient.generate(anyString(), anyInt())).thenReturn(TWO_BRANCHES);
        DecisionService service = new DecisionService(llmClient, props(2));

        service.generateBranches("A", 0);
        service.generateBranches("B", 0);

        assertThrows(LimitExceededException.class, () -> service.generateBranches("C", 0));
    }

    @Test
    void should_not_increment_limit_when_cache_hit() {
        LlmClient llmClient = mock(LlmClient.class);
        when(llmClient.generate(anyString(), anyInt())).thenReturn(TWO_BRANCHES);
        DecisionService service = new DecisionService(llmClient, props(1));

        service.generateBranches("X", 1);
        DecisionResponse cached = service.generateBranches("X", 1);

        assertTrue(!cached.template());
        assertEquals(2, cached.branches().size());
        verify(llmClient, times(1)).generate(anyString(), anyInt());
    }

    @Test
    void should_warn_not_fail_when_quota_check_fails() {
        LlmClient llmClient = mock(LlmClient.class);
        when(llmClient.getRemainingQuota()).thenReturn(OptionalInt.empty());
        when(llmClient.generate(anyString(), anyInt())).thenReturn(TWO_BRANCHES);
        DecisionService service = new DecisionService(llmClient, props(50));

        DecisionResponse response = service.generateBranches("X", 0);

        assertTrue(!response.template());
        assertEquals(2, response.branches().size());
    }

    @Test
    void should_invoke_quota_check_on_generate() {
        LlmClient llmClient = mock(LlmClient.class);
        when(llmClient.generate(anyString(), anyInt())).thenReturn(TWO_BRANCHES);
        DecisionService service = new DecisionService(llmClient, props(50));

        service.generateBranches("X", 0);

        verify(llmClient, times(1)).getRemainingQuota();
    }
}
