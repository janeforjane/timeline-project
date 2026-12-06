package ru.janeforjane.timeline.llm.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import ru.janeforjane.timeline.controller.dto.Branch;

public record LlmBranchesResponse(
        List<Branch> branches, @JsonProperty("final_summary") String finalSummary) {}
