package com.desafio.atendimento.solicitation.domain;

/**
 * Publicado a cada mudança da solicitação (criação, etapa salva, submit, início de análise, decisão).
 * Quem consome (indexação no Elasticsearch) recebe o evento só depois do commit.
 */
public record SolicitationChangedEvent(Solicitation solicitation) {
}
