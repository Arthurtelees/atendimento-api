package com.desafio.atendimento.common.security;

import java.util.UUID;

import com.desafio.atendimento.user.domain.Role;

public record CurrentUser(UUID id, String email, Role role) {

    public boolean is(Role expected) {
        return role == expected;
    }
}
