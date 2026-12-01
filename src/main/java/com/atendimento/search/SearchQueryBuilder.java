package com.atendimento.search;

import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;

import org.springframework.util.StringUtils;

import com.atendimento.config.ClockConfig;
import com.atendimento.domain.SolicitationStatus;
import com.atendimento.dto.SearchCriteria;
import com.atendimento.service.ReviewerAccessPolicy.StateFilter;

import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Operator;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch._types.query_dsl.TextQueryType;

/** Texto livre em {@code must} (conta para a relevância); os demais critérios em {@code filter}. */
public final class SearchQueryBuilder {

    static final List<FieldValue> REVIEWABLE_STATUSES = Arrays.stream(SolicitationStatus.values())
            .filter(status -> status != SolicitationStatus.DRAFT)
            .map(status -> FieldValue.of(status.name()))
            .toList();
    private static final ZoneId ZONE = ClockConfig.BUSINESS_ZONE;

    private SearchQueryBuilder() {
    }

    public static Query build(SearchCriteria c, StateFilter stateFilter) {
        BoolQuery.Builder b = new BoolQuery.Builder();

        if (StringUtils.hasText(c.q())) {
            b.must(m -> m.multiMatch(mm -> mm
                    .query(c.q().strip())
                    .fields("title^3", "description", "city^2", "neighborhood", "street")
                    .type(TextQueryType.BestFields)
                    .fuzziness("AUTO")
                    .prefixLength(1)
                    .operator(Operator.And)));
        }

        // allow-list em vez de excluir DRAFT: se o mapping estiver errado, a busca falha fechada
        b.filter(f -> f.terms(t -> t.field("status").terms(v -> v.value(REVIEWABLE_STATUSES))));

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
        return Query.of(q -> q.bool(b.build()));
    }
}
