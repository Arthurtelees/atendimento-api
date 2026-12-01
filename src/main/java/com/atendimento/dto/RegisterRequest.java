package com.atendimento.dto;

import com.atendimento.validation.StrongPassword;
import com.atendimento.validation.Trim;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "é obrigatório") @Size(min = 2, max = 120, message = "deve ter entre 2 e 120 caracteres")
        @Schema(example = "Maria Cliente")
        String name,

        @NotBlank(message = "é obrigatório") @Email(message = "formato inválido")
        @Size(max = 160, message = "deve ter no máximo 160 caracteres")
        @Schema(example = "maria@email.com")
        String email,

        @StrongPassword
        @Schema(example = "Senha123")
        String password) {

    public RegisterRequest {
        name = Trim.of(name);
        email = Trim.of(email);
    }
}
