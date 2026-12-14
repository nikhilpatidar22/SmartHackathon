package com.smarthackathon.service;

import com.smarthackathon.dto.CreateSubmissionRequest;
import com.smarthackathon.dto.SubmissionResponse;
import com.smarthackathon.entity.Hackathon;
import com.smarthackathon.entity.HackathonStatus;
import com.smarthackathon.entity.Project;
import com.smarthackathon.entity.Submission;
import com.smarthackathon.entity.Team;
import com.smarthackathon.entity.TeamMember;
import com.smarthackathon.entity.TeamMemberStatus;
import com.smarthackathon.entity.User;
import com.smarthackathon.exception.BadRequestException;
import com.smarthackathon.exception.StorageUnavailableException;
import com.smarthackathon.repository.ProjectRepository;
import com.smarthackathon.repository.SubmissionRepository;
import com.smarthackathon.repository.TeamMemberRepository;
import com.smarthackathon.repository.UserRepository;
import com.smarthackathon.storage.SupabaseStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SubmissionServiceTest {

    @Mock
    private SubmissionRepository submissionRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private TeamMemberRepository teamMemberRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SupabaseStorageService storageService;

    @InjectMocks
    private SubmissionService submissionService;

    private UUID hackathonId;
    private UUID teamId;
    private UUID projectId;
    private UUID memberId;
    private UUID outsiderId;

    private Hackathon hackathon;
    private Project project;
    private User member;

    @BeforeEach
    void setUp() {
        hackathonId = UUID.randomUUID();
        teamId = UUID.randomUUID();
        projectId = UUID.randomUUID();
        memberId = UUID.randomUUID();
        outsiderId = UUID.randomUUID();

        User organizer = user(UUID.randomUUID(), "Organizer");
        User leader = user(UUID.randomUUID(), "Leader");
        member = user(memberId, "Member");

        hackathon = new Hackathon("Hack", "hack", organizer);
        hackathon.setStatus(HackathonStatus.UPCOMING);
        ReflectionTestUtils.setField(hackathon, "id", hackathonId);

        Team team = new Team("Alpha", "CODE1234", hackathon, leader);
        ReflectionTestUtils.setField(team, "id", teamId);

        project = new Project("Vision Helper", team, hackathon);
        ReflectionTestUtils.setField(project, "id", projectId);

        lenient().when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        lenient().when(teamMemberRepository.findByTeamIdAndUserId(teamId, memberId))
                .thenReturn(Optional.of(new TeamMember(team, member, TeamMemberStatus.ACTIVE)));
        lenient().when(userRepository.findById(memberId)).thenReturn(Optional.of(member));
        lenient().when(submissionRepository.saveAndFlush(any(Submission.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private static User user(UUID id, String name) {
        User user = mock(User.class);
        lenient().when(user.getId()).thenReturn(id);
        lenient().when(user.getName()).thenReturn(name);
        return user;
    }

    @Test
    void firstUrlSubmissionIsVersionOne() {
        when(submissionRepository.findTopByProjectIdOrderBySubmissionVersionDesc(projectId))
                .thenReturn(Optional.empty());

        SubmissionResponse response = submissionService.createUrlSubmission(
                projectId,
                new CreateSubmissionRequest("https://example.com/deck.pdf", "First cut"),
                memberId,
                false);

        assertThat(response.submissionVersion()).isEqualTo(1);
        assertThat(response.documentUrl()).isEqualTo("https://example.com/deck.pdf");
        assertThat(response.submittedBy()).isEqualTo(memberId);
    }

    @Test
    void versionIncrementsFromTheLatestSubmission() {
        Submission previous = new Submission(project, member, 2);
        when(submissionRepository.findTopByProjectIdOrderBySubmissionVersionDesc(projectId))
                .thenReturn(Optional.of(previous));

        SubmissionResponse response = submissionService.createUrlSubmission(
                projectId,
                new CreateSubmissionRequest("https://example.com/deck-v3.pdf", null),
                memberId,
                false);

        assertThat(response.submissionVersion()).isEqualTo(3);
    }

    @Test
    void emptySubmissionIsRejected() {
        assertThatThrownBy(() -> submissionService.createUrlSubmission(
                projectId,
                new CreateSubmissionRequest("  ", null),
                memberId,
                false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("document URL or additional notes");

        verify(submissionRepository, never()).saveAndFlush(any(Submission.class));
    }

    @Test
    void nonMemberCannotSubmit() {
        when(teamMemberRepository.findByTeamIdAndUserId(teamId, outsiderId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> submissionService.createUrlSubmission(
                projectId,
                new CreateSubmissionRequest("https://example.com/deck.pdf", null),
                outsiderId,
                false))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void completedHackathonRejectsSubmissions() {
        hackathon.setStatus(HackathonStatus.COMPLETED);

        assertThatThrownBy(() -> submissionService.createUrlSubmission(
                projectId,
                new CreateSubmissionRequest("https://example.com/deck.pdf", null),
                memberId,
                false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("not open");
    }

    @Test
    void fileUploadFailsCleanlyWhenStorageIsNotConfigured() {
        doThrow(new StorageUnavailableException("File storage is not configured"))
                .when(storageService).assertEnabled();
        MultipartFile file = mock(MultipartFile.class);

        assertThatThrownBy(() -> submissionService.createFileSubmission(
                projectId, file, null, memberId, false))
                .isInstanceOf(StorageUnavailableException.class);

        verify(submissionRepository, never()).saveAndFlush(any(Submission.class));
    }

    @Test
    void fileUploadStoresAndReturnsTheStorageUrl() throws Exception {
        MultipartFile file = mock(MultipartFile.class);
        when(file.isEmpty()).thenReturn(false);
        when(file.getOriginalFilename()).thenReturn("final deck.pdf");
        when(file.getContentType()).thenReturn("application/pdf");
        when(file.getBytes()).thenReturn("%PDF-fake".getBytes(StandardCharsets.UTF_8));
        when(storageService.upload(any(String.class), any(byte[].class), eq("application/pdf")))
                .thenReturn("https://example.supabase.co/storage/v1/object/public/submissions/deck.pdf");

        SubmissionResponse response = submissionService.createFileSubmission(
                projectId, file, "Uploaded deck", memberId, false);

        assertThat(response.submissionVersion()).isEqualTo(1);
        assertThat(response.documentUrl())
                .isEqualTo("https://example.supabase.co/storage/v1/object/public/submissions/deck.pdf");
        assertThat(response.additionalNotes()).isEqualTo("Uploaded deck");
    }

    @Test
    void disallowedFileTypesAreRejected() {
        MultipartFile file = mock(MultipartFile.class);
        when(file.isEmpty()).thenReturn(false);
        when(file.getOriginalFilename()).thenReturn("payload.exe");

        assertThatThrownBy(() -> submissionService.createFileSubmission(
                projectId, file, null, memberId, false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("File type not allowed");

        verify(storageService, never()).upload(any(), any(), any());
    }
}
