package com.smarthackathon.service;

import com.smarthackathon.dto.PageResponse;
import com.smarthackathon.dto.RegistrationResponse;
import com.smarthackathon.entity.Hackathon;
import com.smarthackathon.entity.HackathonStatus;
import com.smarthackathon.entity.Registration;
import com.smarthackathon.entity.RegistrationStatus;
import com.smarthackathon.entity.TeamMemberStatus;
import com.smarthackathon.entity.User;
import com.smarthackathon.exception.BadRequestException;
import com.smarthackathon.exception.ConflictException;
import com.smarthackathon.exception.ResourceNotFoundException;
import com.smarthackathon.mapper.RegistrationMapper;
import com.smarthackathon.repository.HackathonRepository;
import com.smarthackathon.repository.RegistrationRepository;
import com.smarthackathon.repository.TeamMemberRepository;
import com.smarthackathon.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Registration lifecycle for a hackathon.
 *
 * There is deliberately no approval step: the schema only models
 * REGISTERED / CANCELLED, so registering is immediate and cancellations are
 * recorded (never deleted) for audit purposes. Re-registering after a
 * cancellation reactivates the same row.
 */
@Service
public class RegistrationService {

    private final RegistrationRepository registrationRepository;
    private final HackathonRepository hackathonRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final UserRepository userRepository;

    public RegistrationService(
            RegistrationRepository registrationRepository,
            HackathonRepository hackathonRepository,
            TeamMemberRepository teamMemberRepository,
            UserRepository userRepository) {
        this.registrationRepository = registrationRepository;
        this.hackathonRepository = hackathonRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public RegistrationResponse register(UUID hackathonId, UUID actorId, boolean admin) {
        Hackathon hackathon = loadHackathon(hackathonId);
        HackathonAccessPolicy.assertVisible(hackathon, actorId, admin);
        assertRegistrationOpen(hackathon);

        User user = userRepository.findById(actorId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        Optional<Registration> existing =
                registrationRepository.findByHackathonIdAndUserId(hackathonId, actorId);

        if (existing.isPresent()) {
            Registration registration = existing.get();
            if (registration.getStatus() == RegistrationStatus.REGISTERED) {
                throw new ConflictException("You are already registered for this hackathon");
            }
            registration.setStatus(RegistrationStatus.REGISTERED);
            registration.setRegisteredAt(Instant.now());
            return RegistrationMapper.toResponse(save(registration));
        }

        Registration registration = new Registration(hackathon, user);
        return RegistrationMapper.toResponse(save(registration));
    }

    @Transactional
    public RegistrationResponse cancelMine(UUID hackathonId, UUID actorId, boolean admin) {
        Hackathon hackathon = loadHackathon(hackathonId);
        HackathonAccessPolicy.assertVisible(hackathon, actorId, admin);
        return cancel(hackathon, actorId);
    }

    /** Organizer/ADMIN cancelling somebody else's registration. */
    @Transactional
    public RegistrationResponse cancelParticipant(
            UUID hackathonId, UUID targetUserId, UUID actorId, boolean admin) {

        Hackathon hackathon = loadHackathon(hackathonId);
        HackathonAccessPolicy.assertCanManage(hackathon, actorId, admin);
        return cancel(hackathon, targetUserId);
    }

    @Transactional(readOnly = true)
    public RegistrationResponse getMine(UUID hackathonId, UUID actorId, boolean admin) {
        Hackathon hackathon = loadHackathon(hackathonId);
        HackathonAccessPolicy.assertVisible(hackathon, actorId, admin);

        Registration registration = registrationRepository
                .findByHackathonIdAndUserId(hackathonId, actorId)
                .orElseThrow(() -> new ResourceNotFoundException("Registration not found"));

        return RegistrationMapper.toResponse(registration);
    }

    @Transactional(readOnly = true)
    public PageResponse<RegistrationResponse> listForHackathon(
            UUID hackathonId,
            UUID actorId,
            boolean admin,
            RegistrationStatus status,
            int page,
            int size) {

        Hackathon hackathon = loadHackathon(hackathonId);
        HackathonAccessPolicy.assertVisible(hackathon, actorId, admin);

        boolean canManage = admin || hackathon.getOrganizer().getId().equals(actorId);
        if (!canManage && status == RegistrationStatus.CANCELLED) {
            throw new BadRequestException(
                    "Only the organizer can view cancelled registrations");
        }

        RegistrationStatus effectiveStatus =
                canManage ? status : RegistrationStatus.REGISTERED;
        Pageable pageable = PageRequest.of(
                page, size,
                Sort.by(Sort.Direction.ASC, "registeredAt").and(Sort.by("id")));

        Page<Registration> result = effectiveStatus == null
                ? registrationRepository.findByHackathonId(hackathonId, pageable)
                : registrationRepository.findByHackathonIdAndStatus(hackathonId, effectiveStatus, pageable);

        return PageResponse.of(result, RegistrationMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PageResponse<RegistrationResponse> listMine(
            UUID actorId, RegistrationStatus status, int page, int size) {

        Pageable pageable = PageRequest.of(
                page, size,
                Sort.by(Sort.Direction.DESC, "registeredAt").and(Sort.by("id")));

        Page<Registration> result = status == null
                ? registrationRepository.findByUserId(actorId, pageable)
                : registrationRepository.findByUserIdAndStatus(actorId, status, pageable);

        return PageResponse.of(result, RegistrationMapper::toResponse);
    }

    private RegistrationResponse cancel(Hackathon hackathon, UUID userId) {
        Registration registration = registrationRepository
                .findByHackathonIdAndUserId(hackathon.getId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Registration not found"));

        if (registration.getStatus() == RegistrationStatus.CANCELLED) {
            throw new ConflictException("Registration is already cancelled");
        }

        boolean inTeam = teamMemberRepository.existsByUserIdAndTeamHackathonIdAndStatusIn(
                userId, hackathon.getId(),
                List.of(TeamMemberStatus.ACTIVE, TeamMemberStatus.INVITED));
        if (inTeam) {
            throw new BadRequestException(
                    "Leave your team (or respond to team invitations) before cancelling "
                            + "this registration; a team leader must transfer leadership or delete the team first");
        }

        registration.setStatus(RegistrationStatus.CANCELLED);
        return RegistrationMapper.toResponse(save(registration));
    }

    private Registration save(Registration registration) {
        try {
            return registrationRepository.saveAndFlush(registration);
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException("You are already registered for this hackathon");
        }
    }

    private Hackathon loadHackathon(UUID hackathonId) {
        return hackathonRepository.findById(hackathonId)
                .orElseThrow(() -> new ResourceNotFoundException("Hackathon not found"));
    }

    static void assertRegistrationOpen(Hackathon hackathon) {
        HackathonStatus status = hackathon.getStatus();
        if (status != HackathonStatus.UPCOMING && status != HackathonStatus.REGISTRATION_OPEN) {
            throw new BadRequestException("Registration is not open for this hackathon");
        }

        Instant now = Instant.now();
        if (hackathon.getRegistrationStart() != null && now.isBefore(hackathon.getRegistrationStart())) {
            throw new BadRequestException("Registration has not opened yet");
        }
        if (hackathon.getRegistrationEnd() != null && now.isAfter(hackathon.getRegistrationEnd())) {
            throw new BadRequestException("Registration has closed");
        }
    }
}
