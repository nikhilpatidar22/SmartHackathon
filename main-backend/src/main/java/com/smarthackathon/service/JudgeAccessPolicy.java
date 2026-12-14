package com.smarthackathon.service;

import com.smarthackathon.entity.JudgeAssignment;
import org.springframework.security.access.AccessDeniedException;

import java.util.UUID;

/**
 * Who may see or score a judge assignment.
 *
 * Viewing: the assigned judge, the hackathon organizer, or ADMIN.
 * Scoring: only the assigned judge (ADMINs included only when they are the
 * assigned judge) — scores must come from the accountable judge.
 */
final class JudgeAccessPolicy {

    private JudgeAccessPolicy() {
    }

    static void assertCanViewAssignment(JudgeAssignment assignment, UUID actorId, boolean admin) {
        if (admin || isJudge(assignment, actorId) || isOrganizer(assignment, actorId)) {
            return;
        }
        throw new AccessDeniedException(
                "Only the assigned judge, the hackathon organizer or an ADMIN can view this assignment");
    }

    static void assertAssignedJudge(JudgeAssignment assignment, UUID actorId) {
        if (!isJudge(assignment, actorId)) {
            throw new AccessDeniedException("Only the assigned judge can record scores");
        }
    }

    static boolean isJudge(JudgeAssignment assignment, UUID userId) {
        return assignment.getJudge().getId().equals(userId);
    }

    static boolean isOrganizer(JudgeAssignment assignment, UUID userId) {
        return assignment.getHackathon().getOrganizer().getId().equals(userId);
    }
}
