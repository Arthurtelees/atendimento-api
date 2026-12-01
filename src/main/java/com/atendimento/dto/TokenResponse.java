package com.atendimento.dto;

import java.util.UUID;

import com.atendimento.domain.Role;

public record TokenResponse(String accessToken, String tokenType, long expiresIn, UUID userId, Role role) {
}
