package ru.janeforjane.timeline.controller.dto;

import java.time.Instant;

public record DecisionSummaryDto(Long id, String title, Instant createdAt) {}
