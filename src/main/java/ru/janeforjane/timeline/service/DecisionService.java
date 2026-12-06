package ru.janeforjane.timeline.service;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import ru.janeforjane.timeline.controller.dto.Branch;
import ru.janeforjane.timeline.controller.dto.DecisionResponse;
import ru.janeforjane.timeline.llm.LlmClient;
import ru.janeforjane.timeline.llm.LlmUnavailableException;

@Service
public class DecisionService {

    private static final Logger log = LoggerFactory.getLogger(DecisionService.class);

    private static final List<Branch> FALLBACK_BRANCHES =
            List.of(
                    new Branch("Шаблонная ветка A", null, null),
                    new Branch("Шаблонная ветка B", null, null));

    private final LlmClient llmClient;

    public DecisionService(LlmClient llmClient) {
        this.llmClient = llmClient;
    }

    public DecisionResponse generateBranches(String decision, int level) {
        log.info("Generating branches for decision (level {})", level);
        try {
            return new DecisionResponse(llmClient.generate(decision, level), false);
        } catch (LlmUnavailableException e) {
            log.warn("LLM недоступна, возвращаю шаблонные ветки: {}", e.getMessage());
            return new DecisionResponse(FALLBACK_BRANCHES, true);
        }
    }
}
