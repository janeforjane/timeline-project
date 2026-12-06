package ru.janeforjane.timeline.llm;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "neuraldeep")
public record LlmProperties(
        String apiKey,
        String baseUrl,
        String model,
        Duration timeout,
        Duration connectTimeout,
        int sessionLimit) {}
