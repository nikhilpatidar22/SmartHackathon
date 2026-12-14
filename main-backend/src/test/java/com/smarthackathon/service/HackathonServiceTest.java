package com.smarthackathon.service;

import com.smarthackathon.dto.CreateHackathonRequest;
import com.smarthackathon.dto.HackathonResponse;
import com.smarthackathon.dto.UpdateHackathonRequest;
import com.smarthackathon.entity.Hackathon;
import com.smarthackathon.entity.HackathonMode;
import com.smarthackathon.entity.HackathonStatus;
import com.smarthackathon.entity.User;
import com.smarthackathon.exception.BadRequestException;
import com.smarthackathon.exception.ResourceNotFoundException;
import com.smarthackathon.repository.HackathonRepository;
import com.smarthackathon.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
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
class HackathonServiceTest {

    @Mock
    private HackathonRepository hackathonRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private HackathonService hackathonService;

    private UUID organizerId;
    private User organizer;

    @BeforeEach
    void setUp() {
        organizerId = UUID.randomUUID();
        organizer = mock(User.class);
        lenient().when(organizer.getId()).thenReturn(organizerId);
        lenient().when(organizer.getName()).thenReturn("Organizer");
    }

    @Test
    void createsWithGeneratedSlugAndDefaults() {
        when(userRepository.findById(organizerId)).thenReturn(Optional.of(organizer));
        when(hackathonRepository.existsBySlug("spring-hackathon-2026")).thenReturn(false);
        when(hackathonRepository.saveAndFlush(any(Hackathon.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        HackathonResponse response =
                hackathonService.create(createRequest("Spring Hackathon 2026"), organizerId);

        assertThat(response.title()).isEqualTo("Spring Hackathon 2026");
        assertThat(response.slug()).isEqualTo("spring-hackathon-2026");
        assertThat(response.status()).isEqualTo(HackathonStatus.DRAFT);
        assertThat(response.mode()).isEqualTo(HackathonMode.ONLINE);
        assertThat(response.teamMinSize()).isEqualTo(1);
        assertThat(response.teamMaxSize()).isEqualTo(4);
        assertThat(response.organizerId()).isEqualTo(organizerId);
    }

    @Test
    void appendsSuffixWhenGeneratedSlugIsTaken() {
        when(userRepository.findById(organizerId)).thenReturn(Optional.of(organizer));
        when(hackathonRepository.existsBySlug("spring-hackathon-2026")).thenReturn(true);
        when(hackathonRepository.existsBySlug("spring-hackathon-2026-2")).thenReturn(false);
        when(hackathonRepository.saveAndFlush(any(Hackathon.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        HackathonResponse response =
                hackathonService.create(createRequest("Spring Hackathon 2026"), organizerId);

        assertThat(response.slug()).isEqualTo("spring-hackathon-2026-2");
    }

    @Test
    void rejectsInvertedTeamSize() {
        when(userRepository.findById(organizerId)).thenReturn(Optional.of(organizer));

        CreateHackathonRequest request = new CreateHackathonRequest(
                "Hack", null, null, null, null, null,
                null, null, null, null, 5, 3, null);

        assertThatThrownBy(() -> hackathonService.create(request, organizerId))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Minimum team size");

        verify(hackathonRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsAnInvertedRegistrationWindow() {
        when(userRepository.findById(organizerId)).thenReturn(Optional.of(organizer));

        CreateHackathonRequest request = new CreateHackathonRequest(
                "Hack", null, null, null, null, null,
                Instant.parse("2026-05-02T00:00:00Z"),
                Instant.parse("2026-05-01T00:00:00Z"),
                null, null, null, null, null);

        assertThatThrownBy(() -> hackathonService.create(request, organizerId))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Registration start");

        verify(hackathonRepository, never()).saveAndFlush(any());
    }

    @Test
    void hidesDraftsFromOtherUsers() {
        UUID hackathonId = UUID.randomUUID();
        Hackathon draft = new Hackathon("Draft", "draft", organizer);
        when(hackathonRepository.findById(hackathonId)).thenReturn(Optional.of(draft));

        assertThatThrownBy(() ->
                hackathonService.get(hackathonId, UUID.randomUUID(), false))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void showsDraftsToTheirOrganizer() {
        UUID hackathonId = UUID.randomUUID();
        Hackathon draft = new Hackathon("Draft", "draft", organizer);
        when(hackathonRepository.findById(hackathonId)).thenReturn(Optional.of(draft));

        HackathonResponse response = hackathonService.get(hackathonId, organizerId, false);

        assertThat(response.title()).isEqualTo("Draft");
    }

    @Test
    void deniesUpdateByANonOwner() {
        UUID hackathonId = UUID.randomUUID();
        Hackathon hackathon = new Hackathon("Hack", "hack", organizer);
        when(hackathonRepository.findById(hackathonId)).thenReturn(Optional.of(hackathon));

        assertThatThrownBy(() -> hackathonService.update(
                hackathonId, updateRequest("Renamed"), UUID.randomUUID(), false))
                .isInstanceOf(AccessDeniedException.class);

        verify(hackathonRepository, never()).saveAndFlush(any());
    }

    @Test
    void allowsAdminToUpdateSomeoneElsesHackathon() {
        UUID hackathonId = UUID.randomUUID();
        Hackathon hackathon = new Hackathon("Hack", "hack", organizer);
        when(hackathonRepository.findById(hackathonId)).thenReturn(Optional.of(hackathon));
        when(hackathonRepository.saveAndFlush(any(Hackathon.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        HackathonResponse response = hackathonService.update(
                hackathonId, updateRequest("Renamed"), UUID.randomUUID(), true);

        assertThat(response.title()).isEqualTo("Renamed");
    }

    @Test
    void deniesDeleteByANonOwner() {
        UUID hackathonId = UUID.randomUUID();
        Hackathon hackathon = new Hackathon("Hack", "hack", organizer);
        when(hackathonRepository.findById(hackathonId)).thenReturn(Optional.of(hackathon));

        assertThatThrownBy(() ->
                hackathonService.delete(hackathonId, UUID.randomUUID(), false))
                .isInstanceOf(AccessDeniedException.class);

        verify(hackathonRepository, never()).delete(any(Hackathon.class));
    }

    @Test
    void rejectsAnUnsupportedSortField() {
        assertThatThrownBy(() -> hackathonService.list(
                organizerId, false, null, null, null, null, 0, 20, "passwordHash", "asc"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Unsupported sort field");
    }

    @Test
    void rejectsAnInvalidSortDirection() {
        assertThatThrownBy(() -> hackathonService.list(
                organizerId, false, null, null, null, null, 0, 20, "createdAt", "sideways"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Sort direction");
    }

    private static CreateHackathonRequest createRequest(String title) {
        return new CreateHackathonRequest(
                title, null, "A description", null, null, null,
                null, null, null, null, null, null, null);
    }

    private static UpdateHackathonRequest updateRequest(String title) {
        return new UpdateHackathonRequest(
                title, null, null, null, null, null,
                null, null, null, null, null, null, null);
    }
}
