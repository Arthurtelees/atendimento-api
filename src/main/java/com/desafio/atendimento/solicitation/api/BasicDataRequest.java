package com.desafio.atendimento.solicitation.api;

import com.desafio.atendimento.common.validation.Trim;
import com.desafio.atendimento.solicitation.domain.ServiceType;
import com.desafio.atendimento.solicitation.domain.Solicitation;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Etapa 1. Texto é normalizado (trim) antes da validação, então "  ab  " conta como 2 caracteres. */
public record BasicDataRequest(
        @NotNull(message = "é obrigatório")
        @Schema(example = "INSTALLATION")
        ServiceType serviceType,

        @NotBlank(message = "é obrigatório")
        @Size(min = 3, max = 80, message = "deve ter entre 3 e 80 caracteres")
        @Schema(example = "Instalação de ar-condicionado")
        String title,

        @NotBlank(message = "é obrigatória")
        @Size(min = 20, max = 1000, message = "deve ter entre 20 e 1000 caracteres")
        @Schema(example = "Instalar um split de 12000 BTUs na sala, com tubulação de 3 metros.")
        String description) {

    public BasicDataRequest {
        title = Trim.of(title);
        description = Trim.of(description);
    }

    /** Reconstrói a etapa a partir do estado salvo, para revalidação no submit. */
    public static BasicDataRequest from(Solicitation s) {
        return new BasicDataRequest(s.getServiceType(), s.getTitle(), s.getDescription());
    }
}
