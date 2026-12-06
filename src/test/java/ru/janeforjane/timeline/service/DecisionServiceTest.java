package ru.janeforjane.timeline.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import ru.janeforjane.timeline.controller.dto.Branch;
import ru.janeforjane.timeline.controller.dto.DecisionResponse;
import ru.janeforjane.timeline.llm.LlmClient;
import ru.janeforjane.timeline.llm.LlmUnavailableException;

class DecisionServiceTest {

    private static final List<Branch> TWO_BRANCHES =
            List.of(
                    new Branch("Ветка A", "Дилемма A", null),
                    new Branch("Ветка B", "Дилемма B", null));

    @Test
    void should_return_fallback_branches_when_llm_unavailable() {
        LlmClient llmClient = mock(LlmClient.class);
        when(llmClient.generate(anyString(), anyInt()))
                .thenThrow(new LlmUnavailableException("down", new RuntimeException("down")));
        DecisionService service = new DecisionService(llmClient);

        DecisionResponse response = service.generateBranches("Переехать", 0);

        assertTrue(response.template());
        assertEquals(2, response.branches().size());
    }

    @Test
    void should_return_cached_branches_when_same_node_and_level() {
        LlmClient llmClient = mock(LlmClient.class);
        when(llmClient.generate(anyString(), anyInt())).thenReturn(TWO_BRANCHES);
        DecisionService service = new DecisionService(llmClient);

        service.generateBranches("X", 1);
        service.generateBranches("X", 1);

        verify(llmClient, times(1)).generate(anyString(), anyInt());
    }

    @Test
    void should_call_llm_when_level_differs() {
        LlmClient llmClient = mock(LlmClient.class);
        when(llmClient.generate(anyString(), anyInt())).thenReturn(TWO_BRANCHES);
        DecisionService service = new DecisionService(llmClient);

        service.generateBranches("X", 1);
        service.generateBranches("X", 2);

        verify(llmClient, times(2)).generate(anyString(), anyInt());
    }
}
