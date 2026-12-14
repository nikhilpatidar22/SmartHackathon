package com.smarthackathon.service;

import com.smarthackathon.dto.CreateHackathonRequest;
import com.smarthackathon.dto.HackathonResponse;
import com.smarthackathon.dto.PageResponse;
import com.smarthackathon.dto.UpdateHackathonRequest;
import com.smarthackathon.entity.Hackathon;
import com.smarthackathon.entity.HackathonMode;
import com.smarthackathon.entity.HackathonStatus;
import com.smarthackathon.entity.User;
import com.smarthackathon.exception.BadRequestException;
import com.smarthackathon.exception.ConflictException;
import com.smarthackathon.exception.ResourceNotFoundException;
import com.smarthackathon.mapper.HackathonMapper;
import com.smarthackathon.repository.HackathonRepository;
import com.smarthackathon.repository.HackathonSpecifications;
import com.smarthackathon.repository.UserRepository;
import com.smarthackathon.util.SlugUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class HackathonService {

    /** Allow-list of sortable fields; arbitrary property names would leak schema details. */
    private static final List<String> SORTABLE_FIELDS =
            List.of("createdAt", "updatedAt", "startDate", "registrationEnd", "title");

    private final HackathonRepository hackathonRepository;
    private final UserRepository userRepository;

    public HackathonService(HackathonRepository hackathonRepository, UserRepository userRepository) {
        this.hackathonRepository = hackathonRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public HackathonResponse create(CreateHackathonRequest request, UUID organizerId) {
        User organizer = userRepository.findById(organizerId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        String title = request.title().trim();
        int teamMinSize = request.teamMinSize() != null ? request.teamMinSize() : 1;
        int teamMaxSize = request.teamMaxSize() != null ? request.teamMaxSize() : 4;

        validateTeamSize(teamMinSize, teamMaxSize);
        validateWindows(
                request.registrationStart(),
                request.registrationEnd(),
                request.startDate(),
                request.endDate());

        String baseSlug = request.slug() != null && !request.slug().isBlank()
                ? request.slug().trim()
                : SlugUtils.slugify(title);

        Hackathon hackathon = new Hackathon(title, uniqueSlug(baseSlug), organizer);
        hackathon.setDescription(clean(request.description()));
        hackathon.setMode(request.mode() != null ? request.mode() : HackathonMode.ONLINE);
        hackathon.setLocation(clean(request.location()));
        hackathon.setBannerUrl(clean(request.bannerUrl()));
        hackathon.setRegistrationStart(request.registrationStart());
        hackathon.setRegistrationEnd(request.registrationEnd());
        hackathon.setStartDate(request.startDate());
        hackathon.setEndDate(request.endDate());
        hackathon.setTeamMinSize(teamMinSize);
        hackathon.setTeamMaxSize(teamMaxSize);
        hackathon.setStatus(request.status() != null ? request.status() : HackathonStatus.DRAFT);

        return HackathonMapper.toResponse(save(hackathon));
    }

    @Transactional(readOnly = true)
    public HackathonResponse get(UUID hackathonId, UUID actorId, boolean admin) {
        Hackathon hackathon = load(hackathonId);
        HackathonAccessPolicy.assertVisible(hackathon, actorId, admin);
        return HackathonMapper.toResponse(hackathon);
    }

    @Transactional(readOnly = true)
    public HackathonResponse getBySlug(String slug, UUID actorId, boolean admin) {
        Hackathon hackathon = hackathonRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Hackathon not found"));
        HackathonAccessPolicy.assertVisible(hackathon, actorId, admin);
        return HackathonMapper.toResponse(hackathon);
    }

    @Transactional(readOnly = true)
    public PageResponse<HackathonResponse> list(
            UUID actorId,
            boolean admin,
            String search,
            HackathonStatus status,
            HackathonMode mode,
            UUID organizerId,
            int page,
            int size,
            String sortBy,
            String direction) {

        List<Specification<Hackathon>> specifications = new ArrayList<>();
        specifications.add(HackathonSpecifications.visibleTo(actorId, admin));
        specifications.add(HackathonSpecifications.matches(search));
        specifications.add(HackathonSpecifications.hasStatus(status));
        specifications.add(HackathonSpecifications.hasMode(mode));
        specifications.add(HackathonSpecifications.organizedBy(organizerId));

        Page<Hackathon> result = hackathonRepository.findAll(
                combine(specifications),
                pageable(page, size, sortBy, direction));

        return PageResponse.of(result, HackathonMapper::toResponse);
    }

    /** Every hackathon owned by the caller, including drafts. */
    @Transactional(readOnly = true)
    public PageResponse<HackathonResponse> listMine(
            UUID actorId, int page, int size, String sortBy, String direction) {

        Page<Hackathon> result = hackathonRepository.findAll(
                HackathonSpecifications.organizedBy(actorId),
                pageable(page, size, sortBy, direction));

        return PageResponse.of(result, HackathonMapper::toResponse);
    }

    @Transactional
    public HackathonResponse update(
            UUID hackathonId, UpdateHackathonRequest request, UUID actorId, boolean admin) {

        Hackathon hackathon = load(hackathonId);
        HackathonAccessPolicy.assertCanManage(hackathon, actorId, admin);

        if (request.title() != null) {
            String title = request.title().trim();
            if (title.isEmpty()) {
                throw new BadRequestException("Title cannot be blank");
            }
            hackathon.setTitle(title);
        }

        if (request.slug() != null && !request.slug().equals(hackathon.getSlug())) {
            hackathon.setSlug(uniqueSlug(request.slug()));
        }

        if (request.description() != null) {
            hackathon.setDescription(clean(request.description()));
        }
        if (request.mode() != null) {
            hackathon.setMode(request.mode());
        }
        if (request.location() != null) {
            hackathon.setLocation(clean(request.location()));
        }
        if (request.bannerUrl() != null) {
            hackathon.setBannerUrl(clean(request.bannerUrl()));
        }
        if (request.registrationStart() != null) {
            hackathon.setRegistrationStart(request.registrationStart());
        }
        if (request.registrationEnd() != null) {
            hackathon.setRegistrationEnd(request.registrationEnd());
        }
        if (request.startDate() != null) {
            hackathon.setStartDate(request.startDate());
        }
        if (request.endDate() != null) {
            hackathon.setEndDate(request.endDate());
        }

        int teamMinSize = request.teamMinSize() != null
                ? request.teamMinSize() : hackathon.getTeamMinSize();
        int teamMaxSize = request.teamMaxSize() != null
                ? request.teamMaxSize() : hackathon.getTeamMaxSize();
        validateTeamSize(teamMinSize, teamMaxSize);
        hackathon.setTeamMinSize(teamMinSize);
        hackathon.setTeamMaxSize(teamMaxSize);

        // Validate the combined state, not just the submitted fields.
        validateWindows(
                hackathon.getRegistrationStart(),
                hackathon.getRegistrationEnd(),
                hackathon.getStartDate(),
                hackathon.getEndDate());

        if (request.status() != null) {
            hackathon.setStatus(request.status());
        }

        return HackathonMapper.toResponse(save(hackathon));
    }

    @Transactional
    public void delete(UUID hackathonId, UUID actorId, boolean admin) {
        Hackathon hackathon = load(hackathonId);
        HackathonAccessPolicy.assertCanManage(hackathon, actorId, admin);
        // Child rows (problem statements, registrations, teams, ...) are removed
        // by ON DELETE CASCADE in the schema.
        hackathonRepository.delete(hackathon);
    }

    private Hackathon load(UUID hackathonId) {
        return hackathonRepository.findById(hackathonId)
                .orElseThrow(() -> new ResourceNotFoundException("Hackathon not found"));
    }

    private Hackathon save(Hackathon hackathon) {
        try {
            return hackathonRepository.saveAndFlush(hackathon);
        } catch (DataIntegrityViolationException exception) {
            // Two concurrent creates can both pass uniqueSlug(); the unique
            // constraint is the source of truth.
            throw new ConflictException("A hackathon with this slug already exists");
        }
    }

    private String uniqueSlug(String baseSlug) {
        if (!hackathonRepository.existsBySlug(baseSlug)) {
            return baseSlug;
        }
        for (int suffix = 2; suffix <= 100; suffix++) {
            String candidate = SlugUtils.withSuffix(baseSlug, suffix);
            if (!hackathonRepository.existsBySlug(candidate)) {
                return candidate;
            }
        }
        throw new ConflictException(
                "Could not derive a unique slug from the title; please provide a slug explicitly");
    }

    private static Specification<Hackathon> combine(List<Specification<Hackathon>> specifications) {
        Specification<Hackathon> result = null;
        for (Specification<Hackathon> specification : specifications) {
            if (specification == null) {
                continue;
            }
            result = result == null ? specification : result.and(specification);
        }
        return result;
    }

    private static Pageable pageable(int page, int size, String sortBy, String direction) {
        return PageRequest.of(page, size, sort(sortBy, direction));
    }

    private static Sort sort(String sortBy, String direction) {
        String field = sortBy == null || sortBy.isBlank() ? "createdAt" : sortBy.trim();
        if (!SORTABLE_FIELDS.contains(field)) {
            throw new BadRequestException(
                    "Unsupported sort field '%s'. Allowed: %s"
                            .formatted(field, String.join(", ", SORTABLE_FIELDS)));
        }

        Sort.Direction sortDirection;
        if (direction == null || direction.isBlank() || "desc".equalsIgnoreCase(direction)) {
            sortDirection = Sort.Direction.DESC;
        } else if ("asc".equalsIgnoreCase(direction)) {
            sortDirection = Sort.Direction.ASC;
        } else {
            throw new BadRequestException("Sort direction must be 'asc' or 'desc'");
        }

        // Secondary key keeps pagination stable when many rows share a timestamp.
        return Sort.by(sortDirection, field).and(Sort.by(Sort.Direction.ASC, "id"));
    }

    private static void validateTeamSize(int teamMinSize, int teamMaxSize) {
        if (teamMinSize > teamMaxSize) {
            throw new BadRequestException(
                    "Minimum team size cannot exceed maximum team size");
        }
    }

    private static void validateWindows(
            Instant registrationStart,
            Instant registrationEnd,
            Instant startDate,
            Instant endDate) {

        if (registrationStart != null && registrationEnd != null
                && registrationStart.isAfter(registrationEnd)) {
            throw new BadRequestException(
                    "Registration start must be before registration end");
        }
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new BadRequestException("Start date must be before end date");
        }
        if (registrationEnd != null && startDate != null
                && registrationEnd.isAfter(startDate)) {
            throw new BadRequestException(
                    "Registration must close on or before the event start date");
        }
    }

    /** Empty strings clear optional text fields instead of storing whitespace. */
    private static String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
