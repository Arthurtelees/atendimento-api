package com.atendimento.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import com.atendimento.domain.Priority;
import com.atendimento.domain.ServiceType;
import com.atendimento.domain.SolicitationStatus;
import com.atendimento.domain.Uf;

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
}
