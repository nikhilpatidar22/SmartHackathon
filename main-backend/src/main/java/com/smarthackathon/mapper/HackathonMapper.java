package com.smarthackathon.mapper;

import com.smarthackathon.dto.HackathonResponse;
import com.smarthackathon.entity.Hackathon;

/** Entity -> DTO mapping so controllers never return JPA entities. */
public final class HackathonMapper {

    private HackathonMapper() {
    }

    public static HackathonResponse toResponse(Hackathon hackathon) {
        return new HackathonResponse(
                hackathon.getId(),
                hackathon.getTitle(),
                hackathon.getSlug(),
                hackathon.getDescription(),
                hackathon.getOrganizer().getId(),
                hackathon.getOrganizer().getName(),
                hackathon.getMode(),
                hackathon.getLocation(),
                hackathon.getBannerUrl(),
                hackathon.getRegistrationStart(),
                hackathon.getRegistrationEnd(),
                hackathon.getStartDate(),
                hackathon.getEndDate(),
                hackathon.getTeamMinSize(),
                hackathon.getTeamMaxSize(),
                hackathon.getStatus(),
                hackathon.getResultsPublishedAt(),
                hackathon.getCreatedAt(),
                hackathon.getUpdatedAt()
        );
    }
}
