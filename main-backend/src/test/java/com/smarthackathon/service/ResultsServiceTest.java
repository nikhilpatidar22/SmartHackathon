package com.smarthackathon.service;

import com.smarthackathon.dto.HackathonResponse;
import com.smarthackathon.dto.LeaderboardEntryResponse;
import com.smarthackathon.dto.PageResponse;
import com.smarthackathon.entity.EvaluationCriterion;
import com.smarthackathon.entity.Hackathon;
import com.smarthackathon.entity.HackathonStatus;
import com.smarthackathon.entity.JudgeAssignment;
import com.smarthackathon.entity.Project;
import com.smarthackathon.entity.Score;
import com.smarthackathon.entity.Team;
import com.smarthackathon.entity.User;
import com.smarthackathon.repository.EvaluationCriterionRepository;
import com.smarthackathon.repository.HackathonRepository;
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
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResultsServiceTest {

    @Mock
    private HackathonRepository hackathonRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private EvaluationCriterionRepository criterionRepository;

    @Mock
    private ScoreRepository scoreRepository;

    @Mock
    private JudgeAssignmentRepository assignmentRepository;

    @InjectMocks
    private ResultsService resultsService;

    private UUID hackathonId;
    private UUID organizerId;
    private UUID judgeId;
    private UUID outsiderId;

    private Hackathon hackathon;
    private Project projectA;
    private Project projectB;
    private Project projectC;
    private EvaluationCriterion criterion1;
    private EvaluationCriterion criterion2;

    @BeforeEach
    void setUp() {
        hackathonId = UUID.randomUUID();
        organizerId = UUID.randomUUID();
        judgeId = UUID.randomUUID();
        outsiderId = UUID.randomUUID();

        User organizer = user(organizerId);
        User judge = user(judgeId);
        User leader = user(UUID.randomUUID());

        hackathon = new Hackathon("Hack", "hack", organizer);
        hackathon.setStatus(HackathonStatus.UPCOMING);
        ReflectionTestUtils.setField(hackathon, "id", hackathonId);

        criterion1 = criterion("Innovation", "10.00", "2.00");
        criterion2 = criterion("Presentation", "5.00", "1.00");

        projectA = project("Project A", "Alpha", leader);
        projectB = project("Project B", "Beta", leader);
        projectC = project("Project C", "Gamma", leader);

        JudgeAssignment assignmentA = new JudgeAssignment(hackathon, judge, projectA);
        JudgeAssignment assignmentB = new JudgeAssignment(hackathon, judge, projectB);

        List<Score> scores = List.of(
                new Score(assignmentA, criterion1, new BigDecimal("8.00")),
                new Score(assignmentA, criterion2, new BigDecimal("4.00")),
                new Score(assignmentB, criterion1, new BigDecimal("5.00")),
                new Score(assignmentB, criterion2, new BigDecimal("5.00")));

        lenient().when(hackathonRepository.findById(hackathonId)).thenReturn(Optional.of(hackathon));
        lenient().when(hackathonRepository.saveAndFlush(any(Hackathon.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        lenient().when(criterionRepository.findAllByHackathonIdOrderByCreatedAtAscIdAsc(hackathonId))
                .thenReturn(List.of(criterion1, criterion2));
        lenient().when(projectRepository.findAllByHackathonId(hackathonId))
                .thenReturn(List.of(projectA, projectB, projectC));
        lenient().when(scoreRepository.findAllByJudgeAssignmentHackathonId(hackathonId))
                .thenReturn(scores);
        lenient().when(assignmentRepository.countByProjectId(projectA.getId())).thenReturn(1L);
        lenient().when(assignmentRepository.countByProjectId(projectB.getId())).thenReturn(1L);
        lenient().when(assignmentRepository.countByProjectId(projectC.getId())).thenReturn(0L);
        lenient().when(projectRepository.findById(projectA.getId())).thenReturn(Optional.of(projectA));
        lenient().when(assignmentRepository.existsByJudgeIdAndProjectId(judgeId, projectA.getId()))
                .thenReturn(true);
    }

    private static User user(UUID id) {
        User user = mock(User.class);
        lenient().when(user.getId()).thenReturn(id);
        lenient().when(user.getName()).thenReturn("User");
        return user;
    }

    private EvaluationCriterion criterion(String name, String maxScore, String weight) {
        EvaluationCriterion criterion = new EvaluationCriterion(
                name, new BigDecimal(maxScore), new BigDecimal(weight), hackathon);
        ReflectionTestUtils.setField(criterion, "id", UUID.randomUUID());
        return criterion;
    }

    private Project project(String title, String teamName, User leader) {
        Team team = new Team(teamName, "CODE1234", hackathon, leader);
        ReflectionTestUtils.setField(team, "id", UUID.randomUUID());
        Project project = new Project(title, team, hackathon);
        ReflectionTestUtils.setField(project, "id", UUID.randomUUID());
        return project;
    }

    @Test
    void leaderboardIsHiddenFromParticipantsBeforePublication() {
        assertThatThrownBy(() -> resultsService.leaderboard(hackathonId, outsiderId, false, 0, 20))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("not been published");
    }

    @Test
    void organizerPreviewsWeightedRanksBeforePublication() {
        PageResponse<LeaderboardEntryResponse> board =
                resultsService.leaderboard(hackathonId, organizerId, false, 0, 20);

        assertThat(board.content()).hasSize(3);

        LeaderboardEntryResponse first = board.content().get(0);
        assertThat(first.projectTitle()).isEqualTo("Project A");
        assertThat(first.rank()).isEqualTo(1);
        assertThat(first.weightedTotal()).isEqualByComparingTo("2.40");
        assertThat(first.percentage()).isEqualByComparingTo("80.00");
        assertThat(first.scoredCriterionCount()).isEqualTo(2);
        assertThat(first.breakdown().get(0).averageScore()).isEqualByComparingTo("8.0000");

        LeaderboardEntryResponse second = board.content().get(1);
        assertThat(second.projectTitle()).isEqualTo("Project B");
        assertThat(second.rank()).isEqualTo(2);
        assertThat(second.weightedTotal()).isEqualByComparingTo("2.00");
        assertThat(second.percentage()).isEqualByComparingTo("66.67");

        LeaderboardEntryResponse unscored = board.content().get(2);
        assertThat(unscored.projectTitle()).isEqualTo("Project C");
        assertThat(unscored.rank()).isNull();
        assertThat(unscored.scoredCriterionCount()).isZero();
        assertThat(unscored.breakdown().get(0).averageScore()).isNull();
    }

    @Test
    void publishAndUnpublishAreIdempotent() {
        HackathonResponse published = resultsService.publish(hackathonId, organizerId, false);
        assertThat(published.resultsPublishedAt()).isNotNull();

        HackathonResponse publishedAgain = resultsService.publish(hackathonId, organizerId, false);
        assertThat(publishedAgain.resultsPublishedAt())
                .isEqualTo(published.resultsPublishedAt());

        HackathonResponse unpublished = resultsService.unpublish(hackathonId, organizerId, false);
        assertThat(unpublished.resultsPublishedAt()).isNull();

        HackathonResponse unpublishedAgain = resultsService.unpublish(hackathonId, organizerId, false);
        assertThat(unpublishedAgain.resultsPublishedAt()).isNull();
    }

    @Test
    void assignedJudgeCanPreviewAProjectSummaryBeforePublication() {
        LeaderboardEntryResponse summary =
                resultsService.projectSummary(projectA.getId(), judgeId, false);

        assertThat(summary.rank()).isEqualTo(1);
        assertThat(summary.weightedTotal()).isEqualByComparingTo("2.40");
    }

    @Test
    void outsiderCannotPreviewAProjectSummaryBeforePublication() {
        assertThatThrownBy(() ->
                resultsService.projectSummary(projectA.getId(), outsiderId, false))
                .isInstanceOf(AccessDeniedException.class);
    }
}
