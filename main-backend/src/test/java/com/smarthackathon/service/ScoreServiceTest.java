package com.smarthackathon.service;

import com.smarthackathon.dto.CreateScoreRequest;
import com.smarthackathon.dto.ScoreResponse;
import com.smarthackathon.dto.UpdateScoreRequest;
import com.smarthackathon.entity.EvaluationCriterion;
import com.smarthackathon.entity.Hackathon;
import com.smarthackathon.entity.HackathonStatus;
import com.smarthackathon.entity.JudgeAssignment;
import com.smarthackathon.entity.Project;
import com.smarthackathon.entity.Score;
import com.smarthackathon.entity.Team;
import com.smarthackathon.entity.User;
import com.smarthackathon.exception.BadRequestException;
import com.smarthackathon.exception.ConflictException;
import com.smarthackathon.repository.EvaluationCriterionRepository;
import com.smarthackathon.repository.JudgeAssignmentRepository;
import com.smarthackathon.repository.ProjectRepository;
import com.smarthackathon.repository.ScoreRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ScoreServiceTest {

    @Mock
    private ScoreRepository scoreRepository;

    @Mock
    private JudgeAssignmentRepository assignmentRepository;

    @Mock
    private EvaluationCriterionRepository criterionRepository;

    @Mock
    private ProjectRepository projectRepository;

    @InjectMocks
    private ScoreService scoreService;

    private UUID hackathonId;
    private UUID assignmentId;
    private UUID criterion1Id;
    private UUID criterion2Id;
    private UUID judgeId;
    private UUID outsiderId;

    private Hackathon hackathon;
    private JudgeAssignment assignment;
    private EvaluationCriterion criterion1;
    private EvaluationCriterion criterion2;

    @BeforeEach
    void setUp() {
        hackathonId = UUID.randomUUID();
        assignmentId = UUID.randomUUID();
        criterion1Id = UUID.randomUUID();
        criterion2Id = UUID.randomUUID();
        judgeId = UUID.randomUUID();
        outsiderId = UUID.randomUUID();

        User organizer = user(UUID.randomUUID());
        User leader = user(UUID.randomUUID());
        User judge = user(judgeId);

        hackathon = new Hackathon("Hack", "hack", organizer);
        hackathon.setStatus(HackathonStatus.UPCOMING);
        ReflectionTestUtils.setField(hackathon, "id", hackathonId);

        Team team = new Team("Alpha", "CODE1234", hackathon, leader);
        ReflectionTestUtils.setField(team, "id", UUID.randomUUID());

        Project project = new Project("Vision Helper", team, hackathon);
        ReflectionTestUtils.setField(project, "id", UUID.randomUUID());

        assignment = new JudgeAssignment(hackathon, judge, project);
        ReflectionTestUtils.setField(assignment, "id", assignmentId);

        criterion1 = new EvaluationCriterion(
                "Innovation", new BigDecimal("10.00"), BigDecimal.ONE, hackathon);
        ReflectionTestUtils.setField(criterion1, "id", criterion1Id);

        criterion2 = new EvaluationCriterion(
                "Presentation", new BigDecimal("5.00"), BigDecimal.ONE, hackathon);
        ReflectionTestUtils.setField(criterion2, "id", criterion2Id);

        lenient().when(assignmentRepository.findById(assignmentId)).thenReturn(Optional.of(assignment));
        lenient().when(criterionRepository.findById(criterion1Id)).thenReturn(Optional.of(criterion1));
        lenient().when(criterionRepository.findById(criterion2Id)).thenReturn(Optional.of(criterion2));
        lenient().when(scoreRepository.saveAndFlush(any(Score.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private static User user(UUID id) {
        User user = mock(User.class);
        lenient().when(user.getId()).thenReturn(id);
        lenient().when(user.getName()).thenReturn("User");
        return user;
    }

    @Test
    void assignedJudgeCreatesAScoreWithinRange() {
        when(scoreRepository.findByJudgeAssignmentIdAndCriterionId(assignmentId, criterion1Id))
                .thenReturn(Optional.empty());

        ScoreResponse response = scoreService.create(
                assignmentId,
                new CreateScoreRequest(criterion1Id, new BigDecimal("8.50"), "Strong idea"),
                judgeId,
                false);

        assertThat(response.score()).isEqualByComparingTo("8.50");
        assertThat(response.criterionName()).isEqualTo("Innovation");
        assertThat(response.feedback()).isEqualTo("Strong idea");
    }

    @Test
    void scoreAboveTheCriterionMaximumIsRejected() {
        assertThatThrownBy(() -> scoreService.create(
                assignmentId,
                new CreateScoreRequest(criterion1Id, new BigDecimal("10.01"), null),
                judgeId,
                false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("between 0 and 10.00");

        verify(scoreRepository, never()).saveAndFlush(any(Score.class));
    }

    @Test
    void duplicateCreateConflictsAndPointsToUpsert() {
        Score existing = new Score(assignment, criterion1, new BigDecimal("5.00"));
        when(scoreRepository.findByJudgeAssignmentIdAndCriterionId(assignmentId, criterion1Id))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> scoreService.create(
                assignmentId,
                new CreateScoreRequest(criterion1Id, new BigDecimal("6.00"), null),
                judgeId,
                false))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("use PUT");
    }

    @Test
    void upsertUpdatesAnExistingScore() {
        Score existing = new Score(assignment, criterion1, new BigDecimal("5.00"));
        existing.setFeedback("initial");
        when(scoreRepository.findByJudgeAssignmentIdAndCriterionId(assignmentId, criterion1Id))
                .thenReturn(Optional.of(existing));

        ScoreResponse response = scoreService.upsert(
                assignmentId,
                criterion1Id,
                new UpdateScoreRequest(new BigDecimal("9.25"), null),
                judgeId,
                false);

        assertThat(response.score()).isEqualByComparingTo("9.25");
        assertThat(response.feedback()).isEqualTo("initial");
    }

    @Test
    void nonAssignedUserCannotScore() {
        assertThatThrownBy(() -> scoreService.create(
                assignmentId,
                new CreateScoreRequest(criterion1Id, new BigDecimal("8.00"), null),
                outsiderId,
                false))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void criterionFromAnotherHackathonIsRejected() {
        UUID foreignId = UUID.randomUUID();
        User otherOrganizer = user(UUID.randomUUID());
        Hackathon otherHackathon = new Hackathon("Other", "other", otherOrganizer);
        ReflectionTestUtils.setField(otherHackathon, "id", UUID.randomUUID());
        EvaluationCriterion foreign = new EvaluationCriterion(
                "Foreign", new BigDecimal("10.00"), BigDecimal.ONE, otherHackathon);
        when(criterionRepository.findById(foreignId)).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> scoreService.create(
                assignmentId,
                new CreateScoreRequest(foreignId, new BigDecimal("8.00"), null),
                judgeId,
                false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("does not belong");
    }

    @Test
    void outsiderCannotDeleteAScore() {
        assertThatThrownBy(() -> scoreService.delete(assignmentId, criterion1Id, outsiderId, false))
                .isInstanceOf(AccessDeniedException.class);

        verify(scoreRepository, never()).delete(any(Score.class));
    }
}
