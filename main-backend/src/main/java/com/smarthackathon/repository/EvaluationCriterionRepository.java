package com.smarthackathon.repository;

import com.smarthackathon.entity.EvaluationCriterion;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface EvaluationCriterionRepository extends JpaRepository<EvaluationCriterion, UUID> {

    @Override
    @EntityGraph(attributePaths = "hackathon")
    Optional<EvaluationCriterion> findById(UUID id);

    @EntityGraph(attributePaths = "hackathon")
    Page<EvaluationCriterion> findByHackathonId(UUID hackathonId, Pageable pageable);

    @EntityGraph(attributePaths = "hackathon")
    java.util.List<EvaluationCriterion> findAllByHackathonIdOrderByCreatedAtAscIdAsc(UUID hackathonId);

    boolean existsByHackathonIdAndNameIgnoreCase(UUID hackathonId, String name);

    boolean existsByHackathonIdAndNameIgnoreCaseAndIdNot(UUID hackathonId, String name, UUID id);
}
