package com.smarthackathon.repository;

import com.smarthackathon.entity.Team;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface TeamRepository extends JpaRepository<Team, UUID> {

    @Override
    @EntityGraph(attributePaths = {"leader", "hackathon"})
    Optional<Team> findById(UUID id);

    @EntityGraph(attributePaths = {"leader", "hackathon"})
    Optional<Team> findByTeamCodeIgnoreCase(String teamCode);

    @EntityGraph(attributePaths = {"leader", "hackathon"})
    Page<Team> findByHackathonId(UUID hackathonId, Pageable pageable);

    @EntityGraph(attributePaths = {"leader", "hackathon"})
    Page<Team> findByHackathonIdAndNameContainingIgnoreCase(
            UUID hackathonId, String name, Pageable pageable);

    boolean existsByTeamCode(String teamCode);

    boolean existsByHackathonIdAndNameIgnoreCase(UUID hackathonId, String name);

    boolean existsByHackathonIdAndNameIgnoreCaseAndIdNot(UUID hackathonId, String name, UUID id);
}
