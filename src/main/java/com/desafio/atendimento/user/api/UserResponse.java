package com.desafio.atendimento.user.api;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import com.desafio.atendimento.user.domain.Role;
import com.desafio.atendimento.user.domain.Uf;
import com.desafio.atendimento.user.domain.User;

public record UserResponse(UUID id, String name, String email, Role role, Set<Uf> coverageUfs, boolean active,
        Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole(),
                user.getCoverageUfs(), user.isActive(), user.getCreatedAt());
    }
}
