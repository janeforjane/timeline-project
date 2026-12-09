package ru.janeforjane.timeline.controller.dto;

import java.util.List;

public record DecisionDetailDto(Long id, String title, List<NodeDto> nodes, List<EdgeDto> edges) {

    public record NodeDto(
            Long id, Long parentId, int level, String text, boolean isFinal, String finalSummary) {}

    public record EdgeDto(Long parentNodeId, Long childNodeId, boolean isPrimary) {}
}
