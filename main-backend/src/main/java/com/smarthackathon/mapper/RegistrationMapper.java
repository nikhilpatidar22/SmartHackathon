package com.smarthackathon.mapper;

import com.smarthackathon.dto.RegistrationResponse;
import com.smarthackathon.entity.Registration;

public final class RegistrationMapper {

    private RegistrationMapper() {
    }

    public static RegistrationResponse toResponse(Registration registration) {
        return new RegistrationResponse(
                registration.getId(),
                registration.getHackathon().getId(),
                registration.getHackathon().getTitle(),
                registration.getHackathon().getSlug(),
                registration.getHackathon().getStatus(),
                registration.getUser().getId(),
                registration.getUser().getName(),
                registration.getStatus(),
                registration.getRegisteredAt()
        );
    }
}
