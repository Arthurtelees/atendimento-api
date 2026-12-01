package com.desafio.atendimento.solicitation.domain;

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
