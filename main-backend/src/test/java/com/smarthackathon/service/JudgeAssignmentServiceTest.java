package com.smarthackathon.service;

import com.smarthackathon.dto.CreateJudgeAssignmentRequest;
import com.smarthackathon.dto.JudgeAssignmentResponse;
import com.smarthackathon.entity.Hackathon;
import com.smarthackathon.entity.HackathonStatus;
import com.smarthackathon.entity.JudgeAssignment;
import com.smarthackathon.entity.Project;
import com.smarthackathon.entity.Role;
import com.smarthackathon.entity.Team;
import com.smarthackathon.entity.User;
import com.smarthackathon.exception.BadRequestException;
import com.smarthackathon.exception.ConflictException;
import com.smarthackathon.repository.HackathonRepository;
import com.smarthackathon.repository.JudgeAssignmentRepository;
import com.smarthackathon.repository.ProjectRepository;
import com.smarthackathon.repository.UserRepository;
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
class JudgeAssignmentServiceTest {

    @Mock
    private JudgeAssignmentRepository assignmentRepository;

    @Mock
    private HackathonRepository hackathonRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private JudgeAssignmentService assignmentService;

    private UUID hackathonId;
    private UUID projectId;
    private UUID assignmentId;
    private UUID organizerId;
    private UUID judgeId;
    private UUID outsiderId;

    private Hackathon hackathon;
    private Project project;
    private User judge;

    @BeforeEach
    void setUp() {
        hackathonId = UUID.randomUUID();
        projectId = UUID.randomUUID();
        assignmentId = UUID.randomUUID();
        organizerId = UUID.randomUUID();
        judgeId = UUID.randomUUID();
        outsiderId = UUID.randomUUID();

        User organizer = user(organizerId, "Organizer");
        User leader = user(UUID.randomUUID(), "Leader");
        judge = user(judgeId, "Judge");

        hackathon = new Hackathon("Hack", "hack", organizer);
        hackathon.setStatus(HackathonStatus.UPCOMING);
        ReflectionTestUtils.setField(hackathon, "id", hackathonId);

        Team team = new Team("Alpha", "CODE1234", hackathon, leader);
        ReflectionTestUtils.setField(team, "id", UUID.randomUUID());

        project = new Project("Vision Helper", team, hackathon);
        ReflectionTestUtils.setField(project, "id", projectId);

        lenient().when(hackathonRepository.findById(hackathonId)).thenReturn(Optional.of(hackathon));
        lenient().when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        lenient().when(assignmentRepository.saveAndFlush(any(JudgeAssignment.class)))
                .thenAnswer(invocation -> {
                    JudgeAssignment saved = invocation.getArgument(0);
                    ReflectionTestUtils.setField(saved, "id", assignmentId);
                    return saved;
                });
    }

    private static User user(UUID id, String name) {
        User user = mock(User.class);
        lenient().when(user.getId()).thenReturn(id);
        lenient().when(user.getName()).thenReturn(name);
        return user;
    }

    private JudgeAssignment existingAssignment() {
        JudgeAssignment assignment = new JudgeAssignment(hackathon, judge, project);
        ReflectionTestUtils.setField(assignment, "id", assignmentId);
        return assignment;
    }

    @Test
    void organizerAssignsAJudgeToAProject() {
        when(userRepository.findById(judgeId)).thenReturn(Optional.of(judge));
        lenient().when(judge.getRole()).thenReturn(Role.JUDGE);
        when(assignmentRepository.existsByJudgeIdAndProjectId(judgeId, projectId)).thenReturn(false);

        JudgeAssignmentResponse response = assignmentService.assign(
                hackathonId,
                new CreateJudgeAssignmentRequest(judgeId, projectId),
                organizerId,
                false);

        assertThat(response.judgeId()).isEqualTo(judgeId);
        assertThat(response.projectTitle()).isEqualTo("Vision Helper");
        assertThat(response.teamName()).isEqualTo("Alpha");
    }

    @Test
    void rejectsUsersWithoutTheJudgeRole() {
        when(userRepository.findById(judgeId)).thenReturn(Optional.of(judge));
        lenient().when(judge.getRole()).thenReturn(Role.PARTICIPANT);

        assertThatThrownBy(() -> assignmentService.assign(
                hackathonId,
                new CreateJudgeAssignmentRequest(judgeId, projectId),
                organizerId,
                false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("JUDGE role");

        verify(assignmentRepository, never()).saveAndFlush(any(JudgeAssignment.class));
    }

    @Test
    void rejectsDuplicateAssignments() {
        when(userRepository.findById(judgeId)).thenReturn(Optional.of(judge));
        lenient().when(judge.getRole()).thenReturn(Role.JUDGE);
        when(assignmentRepository.existsByJudgeIdAndProjectId(judgeId, projectId)).thenReturn(true);

        assertThatThrownBy(() -> assignmentService.assign(
                hackathonId,
                new CreateJudgeAssignmentRequest(judgeId, projectId),
                organizerId,
                false))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already assigned");
    }

    @Test
    void rejectsProjectsFromAnotherHackathon() {
        Hackathon otherHackathon = new Hackathon(
                "Other", "other", user(UUID.randomUUID(), "Other Organizer"));
        ReflectionTestUtils.setField(otherHackathon, "id", UUID.randomUUID());
        Project foreignProject = new Project("Foreign", project.getTeam(), otherHackathon);
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(foreignProject));

        assertThatThrownBy(() -> assignmentService.assign(
                hackathonId,
                new CreateJudgeAssignmentRequest(judgeId, projectId),
                organizerId,
                false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("does not belong");
    }

    @Test
    void outsiderCannotViewAnAssignment() {
        when(assignmentRepository.findById(assignmentId))
                .thenReturn(Optional.of(existingAssignment()));

        assertThatThrownBy(() -> assignmentService.get(assignmentId, outsiderId, false))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void nonOrganizerCannotDeleteAnAssignment() {
        when(assignmentRepository.findById(assignmentId))
                .thenReturn(Optional.of(existingAssignment()));

        assertThatThrownBy(() -> assignmentService.delete(assignmentId, judgeId, false))
                .isInstanceOf(AccessDeniedException.class);

        verify(assignmentRepository, never()).delete(any(JudgeAssignment.class));
    }
}
