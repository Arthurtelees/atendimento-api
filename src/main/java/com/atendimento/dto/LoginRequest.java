package com.atendimento.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "é obrigatório") @Schema(example = "maria@email.com") String email,
        @NotBlank(message = "é obrigatória") @Schema(example = "Senha123") String password) {
}
