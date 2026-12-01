package com.atendimento.search;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.atendimento.domain.Priority;
import com.atendimento.domain.Uf;
import com.atendimento.dto.SearchCriteria;

import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch._types.query_dsl.TextQueryType;

class SearchQueryBuilderTest {

    private static final StateFilter UNRESTRICTED = new StateFilter(null);
    private static final SearchCriteria EMPTY = new SearchCriteria(null, null, null, null, null, null, null);

    @Test
    void alwaysFiltersByReviewableStatusesSoDraftsNeverMatch() {
        BoolQuery bool = SearchQueryBuilder.build(EMPTY, UNRESTRICTED).bool();

        assertThat(bool.must()).isEmpty();
        assertThat(bool.should()).isEmpty();
        assertThat(termsValues(bool, "status")).containsExactlyInAnyOrder("SUBMITTED", "IN_REVIEW", "APPROVED", "REJECTED");
    }

    @Test
    void freeTextMatchesWithinOneFieldWithFuzzinessOrAcrossFields() {
        var criteria = new SearchCriteria("split sao paulo", null, null, Priority.HIGH, null, null, null);

        BoolQuery bool = SearchQueryBuilder.build(criteria, UNRESTRICTED).bool();

        BoolQuery text = bool.must().get(0).bool();
        assertThat(text.minimumShouldMatch()).isEqualTo("1");
        assertThat(text.should()).extracting(q -> q.multiMatch().type())
                .containsExactly(TextQueryType.BestFields, TextQueryType.CrossFields);
        assertThat(text.should().get(0).multiMatch().fuzziness()).isEqualTo("AUTO");
        assertThat(text.should()).allSatisfy(q -> {
            assertThat(q.multiMatch().query()).isEqualTo("split sao paulo");
            assertThat(q.multiMatch().fields()).contains("title^3", "city^2");
        });
        assertThat(bool.filter()).anyMatch(q -> q.isTerm() && q.term().field().equals("priority"));
    }

    @Test
    void exactTitlePhraseOnlyBoostsScore() {
        var criteria = new SearchCriteria("ar condicionado", null, null, null, null, null, null);

        BoolQuery bool = SearchQueryBuilder.build(criteria, UNRESTRICTED).bool();

        assertThat(bool.should()).singleElement().satisfies(q -> {
            assertThat(q.matchPhrase().field()).isEqualTo("title");
            assertThat(q.matchPhrase().boost()).isEqualTo(2.0f);
        });
        assertThat(bool.minimumShouldMatch()).isNull();
    }

    @Test
    void appliesTheEffectiveStateFilterNotTheRequestedOne() {
        var criteria = new SearchCriteria(null, null, null, null, Set.of(Uf.MG), null, null);

        BoolQuery bool = SearchQueryBuilder.build(criteria, new StateFilter(Set.of(Uf.SP))).bool();

        assertThat(termsValues(bool, "state")).containsExactly("SP");
    }

    @Test
    void unrestrictedStateFilterAddsNoStateClause() {
        BoolQuery bool = SearchQueryBuilder.build(EMPTY, UNRESTRICTED).bool();

        assertThat(bool.filter()).noneMatch(q -> q.isTerms() && q.terms().field().equals("state"));
    }

    @Test
    void dateRangeCoversWholeDaysInSaoPauloTime() {
        var criteria = new SearchCriteria(null, null, null, null, null, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1));

        BoolQuery bool = SearchQueryBuilder.build(criteria, UNRESTRICTED).bool();

        Query range = bool.filter().stream().filter(Query::isRange).findFirst().orElseThrow();
        assertThat(range.range().date().gte()).isEqualTo("2026-12-01T03:00:00Z");
        assertThat(range.range().date().lt()).isEqualTo("2026-12-02T03:00:00Z");
    }

    private static List<String> termsValues(BoolQuery bool, String field) {
        return bool.filter().stream()
                .filter(q -> q.isTerms() && q.terms().field().equals(field))
                .findFirst().orElseThrow()
                .terms().terms().value().stream().map(FieldValue::stringValue).toList();
    }
}
