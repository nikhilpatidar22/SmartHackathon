package com.smarthackathon.mapper;

import com.smarthackathon.dto.AnnouncementResponse;
import com.smarthackathon.entity.Announcement;

public final class AnnouncementMapper {

    private AnnouncementMapper() {
    }

    public static AnnouncementResponse toResponse(Announcement announcement) {
        return new AnnouncementResponse(
                announcement.getId(),
                announcement.getHackathon().getId(),
                announcement.getOrganizer().getId(),
                announcement.getOrganizer().getName(),
                announcement.getTitle(),
                announcement.getMessage(),
                announcement.getCreatedAt()
        );
    }
}
