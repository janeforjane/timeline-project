package ru.janeforjane.timeline.repository;

import java.util.List;
import org.springframework.data.repository.CrudRepository;

public interface NodeRepository extends CrudRepository<Node, Long> {

    List<Node> findByDecisionId(Long decisionId);
}
