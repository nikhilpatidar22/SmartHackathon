package com.smarthackathon.service;

import com.smarthackathon.dto.CriterionScoreResponse;
import com.smarthackathon.dto.HackathonResponse;
import com.smarthackathon.dto.LeaderboardEntryResponse;
import com.smarthackathon.dto.PageResponse;
import com.smarthackathon.entity.EvaluationCriterion;
import com.smarthackathon.entity.Hackathon;
import com.smarthackathon.entity.Project;
import com.smarthackathon.entity.Score;
import com.smarthackathon.exception.ResourceNotFoundException;
import com.smarthackathon.mapper.HackathonMapper;
import com.smarthackathon.repository.EvaluationCriterionRepository;
import com.smarthackathon.repository.HackathonRepository;
import com.smarthackathon.repository.JudgeAssignmentRepository;
import com.smarthackathon.repository.ProjectRepository;
import com.smarthackathon.repository.ScoreRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Weighted leaderboard and result publication.
 *
 * Aggregation formula (per project, per criterion):
 *   averageScore  = mean of scores across judges who scored that criterion
 *   contribution  = (averageScore / maxScore) * weight
 *   weightedTotal = sum of contributions, rounded to 2 decimals
 *   percentage    = weightedTotal / sum(all weights) * 100, rounded to 2dp
 *
 * Ranks use competition ranking ("1224") on the rounded weightedTotal among
 * projects with at least one score; unscored projects get a null rank and
 * sort last. Ranking is recomputed from live scores on every request, so
 * publishing is just a visibility gate on `results_published_at`.
 */
@Service
public class ResultsService {

    private final HackathonRepository hackathonRepository;
    private final ProjectRepository projectRepository;
    private final EvaluationCriterionRepository criterionRepository;
    private final ScoreRepository scoreRepository;
    private final JudgeAssignmentRepository assignmentRepository;

    public ResultsService(
            HackathonRepository hackathonRepository,
            ProjectRepository projectRepository,
            EvaluationCriterionRepository criterionRepository,
            ScoreRepository scoreRepository,
            JudgeAssignmentRepository assignmentRepository) {
        this.hackathonRepository = hackathonRepository;
        this.projectRepository = projectRepository;
        this.criterionRepository = criterionRepository;
        this.scoreRepository = scoreRepository;
        this.assignmentRepository = assignmentRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<LeaderboardEntryResponse> leaderboard(
            UUID hackathonId, UUID actorId, boolean admin, int page, int size) {

        Hackathon hackathon = loadHackathon(hackathonId);
        HackathonAccessPolicy.assertVisible(hackathon, actorId, admin);
        assertResultsViewable(hackathon, actorId, admin);

        List<LeaderboardEntryResponse> entries = computeEntries(hackathon);
        return paginate(entries, page, size);
    }

    /**
     * One project's weighted summary. Organizers, ADMINs and judges assigned
     * to the project may preview it before publication; everyone else needs
     * published results.
     */
    @Transactional(readOnly = true)
    public LeaderboardEntryResponse projectSummary(UUID projectId, UUID actorId, boolean admin) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
        Hackathon hackathon = project.getHackathon();
        HackathonAccessPolicy.assertVisible(hackathon, actorId, admin);

        boolean isOrganizer = hackathon.getOrganizer().getId().equals(actorId);
        boolean isAssignedJudge = assignmentRepository.existsByJudgeIdAndProjectId(actorId, projectId);
        if (!admin && !isOrganizer && !isAssignedJudge) {
            assertResultsViewable(hackathon, actorId, admin);
        }

        return computeEntries(hackathon).stream()
                .filter(entry -> entry.projectId().equals(projectId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
    }

    /** Idempotent: publishing an already-published hackathon changes nothing. */
    @Transactional
    public HackathonResponse publish(UUID hackathonId, UUID actorId, boolean admin) {
        Hackathon hackathon = loadHackathon(hackathonId);
        HackathonAccessPolicy.assertCanManage(hackathon, actorId, admin);

        if (hackathon.getResultsPublishedAt() == null) {
            hackathon.setResultsPublishedAt(Instant.now());
            hackathon = hackathonRepository.saveAndFlush(hackathon);
        }
        return HackathonMapper.toResponse(hackathon);
    }

    /** Idempotent: unpublishing an unpublished hackathon changes nothing. */
    @Transactional
    public HackathonResponse unpublish(UUID hackathonId, UUID actorId, boolean admin) {
        Hackathon hackathon = loadHackathon(hackathonId);
        HackathonAccessPolicy.assertCanManage(hackathon, actorId, admin);

        if (hackathon.getResultsPublishedAt() != null) {
            hackathon.setResultsPublishedAt(null);
            hackathon = hackathonRepository.saveAndFlush(hackathon);
        }
        return HackathonMapper.toResponse(hackathon);
    }

    // ------------------------------------------------------------- aggregation

    private List<LeaderboardEntryResponse> computeEntries(Hackathon hackathon) {
        List<EvaluationCriterion> criteria =
                criterionRepository.findAllByHackathonIdOrderByCreatedAtAscIdAsc(hackathon.getId());
        List<Project> projects = projectRepository.findAllByHackathonId(hackathon.getId());
        List<Score> scores = scoreRepository.findAllByJudgeAssignmentHackathonId(hackathon.getId());

        BigDecimal totalWeight = criteria.stream()
                .map(EvaluationCriterion::getWeight)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // projectId -> criterionId -> scores
        Map<UUID, Map<UUID, List<Score>>> scoresByProject = new HashMap<>();
        Map<UUID, Instant> lastEvaluatedByProject = new HashMap<>();
        for (Score score : scores) {
            UUID projectId = score.getJudgeAssignment().getProject().getId();
            scoresByProject
                    .computeIfAbsent(projectId, key -> new HashMap<>())
                    .computeIfAbsent(score.getCriterion().getId(), key -> new ArrayList<>())
                    .add(score);
            lastEvaluatedByProject.merge(
                    projectId, score.getEvaluatedAt(),
                    (current, candidate) -> candidate.isAfter(current) ? candidate : current);
        }

        List<LeaderboardEntryResponse> entries = new ArrayList<>();
        for (Project project : projects) {
            Map<UUID, List<Score>> byCriterion =
                    scoresByProject.getOrDefault(project.getId(), Map.of());

            List<CriterionScoreResponse> breakdown = new ArrayList<>();
            BigDecimal weightedTotal = BigDecimal.ZERO;
            int scoredCriteria = 0;

            for (EvaluationCriterion criterion : criteria) {
                List<Score> criterionScores =
                        byCriterion.getOrDefault(criterion.getId(), List.of());

                BigDecimal average = null;
                BigDecimal contribution = BigDecimal.ZERO.setScale(2);
                if (!criterionScores.isEmpty()) {
                    scoredCriteria++;
                    BigDecimal sum = criterionScores.stream()
                            .map(Score::getScore)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    average = sum.divide(
                            BigDecimal.valueOf(criterionScores.size()), 4, RoundingMode.HALF_UP);
                    contribution = average
                            .divide(criterion.getMaxScore(), 4, RoundingMode.HALF_UP)
                            .multiply(criterion.getWeight())
                            .setScale(4, RoundingMode.HALF_UP);
                }
                weightedTotal = weightedTotal.add(contribution);

                breakdown.add(new CriterionScoreResponse(
                        criterion.getId(),
                        criterion.getName(),
                        criterion.getMaxScore(),
                        criterion.getWeight(),
                        criterionScores.size(),
                        average,
                        contribution.setScale(2, RoundingMode.HALF_UP)));
            }

            BigDecimal total = weightedTotal.setScale(2, RoundingMode.HALF_UP);
            BigDecimal percentage = totalWeight.compareTo(BigDecimal.ZERO) == 0
                    ? null
                    : total.divide(totalWeight, 4, RoundingMode.HALF_UP)
                            .multiply(BigDecimal.valueOf(100))
                            .setScale(2, RoundingMode.HALF_UP);

            entries.add(new LeaderboardEntryResponse(
                    null,
                    project.getId(),
                    project.getTitle(),
                    project.getTeam().getId(),
                    project.getTeam().getName(),
                    total,
                    percentage,
                    totalWeight.setScale(2),
                    scoredCriteria,
                    criteria.size(),
                    assignmentRepository.countByProjectId(project.getId()),
                    lastEvaluatedByProject.get(project.getId()),
                    breakdown));
        }

        return rank(entries);
    }

    /** Competition ranking among scored projects; unscored projects go last. */
    private static List<LeaderboardEntryResponse> rank(List<LeaderboardEntryResponse> entries) {
        List<LeaderboardEntryResponse> scored = new ArrayList<>();
        List<LeaderboardEntryResponse> unscored = new ArrayList<>();
        for (LeaderboardEntryResponse entry : entries) {
            (entry.scoredCriterionCount() > 0 ? scored : unscored).add(entry);
        }

        scored.sort(Comparator
                .comparing(LeaderboardEntryResponse::weightedTotal, Comparator.reverseOrder())
                .thenComparing(LeaderboardEntryResponse::projectTitle));

        List<LeaderboardEntryResponse> ranked = new ArrayList<>();
        BigDecimal previousTotal = null;
        int previousRank = 0;
        for (int index = 0; index < scored.size(); index++) {
            LeaderboardEntryResponse entry = scored.get(index);
            int currentRank = previousTotal != null
                    && entry.weightedTotal().compareTo(previousTotal) == 0
                    ? previousRank
                    : index + 1;
            ranked.add(withRank(entry, currentRank));
            previousTotal = entry.weightedTotal();
            previousRank = currentRank;
        }

        unscored.sort(Comparator.comparing(LeaderboardEntryResponse::projectTitle));
        ranked.addAll(unscored);
        return ranked;
    }

    private static LeaderboardEntryResponse withRank(LeaderboardEntryResponse entry, int rank) {
        return new LeaderboardEntryResponse(
                rank,
                entry.projectId(),
                entry.projectTitle(),
                entry.teamId(),
                entry.teamName(),
                entry.weightedTotal(),
                entry.percentage(),
                entry.maxPossibleWeight(),
                entry.scoredCriterionCount(),
                entry.totalCriterionCount(),
                entry.judgeAssignmentCount(),
                entry.lastEvaluatedAt(),
                entry.breakdown());
    }

    private static PageResponse<LeaderboardEntryResponse> paginate(
            List<LeaderboardEntryResponse> entries, int page, int size) {

        int total = entries.size();
        int fromIndex = Math.min(page * size, total);
        int toIndex = Math.min(fromIndex + size, total);
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / size);

        return new PageResponse<>(
                entries.subList(fromIndex, toIndex),
                page,
                size,
                total,
                totalPages,
                page == 0,
                page >= totalPages - 1);
    }

    private static void assertResultsViewable(Hackathon hackathon, UUID actorId, boolean admin) {
        if (admin || hackathon.getOrganizer().getId().equals(actorId)) {
            return;
        }
        if (hackathon.getResultsPublishedAt() == null) {
            throw new AccessDeniedException("Results have not been published yet");
        }
    }

    private Hackathon loadHackathon(UUID hackathonId) {
        return hackathonRepository.findById(hackathonId)
                .orElseThrow(() -> new ResourceNotFoundException("Hackathon not found"));
    }
}
