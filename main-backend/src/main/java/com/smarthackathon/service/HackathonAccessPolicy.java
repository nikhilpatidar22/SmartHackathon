package com.smarthackathon.service;

import com.smarthackathon.entity.Hackathon;
import com.smarthackathon.entity.HackathonStatus;
import com.smarthackathon.exception.ResourceNotFoundException;
import org.springframework.security.access.AccessDeniedException;

import java.util.UUID;

/**
 * Single place for hackathon visibility and ownership rules, shared by the
 * hackathon and problem-statement services so the two can never drift apart.
 *
 * - DRAFT hackathons are hidden from everyone except their organizer and ADMIN.
 * - Only the organizer (or ADMIN) may modify a hackathon or its content.
 */
final class HackathonAccessPolicy {

    private HackathonAccessPolicy() {
    }

    static void assertVisible(Hackathon hackathon, UUID actorId, boolean admin) {
        if (admin || hackathon.getStatus() != HackathonStatus.DRAFT) {
            return;
        }
        if (hackathon.getOrganizer().getId().equals(actorId)) {
            return;
        }
        // 404 rather than 403 so the existence of unpublished drafts is not leaked.
        throw new ResourceNotFoundException("Hackathon not found");
    }

    static void assertCanManage(Hackathon hackathon, UUID actorId, boolean admin) {
        if (admin) {
            return;
        }
        if (!hackathon.getOrganizer().getId().equals(actorId)) {
            throw new AccessDeniedException("You can only manage hackathons you organize");
        }
    }
}
