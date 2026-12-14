package com.smarthackathon.service;

import com.smarthackathon.dto.AnnouncementResponse;
import com.smarthackathon.dto.CreateAnnouncementRequest;
import com.smarthackathon.dto.UpdateAnnouncementRequest;
import com.smarthackathon.entity.Announcement;
import com.smarthackathon.entity.Hackathon;
import com.smarthackathon.entity.User;
import com.smarthackathon.exception.BadRequestException;
import com.smarthackathon.repository.AnnouncementRepository;
import com.smarthackathon.repository.HackathonRepository;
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
class AnnouncementServiceTest {

    @Mock
    private AnnouncementRepository announcementRepository;

    @Mock
    private HackathonRepository hackathonRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private AnnouncementService announcementService;

    private UUID hackathonId;
    private UUID announcementId;
    private UUID organizerId;
    private UUID outsiderId;
    private Hackathon hackathon;
    private User organizer;

    @BeforeEach
    void setUp() {
        hackathonId = UUID.randomUUID();
        announcementId = UUID.randomUUID();
        organizerId = UUID.randomUUID();
        outsiderId = UUID.randomUUID();

        organizer = mock(User.class);
        lenient().when(organizer.getId()).thenReturn(organizerId);
        lenient().when(organizer.getName()).thenReturn("Organizer");

        hackathon = new Hackathon("Hack", "hack", organizer);
        ReflectionTestUtils.setField(hackathon, "id", hackathonId);

        lenient().when(hackathonRepository.findById(hackathonId)).thenReturn(Optional.of(hackathon));
        lenient().when(userRepository.findById(organizerId)).thenReturn(Optional.of(organizer));
        lenient().when(announcementRepository.saveAndFlush(any(Announcement.class)))
                .thenAnswer(invocation -> {
                    Announcement saved = invocation.getArgument(0);
                    ReflectionTestUtils.setField(saved, "id", announcementId);
                    return saved;
                });
    }

    private Announcement existingAnnouncement() {
        Announcement announcement = new Announcement("Hello", "Welcome", hackathon, organizer);
        ReflectionTestUtils.setField(announcement, "id", announcementId);
        return announcement;
    }

    @Test
    void organizerCreatesAnAnnouncement() {
        AnnouncementResponse response = announcementService.create(
                hackathonId,
                new CreateAnnouncementRequest("Kickoff", "Starts at 10am"),
                organizerId,
                false);

        assertThat(response.title()).isEqualTo("Kickoff");
        assertThat(response.organizerName()).isEqualTo("Organizer");
        assertThat(response.hackathonId()).isEqualTo(hackathonId);
    }

    @Test
    void nonOrganizerCannotCreateAnAnnouncement() {
        assertThatThrownBy(() -> announcementService.create(
                hackathonId,
                new CreateAnnouncementRequest("Fake", "News"),
                outsiderId,
                false))
                .isInstanceOf(AccessDeniedException.class);

        verify(announcementRepository, never()).saveAndFlush(any(Announcement.class));
    }

    @Test
    void blankTitleIsRejectedOnUpdate() {
        when(announcementRepository.findById(announcementId))
                .thenReturn(Optional.of(existingAnnouncement()));

        assertThatThrownBy(() -> announcementService.update(
                announcementId,
                new UpdateAnnouncementRequest("   ", null),
                organizerId,
                false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Title cannot be blank");
    }

    @Test
    void organizerDeletesAnAnnouncement() {
        when(announcementRepository.findById(announcementId))
                .thenReturn(Optional.of(existingAnnouncement()));

        announcementService.delete(announcementId, organizerId, false);

        verify(announcementRepository).delete(any(Announcement.class));
    }
}
