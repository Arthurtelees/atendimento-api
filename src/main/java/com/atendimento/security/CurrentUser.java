package com.atendimento.security;

import java.util.UUID;

import com.atendimento.domain.Role;

public record CurrentUser(UUID id, String email, Role role) {

    public boolean is(Role expected) {
        return role == expected;
    }
}
