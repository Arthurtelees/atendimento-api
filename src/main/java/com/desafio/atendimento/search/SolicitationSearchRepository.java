package com.desafio.atendimento.search;

import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;

/** Escrita no índice (save/saveAll). A busca usa NativeQuery via ElasticsearchOperations. */
public interface SolicitationSearchRepository extends ElasticsearchRepository<SolicitationDocument, String> {
}
