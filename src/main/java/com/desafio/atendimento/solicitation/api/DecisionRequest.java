package com.desafio.atendimento.solicitation.api;

import com.desafio.atendimento.common.validation.Trim;
import com.desafio.atendimento.solicitation.domain.Decision;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DecisionRequest(
        @NotNull(message = "é obrigatória")
        @Schema(example = "APPROVE")
        Decision decision,

        @NotBlank(message = "é obrigatório")
        @Size(min = 10, max = 1000, message = "deve ter entre 10 e 1000 caracteres")
        @Schema(example = "Documentação conferida, endereço dentro da área atendida.")
        String comment) {

    public DecisionRequest {
        comment = Trim.of(comment);
    }
}
