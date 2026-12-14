package com.smarthackathon.service;

import com.smarthackathon.dto.ProfileResponse;
import com.smarthackathon.dto.UpdateProfileRequest;
import com.smarthackathon.entity.Profile;
import com.smarthackathon.entity.User;
import com.smarthackathon.exception.ResourceNotFoundException;
import com.smarthackathon.mapper.ProfileMapper;
import com.smarthackathon.repository.ProfileRepository;
import com.smarthackathon.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ProfileService {

    private final UserRepository userRepository;
    private final ProfileRepository profileRepository;

    public ProfileService(UserRepository userRepository, ProfileRepository profileRepository) {
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
    }

    /**
     * Identity comes from the verified JWT, never from a path/query parameter,
     * so a user can only read their own profile here.
     */
    @Transactional(readOnly = true)
    public ProfileResponse getCurrentUserProfile(UUID userId) {
        User user = userRepository.findByIdWithProfile(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
        return ProfileMapper.toResponse(user, user.getProfile());
    }

    @Transactional
    public ProfileResponse updateCurrentUserProfile(UUID userId, UpdateProfileRequest request) {
        User user = userRepository.findByIdWithProfile(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        Profile profile = user.getProfile();
        if (profile == null) {
            // Defensive: the auth service creates a profile row on signup, but a
            // manually inserted user should still be able to use the API.
            profile = new Profile(user);
            user.setProfile(profile);
        }

        if (request.bio() != null) {
            profile.setBio(clean(request.bio()));
        }
        if (request.college() != null) {
            profile.setCollege(clean(request.college()));
        }
        if (request.course() != null) {
            profile.setCourse(clean(request.course()));
        }
        if (request.skills() != null) {
            profile.setSkills(clean(request.skills()));
        }
        if (request.githubUrl() != null) {
            profile.setGithubUrl(clean(request.githubUrl()));
        }
        if (request.linkedinUrl() != null) {
            profile.setLinkedinUrl(clean(request.linkedinUrl()));
        }
        if (request.profileImageUrl() != null) {
            profile.setProfileImageUrl(clean(request.profileImageUrl()));
        }

        Profile saved = profileRepository.saveAndFlush(profile);
        return ProfileMapper.toResponse(user, saved);
    }

    /** Empty strings clear an optional field instead of storing whitespace. */
    private static String clean(String value) {
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
