package com.desafio.atendimento.solicitation.domain;

/**
 * Publicado a cada mudança da solicitação. Os consumidores (indexação no Elasticsearch, métricas)
 * recebem o evento só depois do commit.
 */
public record SolicitationChangedEvent(Solicitation solicitation, ChangeType type) {

    public enum ChangeType {
        CREATED,
        STEP_SAVED,
        SUBMITTED,
        REVIEW_STARTED,
        DECIDED
    }
}
