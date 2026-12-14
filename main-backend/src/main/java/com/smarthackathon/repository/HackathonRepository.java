package com.smarthackathon.repository;

import com.smarthackathon.entity.Hackathon;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface HackathonRepository
        extends JpaRepository<Hackathon, UUID>, JpaSpecificationExecutor<Hackathon> {

    boolean existsBySlug(String slug);

    /** EntityGraph avoids an N+1 query when the mapper reads organizer.name. */
    @Override
    @EntityGraph(attributePaths = "organizer")
    Optional<Hackathon> findById(UUID id);

    @EntityGraph(attributePaths = "organizer")
    Optional<Hackathon> findBySlug(String slug);

    @Override
    @EntityGraph(attributePaths = "organizer")
    Page<Hackathon> findAll(Specification<Hackathon> specification, Pageable pageable);
}
