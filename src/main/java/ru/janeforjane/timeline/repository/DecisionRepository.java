package ru.janeforjane.timeline.repository;

import java.util.List;
import org.springframework.data.repository.CrudRepository;

public interface DecisionRepository extends CrudRepository<Decision, Long> {

    List<Decision> findAllByOrderByCreatedAtDesc();
}
