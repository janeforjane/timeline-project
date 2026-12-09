package ru.janeforjane.timeline.controller;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.janeforjane.timeline.controller.dto.DecisionDetailDto;
import ru.janeforjane.timeline.controller.dto.DecisionSummaryDto;
import ru.janeforjane.timeline.controller.dto.SaveDecisionRequest;
import ru.janeforjane.timeline.controller.dto.SaveDecisionResponse;
import ru.janeforjane.timeline.service.DecisionPersistenceService;

@RestController
public class DecisionCrudController {

    private final DecisionPersistenceService persistenceService;

    public DecisionCrudController(DecisionPersistenceService persistenceService) {
        this.persistenceService = persistenceService;
    }

    @PostMapping("/api/decisions")
    public SaveDecisionResponse save(@RequestBody SaveDecisionRequest request) {
        if (request.title() == null || request.title().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Заголовок обязателен");
        }
        Long id = persistenceService.save(request.title(), request.nodes(), request.edges());
        return new SaveDecisionResponse(id);
    }

    @GetMapping("/api/decisions")
    public List<DecisionSummaryDto> list() {
        return persistenceService.list();
    }

    @GetMapping("/api/decisions/{id}")
    public DecisionDetailDto get(@PathVariable Long id) {
        return persistenceService.load(id);
    }
}
