package com.desafio.atendimento.search;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.IndexOperations;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.desafio.atendimento.audit.Audit;
import com.desafio.atendimento.audit.AuditAction;
import com.desafio.atendimento.solicitation.domain.Solicitation;
import com.desafio.atendimento.solicitation.domain.SolicitationChangedEvent;
import com.desafio.atendimento.solicitation.domain.SolicitationRepository;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

/**
 * Mantém o índice em sincronia com o PostgreSQL (fonte da verdade).
 * <p>
 * Indexa só depois do commit: se a transação der rollback, nada vai para o índice.
 * Se o Elasticsearch falhar, a requisição do usuário não falha (o dado já está salvo);
 * o erro é logado e o {@link #reindexAll()} recompõe o índice.
 */
@Component
public class SolicitationIndexer {

    private static final Logger log = LoggerFactory.getLogger(SolicitationIndexer.class);
    private static final int REINDEX_BATCH = 500;

    private final SolicitationSearchRepository index;
    private final SolicitationRepository solicitations;
    private final ElasticsearchOperations operations;
    /** Alerta sugerido: increase(search_index_failures_total[5m]) > 0 → índice dessincronizado, rodar reindex. */
    private final Counter indexFailures;

    public SolicitationIndexer(SolicitationSearchRepository index, SolicitationRepository solicitations,
            ElasticsearchOperations operations, MeterRegistry registry) {
        this.index = index;
        this.solicitations = solicitations;
        this.operations = operations;
        this.indexFailures = Counter.builder("search.index.failures")
                .description("Falhas ao indexar solicitações no Elasticsearch")
                .register(registry);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onChanged(SolicitationChangedEvent event) {
        Solicitation s = event.solicitation();
        try {
            index.save(SolicitationDocument.from(s));
        } catch (RuntimeException e) {
            indexFailures.increment();
            log.error("Falha ao indexar a solicitação {} (corrigível via POST /admin/search/reindex): {}",
                    s.getId(), e.toString());
        }
    }

    /**
     * Recria o índice (aplica mudanças de mapping) e reindexa tudo em lotes.
     * Em produção, o ideal seria indexar num índice novo e trocar um alias, sem janela vazia.
     */
    @Transactional(readOnly = true)
    @Audit(action = AuditAction.SEARCH_REINDEX, details = "'indexed=' + #result")
    public long reindexAll() {
        IndexOperations indexOps = operations.indexOps(SolicitationDocument.class);
        indexOps.delete();
        indexOps.createWithMapping();

        long total = 0;
        PageRequest page = PageRequest.of(0, REINDEX_BATCH, Sort.by("createdAt", "id"));
        Slice<Solicitation> slice;
        do {
            slice = solicitations.findAll(page);
            List<SolicitationDocument> docs = slice.getContent().stream().map(SolicitationDocument::from).toList();
            if (!docs.isEmpty()) {
                index.saveAll(docs);
            }
            total += docs.size();
            page = page.next();
        } while (slice.hasNext());
        indexOps.refresh();
        log.info("Reindexação concluída: {} solicitações", total);
        return total;
    }
}
