package com.atendimento.search;

import java.util.Set;

import com.atendimento.domain.Uf;

/** UFs que a busca pode retornar. {@code states == null}: sem restrição; conjunto vazio: nenhuma UF. */
public record StateFilter(Set<Uf> states) {

    public static StateFilter unrestricted() {
        return new StateFilter(null);
    }

    public static StateFilter only(Set<Uf> states) {
        return new StateFilter(Set.copyOf(states));
    }

    public boolean isUnrestricted() {
        return states == null;
    }

    public boolean matchesNothing() {
        return states != null && states.isEmpty();
    }
}
