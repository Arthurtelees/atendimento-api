package com.atendimento.dto;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import com.atendimento.domain.Role;
import com.atendimento.domain.Uf;
import com.atendimento.domain.User;

public record UserResponse(UUID id, String name, String email, Role role, Set<Uf> coverageUfs, boolean active,
        Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole(),
                user.getCoverageUfs(), user.isActive(), user.getCreatedAt());
    }
}
