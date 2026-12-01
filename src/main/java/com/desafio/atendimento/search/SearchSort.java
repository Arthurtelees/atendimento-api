package com.desafio.atendimento.search;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.desafio.atendimento.common.exception.ApiFieldError;
import com.desafio.atendimento.common.exception.ValidationException;

import co.elastic.clients.elasticsearch._types.SortOptions;
import co.elastic.clients.elasticsearch._types.SortOrder;

/** Ordenação {@code campo[,asc|desc]} restrita a uma whitelist: o nome recebido nunca é repassado ao Elasticsearch. */
public final class SearchSort {

    private static final Map<String, String> FIELDS = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "submittedAt", "submittedAt",
            "preferredDate", "preferredDate",
            "estimatedValue", "estimatedValue",
            "priority", "priorityRank",
            "title", "title.keyword",
            "relevance", "_score");

    private SearchSort() {
    }

    public static List<SortOptions> parse(String sort, boolean hasQ) {
        if (sort == null || sort.isBlank()) {
            return hasQ ? List.of(score(), field("createdAt", SortOrder.Desc)) : List.of(field("createdAt", SortOrder.Desc));
        }
        String[] parts = sort.split(",", -1);
        String field = FIELDS.get(parts[0].strip());
        if (field == null || parts.length > 2) {
            throw invalid("use campo[,asc|desc]; campos: " + String.join(", ", FIELDS.keySet().stream().sorted().toList()));
        }
        SortOrder order = SortOrder.Desc;
        if (parts.length == 2) {
            order = switch (parts[1].strip().toLowerCase(Locale.ROOT)) {
                case "asc" -> SortOrder.Asc;
                case "desc" -> SortOrder.Desc;
                default -> throw invalid("direção deve ser asc ou desc");
            };
        }
        SortOptions primary = "_score".equals(field) ? score() : field(field, order);
        // desempate estável para a paginação
        return List.of(primary, field("createdAt", SortOrder.Desc));
    }

    private static SortOptions score() {
        return SortOptions.of(s -> s.score(sc -> sc.order(SortOrder.Desc)));
    }

    private static SortOptions field(String name, SortOrder order) {
        return SortOptions.of(s -> s.field(f -> f.field(name).order(order).missing("_last")));
    }

    private static ValidationException invalid(String message) {
        return new ValidationException("Parâmetro de ordenação inválido.", List.of(ApiFieldError.of("sort", message)));
    }
}
