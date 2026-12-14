package com.smarthackathon.repository;

import com.smarthackathon.entity.Project;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ProjectRepository extends JpaRepository<Project, UUID> {

    @Override
    @EntityGraph(attributePaths = {"team", "team.leader", "hackathon", "problemStatement"})
    Optional<Project> findById(UUID id);

    @EntityGraph(attributePaths = {"team", "team.leader", "hackathon", "problemStatement"})
    Optional<Project> findByTeamId(UUID teamId);

    @EntityGraph(attributePaths = {"team", "team.leader", "hackathon", "problemStatement"})
    Page<Project> findByHackathonId(UUID hackathonId, Pageable pageable);

    @EntityGraph(attributePaths = {"team", "team.leader", "hackathon", "problemStatement"})
    Page<Project> findByHackathonIdAndTitleContainingIgnoreCase(
            UUID hackathonId, String title, Pageable pageable);

    @EntityGraph(attributePaths = {"team", "team.leader", "hackathon", "problemStatement"})
    java.util.List<Project> findAllByHackathonId(UUID hackathonId);

    boolean existsByTeamId(UUID teamId);
}
