package ru.janeforjane.timeline.repository;

import java.util.List;
import org.springframework.data.repository.CrudRepository;

public interface EdgeRepository extends CrudRepository<Edge, Long> {

    List<Edge> findByDecisionId(Long decisionId);
}
