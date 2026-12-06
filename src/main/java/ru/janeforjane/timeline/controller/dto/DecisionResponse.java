package ru.janeforjane.timeline.controller.dto;

import java.util.List;

public record DecisionResponse(List<Branch> branches, boolean template) {}
