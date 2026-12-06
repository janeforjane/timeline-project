package ru.janeforjane.timeline.service;

import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import ru.janeforjane.timeline.controller.dto.Branch;
import ru.janeforjane.timeline.controller.dto.DecisionResponse;
import ru.janeforjane.timeline.llm.LlmClient;
import ru.janeforjane.timeline.llm.LlmProperties;
import ru.janeforjane.timeline.llm.LlmUnavailableException;

@Service
public class DecisionService {

    private static final Logger log = LoggerFactory.getLogger(DecisionService.class);

    private static final List<Branch> FALLBACK_BRANCHES =
            List.of(
                    new Branch("Шаблонная ветка A", null, null),
                    new Branch("Шаблонная ветка B", null, null));

    private final LlmClient llmClient;
    private final int sessionLimit;
    private final Map<CacheKey, List<Branch>> cache = new ConcurrentHashMap<>();
    private final AtomicInteger callCounter = new AtomicInteger();

    public DecisionService(LlmClient llmClient, LlmProperties properties) {
        this.llmClient = llmClient;
        this.sessionLimit = properties.sessionLimit();
    }

    public DecisionResponse generateBranches(String decision, int level) {
        log.info("Generating branches for decision (level {})", level);
        CacheKey key = new CacheKey(decision, level);
        List<Branch> cached = cache.get(key);
        if (cached != null) {
            return new DecisionResponse(cached, false);
        }
        if (callCounter.incrementAndGet() > sessionLimit) {
            throw new LimitExceededException("Лимит LLM-запросов исчерпан — попробуйте позже");
        }
        warnIfQuotaExhausted();
        try {
            List<Branch> branches = llmClient.generate(decision, level);
            cache.put(key, branches);
            return new DecisionResponse(branches, false);
        } catch (LlmUnavailableException e) {
            log.warn("LLM недоступна, возвращаю шаблонные ветки: {}", e.getMessage());
            return new DecisionResponse(FALLBACK_BRANCHES, true);
        }
    }

    private void warnIfQuotaExhausted() {
        OptionalInt remaining = llmClient.getRemainingQuota();
        if (remaining.isEmpty() || remaining.getAsInt() <= 0) {
            log.warn("Квота LLM исчерпана или недоступна");
        }
    }

    private record CacheKey(String node, int level) {}
}
