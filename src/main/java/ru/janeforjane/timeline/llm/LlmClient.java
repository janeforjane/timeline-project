package ru.janeforjane.timeline.llm;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class LlmClient {

    private static final Logger log = LoggerFactory.getLogger(LlmClient.class);

    public List<String> generate(String decision) {
        log.info("LLM stub: generating branches for decision '{}'", decision);
        return List.of(
                "взять кота из приюта и пройти полное обследование у ветеринара, "
                        + "потом если потребуется пройти лечение и не факт что все  хорошо, "
                        + "принять риск что кот может быть нездоров  и потребует особого ухода на всю жизнь",
                "купить породистого котёнка у проверенного заводчика, "
                        + "но потенциально поиметь проблемы которые есть у этой породы, "
                        + "так как все породистые котоы имеют какие то известные слабости");
    }
}
