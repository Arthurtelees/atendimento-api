package com.desafio.atendimento.search;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.desafio.atendimento.common.config.ClockConfig;
import com.desafio.atendimento.common.exception.ApiFieldError;
import com.desafio.atendimento.common.exception.ServiceUnavailableException;
import com.desafio.atendimento.common.exception.ValidationException;
import com.desafio.atendimento.common.web.PageResponse;
import com.desafio.atendimento.solicitation.application.ReviewerAccessPolicy;
import com.desafio.atendimento.solicitation.application.ReviewerAccessPolicy.StateFilter;
import com.desafio.atendimento.solicitation.domain.SolicitationStatus;
import com.desafio.atendimento.user.domain.User;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Operator;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch._types.query_dsl.TextQueryType;

/**
 * Busca de solicitações para ANALYST/ADMIN.
 * <p>
 * Estrutura da query: o texto livre vai em {@code must} (influencia o score); todo o resto vai em
 * {@code filter} (sim/não, sem score, cacheável pelo Elasticsearch). O filtro de UF é sempre o
 * calculado pela {@link ReviewerAccessPolicy}, nunca o parâmetro cru da requisição.
 */
@Service
public class SolicitationSearchService {

    static final int MAX_RESULT_WINDOW = 10_000; // index.max_result_window padrão do Elasticsearch
    private static final ZoneId ZONE = ClockConfig.BUSINESS_ZONE;

    private final ElasticsearchOperations operations;
    private final ReviewerAccessPolicy accessPolicy;
    private final MeterRegistry registry;

    public SolicitationSearchService(ElasticsearchOperations operations, ReviewerAccessPolicy accessPolicy,
            MeterRegistry registry) {
        this.operations = operations;
        this.accessPolicy = accessPolicy;
        this.registry = registry;
    }

    @Transactional(readOnly = true) // só para carregar o avaliador (coverage) do banco
    public PageResponse<SolicitationSummary> search(UUID reviewerId, SearchCriteria criteria, int page, int size,
            String sort) {
        validate(criteria, page, size);
        User reviewer = accessPolicy.loadReviewer(reviewerId);
        StateFilter stateFilter = accessPolicy.searchableStates(reviewer, criteria.states());
        if (stateFilter.matchesNothing()) {
            return PageResponse.of(List.of(), page, size, 0); // nem consulta o índice
        }

        boolean hasQ = StringUtils.hasText(criteria.q());
        NativeQuery query = NativeQuery.builder()
                .withQuery(Query.of(q -> q.bool(buildBool(criteria, stateFilter))))
                .withSort(SearchSort.parse(sort, hasQ))
                .withPageable(PageRequest.of(page, size))
                .withTrackTotalHits(true) // total exato mesmo acima de 10 mil
                .build();
        Timer.Sample sample = Timer.start(registry);
        String outcome = "success";
        try {
            SearchHits<SolicitationDocument> hits = operations.search(query, SolicitationDocument.class);
            List<SolicitationSummary> items = hits.getSearchHits().stream()
                    .map(SearchHit::getContent).map(SolicitationSummary::from).toList();
            return PageResponse.of(items, page, size, hits.getTotalHits());
        } catch (DataAccessResourceFailureException e) {
            outcome = "unavailable";
            throw new ServiceUnavailableException("SEARCH_UNAVAILABLE", "Serviço de busca indisponível no momento.");
        } finally {
            sample.stop(Timer.builder("search.queries")
                    .description("Latência das buscas no Elasticsearch")
                    .tag("role", reviewer.getRole().name())
                    .tag("full_text", String.valueOf(hasQ))
                    .tag("outcome", outcome)
                    .publishPercentiles(0.5, 0.95, 0.99)
                    .register(registry));
        }
    }

    private BoolQuery buildBool(SearchCriteria c, StateFilter stateFilter) {
        BoolQuery.Builder b = new BoolQuery.Builder();

        if (StringUtils.hasText(c.q())) {
            b.must(m -> m.multiMatch(mm -> mm
                    .query(c.q().strip())
                    .fields("title^3", "description", "city^2", "neighborhood", "street")
                    .type(TextQueryType.BestFields)
                    .fuzziness("AUTO")      // tolera erro de digitação ("instalaçao", "manutencão")
                    .prefixLength(1)        // 1º caractere exato: menos ruído e mais rápido
                    .operator(Operator.And)));
        }

        // Rascunho é privado do cliente: nunca aparece para avaliadores
        b.mustNot(mn -> mn.term(t -> t.field("status").value(SolicitationStatus.DRAFT.name())));

        if (c.status() != null) {
            b.filter(f -> f.term(t -> t.field("status").value(c.status().name())));
        }
        if (c.serviceType() != null) {
            b.filter(f -> f.term(t -> t.field("serviceType").value(c.serviceType().name())));
        }
        if (c.priority() != null) {
            b.filter(f -> f.term(t -> t.field("priority").value(c.priority().name())));
        }
        if (!stateFilter.isUnrestricted()) {
            List<FieldValue> ufs = stateFilter.states().stream().map(uf -> FieldValue.of(uf.name())).toList();
            b.filter(f -> f.terms(t -> t.field("state").terms(v -> v.value(ufs))));
        }
        if (c.dateFrom() != null || c.dateTo() != null) {
            b.filter(f -> f.range(r -> r.date(d -> {
                d.field("createdAt");
                if (c.dateFrom() != null) {
                    d.gte(c.dateFrom().atStartOfDay(ZONE).toInstant().toString());
                }
                if (c.dateTo() != null) {
                    d.lt(c.dateTo().plusDays(1).atStartOfDay(ZONE).toInstant().toString());
                }
                return d;
            })));
        }
        return b.build();
    }

    private static void validate(SearchCriteria c, int page, int size) {
        List<ApiFieldError> errors = new ArrayList<>();
        if (c.dateFrom() != null && c.dateTo() != null && c.dateFrom().isAfter(c.dateTo())) {
            errors.add(ApiFieldError.of("dateFrom", "deve ser menor ou igual a dateTo"));
        }
        if ((long) (page + 1) * size > MAX_RESULT_WINDOW) {
            errors.add(ApiFieldError.of("page",
                    "paginação limitada aos primeiros %d resultados; refine os filtros".formatted(MAX_RESULT_WINDOW)));
        }
        if (!errors.isEmpty()) {
            throw new ValidationException("Parâmetros de busca inválidos.", errors);
        }
    }
}
