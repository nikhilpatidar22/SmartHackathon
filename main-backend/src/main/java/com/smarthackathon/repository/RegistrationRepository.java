package com.smarthackathon.repository;

import com.smarthackathon.entity.Registration;
import com.smarthackathon.entity.RegistrationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface RegistrationRepository extends JpaRepository<Registration, UUID> {

    @EntityGraph(attributePaths = {"hackathon", "user"})
    Optional<Registration> findByHackathonIdAndUserId(UUID hackathonId, UUID userId);

    @EntityGraph(attributePaths = {"hackathon", "user"})
    Page<Registration> findByHackathonId(UUID hackathonId, Pageable pageable);

    @EntityGraph(attributePaths = {"hackathon", "user"})
    Page<Registration> findByHackathonIdAndStatus(
            UUID hackathonId, RegistrationStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"hackathon", "user"})
    Page<Registration> findByUserId(UUID userId, Pageable pageable);

    @EntityGraph(attributePaths = {"hackathon", "user"})
    Page<Registration> findByUserIdAndStatus(
            UUID userId, RegistrationStatus status, Pageable pageable);
}
