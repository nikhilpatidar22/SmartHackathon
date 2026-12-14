package com.smarthackathon.service;

import com.smarthackathon.dto.CreateJudgeAssignmentRequest;
import com.smarthackathon.dto.JudgeAssignmentResponse;
import com.smarthackathon.dto.PageResponse;
import com.smarthackathon.entity.Hackathon;
import com.smarthackathon.entity.JudgeAssignment;
import com.smarthackathon.entity.Project;
import com.smarthackathon.entity.Role;
import com.smarthackathon.entity.User;
import com.smarthackathon.exception.BadRequestException;
import com.smarthackathon.exception.ConflictException;
import com.smarthackathon.exception.ResourceNotFoundException;
import com.smarthackathon.mapper.JudgeAssignmentMapper;
import com.smarthackathon.repository.HackathonRepository;
import com.smarthackathon.repository.JudgeAssignmentRepository;
import com.smarthackathon.repository.ProjectRepository;
import com.smarthackathon.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Assigning JUDGE users to projects. The organizer of the hackathon (or an
 * ADMIN) manages assignments; the target user must currently hold the JUDGE
 * role in the database.
 */
@Service
public class JudgeAssignmentService {

    private final JudgeAssignmentRepository assignmentRepository;
    private final HackathonRepository hackathonRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;

    public JudgeAssignmentService(
            JudgeAssignmentRepository assignmentRepository,
            HackathonRepository hackathonRepository,
            ProjectRepository projectRepository,
            UserRepository userRepository) {
        this.assignmentRepository = assignmentRepository;
        this.hackathonRepository = hackathonRepository;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public JudgeAssignmentResponse assign(
            UUID hackathonId, CreateJudgeAssignmentRequest request, UUID actorId, boolean admin) {

        Hackathon hackathon = loadHackathon(hackathonId);
        HackathonAccessPolicy.assertCanManage(hackathon, actorId, admin);

        Project project = projectRepository.findById(request.projectId())
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
        if (!project.getHackathon().getId().equals(hackathonId)) {
            throw new BadRequestException("The project does not belong to this hackathon");
        }

        User judge = userRepository.findById(request.judgeId())
                .orElseThrow(() -> new ResourceNotFoundException("Judge user not found"));
        if (judge.getRole() != Role.JUDGE) {
            throw new BadRequestException(
                    "The selected user does not have the JUDGE role");
        }

        if (assignmentRepository.existsByJudgeIdAndProjectId(request.judgeId(), request.projectId())) {
            throw new ConflictException("This judge is already assigned to this project");
        }

        JudgeAssignment assignment = new JudgeAssignment(hackathon, judge, project);
        return JudgeAssignmentMapper.toResponse(save(assignment));
    }

    @Transactional(readOnly = true)
    public JudgeAssignmentResponse get(UUID assignmentId, UUID actorId, boolean admin) {
        JudgeAssignment assignment = load(assignmentId);
        HackathonAccessPolicy.assertVisible(assignment.getHackathon(), actorId, admin);
        JudgeAccessPolicy.assertCanViewAssignment(assignment, actorId, admin);
        return JudgeAssignmentMapper.toResponse(assignment);
    }

    @Transactional(readOnly = true)
    public PageResponse<JudgeAssignmentResponse> listForHackathon(
            UUID hackathonId, UUID actorId, boolean admin, int page, int size) {

        Hackathon hackathon = loadHackathon(hackathonId);
        HackathonAccessPolicy.assertCanManage(hackathon, actorId, admin);

        Page<JudgeAssignment> result = assignmentRepository.findByHackathonId(
                hackathonId, pageable(page, size));
        return PageResponse.of(result, JudgeAssignmentMapper::toResponse);
    }

    /**
     * Assignments for one project: organizer/ADMIN see all of them, a judge
     * sees only their own assignment for that project.
     */
    @Transactional(readOnly = true)
    public PageResponse<JudgeAssignmentResponse> listForProject(
            UUID projectId, UUID actorId, boolean admin, int page, int size) {

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
        HackathonAccessPolicy.assertVisible(project.getHackathon(), actorId, admin);

        boolean canManage = admin
                || project.getHackathon().getOrganizer().getId().equals(actorId);
        Page<JudgeAssignment> result = canManage
                ? assignmentRepository.findByProjectId(projectId, pageable(page, size))
                : assignmentRepository.findByJudgeIdAndProjectId(actorId, projectId, pageable(page, size));

        return PageResponse.of(result, JudgeAssignmentMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PageResponse<JudgeAssignmentResponse> listMine(UUID judgeId, int page, int size) {
        Page<JudgeAssignment> result = assignmentRepository.findByJudgeId(judgeId, pageable(page, size));
        return PageResponse.of(result, JudgeAssignmentMapper::toResponse);
    }

    @Transactional
    public void delete(UUID assignmentId, UUID actorId, boolean admin) {
        JudgeAssignment assignment = load(assignmentId);
        HackathonAccessPolicy.assertCanManage(assignment.getHackathon(), actorId, admin);
        // Scores recorded under this assignment cascade-delete.
        assignmentRepository.delete(assignment);
    }

    private JudgeAssignment save(JudgeAssignment assignment) {
        try {
            return assignmentRepository.saveAndFlush(assignment);
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException("This judge is already assigned to this project");
        }
    }

    private JudgeAssignment load(UUID assignmentId) {
        return assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Judge assignment not found"));
    }

    private Hackathon loadHackathon(UUID hackathonId) {
        return hackathonRepository.findById(hackathonId)
                .orElseThrow(() -> new ResourceNotFoundException("Hackathon not found"));
    }

    private static Pageable pageable(int page, int size) {
        return PageRequest.of(
                page, size,
                Sort.by(Sort.Direction.ASC, "assignedAt").and(Sort.by("id")));
    }
}
