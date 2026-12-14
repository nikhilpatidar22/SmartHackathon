package com.smarthackathon.repository;

import com.smarthackathon.entity.Hackathon;
import com.smarthackathon.entity.HackathonMode;
import com.smarthackathon.entity.HackathonStatus;
import org.springframework.data.jpa.domain.Specification;

import java.util.Locale;
import java.util.UUID;

/**
 * Reusable query fragments for the hackathon list endpoint.
 *
 * A null specification means "no restriction"; callers combine non-null
 * fragments so an ADMIN listing every hackathon does not need a fake predicate.
 */
public final class HackathonSpecifications {

    private HackathonSpecifications() {
    }

    /**
     * DRAFT hackathons are only visible to their organizer and to ADMIN users.
     * Everything else is visible to any authenticated user.
     */
    public static Specification<Hackathon> visibleTo(UUID userId, boolean admin) {
        if (admin) {
            return null;
        }
        return (root, query, criteriaBuilder) -> criteriaBuilder.or(
                criteriaBuilder.notEqual(root.get("status"), HackathonStatus.DRAFT),
                criteriaBuilder.equal(root.get("organizer").get("id"), userId)
        );
    }

    public static Specification<Hackathon> hasStatus(HackathonStatus status) {
        if (status == null) {
            return null;
        }
        return (root, query, criteriaBuilder) ->
                criteriaBuilder.equal(root.get("status"), status);
    }

    public static Specification<Hackathon> hasMode(HackathonMode mode) {
        if (mode == null) {
            return null;
        }
        return (root, query, criteriaBuilder) ->
                criteriaBuilder.equal(root.get("mode"), mode);
    }

    public static Specification<Hackathon> organizedBy(UUID organizerId) {
        if (organizerId == null) {
            return null;
        }
        return (root, query, criteriaBuilder) ->
                criteriaBuilder.equal(root.get("organizer").get("id"), organizerId);
    }

    /** Case-insensitive substring search over title and description. */
    public static Specification<Hackathon> matches(String searchTerm) {
        if (searchTerm == null || searchTerm.isBlank()) {
            return null;
        }

        String pattern = "%" + escapeLike(searchTerm.trim().toLowerCase(Locale.ROOT)) + "%";
        return (root, query, criteriaBuilder) -> criteriaBuilder.or(
                criteriaBuilder.like(criteriaBuilder.lower(root.get("title")), pattern, '\\'),
                criteriaBuilder.like(criteriaBuilder.lower(root.get("description")), pattern, '\\')
        );
    }

    /** Escapes LIKE wildcards so user input cannot widen the search. */
    private static String escapeLike(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
