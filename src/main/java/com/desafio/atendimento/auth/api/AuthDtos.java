package com.desafio.atendimento.auth.api;

import java.util.UUID;

import com.desafio.atendimento.common.validation.StrongPassword;
import com.desafio.atendimento.user.domain.Role;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** DTOs de autenticação agrupados (são pequenos e só usados aqui). */
public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank(message = "é obrigatório") @Size(min = 2, max = 120, message = "deve ter entre 2 e 120 caracteres")
            @Schema(example = "Maria Cliente")
            String name,

            @NotBlank(message = "é obrigatório") @Email(message = "formato inválido") @Size(max = 160)
            @Schema(example = "maria@email.com")
            String email,

            @StrongPassword
            @Schema(example = "Senha123")
            String password) {
    }

    public record LoginRequest(
            @NotBlank(message = "é obrigatório") @Schema(example = "maria@email.com") String email,
            @NotBlank(message = "é obrigatória") @Schema(example = "Senha123") String password) {
    }

    public record TokenResponse(String accessToken, String tokenType, long expiresIn, UUID userId, Role role) {
    }
}
