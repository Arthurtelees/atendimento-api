package com.desafio.atendimento.solicitation.domain;

/** Decisão do analista e o status final correspondente. */
public enum Decision {
    APPROVE(SolicitationStatus.APPROVED),
    REJECT(SolicitationStatus.REJECTED);

    private final SolicitationStatus resultingStatus;

    Decision(SolicitationStatus resultingStatus) {
        this.resultingStatus = resultingStatus;
    }

    public SolicitationStatus resultingStatus() {
        return resultingStatus;
    }
}
