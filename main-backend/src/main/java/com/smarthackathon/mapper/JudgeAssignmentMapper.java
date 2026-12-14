package com.smarthackathon.mapper;

import com.smarthackathon.dto.JudgeAssignmentResponse;
import com.smarthackathon.entity.JudgeAssignment;

public final class JudgeAssignmentMapper {

    private JudgeAssignmentMapper() {
    }

    public static JudgeAssignmentResponse toResponse(JudgeAssignment assignment) {
        return new JudgeAssignmentResponse(
                assignment.getId(),
                assignment.getHackathon().getId(),
                assignment.getHackathon().getTitle(),
                assignment.getJudge().getId(),
                assignment.getJudge().getName(),
                assignment.getProject().getId(),
                assignment.getProject().getTitle(),
                assignment.getProject().getTeam().getId(),
                assignment.getProject().getTeam().getName(),
                assignment.getAssignedAt()
        );
    }
}
