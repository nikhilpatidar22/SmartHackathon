package com.smarthackathon.repository;

import com.smarthackathon.entity.JudgeAssignment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface JudgeAssignmentRepository extends JpaRepository<JudgeAssignment, UUID> {

    @Override
    @EntityGraph(attributePaths = {"hackathon", "judge", "project", "project.team"})
    Optional<JudgeAssignment> findById(UUID id);

    @EntityGraph(attributePaths = {"hackathon", "judge", "project", "project.team"})
    Page<JudgeAssignment> findByHackathonId(UUID hackathonId, Pageable pageable);

    @EntityGraph(attributePaths = {"hackathon", "judge", "project", "project.team"})
    Page<JudgeAssignment> findByJudgeId(UUID judgeId, Pageable pageable);

    @EntityGraph(attributePaths = {"hackathon", "judge", "project", "project.team"})
    Page<JudgeAssignment> findByProjectId(UUID projectId, Pageable pageable);

    @EntityGraph(attributePaths = {"hackathon", "judge", "project", "project.team"})
    Page<JudgeAssignment> findByJudgeIdAndProjectId(UUID judgeId, UUID projectId, Pageable pageable);

    boolean existsByJudgeIdAndProjectId(UUID judgeId, UUID projectId);

    long countByProjectId(UUID projectId);
}
