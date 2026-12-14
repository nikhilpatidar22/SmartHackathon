package com.smarthackathon.mapper;

import com.smarthackathon.dto.ProfileResponse;
import com.smarthackathon.entity.Profile;
import com.smarthackathon.entity.User;

/**
 * Entity -> DTO mapping. Controllers never return JPA entities directly, which
 * avoids lazy-loading surprises and accidental exposure of passwordHash.
 */
public final class ProfileMapper {

    private ProfileMapper() {
    }

    public static ProfileResponse toResponse(User user, Profile profile) {
        return new ProfileResponse(
                profile != null ? profile.getId() : null,
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                profile != null ? profile.getBio() : null,
                profile != null ? profile.getCollege() : null,
                profile != null ? profile.getCourse() : null,
                profile != null ? profile.getSkills() : null,
                profile != null ? profile.getGithubUrl() : null,
                profile != null ? profile.getLinkedinUrl() : null,
                profile != null ? profile.getProfileImageUrl() : null,
                profile != null ? profile.getCreatedAt() : null,
                profile != null ? profile.getUpdatedAt() : null,
                user.getCreatedAt()
        );
    }
}
