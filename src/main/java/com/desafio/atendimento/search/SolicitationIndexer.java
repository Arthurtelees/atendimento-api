package com.desafio.atendimento.search;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.BulkFailureException;
import org.springframework.data.elasticsearch.VersionConflictException;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.IndexOperations;
import org.springframework.data.elasticsearch.core.mapping.IndexCoordinates;
import org.springframework.data.elasticsearch.core.query.IndexQuery;
import org.springframework.data.elasticsearch.core.query.IndexQueryBuilder;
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

/** Indexa após o commit. Falhas não afetam a requisição e são corrigidas pelo {@link #reindexAll()}. */
@Component
public class SolicitationIndexer implements InitializingBean {

    private static final Logger log = LoggerFactory.getLogger(SolicitationIndexer.class);
    private static final int REINDEX_BATCH = 500;
    private static final int HTTP_CONFLICT = 409;

    private final SolicitationRepository solicitations;
    private final ElasticsearchOperations operations;
    private final IndexCoordinates indexName;
    private final Counter indexFailures;

    public SolicitationIndexer(SolicitationRepository solicitations, ElasticsearchOperations operations,
            MeterRegistry registry) {
        this.solicitations = solicitations;
        this.operations = operations;
        this.indexName = operations.getIndexCoordinatesFor(SolicitationDocument.class);
        this.indexFailures = Counter.builder("search.index.failures")
                .description("Falhas ao indexar solicitações no Elasticsearch")
                .register(registry);
    }

    @Override
    public void afterPropertiesSet() {
        ensureIndex();
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onChanged(SolicitationChangedEvent event) {
        Solicitation s = event.solicitation();
        try {
            operations.index(toQuery(s), indexName);
        } catch (VersionConflictException | OptimisticLockingFailureException e) {
            log.debug("Solicitação {} já indexada em versão mais nova", s.getId());
        } catch (RuntimeException e) {
            indexFailures.increment();
            log.error("Falha ao indexar a solicitação {}: {}", s.getId(), e.toString());
        }
    }

    /**
     * Regrava todos os documentos a partir do PostgreSQL, sem apagar o índice: a busca segue
     * disponível e escritas concorrentes mais novas prevalecem pela versão.
     */
    @Transactional(readOnly = true)
    @Audit(action = AuditAction.SEARCH_REINDEX, details = "'indexed=' + #result")
    public long reindexAll() {
        IndexOperations indexOps = ensureIndex();
        long total = 0;
        PageRequest page = PageRequest.of(0, REINDEX_BATCH, Sort.by("createdAt", "id"));
        Slice<Solicitation> slice;
        do {
            slice = solicitations.findAll(page);
            List<IndexQuery> queries = slice.getContent().stream().map(SolicitationIndexer::toQuery).toList();
            if (!queries.isEmpty()) {
                bulkIndex(queries);
            }
            total += queries.size();
            page = page.next();
        } while (slice.hasNext());
        indexOps.refresh();
        log.info("Reindexação concluída: {} solicitações", total);
        return total;
    }

    private IndexOperations ensureIndex() {
        IndexOperations indexOps = operations.indexOps(SolicitationDocument.class);
        if (!indexOps.exists()) {
            indexOps.createWithMapping();
        }
        return indexOps;
    }

    private void bulkIndex(List<IndexQuery> queries) {
        try {
            operations.bulkIndex(queries, indexName);
        } catch (BulkFailureException e) {
            boolean onlyStaleWrites = e.getFailedDocuments().values().stream()
                    .allMatch(failure -> Integer.valueOf(HTTP_CONFLICT).equals(failure.status()));
            if (!onlyStaleWrites) {
                throw e;
            }
        }
    }

    private static IndexQuery toQuery(Solicitation s) {
        SolicitationDocument document = SolicitationDocument.from(s);
        return new IndexQueryBuilder()
                .withId(document.id())
                .withObject(document)
                .withVersion(s.getVersion())
                .build();
    }
}
