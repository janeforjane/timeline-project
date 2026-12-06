package ru.janeforjane.timeline.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import ru.janeforjane.timeline.controller.dto.DecisionResponse;
import ru.janeforjane.timeline.llm.LlmClient;
import ru.janeforjane.timeline.llm.LlmUnavailableException;

class DecisionServiceTest {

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
}
