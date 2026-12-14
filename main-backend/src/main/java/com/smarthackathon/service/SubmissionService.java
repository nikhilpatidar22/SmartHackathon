package com.smarthackathon.service;

import com.smarthackathon.dto.CreateSubmissionRequest;
import com.smarthackathon.dto.PageResponse;
import com.smarthackathon.dto.SubmissionResponse;
import com.smarthackathon.entity.Hackathon;
import com.smarthackathon.entity.HackathonStatus;
import com.smarthackathon.entity.Project;
import com.smarthackathon.entity.Submission;
import com.smarthackathon.entity.User;
import com.smarthackathon.exception.BadRequestException;
import com.smarthackathon.exception.ConflictException;
import com.smarthackathon.exception.ResourceNotFoundException;
import com.smarthackathon.mapper.SubmissionMapper;
import com.smarthackathon.repository.ProjectRepository;
import com.smarthackathon.repository.SubmissionRepository;
import com.smarthackathon.repository.TeamMemberRepository;
import com.smarthackathon.repository.UserRepository;
import com.smarthackathon.storage.SupabaseStorageService;
import com.smarthackathon.util.StoragePathUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.UUID;

/**
 * Immutable, auto-versioned submissions.
 *
 * Two intake paths produce the same version sequence:
 *  - JSON submissions carrying an external document URL, and
 *  - multipart file uploads stored in Supabase Storage (requires storage to
 *    be configured; the stored documentUrl is the public storage URL).
 *
 * Submissions are never edited or deleted through the API — fixing a mistake
 * means submitting a new version.
 */
@Service
public class SubmissionService {

    private final SubmissionRepository submissionRepository;
    private final ProjectRepository projectRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final UserRepository userRepository;
    private final SupabaseStorageService storageService;

    public SubmissionService(
            SubmissionRepository submissionRepository,
            ProjectRepository projectRepository,
            TeamMemberRepository teamMemberRepository,
            UserRepository userRepository,
            SupabaseStorageService storageService) {
        this.submissionRepository = submissionRepository;
        this.projectRepository = projectRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.userRepository = userRepository;
        this.storageService = storageService;
    }

    @Transactional
    public SubmissionResponse createUrlSubmission(
            UUID projectId, CreateSubmissionRequest request, UUID actorId, boolean admin) {

        Project project = loadProject(projectId);
        assertSubmittable(project, actorId, admin);

        String documentUrl = clean(request.documentUrl());
        String notes = clean(request.additionalNotes());
        if (documentUrl == null && notes == null) {
            throw new BadRequestException(
                    "Provide a document URL or additional notes for this submission");
        }

        User submitter = loadUser(actorId);
        Submission submission = new Submission(project, submitter, nextVersion(projectId));
        submission.setDocumentUrl(documentUrl);
        submission.setAdditionalNotes(notes);

        return SubmissionMapper.toResponse(save(submission));
    }

    @Transactional
    public SubmissionResponse createFileSubmission(
            UUID projectId, MultipartFile file, String additionalNotes, UUID actorId, boolean admin) {

        Project project = loadProject(projectId);
        assertSubmittable(project, actorId, admin);

        // Fail fast with a clear 503 instead of reading a file we cannot store.
        storageService.assertEnabled();

        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Uploaded file is empty");
        }
        if (!StoragePathUtils.isAllowedFileName(file.getOriginalFilename())) {
            throw new BadRequestException(
                    "File type not allowed. Allowed types: pdf, ppt, pptx, zip, txt, md, "
                            + "mp4, mov, png, jpg, jpeg, webp");
        }

        String notes = clean(additionalNotes);
        if (notes != null && notes.length() > 5000) {
            throw new BadRequestException("Additional notes must be at most 5000 characters");
        }

        User submitter = loadUser(actorId);
        int version = nextVersion(projectId);

        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException exception) {
            throw new BadRequestException("Could not read the uploaded file");
        }

        String objectPath = StoragePathUtils.buildObjectPath(
                project.getHackathon().getId(),
                project.getId(),
                version,
                UUID.randomUUID(),
                file.getOriginalFilename());

        String documentUrl = storageService.upload(objectPath, content, file.getContentType());

        Submission submission = new Submission(project, submitter, version);
        submission.setDocumentUrl(documentUrl);
        submission.setAdditionalNotes(notes);

        return SubmissionMapper.toResponse(save(submission));
    }

    @Transactional(readOnly = true)
    public PageResponse<SubmissionResponse> listForProject(
            UUID projectId, UUID actorId, boolean admin, int page, int size) {

        Project project = loadProject(projectId);
        HackathonAccessPolicy.assertVisible(project.getHackathon(), actorId, admin);

        Pageable pageable = PageRequest.of(
                page, size, Sort.by(Sort.Direction.DESC, "submissionVersion"));
        Page<Submission> result = submissionRepository.findByProjectId(projectId, pageable);

        return PageResponse.of(result, SubmissionMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public SubmissionResponse getLatest(UUID projectId, UUID actorId, boolean admin) {
        Project project = loadProject(projectId);
        HackathonAccessPolicy.assertVisible(project.getHackathon(), actorId, admin);

        Submission latest = submissionRepository
                .findTopByProjectIdOrderBySubmissionVersionDesc(projectId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No submissions yet for this project"));
        return SubmissionMapper.toResponse(latest);
    }

    @Transactional(readOnly = true)
    public SubmissionResponse get(UUID submissionId, UUID actorId, boolean admin) {
        Submission submission = submissionRepository.findById(submissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Submission not found"));
        HackathonAccessPolicy.assertVisible(submission.getProject().getHackathon(), actorId, admin);
        return SubmissionMapper.toResponse(submission);
    }

    private void assertSubmittable(Project project, UUID actorId, boolean admin) {
        Hackathon hackathon = project.getHackathon();
        HackathonAccessPolicy.assertVisible(hackathon, actorId, admin);

        HackathonStatus status = hackathon.getStatus();
        if (status == HackathonStatus.DRAFT
                || status == HackathonStatus.COMPLETED
                || status == HackathonStatus.CANCELLED) {
            throw new BadRequestException("Submissions are not open for this hackathon");
        }
        if (hackathon.getEndDate() != null && Instant.now().isAfter(hackathon.getEndDate())) {
            throw new BadRequestException("The submission deadline has passed");
        }

        TeamAccessPolicy.assertActiveMember(
                teamMemberRepository, project.getTeam().getId(), actorId, admin);
    }

    private int nextVersion(UUID projectId) {
        return submissionRepository.findTopByProjectIdOrderBySubmissionVersionDesc(projectId)
                .map(submission -> submission.getSubmissionVersion() + 1)
                .orElse(1);
    }

    private Submission save(Submission submission) {
        try {
            return submissionRepository.saveAndFlush(submission);
        } catch (DataIntegrityViolationException exception) {
            // Two concurrent submissions computed the same next version; the
            // unique (project_id, submission_version) constraint is the guard.
            throw new ConflictException(
                    "A submission with this version already exists; please retry");
        }
    }

    private Project loadProject(UUID projectId) {
        return projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
    }

    private User loadUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
    }

    private static String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
