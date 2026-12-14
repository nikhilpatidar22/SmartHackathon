package com.smarthackathon.service;

import com.smarthackathon.dto.CreateProjectRequest;
import com.smarthackathon.dto.ProjectResponse;
import com.smarthackathon.dto.UpdateProjectRequest;
import com.smarthackathon.entity.Hackathon;
import com.smarthackathon.entity.HackathonStatus;
import com.smarthackathon.entity.ProblemStatement;
import com.smarthackathon.entity.Project;
import com.smarthackathon.entity.Team;
import com.smarthackathon.entity.TeamMember;
import com.smarthackathon.entity.TeamMemberStatus;
import com.smarthackathon.entity.User;
import com.smarthackathon.exception.BadRequestException;
import com.smarthackathon.exception.ConflictException;
import com.smarthackathon.repository.HackathonRepository;
import com.smarthackathon.repository.ProblemStatementRepository;
import com.smarthackathon.repository.ProjectRepository;
import com.smarthackathon.repository.SubmissionRepository;
import com.smarthackathon.repository.TeamMemberRepository;
import com.smarthackathon.repository.TeamRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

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
class ProjectServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private SubmissionRepository submissionRepository;

    @Mock
    private TeamRepository teamRepository;

    @Mock
    private HackathonRepository hackathonRepository;

    @Mock
    private ProblemStatementRepository problemStatementRepository;

    @Mock
    private TeamMemberRepository teamMemberRepository;

    @InjectMocks
    private ProjectService projectService;

    private UUID hackathonId;
    private UUID teamId;
    private UUID projectId;
    private UUID leaderId;
    private UUID memberId;
    private UUID outsiderId;

    private Hackathon hackathon;
    private Team team;
    private User leader;
    private User member;

    @BeforeEach
    void setUp() {
        hackathonId = UUID.randomUUID();
        teamId = UUID.randomUUID();
        projectId = UUID.randomUUID();
        leaderId = UUID.randomUUID();
        memberId = UUID.randomUUID();
        outsiderId = UUID.randomUUID();

        User organizer = user(UUID.randomUUID(), "Organizer");
        leader = user(leaderId, "Leader");
        member = user(memberId, "Member");

        hackathon = new Hackathon("Hack", "hack", organizer);
        hackathon.setStatus(HackathonStatus.UPCOMING);
        ReflectionTestUtils.setField(hackathon, "id", hackathonId);

        team = new Team("Alpha", "CODE1234", hackathon, leader);
        ReflectionTestUtils.setField(team, "id", teamId);

        lenient().when(teamRepository.findById(teamId)).thenReturn(Optional.of(team));
        lenient().when(teamMemberRepository.findByTeamIdAndUserId(teamId, leaderId))
                .thenReturn(Optional.of(new TeamMember(team, leader, TeamMemberStatus.ACTIVE)));
        lenient().when(teamMemberRepository.findByTeamIdAndUserId(teamId, memberId))
                .thenReturn(Optional.of(new TeamMember(team, member, TeamMemberStatus.ACTIVE)));
        lenient().when(projectRepository.saveAndFlush(any(Project.class)))
                .thenAnswer(invocation -> {
                    Project saved = invocation.getArgument(0);
                    ReflectionTestUtils.setField(saved, "id", projectId);
                    return saved;
                });
    }

    private static User user(UUID id, String name) {
        User user = mock(User.class);
        lenient().when(user.getId()).thenReturn(id);
        lenient().when(user.getName()).thenReturn(name);
        return user;
    }

    private Project existingProject() {
        Project project = new Project("Old Title", team, hackathon);
        ReflectionTestUtils.setField(project, "id", projectId);
        project.setGithubUrl("https://github.com/example/old");
        return project;
    }

    @Test
    void activeMemberCreatesAProjectLinkedToAProblemStatement() {
        UUID statementId = UUID.randomUUID();
        ProblemStatement statement = new ProblemStatement("AI for good", hackathon);
        ReflectionTestUtils.setField(statement, "id", statementId);
        when(problemStatementRepository.findById(statementId)).thenReturn(Optional.of(statement));
        when(projectRepository.existsByTeamId(teamId)).thenReturn(false);

        ProjectResponse response = projectService.create(
                teamId,
                new CreateProjectRequest(
                        "Vision Helper", "About it",
                        "https://github.com/example/vision", null, statementId),
                memberId,
                false);

        assertThat(response.title()).isEqualTo("Vision Helper");
        assertThat(response.teamId()).isEqualTo(teamId);
        assertThat(response.problemStatementId()).isEqualTo(statementId);
        assertThat(response.problemStatementTitle()).isEqualTo("AI for good");
        assertThat(response.submissionCount()).isZero();
        assertThat(response.latestSubmissionVersion()).isNull();
    }

    @Test
    void nonMemberCannotCreateAProject() {
        when(teamMemberRepository.findByTeamIdAndUserId(teamId, outsiderId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.create(
                teamId,
                new CreateProjectRequest("Nope", null, null, null, null),
                outsiderId,
                false))
                .isInstanceOf(AccessDeniedException.class);

        verify(projectRepository, never()).saveAndFlush(any(Project.class));
    }

    @Test
    void secondProjectForTheSameTeamConflicts() {
        when(projectRepository.existsByTeamId(teamId)).thenReturn(true);

        assertThatThrownBy(() -> projectService.create(
                teamId,
                new CreateProjectRequest("Second", null, null, null, null),
                leaderId,
                false))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already has a project");
    }

    @Test
    void problemStatementFromAnotherHackathonIsRejected() {
        UUID statementId = UUID.randomUUID();
        User otherOrganizer = user(UUID.randomUUID(), "Other Organizer");
        Hackathon otherHackathon = new Hackathon("Other", "other", otherOrganizer);
        ReflectionTestUtils.setField(otherHackathon, "id", UUID.randomUUID());
        ProblemStatement statement = new ProblemStatement("Foreign", otherHackathon);
        when(problemStatementRepository.findById(statementId)).thenReturn(Optional.of(statement));
        when(projectRepository.existsByTeamId(teamId)).thenReturn(false);

        assertThatThrownBy(() -> projectService.create(
                teamId,
                new CreateProjectRequest("Project", null, null, null, statementId),
                leaderId,
                false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("does not belong");
    }

    @Test
    void activeMemberUpdatesProjectAndClearsLinks() {
        Project project = existingProject();
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));

        ProjectResponse response = projectService.update(
                projectId,
                new UpdateProjectRequest("New Title", null, "", null, null),
                memberId,
                false);

        assertThat(response.title()).isEqualTo("New Title");
        assertThat(response.githubUrl()).isNull();
    }

    @Test
    void plainMemberCannotDeleteTheProject() {
        Project project = existingProject();
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));

        assertThatThrownBy(() -> projectService.delete(projectId, memberId, false))
                .isInstanceOf(AccessDeniedException.class);

        verify(projectRepository, never()).delete(any(Project.class));
    }
}
