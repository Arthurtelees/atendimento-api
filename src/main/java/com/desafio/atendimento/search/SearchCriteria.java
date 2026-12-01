package com.desafio.atendimento.search;

import java.time.LocalDate;
import java.util.Set;

import com.desafio.atendimento.solicitation.domain.Priority;
import com.desafio.atendimento.solicitation.domain.ServiceType;
import com.desafio.atendimento.solicitation.domain.SolicitationStatus;
import com.desafio.atendimento.user.domain.Uf;

/**
 * Filtros pedidos na busca. {@code states} é o que o cliente da API PEDIU; o filtro efetivo de UF
 * é decidido pela {@code ReviewerAccessPolicy}. {@code dateFrom/dateTo} filtram a data de criação
 * (dias inclusivos, fuso America/Sao_Paulo).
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
