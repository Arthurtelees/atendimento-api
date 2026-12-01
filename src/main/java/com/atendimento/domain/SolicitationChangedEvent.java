package com.atendimento.domain;

public record SolicitationChangedEvent(Solicitation solicitation, ChangeType type) {

    public enum ChangeType {
        CREATED,
        STEP_SAVED,
        SUBMITTED,
        REVIEW_STARTED,
        DECIDED
    }
}
