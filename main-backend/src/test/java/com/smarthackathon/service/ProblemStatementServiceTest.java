package com.smarthackathon.service;

import com.smarthackathon.dto.CreateProblemStatementRequest;
import com.smarthackathon.dto.ProblemStatementResponse;
import com.smarthackathon.entity.Hackathon;
import com.smarthackathon.entity.ProblemDifficulty;
import com.smarthackathon.entity.ProblemStatement;
import com.smarthackathon.entity.User;
import com.smarthackathon.exception.ResourceNotFoundException;
import com.smarthackathon.repository.HackathonRepository;
import com.smarthackathon.repository.ProblemStatementRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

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
class ProblemStatementServiceTest {

    @Mock
    private ProblemStatementRepository problemStatementRepository;

    @Mock
    private HackathonRepository hackathonRepository;

    @InjectMocks
    private ProblemStatementService problemStatementService;

    private UUID organizerId;
    private Hackathon hackathon;

    @BeforeEach
    void setUp() {
        organizerId = UUID.randomUUID();
        User organizer = mock(User.class);
        lenient().when(organizer.getId()).thenReturn(organizerId);
        hackathon = new Hackathon("Hack", "hack", organizer);
    }

    @Test
    void deniesCreateByANonOwner() {
        UUID hackathonId = UUID.randomUUID();
        when(hackathonRepository.findById(hackathonId)).thenReturn(Optional.of(hackathon));

        assertThatThrownBy(() -> problemStatementService.create(
                hackathonId,
                new CreateProblemStatementRequest("PS", null, null, null),
                UUID.randomUUID(),
                false))
                .isInstanceOf(AccessDeniedException.class);

        verify(problemStatementRepository, never()).saveAndFlush(any());
    }

    @Test
    void createsForTheOwningOrganizer() {
        UUID hackathonId = UUID.randomUUID();
        when(hackathonRepository.findById(hackathonId)).thenReturn(Optional.of(hackathon));
        when(problemStatementRepository.saveAndFlush(any(ProblemStatement.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ProblemStatementResponse response = problemStatementService.create(
                hackathonId,
                new CreateProblemStatementRequest("AI challenge", "Build it", "AI", ProblemDifficulty.HARD),
                organizerId,
                false);

        assertThat(response.title()).isEqualTo("AI challenge");
        assertThat(response.category()).isEqualTo("AI");
        assertThat(response.difficulty()).isEqualTo(ProblemDifficulty.HARD);
    }

    @Test
    void hidesStatementsOfDraftHackathonsFromStrangers() {
        UUID statementId = UUID.randomUUID();
        ProblemStatement statement = new ProblemStatement("PS", hackathon);
        when(problemStatementRepository.findById(statementId)).thenReturn(Optional.of(statement));

        assertThatThrownBy(() ->
                problemStatementService.get(statementId, UUID.randomUUID(), false))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void showsStatementsOfDraftHackathonsToTheOrganizer() {
        UUID statementId = UUID.randomUUID();
        ProblemStatement statement = new ProblemStatement("PS", hackathon);
        when(problemStatementRepository.findById(statementId)).thenReturn(Optional.of(statement));

        ProblemStatementResponse response =
                problemStatementService.get(statementId, organizerId, false);

        assertThat(response.title()).isEqualTo("PS");
    }

    @Test
    void deniesDeleteByANonOwner() {
        UUID statementId = UUID.randomUUID();
        ProblemStatement statement = new ProblemStatement("PS", hackathon);
        when(problemStatementRepository.findById(statementId)).thenReturn(Optional.of(statement));

        assertThatThrownBy(() ->
                problemStatementService.delete(statementId, UUID.randomUUID(), false))
                .isInstanceOf(AccessDeniedException.class);

        verify(problemStatementRepository, never()).delete(any());
    }
}
