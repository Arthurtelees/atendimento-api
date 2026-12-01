package com.atendimento.service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.elasticsearch.NoSuchIndexException;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.atendimento.domain.User;
import com.atendimento.dto.PageResponse;
import com.atendimento.dto.SearchCriteria;
import com.atendimento.dto.SolicitationSummary;
import com.atendimento.exception.ApiFieldError;
import com.atendimento.exception.ServiceUnavailableException;
import com.atendimento.exception.ValidationException;
import com.atendimento.search.SearchQueryBuilder;
import com.atendimento.search.SearchSort;
import com.atendimento.search.SolicitationDocument;
import com.atendimento.service.ReviewerAccessPolicy.StateFilter;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

/** O filtro de UF aplicado é sempre o da {@link ReviewerAccessPolicy}, nunca o parâmetro recebido. */
@Service
public class SolicitationSearchService {

    static final int MAX_RESULT_WINDOW = 10_000; // index.max_result_window padrão

    private final ElasticsearchOperations operations;
    private final ReviewerAccessPolicy accessPolicy;
    private final MeterRegistry registry;

    public SolicitationSearchService(ElasticsearchOperations operations, ReviewerAccessPolicy accessPolicy,
            MeterRegistry registry) {
        this.operations = operations;
        this.accessPolicy = accessPolicy;
        this.registry = registry;
    }

    @Transactional(readOnly = true)
    public PageResponse<SolicitationSummary> search(UUID reviewerId, SearchCriteria criteria, int page, int size,
            String sort) {
        validate(criteria, page, size);
        User reviewer = accessPolicy.loadReviewer(reviewerId);
        StateFilter stateFilter = accessPolicy.searchableStates(reviewer, criteria.states());
        if (stateFilter.matchesNothing()) {
            return PageResponse.of(List.of(), page, size, 0);
        }

        boolean hasQ = StringUtils.hasText(criteria.q());
        NativeQuery query = NativeQuery.builder()
                .withQuery(SearchQueryBuilder.build(criteria, stateFilter))
                .withSort(SearchSort.parse(sort, hasQ))
                .withPageable(PageRequest.of(page, size))
                .withTrackTotalHits(true)
                .build();
        Timer.Sample sample = Timer.start(registry);
        String outcome = "error";
        try {
            SearchHits<SolicitationDocument> hits = operations.search(query, SolicitationDocument.class);
            List<SolicitationSummary> items = hits.getSearchHits().stream()
                    .map(SearchHit::getContent).map(SolicitationSummary::from).toList();
            outcome = "success";
            return PageResponse.of(items, page, size, hits.getTotalHits());
        } catch (DataAccessResourceFailureException | NoSuchIndexException e) {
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
