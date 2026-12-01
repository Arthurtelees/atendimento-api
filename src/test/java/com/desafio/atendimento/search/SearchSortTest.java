package com.desafio.atendimento.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.desafio.atendimento.common.exception.ValidationException;

import co.elastic.clients.elasticsearch._types.SortOptions;
import co.elastic.clients.elasticsearch._types.SortOrder;

class SearchSortTest {

    @Test
    void semTextoOrdenaPorCriacaoMaisRecente() {
        List<SortOptions> sort = SearchSort.parse(null, false);

        assertThat(sort).hasSize(1);
        assertField(sort.get(0), "createdAt", SortOrder.Desc);
    }

    @Test
    void comTextoOrdenaPorRelevancia() {
        List<SortOptions> sort = SearchSort.parse("", true);

        assertThat(sort.get(0).isScore()).isTrue();
    }

    @Test
    void prioridadeUsaRankNumericoENaoOrdemAlfabetica() {
        assertField(SearchSort.parse("priority,asc", false).get(0), "priorityRank", SortOrder.Asc);
    }

    @Test
    void tituloUsaSubcampoKeywordEDirecaoPadraoDesc() {
        assertField(SearchSort.parse("title", false).get(0), "title.keyword", SortOrder.Desc);
    }

    @Test
    void sempreTemDesempateEstavelParaPaginacao() {
        List<SortOptions> sort = SearchSort.parse("estimatedValue,asc", false);

        assertField(sort.get(sort.size() - 1), "createdAt", SortOrder.Desc);
    }

    @ParameterizedTest
    @ValueSource(strings = { "description", "createdAt,up", "createdAt,asc,extra", "_id" })
    void recusaCampoForaDaWhitelistOuDirecaoInvalida(String sort) {
        assertThatThrownBy(() -> SearchSort.parse(sort, false))
                .isInstanceOf(ValidationException.class)
                .satisfies(e -> assertThat(((ValidationException) e).getErrors()).extracting("field").containsOnly("sort"));
    }

    private static void assertField(SortOptions options, String field, SortOrder order) {
        assertThat(options.isField()).isTrue();
        assertThat(options.field().field()).isEqualTo(field);
        assertThat(options.field().order()).isEqualTo(order);
    }
}
