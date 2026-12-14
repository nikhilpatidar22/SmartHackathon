package com.smarthackathon.mapper;

import com.smarthackathon.dto.ProjectResponse;
import com.smarthackathon.entity.Project;

public final class ProjectMapper {

    private ProjectMapper() {
    }

    public static ProjectResponse toResponse(
            Project project, long submissionCount, Integer latestSubmissionVersion) {

        return new ProjectResponse(
                project.getId(),
                project.getTeam().getId(),
                project.getTeam().getName(),
                project.getHackathon().getId(),
                project.getHackathon().getTitle(),
                project.getProblemStatement() != null ? project.getProblemStatement().getId() : null,
                project.getProblemStatement() != null ? project.getProblemStatement().getTitle() : null,
                project.getTitle(),
                project.getDescription(),
                project.getGithubUrl(),
                project.getDemoUrl(),
                submissionCount,
                latestSubmissionVersion,
                project.getCreatedAt(),
                project.getUpdatedAt()
        );
    }
}
