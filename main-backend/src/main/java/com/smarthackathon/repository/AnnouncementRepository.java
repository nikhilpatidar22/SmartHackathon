package com.smarthackathon.repository;

import com.smarthackathon.entity.Announcement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AnnouncementRepository extends JpaRepository<Announcement, UUID> {

    @Override
    @EntityGraph(attributePaths = {"hackathon", "organizer"})
    Optional<Announcement> findById(UUID id);

    @EntityGraph(attributePaths = {"organizer"})
    Page<Announcement> findByHackathonId(UUID hackathonId, Pageable pageable);
}
