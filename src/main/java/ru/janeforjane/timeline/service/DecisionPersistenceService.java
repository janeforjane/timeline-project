package ru.janeforjane.timeline.service;

import java.sql.Statement;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.janeforjane.timeline.controller.dto.DecisionDetailDto;
import ru.janeforjane.timeline.controller.dto.DecisionDetailDto.EdgeDto;
import ru.janeforjane.timeline.controller.dto.DecisionDetailDto.NodeDto;
import ru.janeforjane.timeline.controller.dto.DecisionSummaryDto;
import ru.janeforjane.timeline.controller.dto.SaveDecisionRequest.EdgeInput;
import ru.janeforjane.timeline.controller.dto.SaveDecisionRequest.NodeInput;
import ru.janeforjane.timeline.repository.Decision;
import ru.janeforjane.timeline.repository.DecisionRepository;
import ru.janeforjane.timeline.repository.Edge;
import ru.janeforjane.timeline.repository.EdgeRepository;
import ru.janeforjane.timeline.repository.Node;
import ru.janeforjane.timeline.repository.NodeRepository;
import ru.janeforjane.timeline.security.UserContext;

@Service
public class DecisionPersistenceService {

    private final DecisionRepository decisionRepository;
    private final NodeRepository nodeRepository;
    private final EdgeRepository edgeRepository;
    private final JdbcTemplate jdbcTemplate;
    private final UserContext userContext;

    public DecisionPersistenceService(
            DecisionRepository decisionRepository,
            NodeRepository nodeRepository,
            EdgeRepository edgeRepository,
            JdbcTemplate jdbcTemplate,
            UserContext userContext) {
        this.decisionRepository = decisionRepository;
        this.nodeRepository = nodeRepository;
        this.edgeRepository = edgeRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.userContext = userContext;
    }

    @Transactional
    public Long save(String title, List<NodeInput> nodes, List<EdgeInput> edges) {
        Long userId = requireUserId();
        applyRlsContext(userId);

        Decision decision = new Decision();
        decision.setUserId(userId);
        decision.setTitle(title);
        decision.setCreatedAt(Instant.now());
        decision = decisionRepository.save(decision);

        Map<String, Long> idsByClientId = new HashMap<>();
        for (NodeInput input : nodes) {
            Node node = new Node();
            node.setDecisionId(decision.getId());
            node.setParentId(input.parentId() == null ? null : idsByClientId.get(input.parentId()));
            node.setLevel(input.level());
            node.setText(input.text());
            node.setIsFinal(input.isFinal());
            node.setFinalSummary(input.finalSummary());
            node = nodeRepository.save(node);
            idsByClientId.put(input.id(), node.getId());
        }

        for (EdgeInput input : edges) {
            Edge edge = new Edge();
            edge.setDecisionId(decision.getId());
            edge.setParentNodeId(idsByClientId.get(input.parentId()));
            edge.setChildNodeId(idsByClientId.get(input.childId()));
            edge.setPrimary(input.isPrimary());
            edgeRepository.save(edge);
        }
        return decision.getId();
    }

    @Transactional(readOnly = true)
    public List<DecisionSummaryDto> list() {
        Long userId = requireUserId();
        applyRlsContext(userId);
        return decisionRepository.findAllByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(d -> new DecisionSummaryDto(d.getId(), d.getTitle(), d.getCreatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public DecisionDetailDto load(Long id) {
        Long userId = requireUserId();
        applyRlsContext(userId);
        Decision decision =
                decisionRepository
                        .findByIdAndUserId(id, userId)
                        .orElseThrow(
                                () ->
                                        new ResponseStatusException(
                                                HttpStatus.NOT_FOUND, "Решение не найдено"));
        List<NodeDto> nodes =
                nodeRepository.findByDecisionId(id).stream()
                        .map(
                                n ->
                                        new NodeDto(
                                                n.getId(),
                                                n.getParentId(),
                                                n.getLevel(),
                                                n.getText(),
                                                Boolean.TRUE.equals(n.getIsFinal()),
                                                n.getFinalSummary()))
                        .toList();
        List<EdgeDto> edges =
                edgeRepository.findByDecisionId(id).stream()
                        .map(
                                e ->
                                        new EdgeDto(
                                                e.getParentNodeId(),
                                                e.getChildNodeId(),
                                                Boolean.TRUE.equals(e.getPrimary())))
                        .toList();
        return new DecisionDetailDto(decision.getId(), decision.getTitle(), nodes, edges);
    }

    private Long requireUserId() {
        Long userId = userContext.get();
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Не авторизован");
        }
        return userId;
    }

    private void applyRlsContext(Long userId) {
        jdbcTemplate.execute(
                (ConnectionCallback<Void>)
                        con -> {
                            try (Statement statement = con.createStatement()) {
                                statement.execute("SET LOCAL ROLE app");
                                statement.execute("SET LOCAL app.user_id = '" + userId + "'");
                            }
                            return null;
                        });
    }
}
