package com.desafio.atendimento.user.api;

import java.util.Set;

import com.desafio.atendimento.common.validation.StrongPassword;
import com.desafio.atendimento.user.domain.Role;
import com.desafio.atendimento.user.domain.Uf;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Criação de usuário interno (ANALYST/ADMIN) por um ADMIN. */
public record CreateUserRequest(
        @NotBlank(message = "é obrigatório") @Size(min = 2, max = 120, message = "deve ter entre 2 e 120 caracteres")
        String name,

        @NotBlank(message = "é obrigatório") @Email(message = "formato inválido") @Size(max = 160)
        String email,

        @StrongPassword
        String password,

        @NotNull(message = "é obrigatório")
        @Schema(allowableValues = { "ANALYST", "ADMIN" })
        Role role,

        @Schema(description = "UFs atendidas. Obrigatório (ao menos 1) para ANALYST; ignorado para ADMIN.",
                example = "[\"SP\", \"RJ\"]")
        Set<Uf> coverageUfs) {
}
