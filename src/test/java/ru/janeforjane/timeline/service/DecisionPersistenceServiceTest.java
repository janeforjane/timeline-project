package ru.janeforjane.timeline.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import ru.janeforjane.timeline.controller.dto.DecisionDetailDto;
import ru.janeforjane.timeline.controller.dto.DecisionSummaryDto;
import ru.janeforjane.timeline.repository.Decision;
import ru.janeforjane.timeline.repository.DecisionRepository;
import ru.janeforjane.timeline.repository.EdgeRepository;
import ru.janeforjane.timeline.repository.NodeRepository;
import ru.janeforjane.timeline.security.UserContext;

@ExtendWith(MockitoExtension.class)
class DecisionPersistenceServiceTest {

    private static final long USER_ID = 7L;

    @Mock private DecisionRepository decisionRepository;
    @Mock private NodeRepository nodeRepository;
    @Mock private EdgeRepository edgeRepository;
    @Mock private JdbcTemplate jdbcTemplate;
    @Mock private UserContext userContext;

    private DecisionPersistenceService service;

    @BeforeEach
    void setUp() {
        service =
                new DecisionPersistenceService(
                        decisionRepository,
                        nodeRepository,
                        edgeRepository,
                        jdbcTemplate,
                        userContext);
        when(userContext.get()).thenReturn(USER_ID);
    }

    @Test
    void should_return_owned_decision_when_load_owned_id() {
        Decision decision = decision(1L, "Решение", USER_ID);
        when(decisionRepository.findByIdAndUserId(1L, USER_ID)).thenReturn(Optional.of(decision));
        when(nodeRepository.findByDecisionId(1L)).thenReturn(List.of());
        when(edgeRepository.findByDecisionId(1L)).thenReturn(List.of());

        DecisionDetailDto result = service.load(1L);

        assertEquals(1L, result.id());
        assertEquals("Решение", result.title());
        verify(decisionRepository).findByIdAndUserId(eq(1L), eq(USER_ID));
    }

    @Test
    void should_throw_404_when_load_foreign_id() {
        when(decisionRepository.findByIdAndUserId(1L, USER_ID)).thenReturn(Optional.empty());

        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> service.load(1L));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void should_list_only_own_decisions_when_user_has_foreign_ones() {
        when(decisionRepository.findAllByUserIdOrderByCreatedAtDesc(USER_ID))
                .thenReturn(
                        List.of(decision(1L, "Своё", USER_ID), decision(2L, "Тоже своё", USER_ID)));

        List<DecisionSummaryDto> result = service.list();

        assertEquals(2, result.size());
        assertEquals(1L, result.get(0).id());
        assertEquals("Своё", result.get(0).title());
        verify(decisionRepository).findAllByUserIdOrderByCreatedAtDesc(eq(USER_ID));
    }

    private Decision decision(long id, String title, long userId) {
        Decision decision = new Decision();
        decision.setId(id);
        decision.setTitle(title);
        decision.setUserId(userId);
        decision.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        return decision;
    }
}
