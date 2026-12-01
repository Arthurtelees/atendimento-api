package com.desafio.atendimento.search;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;

import com.desafio.atendimento.solicitation.domain.Priority;
import com.desafio.atendimento.solicitation.domain.ServiceType;
import com.desafio.atendimento.solicitation.domain.SolicitationStatus;
import com.desafio.atendimento.user.domain.Uf;

/** Item da listagem de busca (o detalhe completo fica em GET /analyst/solicitations/{id}). */
public record SolicitationSummary(
        String id,
        String title,
        ServiceType serviceType,
        SolicitationStatus status,
        Priority priority,
        String city,
        Uf state,
        LocalDate preferredDate,
        BigDecimal estimatedValue,
        Instant createdAt,
        Instant submittedAt) {

    static SolicitationSummary from(SolicitationDocument d) {
        return new SolicitationSummary(d.id(), d.title(), d.serviceType(), d.status(), d.priority(), d.city(),
                d.state(), d.preferredDate(),
                d.estimatedValue() == null ? null : BigDecimal.valueOf(d.estimatedValue()).setScale(2, RoundingMode.HALF_UP),
                d.createdAt(), d.submittedAt());
    }
}
