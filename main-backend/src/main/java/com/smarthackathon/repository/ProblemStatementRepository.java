package com.smarthackathon.repository;

import com.smarthackathon.entity.ProblemStatement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ProblemStatementRepository extends JpaRepository<ProblemStatement, UUID> {

    @Override
    @EntityGraph(attributePaths = "hackathon")
    Optional<ProblemStatement> findById(UUID id);

    @EntityGraph(attributePaths = "hackathon")
    Page<ProblemStatement> findByHackathonId(UUID hackathonId, Pageable pageable);
}
