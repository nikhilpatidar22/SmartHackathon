package com.smarthackathon.service;

import com.smarthackathon.dto.CreateEvaluationCriterionRequest;
import com.smarthackathon.dto.EvaluationCriterionResponse;
import com.smarthackathon.dto.UpdateEvaluationCriterionRequest;
import com.smarthackathon.entity.EvaluationCriterion;
import com.smarthackathon.entity.Hackathon;
import com.smarthackathon.entity.User;
import com.smarthackathon.exception.BadRequestException;
import com.smarthackathon.exception.ConflictException;
import com.smarthackathon.repository.EvaluationCriterionRepository;
import com.smarthackathon.repository.HackathonRepository;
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
class EvaluationCriterionServiceTest {

    @Mock
    private EvaluationCriterionRepository criterionRepository;

    @Mock
    private HackathonRepository hackathonRepository;

    @Mock
    private ScoreRepository scoreRepository;

    @InjectMocks
    private EvaluationCriterionService criterionService;

    private UUID hackathonId;
    private UUID criterionId;
    private UUID organizerId;
    private UUID outsiderId;
    private Hackathon hackathon;

    @BeforeEach
    void setUp() {
        hackathonId = UUID.randomUUID();
        criterionId = UUID.randomUUID();
        organizerId = UUID.randomUUID();
        outsiderId = UUID.randomUUID();

        User organizer = mock(User.class);
        lenient().when(organizer.getId()).thenReturn(organizerId);

        hackathon = new Hackathon("Hack", "hack", organizer);
        ReflectionTestUtils.setField(hackathon, "id", hackathonId);

        lenient().when(hackathonRepository.findById(hackathonId)).thenReturn(Optional.of(hackathon));
        lenient().when(criterionRepository.saveAndFlush(any(EvaluationCriterion.class)))
                .thenAnswer(invocation -> {
                    EvaluationCriterion saved = invocation.getArgument(0);
                    ReflectionTestUtils.setField(saved, "id", criterionId);
                    return saved;
                });
    }

    private EvaluationCriterion existingCriterion() {
        EvaluationCriterion criterion = new EvaluationCriterion(
                "Innovation", new BigDecimal("10.00"), new BigDecimal("1.00"), hackathon);
        ReflectionTestUtils.setField(criterion, "id", criterionId);
        return criterion;
    }

    @Test
    void organizerCreatesACriterion() {
        when(criterionRepository.existsByHackathonIdAndNameIgnoreCase(hackathonId, "Innovation"))
                .thenReturn(false);

        EvaluationCriterionResponse response = criterionService.create(
                hackathonId,
                new CreateEvaluationCriterionRequest(
                        "Innovation", "Novelty", new BigDecimal("10.00"), new BigDecimal("2.50")),
                organizerId,
                false);

        assertThat(response.name()).isEqualTo("Innovation");
        assertThat(response.maxScore()).isEqualByComparingTo("10.00");
        assertThat(response.weight()).isEqualByComparingTo("2.50");
    }

    @Test
    void duplicateCriterionNamesConflict() {
        when(criterionRepository.existsByHackathonIdAndNameIgnoreCase(hackathonId, "Innovation"))
                .thenReturn(true);

        assertThatThrownBy(() -> criterionService.create(
                hackathonId,
                new CreateEvaluationCriterionRequest(
                        "Innovation", null, new BigDecimal("10.00"), BigDecimal.ONE),
                organizerId,
                false))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    void maxScoreCannotDropBelowAnAwardedScore() {
        when(criterionRepository.findById(criterionId)).thenReturn(Optional.of(existingCriterion()));
        when(scoreRepository.findMaxScoreByCriterionId(criterionId))
                .thenReturn(new BigDecimal("9.25"));

        assertThatThrownBy(() -> criterionService.update(
                criterionId,
                new UpdateEvaluationCriterionRequest(null, null, new BigDecimal("5.00"), null),
                organizerId,
                false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already awarded");
    }

    @Test
    void maxScoreCanBeRaisedAboveAwardedScores() {
        when(criterionRepository.findById(criterionId)).thenReturn(Optional.of(existingCriterion()));
        when(scoreRepository.findMaxScoreByCriterionId(criterionId))
                .thenReturn(new BigDecimal("9.25"));

        EvaluationCriterionResponse response = criterionService.update(
                criterionId,
                new UpdateEvaluationCriterionRequest(null, null, new BigDecimal("20.00"), null),
                organizerId,
                false);

        assertThat(response.maxScore()).isEqualByComparingTo("20.00");
    }

    @Test
    void nonOrganizerCannotDeleteACriterion() {
        when(criterionRepository.findById(criterionId)).thenReturn(Optional.of(existingCriterion()));

        assertThatThrownBy(() -> criterionService.delete(criterionId, outsiderId, false))
                .isInstanceOf(AccessDeniedException.class);

        verify(criterionRepository, never()).delete(any(EvaluationCriterion.class));
    }
}
