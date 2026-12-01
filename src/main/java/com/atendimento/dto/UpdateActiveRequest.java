package com.atendimento.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record UpdateActiveRequest(
        @NotNull(message = "é obrigatório")
        @Schema(example = "false")
        Boolean active) {
}
