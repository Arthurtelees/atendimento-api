package com.desafio.atendimento.search;

import java.time.LocalDate;
import java.util.Set;

import com.desafio.atendimento.solicitation.domain.Priority;
import com.desafio.atendimento.solicitation.domain.ServiceType;
import com.desafio.atendimento.solicitation.domain.SolicitationStatus;
import com.desafio.atendimento.user.domain.Uf;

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
