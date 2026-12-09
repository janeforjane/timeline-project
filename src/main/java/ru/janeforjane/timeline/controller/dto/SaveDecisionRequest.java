package ru.janeforjane.timeline.controller.dto;

import java.util.List;

public record SaveDecisionRequest(String title, List<NodeInput> nodes, List<EdgeInput> edges) {

    public record NodeInput(
            String id,
            String parentId,
            int level,
            String text,
            boolean isFinal,
            String finalSummary) {}

    public record EdgeInput(String parentId, String childId, boolean isPrimary) {}
}
