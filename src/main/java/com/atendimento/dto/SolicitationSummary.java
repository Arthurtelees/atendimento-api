package com.atendimento.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;

import com.atendimento.domain.Priority;
import com.atendimento.domain.ServiceType;
import com.atendimento.domain.SolicitationStatus;
import com.atendimento.domain.Uf;
import com.atendimento.search.SolicitationDocument;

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

    public static SolicitationSummary from(SolicitationDocument d) {
        return new SolicitationSummary(d.id(), d.title(), d.serviceType(), d.status(), d.priority(), d.city(),
                d.state(), d.preferredDate(),
                d.estimatedValue() == null ? null : BigDecimal.valueOf(d.estimatedValue()).setScale(2, RoundingMode.HALF_UP),
                d.createdAt(), d.submittedAt());
    }
}
