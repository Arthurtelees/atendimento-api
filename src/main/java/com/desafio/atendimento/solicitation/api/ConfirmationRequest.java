package com.desafio.atendimento.solicitation.api;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.desafio.atendimento.solicitation.domain.Priority;
import com.desafio.atendimento.solicitation.domain.Solicitation;
import com.desafio.atendimento.solicitation.validation.HighPriorityMinimumValue;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;

/** Etapa 3. A regra cruzada (HIGH ⇒ valor ≥ 100) é uma constraint de classe. */
@HighPriorityMinimumValue
public record ConfirmationRequest(
        @NotNull(message = "é obrigatória")
        @Schema(example = "HIGH")
        Priority priority,

        @NotNull(message = "é obrigatória")
        @FutureOrPresent(message = "não pode estar no passado")
        @Schema(example = "2027-01-15")
        LocalDate preferredDate,

        @NotNull(message = "é obrigatório")
        @DecimalMin(value = "0.00", message = "deve ser maior ou igual a 0")
        @Digits(integer = 10, fraction = 2, message = "deve ter no máximo 10 dígitos inteiros e 2 decimais")
        @Schema(example = "350.00")
        BigDecimal estimatedValue,

        @NotNull(message = "é obrigatório")
        @AssertTrue(message = "os termos devem ser aceitos")
        @Schema(example = "true")
        Boolean termsAccepted) {

    public static ConfirmationRequest from(Solicitation s) {
        return new ConfirmationRequest(s.getPriority(), s.getPreferredDate(), s.getEstimatedValue(),
                s.isTermsAccepted());
    }
}
