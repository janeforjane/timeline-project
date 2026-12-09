package ru.janeforjane.timeline.integration;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import ru.janeforjane.timeline.controller.dto.Branch;
import ru.janeforjane.timeline.controller.dto.SaveDecisionRequest;
import ru.janeforjane.timeline.controller.dto.SaveDecisionRequest.EdgeInput;
import ru.janeforjane.timeline.controller.dto.SaveDecisionRequest.NodeInput;
import ru.janeforjane.timeline.llm.LlmClient;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BusinessFlowIntegrationTest {

    @Autowired private MockMvc mockMvc;

    @Autowired private ObjectMapper objectMapper;

    @MockBean private LlmClient llmClient;

    @BeforeEach
    void stubLlm() {
        when(llmClient.generate(anyString(), anyInt()))
                .thenReturn(
                        List.of(
                                new Branch("Ветка A", null, null),
                                new Branch("Ветка B", null, null)));
        when(llmClient.getRemainingQuota()).thenReturn(OptionalInt.empty());
    }

    @Test
    void should_register_login_calculate_save_and_reopen_when_full_flow() throws Exception {
        String login = "flow_" + UUID.randomUUID().toString().substring(0, 8);
        register(login, "password");
        String token = login(login, "password");

        mockMvc.perform(
                        post("/api/decision")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"decision\":\"Переехать\",\"level\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.branches.length()").value(2));

        SaveDecisionRequest save =
                new SaveDecisionRequest(
                        "Переехать в другой город",
                        List.of(
                                new NodeInput(
                                        "n0", null, 0, "Переехать в другой город", false, null),
                                new NodeInput("n1", "n0", 1, "Ветка A", false, null),
                                new NodeInput("n2", "n0", 1, "Ветка B", false, null)),
                        List.of(new EdgeInput("n0", "n1", true), new EdgeInput("n0", "n2", false)));

        String saveJson =
                mockMvc.perform(
                                post("/api/decisions")
                                        .header("Authorization", "Bearer " + token)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(objectMapper.writeValueAsString(save)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.id").isNumber())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        long id = objectMapper.readTree(saveJson).get("id").asLong();

        mockMvc.perform(get("/api/decisions/" + id).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Переехать в другой город"))
                .andExpect(jsonPath("$.nodes.length()").value(3))
                .andExpect(jsonPath("$.edges.length()").value(2));
    }

    private void register(String login, String password) throws Exception {
        mockMvc.perform(
                        post("/api/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"login\":\""
                                                + login
                                                + "\",\"password\":\""
                                                + password
                                                + "\"}"))
                .andExpect(status().isOk());
    }

    private String login(String login, String password) throws Exception {
        String json =
                mockMvc.perform(
                                post("/api/login")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                "{\"login\":\""
                                                        + login
                                                        + "\",\"password\":\""
                                                        + password
                                                        + "\"}"))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        JsonNode node = objectMapper.readTree(json);
        return node.get("token").asText();
    }
}
