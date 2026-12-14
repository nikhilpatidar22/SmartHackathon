package com.smarthackathon.repository;

import com.smarthackathon.entity.Submission;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SubmissionRepository extends JpaRepository<Submission, UUID> {

    @Override
    @EntityGraph(attributePaths = {"project", "project.hackathon", "submittedBy"})
    Optional<Submission> findById(UUID id);

    @EntityGraph(attributePaths = {"submittedBy"})
    Page<Submission> findByProjectId(UUID projectId, Pageable pageable);

    @EntityGraph(attributePaths = {"submittedBy"})
    Optional<Submission> findTopByProjectIdOrderBySubmissionVersionDesc(UUID projectId);

    long countByProjectId(UUID projectId);
}
