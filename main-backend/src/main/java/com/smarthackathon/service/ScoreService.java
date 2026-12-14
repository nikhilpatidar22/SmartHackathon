package com.smarthackathon.service;

import com.smarthackathon.dto.CreateScoreRequest;
import com.smarthackathon.dto.PageResponse;
import com.smarthackathon.dto.ScoreResponse;
import com.smarthackathon.dto.UpdateScoreRequest;
import com.smarthackathon.entity.EvaluationCriterion;
import com.smarthackathon.entity.JudgeAssignment;
import com.smarthackathon.entity.Project;
import com.smarthackathon.entity.Score;
import com.smarthackathon.exception.BadRequestException;
import com.smarthackathon.exception.ConflictException;
import com.smarthackathon.exception.ResourceNotFoundException;
import com.smarthackathon.mapper.ScoreMapper;
import com.smarthackathon.repository.EvaluationCriterionRepository;
import com.smarthackathon.repository.JudgeAssignmentRepository;
import com.smarthackathon.repository.ProjectRepository;
import com.smarthackathon.repository.ScoreRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Score recording. Only the assigned judge may create/update scores, every
 * score must lie within 0..criterion.maxScore, and there is at most one score
 * per (assignment, criterion) — POST conflicts on duplicates, PUT upserts.
 */
@Service
public class ScoreService {

    private final ScoreRepository scoreRepository;
    private final JudgeAssignmentRepository assignmentRepository;
    private final EvaluationCriterionRepository criterionRepository;
    private final ProjectRepository projectRepository;

    public ScoreService(
            ScoreRepository scoreRepository,
            JudgeAssignmentRepository assignmentRepository,
            EvaluationCriterionRepository criterionRepository,
            ProjectRepository projectRepository) {
        this.scoreRepository = scoreRepository;
        this.assignmentRepository = assignmentRepository;
        this.criterionRepository = criterionRepository;
        this.projectRepository = projectRepository;
    }

    @Transactional
    public ScoreResponse create(
            UUID assignmentId, CreateScoreRequest request, UUID actorId, boolean admin) {

        JudgeAssignment assignment = loadAssignment(assignmentId);
        assertScorable(assignment, actorId);

        EvaluationCriterion criterion = resolveCriterion(request.criterionId(), assignment);
        assertWithinRange(request.score(), criterion);

        if (scoreRepository.findByJudgeAssignmentIdAndCriterionId(assignmentId, criterion.getId()).isPresent()) {
            throw new ConflictException(
                    "A score for this criterion already exists; use PUT to update it");
        }

        Score score = new Score(assignment, criterion, request.score());
        score.setFeedback(clean(request.feedback()));
        return ScoreMapper.toResponse(save(score));
    }

    /** Creates the score if missing, otherwise updates score/feedback. */
    @Transactional
    public ScoreResponse upsert(
            UUID assignmentId, UUID criterionId, UpdateScoreRequest request, UUID actorId, boolean admin) {

        JudgeAssignment assignment = loadAssignment(assignmentId);
        assertScorable(assignment, actorId);

        EvaluationCriterion criterion = resolveCriterion(criterionId, assignment);
        assertWithinRange(request.score(), criterion);

        Score score = scoreRepository.findByJudgeAssignmentIdAndCriterionId(assignmentId, criterion.getId())
                .orElseGet(() -> new Score(assignment, criterion, request.score()));

        score.setScore(request.score());
        if (request.feedback() != null) {
            score.setFeedback(clean(request.feedback()));
        }
        score.setEvaluatedAt(Instant.now());

        return ScoreMapper.toResponse(save(score));
    }

    @Transactional
    public void delete(UUID assignmentId, UUID criterionId, UUID actorId, boolean admin) {
        JudgeAssignment assignment = loadAssignment(assignmentId);
        HackathonAccessPolicy.assertVisible(assignment.getHackathon(), actorId, admin);

        if (!admin && !JudgeAccessPolicy.isJudge(assignment, actorId)) {
            throw new AccessDeniedException(
                    "Only the assigned judge or an ADMIN can delete this score");
        }

        Score score = scoreRepository.findByJudgeAssignmentIdAndCriterionId(assignmentId, criterionId)
                .orElseThrow(() -> new ResourceNotFoundException("Score not found"));
        scoreRepository.delete(score);
    }

    @Transactional(readOnly = true)
    public PageResponse<ScoreResponse> listForAssignment(
            UUID assignmentId, UUID actorId, boolean admin, int page, int size) {

        JudgeAssignment assignment = loadAssignment(assignmentId);
        HackathonAccessPolicy.assertVisible(assignment.getHackathon(), actorId, admin);
        JudgeAccessPolicy.assertCanViewAssignment(assignment, actorId, admin);

        Pageable pageable = PageRequest.of(
                page, size, Sort.by(Sort.Direction.ASC, "criterion.name").and(Sort.by("id")));
        Page<Score> result = scoreRepository.findByJudgeAssignmentId(assignmentId, pageable);

        return PageResponse.of(result, ScoreMapper::toResponse);
    }

    /**
     * All scores recorded against a project. Visible to the organizer/ADMIN
     * and to judges assigned to the project; hidden from everyone else.
     */
    @Transactional(readOnly = true)
    public PageResponse<ScoreResponse> listForProject(
            UUID projectId, UUID actorId, boolean admin, int page, int size) {

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
        HackathonAccessPolicy.assertVisible(project.getHackathon(), actorId, admin);

        boolean isOrganizer = project.getHackathon().getOrganizer().getId().equals(actorId);
        boolean isAssignedJudge = assignmentRepository.existsByJudgeIdAndProjectId(actorId, projectId);
        if (!admin && !isOrganizer && !isAssignedJudge) {
            throw new AccessDeniedException(
                    "Only the organizer, an assigned judge or an ADMIN can view project scores");
        }

        Pageable pageable = PageRequest.of(
                page, size,
                Sort.by(Sort.Direction.DESC, "evaluatedAt").and(Sort.by("id")));
        Page<Score> result = scoreRepository.findByJudgeAssignmentProjectId(projectId, pageable);

        return PageResponse.of(result, ScoreMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public ScoreResponse get(UUID scoreId, UUID actorId, boolean admin) {
        Score score = scoreRepository.findById(scoreId)
                .orElseThrow(() -> new ResourceNotFoundException("Score not found"));
        JudgeAssignment assignment = score.getJudgeAssignment();
        HackathonAccessPolicy.assertVisible(assignment.getHackathon(), actorId, admin);
        JudgeAccessPolicy.assertCanViewAssignment(assignment, actorId, admin);
        return ScoreMapper.toResponse(score);
    }

    private void assertScorable(JudgeAssignment assignment, UUID actorId) {
        // Visibility first so draft hackathons stay hidden (404), then the
        // assigned-judge check (403).
        HackathonAccessPolicy.assertVisible(assignment.getHackathon(), actorId, false);
        JudgeAccessPolicy.assertAssignedJudge(assignment, actorId);
    }

    private EvaluationCriterion resolveCriterion(UUID criterionId, JudgeAssignment assignment) {
        EvaluationCriterion criterion = criterionRepository.findById(criterionId)
                .orElseThrow(() -> new ResourceNotFoundException("Evaluation criterion not found"));
        if (!criterion.getHackathon().getId().equals(assignment.getHackathon().getId())) {
            throw new BadRequestException(
                    "The criterion does not belong to this hackathon");
        }
        return criterion;
    }

    private static void assertWithinRange(BigDecimal score, EvaluationCriterion criterion) {
        if (score.compareTo(BigDecimal.ZERO) < 0 || score.compareTo(criterion.getMaxScore()) > 0) {
            throw new BadRequestException(
                    "Score must be between 0 and " + criterion.getMaxScore().toPlainString()
                            + " for criterion '" + criterion.getName() + "'");
        }
    }

    private Score save(Score score) {
        try {
            return scoreRepository.saveAndFlush(score);
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException(
                    "A score for this criterion already exists for this assignment");
        }
    }

    private JudgeAssignment loadAssignment(UUID assignmentId) {
        return assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Judge assignment not found"));
    }

    private static String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
