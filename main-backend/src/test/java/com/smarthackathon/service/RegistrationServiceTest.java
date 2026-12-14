package com.smarthackathon.service;

import com.smarthackathon.dto.RegistrationResponse;
import com.smarthackathon.entity.Hackathon;
import com.smarthackathon.entity.HackathonStatus;
import com.smarthackathon.entity.Registration;
import com.smarthackathon.entity.RegistrationStatus;
import com.smarthackathon.entity.User;
import com.smarthackathon.exception.BadRequestException;
import com.smarthackathon.exception.ConflictException;
import com.smarthackathon.repository.HackathonRepository;
import com.smarthackathon.repository.RegistrationRepository;
import com.smarthackathon.repository.TeamMemberRepository;
import com.smarthackathon.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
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
class RegistrationServiceTest {

    @Mock
    private RegistrationRepository registrationRepository;

    @Mock
    private HackathonRepository hackathonRepository;

    @Mock
    private TeamMemberRepository teamMemberRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private RegistrationService registrationService;

    private UUID hackathonId;
    private UUID organizerId;
    private UUID participantId;
    private Hackathon hackathon;
    private User participant;

    @BeforeEach
    void setUp() {
        hackathonId = UUID.randomUUID();
        organizerId = UUID.randomUUID();
        participantId = UUID.randomUUID();

        User organizer = mock(User.class);
        lenient().when(organizer.getId()).thenReturn(organizerId);
        lenient().when(organizer.getName()).thenReturn("Organizer");

        participant = mock(User.class);
        lenient().when(participant.getId()).thenReturn(participantId);
        lenient().when(participant.getName()).thenReturn("Participant");

        hackathon = new Hackathon("Hack", "hack", organizer);
        hackathon.setStatus(HackathonStatus.UPCOMING);
        ReflectionTestUtils.setField(hackathon, "id", hackathonId);

        lenient().when(hackathonRepository.findById(hackathonId)).thenReturn(Optional.of(hackathon));
        lenient().when(registrationRepository.saveAndFlush(any(Registration.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void registersAUserForAnUpcomingHackathon() {
        when(userRepository.findById(participantId)).thenReturn(Optional.of(participant));
        when(registrationRepository.findByHackathonIdAndUserId(hackathonId, participantId))
                .thenReturn(Optional.empty());

        RegistrationResponse response = registrationService.register(hackathonId, participantId, false);

        assertThat(response.status()).isEqualTo(RegistrationStatus.REGISTERED);
        assertThat(response.userId()).isEqualTo(participantId);
        assertThat(response.hackathonId()).isEqualTo(hackathonId);
    }

    @Test
    void rejectsRegistrationWhenHackathonIsClosed() {
        hackathon.setStatus(HackathonStatus.REGISTRATION_CLOSED);

        assertThatThrownBy(() -> registrationService.register(hackathonId, participantId, false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("not open");

        verify(registrationRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsRegistrationBeforeTheWindowOpens() {
        hackathon.setRegistrationStart(Instant.now().plusSeconds(3600));

        assertThatThrownBy(() -> registrationService.register(hackathonId, participantId, false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("not opened yet");

        verify(registrationRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsADuplicateActiveRegistration() {
        Registration existing = new Registration(hackathon, participant);
        when(userRepository.findById(participantId)).thenReturn(Optional.of(participant));
        when(registrationRepository.findByHackathonIdAndUserId(hackathonId, participantId))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> registrationService.register(hackathonId, participantId, false))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already registered");
    }

    @Test
    void reactivatesACancelledRegistration() {
        Registration existing = new Registration(hackathon, participant);
        existing.setStatus(RegistrationStatus.CANCELLED);
        when(userRepository.findById(participantId)).thenReturn(Optional.of(participant));
        when(registrationRepository.findByHackathonIdAndUserId(hackathonId, participantId))
                .thenReturn(Optional.of(existing));

        RegistrationResponse response = registrationService.register(hackathonId, participantId, false);

        assertThat(response.status()).isEqualTo(RegistrationStatus.REGISTERED);
    }

    @Test
    void blocksCancellationWhileInATeam() {
        Registration existing = new Registration(hackathon, participant);
        when(registrationRepository.findByHackathonIdAndUserId(hackathonId, participantId))
                .thenReturn(Optional.of(existing));
        when(teamMemberRepository.existsByUserIdAndTeamHackathonIdAndStatusIn(
                participantId, hackathonId, List.of(
                        com.smarthackathon.entity.TeamMemberStatus.ACTIVE,
                        com.smarthackathon.entity.TeamMemberStatus.INVITED)))
                .thenReturn(true);

        assertThatThrownBy(() -> registrationService.cancelMine(hackathonId, participantId, false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Leave your team");

        assertThat(existing.getStatus()).isEqualTo(RegistrationStatus.REGISTERED);
    }

    @Test
    void cancelsARegistration() {
        Registration existing = new Registration(hackathon, participant);
        when(registrationRepository.findByHackathonIdAndUserId(hackathonId, participantId))
                .thenReturn(Optional.of(existing));
        when(teamMemberRepository.existsByUserIdAndTeamHackathonIdAndStatusIn(
                participantId, hackathonId, List.of(
                        com.smarthackathon.entity.TeamMemberStatus.ACTIVE,
                        com.smarthackathon.entity.TeamMemberStatus.INVITED)))
                .thenReturn(false);

        RegistrationResponse response =
                registrationService.cancelMine(hackathonId, participantId, false);

        assertThat(response.status()).isEqualTo(RegistrationStatus.CANCELLED);
    }

    @Test
    void organizerCanCancelAnotherUsersRegistration() {
        Registration existing = new Registration(hackathon, participant);
        when(registrationRepository.findByHackathonIdAndUserId(hackathonId, participantId))
                .thenReturn(Optional.of(existing));

        RegistrationResponse response =
                registrationService.cancelParticipant(hackathonId, participantId, organizerId, false);

        assertThat(response.status()).isEqualTo(RegistrationStatus.CANCELLED);
        assertThat(response.userId()).isEqualTo(participantId);
    }
}
