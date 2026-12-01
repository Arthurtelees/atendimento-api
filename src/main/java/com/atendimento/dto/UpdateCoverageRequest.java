package com.atendimento.dto;

import java.util.Set;

import com.atendimento.domain.Uf;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record UpdateCoverageRequest(
        @Schema(example = "[\"SP\", \"MG\"]", description = "Ao menos uma UF")
        Set<@NotNull(message = "não pode conter valores nulos") Uf> coverageUfs) {
}
