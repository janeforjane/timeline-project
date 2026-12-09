package ru.janeforjane.timeline.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import ru.janeforjane.timeline.controller.dto.SaveDecisionRequest;
import ru.janeforjane.timeline.controller.dto.SaveDecisionRequest.EdgeInput;
import ru.janeforjane.timeline.controller.dto.SaveDecisionRequest.NodeInput;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RlsIsolationIntegrationTest {

    @Autowired private MockMvc mockMvc;

    @Autowired private ObjectMapper objectMapper;

    @Test
    void should_not_see_foreign_decision_when_user_b() throws Exception {
        String aliceToken = login("alice", "password1");
        String bobToken = login("bob", "password2");

        SaveDecisionRequest save =
                new SaveDecisionRequest(
                        "Решение Алисы",
                        List.of(
                                new NodeInput("n0", null, 0, "Решение Алисы", false, null),
                                new NodeInput("n1", "n0", 1, "Ветка A", false, null)),
                        List.of(new EdgeInput("n0", "n1", true)));

        String saveJson =
                mockMvc.perform(
                                post("/api/decisions")
                                        .header("Authorization", "Bearer " + aliceToken)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(objectMapper.writeValueAsString(save)))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        long aliceDecisionId = objectMapper.readTree(saveJson).get("id").asLong();

        mockMvc.perform(
                        get("/api/decisions/" + aliceDecisionId)
                                .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/decisions").header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(
                        get("/api/decisions/" + aliceDecisionId)
                                .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isNotFound());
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
