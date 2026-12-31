package com.agrometry.auth.dto;

import com.agrometry.auth.entity.Role;
import com.agrometry.auth.entity.User;
import java.util.UUID;

public record MeResponse(
        UUID id, String fullName, String email, Role role, UUID organizationId, String organizationName) {

    public static MeResponse from(User user) {
        return new MeResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.getOrganization().getId(),
                user.getOrganization().getName());
    }
}
