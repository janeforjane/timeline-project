package ru.janeforjane.timeline.llm;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "neuraldeep")
public record LlmProperties(
        String apiKey,
        String baseUrl,
        String model,
        Duration timeout,
        Duration connectTimeout,
        int sessionLimit) {}
