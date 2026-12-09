package ru.janeforjane.timeline.controller;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import ru.janeforjane.timeline.controller.dto.Branch;
import ru.janeforjane.timeline.controller.dto.DecisionResponse;
import ru.janeforjane.timeline.service.DecisionService;
import ru.janeforjane.timeline.service.LimitExceededException;

@WebMvcTest(DecisionController.class)
@AutoConfigureMockMvc(addFilters = false)
class DecisionControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockBean private DecisionService decisionService;

    @Test
    void should_return_400_when_decision_blank() throws Exception {
        mockMvc.perform(
                        post("/api/decision")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"decision\":\"   \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void should_return_structured_branches_when_valid_decision() throws Exception {
        when(decisionService.generateBranches(anyString(), anyInt()))
                .thenReturn(
                        new DecisionResponse(
                                List.of(new Branch("Ветка A", "Дилемма A", null)), false));

        mockMvc.perform(
                        post("/api/decision")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"decision\":\"Переехать\",\"level\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.branches[0].consequence").value("Ветка A"))
                .andExpect(jsonPath("$.template").value(false));
    }

    @Test
    void should_return_template_true_when_llm_unavailable() throws Exception {
        when(decisionService.generateBranches(anyString(), anyInt()))
                .thenReturn(
                        new DecisionResponse(
                                List.of(
                                        new Branch("Шаблонная ветка A", null, null),
                                        new Branch("Шаблонная ветка B", null, null)),
                                true));

        mockMvc.perform(
                        post("/api/decision")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"decision\":\"Переехать\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.template").value(true))
                .andExpect(jsonPath("$.branches.length()").value(2));
    }

    @Test
    void should_return_429_when_limit_exceeded() throws Exception {
        when(decisionService.generateBranches(anyString(), anyInt()))
                .thenThrow(new LimitExceededException("Лимит LLM-запросов исчерпан"));

        mockMvc.perform(
                        post("/api/decision")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"decision\":\"Переехать\"}"))
                .andExpect(status().isTooManyRequests());
    }
}
