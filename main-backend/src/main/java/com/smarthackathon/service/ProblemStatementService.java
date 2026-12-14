package com.smarthackathon.service;

import com.smarthackathon.dto.CreateProblemStatementRequest;
import com.smarthackathon.dto.PageResponse;
import com.smarthackathon.dto.ProblemStatementResponse;
import com.smarthackathon.dto.UpdateProblemStatementRequest;
import com.smarthackathon.entity.Hackathon;
import com.smarthackathon.entity.ProblemStatement;
import com.smarthackathon.exception.BadRequestException;
import com.smarthackathon.exception.ResourceNotFoundException;
import com.smarthackathon.mapper.ProblemStatementMapper;
import com.smarthackathon.repository.HackathonRepository;
import com.smarthackathon.repository.ProblemStatementRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ProblemStatementService {

    private final ProblemStatementRepository problemStatementRepository;
    private final HackathonRepository hackathonRepository;

    public ProblemStatementService(
            ProblemStatementRepository problemStatementRepository,
            HackathonRepository hackathonRepository) {
        this.problemStatementRepository = problemStatementRepository;
        this.hackathonRepository = hackathonRepository;
    }

    @Transactional
    public ProblemStatementResponse create(
            UUID hackathonId,
            CreateProblemStatementRequest request,
            UUID actorId,
            boolean admin) {

        Hackathon hackathon = loadHackathon(hackathonId);
        HackathonAccessPolicy.assertCanManage(hackathon, actorId, admin);

        ProblemStatement statement = new ProblemStatement(request.title().trim(), hackathon);
        statement.setDescription(clean(request.description()));
        statement.setCategory(clean(request.category()));
        statement.setDifficulty(request.difficulty());

        return ProblemStatementMapper.toResponse(
                problemStatementRepository.saveAndFlush(statement));
    }

    @Transactional(readOnly = true)
    public PageResponse<ProblemStatementResponse> list(
            UUID hackathonId, UUID actorId, boolean admin, int page, int size) {

        Hackathon hackathon = loadHackathon(hackathonId);
        HackathonAccessPolicy.assertVisible(hackathon, actorId, admin);

        Pageable pageable = PageRequest.of(
                page, size, Sort.by(Sort.Direction.ASC, "createdAt").and(Sort.by("id")));
        Page<ProblemStatement> result =
                problemStatementRepository.findByHackathonId(hackathonId, pageable);

        return PageResponse.of(result, ProblemStatementMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public ProblemStatementResponse get(UUID statementId, UUID actorId, boolean admin) {
        ProblemStatement statement = load(statementId);
        HackathonAccessPolicy.assertVisible(statement.getHackathon(), actorId, admin);
        return ProblemStatementMapper.toResponse(statement);
    }

    @Transactional
    public ProblemStatementResponse update(
            UUID statementId,
            UpdateProblemStatementRequest request,
            UUID actorId,
            boolean admin) {

        ProblemStatement statement = load(statementId);
        HackathonAccessPolicy.assertCanManage(statement.getHackathon(), actorId, admin);

        if (request.title() != null) {
            String title = request.title().trim();
            if (title.isEmpty()) {
                throw new BadRequestException("Title cannot be blank");
            }
            statement.setTitle(title);
        }
        if (request.description() != null) {
            statement.setDescription(clean(request.description()));
        }
        if (request.category() != null) {
            statement.setCategory(clean(request.category()));
        }
        if (request.difficulty() != null) {
            statement.setDifficulty(request.difficulty());
        }

        return ProblemStatementMapper.toResponse(
                problemStatementRepository.saveAndFlush(statement));
    }

    @Transactional
    public void delete(UUID statementId, UUID actorId, boolean admin) {
        ProblemStatement statement = load(statementId);
        HackathonAccessPolicy.assertCanManage(statement.getHackathon(), actorId, admin);
        problemStatementRepository.delete(statement);
    }

    private Hackathon loadHackathon(UUID hackathonId) {
        return hackathonRepository.findById(hackathonId)
                .orElseThrow(() -> new ResourceNotFoundException("Hackathon not found"));
    }

    private ProblemStatement load(UUID statementId) {
        return problemStatementRepository.findById(statementId)
                .orElseThrow(() -> new ResourceNotFoundException("Problem statement not found"));
    }

    private static String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
