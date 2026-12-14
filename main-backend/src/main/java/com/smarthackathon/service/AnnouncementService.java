package com.smarthackathon.service;

import com.smarthackathon.dto.AnnouncementResponse;
import com.smarthackathon.dto.CreateAnnouncementRequest;
import com.smarthackathon.dto.PageResponse;
import com.smarthackathon.dto.UpdateAnnouncementRequest;
import com.smarthackathon.entity.Announcement;
import com.smarthackathon.entity.Hackathon;
import com.smarthackathon.entity.User;
import com.smarthackathon.exception.BadRequestException;
import com.smarthackathon.exception.ResourceNotFoundException;
import com.smarthackathon.mapper.AnnouncementMapper;
import com.smarthackathon.repository.AnnouncementRepository;
import com.smarthackathon.repository.HackathonRepository;
import com.smarthackathon.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Hackathon announcements. Written by the hackathon organizer (or ADMIN);
 * readable by anyone who can see the hackathon.
 */
@Service
public class AnnouncementService {

    private final AnnouncementRepository announcementRepository;
    private final HackathonRepository hackathonRepository;
    private final UserRepository userRepository;

    public AnnouncementService(
            AnnouncementRepository announcementRepository,
            HackathonRepository hackathonRepository,
            UserRepository userRepository) {
        this.announcementRepository = announcementRepository;
        this.hackathonRepository = hackathonRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public AnnouncementResponse create(
            UUID hackathonId, CreateAnnouncementRequest request, UUID actorId, boolean admin) {

        Hackathon hackathon = loadHackathon(hackathonId);
        HackathonAccessPolicy.assertCanManage(hackathon, actorId, admin);

        User organizer = userRepository.findById(actorId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        Announcement announcement = new Announcement(
                cleanRequired(request.title(), "Title"),
                cleanRequired(request.message(), "Message"),
                hackathon,
                organizer);

        return AnnouncementMapper.toResponse(announcementRepository.saveAndFlush(announcement));
    }

    @Transactional(readOnly = true)
    public PageResponse<AnnouncementResponse> list(
            UUID hackathonId, UUID actorId, boolean admin, int page, int size) {

        Hackathon hackathon = loadHackathon(hackathonId);
        HackathonAccessPolicy.assertVisible(hackathon, actorId, admin);

        Pageable pageable = PageRequest.of(
                page, size,
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id")));
        Page<Announcement> result = announcementRepository.findByHackathonId(hackathonId, pageable);

        return PageResponse.of(result, AnnouncementMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public AnnouncementResponse get(UUID announcementId, UUID actorId, boolean admin) {
        Announcement announcement = load(announcementId);
        HackathonAccessPolicy.assertVisible(announcement.getHackathon(), actorId, admin);
        return AnnouncementMapper.toResponse(announcement);
    }

    @Transactional
    public AnnouncementResponse update(
            UUID announcementId, UpdateAnnouncementRequest request, UUID actorId, boolean admin) {

        Announcement announcement = load(announcementId);
        HackathonAccessPolicy.assertCanManage(announcement.getHackathon(), actorId, admin);

        if (request.title() != null) {
            announcement.setTitle(cleanRequired(request.title(), "Title"));
        }
        if (request.message() != null) {
            announcement.setMessage(cleanRequired(request.message(), "Message"));
        }

        return AnnouncementMapper.toResponse(announcementRepository.saveAndFlush(announcement));
    }

    @Transactional
    public void delete(UUID announcementId, UUID actorId, boolean admin) {
        Announcement announcement = load(announcementId);
        HackathonAccessPolicy.assertCanManage(announcement.getHackathon(), actorId, admin);
        announcementRepository.delete(announcement);
    }

    private Announcement load(UUID announcementId) {
        return announcementRepository.findById(announcementId)
                .orElseThrow(() -> new ResourceNotFoundException("Announcement not found"));
    }

    private Hackathon loadHackathon(UUID hackathonId) {
        return hackathonRepository.findById(hackathonId)
                .orElseThrow(() -> new ResourceNotFoundException("Hackathon not found"));
    }

    private static String cleanRequired(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new BadRequestException(fieldName + " cannot be blank");
        }
        return value.trim();
    }
}
