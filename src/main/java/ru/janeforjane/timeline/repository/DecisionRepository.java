package ru.janeforjane.timeline.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.CrudRepository;

public interface DecisionRepository extends CrudRepository<Decision, Long> {

    List<Decision> findAllByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<Decision> findByIdAndUserId(Long id, Long userId);
}
