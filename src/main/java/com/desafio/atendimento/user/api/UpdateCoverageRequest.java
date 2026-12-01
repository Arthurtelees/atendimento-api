package com.desafio.atendimento.user.api;

import java.util.Set;

import com.desafio.atendimento.user.domain.Uf;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;

public record UpdateCoverageRequest(
        @NotEmpty(message = "deve conter ao menos uma UF")
        @Schema(example = "[\"SP\", \"MG\"]")
        Set<Uf> coverageUfs) {
}
