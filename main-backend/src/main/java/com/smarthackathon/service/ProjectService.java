package com.smarthackathon.service;

import com.smarthackathon.dto.CreateProjectRequest;
import com.smarthackathon.dto.PageResponse;
import com.smarthackathon.dto.ProjectResponse;
import com.smarthackathon.dto.UpdateProjectRequest;
import com.smarthackathon.entity.Hackathon;
import com.smarthackathon.entity.HackathonStatus;
import com.smarthackathon.entity.ProblemStatement;
import com.smarthackathon.entity.Project;
import com.smarthackathon.entity.Team;
import com.smarthackathon.exception.BadRequestException;
import com.smarthackathon.exception.ConflictException;
import com.smarthackathon.exception.ResourceNotFoundException;
import com.smarthackathon.mapper.ProjectMapper;
import com.smarthackathon.repository.HackathonRepository;
import com.smarthackathon.repository.ProblemStatementRepository;
import com.smarthackathon.repository.ProjectRepository;
import com.smarthackathon.repository.SubmissionRepository;
import com.smarthackathon.repository.TeamMemberRepository;
import com.smarthackathon.repository.TeamRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * One project per team. Any ACTIVE team member may create/edit it; deletion
 * is restricted to the team leader, the hackathon organizer, or ADMIN.
 * Reads follow hackathon visibility.
 */
@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final SubmissionRepository submissionRepository;
    private final TeamRepository teamRepository;
    private final HackathonRepository hackathonRepository;
    private final ProblemStatementRepository problemStatementRepository;
    private final TeamMemberRepository teamMemberRepository;

    public ProjectService(
            ProjectRepository projectRepository,
            SubmissionRepository submissionRepository,
            TeamRepository teamRepository,
            HackathonRepository hackathonRepository,
            ProblemStatementRepository problemStatementRepository,
            TeamMemberRepository teamMemberRepository) {
        this.projectRepository = projectRepository;
        this.submissionRepository = submissionRepository;
        this.teamRepository = teamRepository;
        this.hackathonRepository = hackathonRepository;
        this.problemStatementRepository = problemStatementRepository;
        this.teamMemberRepository = teamMemberRepository;
    }

    @Transactional
    public ProjectResponse create(
            UUID teamId, CreateProjectRequest request, UUID actorId, boolean admin) {

        Team team = loadTeam(teamId);
        Hackathon hackathon = team.getHackathon();
        HackathonAccessPolicy.assertVisible(hackathon, actorId, admin);
        assertProjectCreationOpen(hackathon);
        TeamAccessPolicy.assertActiveMember(teamMemberRepository, teamId, actorId, admin);

        if (projectRepository.existsByTeamId(teamId)) {
            throw new ConflictException("This team already has a project");
        }

        Project project = new Project(cleanRequired(request.title(), "Title"), team, hackathon);
        project.setDescription(clean(request.description()));
        project.setGithubUrl(clean(request.githubUrl()));
        project.setDemoUrl(clean(request.demoUrl()));
        if (request.problemStatementId() != null) {
            project.setProblemStatement(resolveProblemStatement(request.problemStatementId(), hackathon));
        }

        return toResponse(save(project));
    }

    @Transactional(readOnly = true)
    public ProjectResponse getByTeam(UUID teamId, UUID actorId, boolean admin) {
        Team team = loadTeam(teamId);
        HackathonAccessPolicy.assertVisible(team.getHackathon(), actorId, admin);

        Project project = projectRepository.findByTeamId(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found for this team"));
        return toResponse(project);
    }

    @Transactional(readOnly = true)
    public ProjectResponse get(UUID projectId, UUID actorId, boolean admin) {
        Project project = load(projectId);
        HackathonAccessPolicy.assertVisible(project.getHackathon(), actorId, admin);
        return toResponse(project);
    }

    @Transactional(readOnly = true)
    public PageResponse<ProjectResponse> listForHackathon(
            UUID hackathonId, UUID actorId, boolean admin, String search, int page, int size) {

        Hackathon hackathon = loadHackathon(hackathonId);
        HackathonAccessPolicy.assertVisible(hackathon, actorId, admin);

        Pageable pageable = PageRequest.of(
                page, size,
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id")));

        Page<Project> result = search == null || search.isBlank()
                ? projectRepository.findByHackathonId(hackathonId, pageable)
                : projectRepository.findByHackathonIdAndTitleContainingIgnoreCase(
                        hackathonId, search.trim(), pageable);

        return PageResponse.of(result, this::toResponse);
    }

    @Transactional
    public ProjectResponse update(
            UUID projectId, UpdateProjectRequest request, UUID actorId, boolean admin) {

        Project project = load(projectId);
        Hackathon hackathon = project.getHackathon();
        HackathonAccessPolicy.assertVisible(hackathon, actorId, admin);

        if (hackathon.getStatus() == HackathonStatus.CANCELLED) {
            throw new BadRequestException("This hackathon has been cancelled");
        }
        TeamAccessPolicy.assertActiveMember(
                teamMemberRepository, project.getTeam().getId(), actorId, admin);

        if (request.title() != null) {
            project.setTitle(cleanRequired(request.title(), "Title"));
        }
        if (request.description() != null) {
            project.setDescription(clean(request.description()));
        }
        if (request.githubUrl() != null) {
            project.setGithubUrl(clean(request.githubUrl()));
        }
        if (request.demoUrl() != null) {
            project.setDemoUrl(clean(request.demoUrl()));
        }
        if (request.problemStatementId() != null) {
            project.setProblemStatement(resolveProblemStatement(request.problemStatementId(), hackathon));
        }

        return toResponse(save(project));
    }

    @Transactional
    public void delete(UUID projectId, UUID actorId, boolean admin) {
        Project project = load(projectId);
        Hackathon hackathon = project.getHackathon();
        HackathonAccessPolicy.assertVisible(hackathon, actorId, admin);

        boolean isLeader = project.getTeam().getLeader().getId().equals(actorId);
        boolean isOrganizer = hackathon.getOrganizer().getId().equals(actorId);
        if (!admin && !isLeader && !isOrganizer) {
            throw new AccessDeniedException(
                    "Only the team leader, the hackathon organizer or an ADMIN can delete this project");
        }

        // Submissions are removed by ON DELETE CASCADE.
        projectRepository.delete(project);
    }

    private ProjectResponse toResponse(Project project) {
        long submissionCount = submissionRepository.countByProjectId(project.getId());
        Integer latestVersion = submissionRepository
                .findTopByProjectIdOrderBySubmissionVersionDesc(project.getId())
                .map(submission -> submission.getSubmissionVersion())
                .orElse(null);
        return ProjectMapper.toResponse(project, submissionCount, latestVersion);
    }

    private ProblemStatement resolveProblemStatement(UUID problemStatementId, Hackathon hackathon) {
        ProblemStatement statement = problemStatementRepository.findById(problemStatementId)
                .orElseThrow(() -> new ResourceNotFoundException("Problem statement not found"));
        if (!statement.getHackathon().getId().equals(hackathon.getId())) {
            throw new BadRequestException(
                    "The problem statement does not belong to this hackathon");
        }
        return statement;
    }

    private Project save(Project project) {
        try {
            return projectRepository.saveAndFlush(project);
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException("This team already has a project");
        }
    }

    private static void assertProjectCreationOpen(Hackathon hackathon) {
        HackathonStatus status = hackathon.getStatus();
        if (status == HackathonStatus.DRAFT
                || status == HackathonStatus.COMPLETED
                || status == HackathonStatus.CANCELLED) {
            throw new BadRequestException("Projects cannot be created for this hackathon right now");
        }
    }

    private Project load(UUID projectId) {
        return projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
    }

    private Team loadTeam(UUID teamId) {
        return teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
    }

    private Hackathon loadHackathon(UUID hackathonId) {
        return hackathonRepository.findById(hackathonId)
                .orElseThrow(() -> new ResourceNotFoundException("Hackathon not found"));
    }

    private static String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String cleanRequired(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new BadRequestException(fieldName + " cannot be blank");
        }
        return value.trim();
    }
}
