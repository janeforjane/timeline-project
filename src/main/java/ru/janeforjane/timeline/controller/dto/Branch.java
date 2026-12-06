package ru.janeforjane.timeline.controller.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record Branch(
        String consequence,
        @JsonProperty("next_dilemma") String nextDilemma,
        @JsonProperty("final_summary") String finalSummary) {}
