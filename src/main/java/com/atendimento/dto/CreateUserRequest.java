package com.atendimento.dto;

import java.util.Set;

import com.atendimento.domain.Role;
import com.atendimento.domain.Uf;
import com.atendimento.validation.StrongPassword;
import com.atendimento.validation.Trim;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
        @NotBlank(message = "é obrigatório") @Size(min = 2, max = 120, message = "deve ter entre 2 e 120 caracteres")
        String name,

        @NotBlank(message = "é obrigatório") @Email(message = "formato inválido")
        @Size(max = 160, message = "deve ter no máximo 160 caracteres")
        String email,

        @StrongPassword
        String password,

        @NotNull(message = "é obrigatório")
        @Schema(allowableValues = { "ANALYST", "ADMIN" })
        Role role,

        @Schema(description = "UFs atendidas. Obrigatório (ao menos 1) para ANALYST; ignorado para ADMIN.",
                example = "[\"SP\", \"RJ\"]")
        Set<@NotNull(message = "não pode conter valores nulos") Uf> coverageUfs) {

    public CreateUserRequest {
        name = Trim.of(name);
        email = Trim.of(email);
    }
}
