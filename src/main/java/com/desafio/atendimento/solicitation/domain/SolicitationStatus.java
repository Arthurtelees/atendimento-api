package com.desafio.atendimento.solicitation.domain;

/** Fluxo: DRAFT → SUBMITTED → IN_REVIEW → APPROVED | REJECTED. */
public enum SolicitationStatus {
    DRAFT,
    SUBMITTED,
    IN_REVIEW,
    APPROVED,
    REJECTED
}
