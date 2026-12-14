package com.smarthackathon.service;

import com.smarthackathon.dto.CreateEvaluationCriterionRequest;
import com.smarthackathon.dto.EvaluationCriterionResponse;
import com.smarthackathon.dto.PageResponse;
import com.smarthackathon.dto.UpdateEvaluationCriterionRequest;
import com.smarthackathon.entity.EvaluationCriterion;
import com.smarthackathon.entity.Hackathon;
import com.smarthackathon.exception.BadRequestException;
import com.smarthackathon.exception.ConflictException;
import com.smarthackathon.exception.ResourceNotFoundException;
import com.smarthackathon.mapper.EvaluationCriterionMapper;
import com.smarthackathon.repository.EvaluationCriterionRepository;
import com.smarthackathon.repository.HackathonRepository;
import com.smarthackathon.repository.ScoreRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Evaluation criteria (the rubric) per hackathon. Managed by the organizer;
 * readable by anyone who can see the hackathon. A criterion's max score can
 * never be lowered below a score that was already awarded against it.
 */
@Service
public class EvaluationCriterionService {

    private final EvaluationCriterionRepository criterionRepository;
    private final HackathonRepository hackathonRepository;
    private final ScoreRepository scoreRepository;

    public EvaluationCriterionService(
            EvaluationCriterionRepository criterionRepository,
            HackathonRepository hackathonRepository,
            ScoreRepository scoreRepository) {
        this.criterionRepository = criterionRepository;
        this.hackathonRepository = hackathonRepository;
        this.scoreRepository = scoreRepository;
    }

    @Transactional
    public EvaluationCriterionResponse create(
            UUID hackathonId, CreateEvaluationCriterionRequest request, UUID actorId, boolean admin) {

        Hackathon hackathon = loadHackathon(hackathonId);
        HackathonAccessPolicy.assertCanManage(hackathon, actorId, admin);

        String name = cleanRequired(request.name(), "Name");
        assertNameAvailable(hackathonId, name, null);

        EvaluationCriterion criterion = new EvaluationCriterion(
                name, request.maxScore(), request.weight(), hackathon);
        criterion.setDescription(clean(request.description()));

        return EvaluationCriterionMapper.toResponse(save(criterion));
    }

    @Transactional(readOnly = true)
    public PageResponse<EvaluationCriterionResponse> list(
            UUID hackathonId, UUID actorId, boolean admin, int page, int size) {

        Hackathon hackathon = loadHackathon(hackathonId);
        HackathonAccessPolicy.assertVisible(hackathon, actorId, admin);

        Pageable pageable = PageRequest.of(
                page, size,
                Sort.by(Sort.Direction.ASC, "createdAt").and(Sort.by("id")));
        Page<EvaluationCriterion> result =
                criterionRepository.findByHackathonId(hackathonId, pageable);

        return PageResponse.of(result, EvaluationCriterionMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public EvaluationCriterionResponse get(UUID criterionId, UUID actorId, boolean admin) {
        EvaluationCriterion criterion = load(criterionId);
        HackathonAccessPolicy.assertVisible(criterion.getHackathon(), actorId, admin);
        return EvaluationCriterionMapper.toResponse(criterion);
    }

    @Transactional
    public EvaluationCriterionResponse update(
            UUID criterionId, UpdateEvaluationCriterionRequest request, UUID actorId, boolean admin) {

        EvaluationCriterion criterion = load(criterionId);
        HackathonAccessPolicy.assertCanManage(criterion.getHackathon(), actorId, admin);

        if (request.name() != null) {
            String name = cleanRequired(request.name(), "Name");
            if (!name.equalsIgnoreCase(criterion.getName())) {
                assertNameAvailable(criterion.getHackathon().getId(), name, criterion.getId());
                criterion.setName(name);
            }
        }
        if (request.description() != null) {
            criterion.setDescription(clean(request.description()));
        }
        if (request.maxScore() != null) {
            BigDecimal highestAwarded = scoreRepository.findMaxScoreByCriterionId(criterion.getId());
            if (highestAwarded != null && request.maxScore().compareTo(highestAwarded) < 0) {
                throw new BadRequestException(
                        "Max score cannot be lowered below an already awarded score of "
                                + highestAwarded.toPlainString());
            }
            criterion.setMaxScore(request.maxScore());
        }
        if (request.weight() != null) {
            criterion.setWeight(request.weight());
        }

        return EvaluationCriterionMapper.toResponse(save(criterion));
    }

    @Transactional
    public void delete(UUID criterionId, UUID actorId, boolean admin) {
        EvaluationCriterion criterion = load(criterionId);
        HackathonAccessPolicy.assertCanManage(criterion.getHackathon(), actorId, admin);
        // Scores recorded against this criterion cascade-delete.
        criterionRepository.delete(criterion);
    }

    private void assertNameAvailable(UUID hackathonId, String name, UUID excludedId) {
        boolean taken = excludedId == null
                ? criterionRepository.existsByHackathonIdAndNameIgnoreCase(hackathonId, name)
                : criterionRepository.existsByHackathonIdAndNameIgnoreCaseAndIdNot(hackathonId, name, excludedId);
        if (taken) {
            throw new ConflictException(
                    "A criterion with this name already exists in this hackathon");
        }
    }

    private EvaluationCriterion save(EvaluationCriterion criterion) {
        try {
            return criterionRepository.saveAndFlush(criterion);
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException(
                    "A criterion with this name already exists in this hackathon");
        }
    }

    private EvaluationCriterion load(UUID criterionId) {
        return criterionRepository.findById(criterionId)
                .orElseThrow(() -> new ResourceNotFoundException("Evaluation criterion not found"));
    }

    private Hackathon loadHackathon(UUID hackathonId) {
        return hackathonRepository.findById(hackathonId)
                .orElseThrow(() -> new ResourceNotFoundException("Hackathon not found"));
    }

    private static String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String cleanRequired(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new BadRequestException(fieldName + " cannot be blank");
        }
        return value.trim();
    }
}
