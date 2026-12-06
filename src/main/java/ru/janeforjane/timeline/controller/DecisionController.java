package ru.janeforjane.timeline.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.janeforjane.timeline.controller.dto.DecisionRequest;
import ru.janeforjane.timeline.controller.dto.DecisionResponse;
import ru.janeforjane.timeline.service.DecisionService;
import ru.janeforjane.timeline.service.LimitExceededException;

@RestController
public class DecisionController {

    private final DecisionService decisionService;

    public DecisionController(DecisionService decisionService) {
        this.decisionService = decisionService;
    }

    @PostMapping("/api/decision")
    public DecisionResponse decide(@RequestBody DecisionRequest request) {
        if (request.decision() == null || request.decision().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Решение не может быть пустым");
        }
        int level = request.level() == null ? 0 : request.level();
        try {
            return decisionService.generateBranches(request.decision(), level);
        } catch (LimitExceededException e) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, e.getMessage());
        }
    }
}
