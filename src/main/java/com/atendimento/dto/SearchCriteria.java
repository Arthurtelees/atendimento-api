package com.atendimento.dto;

import java.time.LocalDate;
import java.util.Set;

import com.atendimento.domain.Priority;
import com.atendimento.domain.ServiceType;
import com.atendimento.domain.SolicitationStatus;
import com.atendimento.domain.Uf;

/**
 * {@code states} é o filtro pedido; o efetivo é definido pela {@code ReviewerAccessPolicy}.
 * {@code dateFrom}/{@code dateTo} filtram a data de criação, em dias inclusivos.
 */
public record SearchCriteria(
        String q,
        SolicitationStatus status,
        ServiceType serviceType,
        Priority priority,
        Set<Uf> states,
        LocalDate dateFrom,
        LocalDate dateTo) {
}
