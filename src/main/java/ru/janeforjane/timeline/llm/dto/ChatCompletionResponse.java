package ru.janeforjane.timeline.llm.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record ChatCompletionResponse(List<Choice> choices) {

    public record Choice(Message message) {}

    public record Message(
            String content, @JsonProperty("reasoning_content") String reasoningContent) {}
}
