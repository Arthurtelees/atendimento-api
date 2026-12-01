package com.atendimento.service;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.atendimento.domain.Role;
import com.atendimento.domain.Solicitation;
import com.atendimento.domain.SolicitationStatus;
import com.atendimento.domain.Uf;
import com.atendimento.domain.User;
import com.atendimento.exception.ForbiddenException;
import com.atendimento.exception.NotFoundException;
import com.atendimento.repository.UserRepository;

/** O coverage é lido do banco a cada operação, não do token: alterações valem imediatamente. */
@Component
public class ReviewerAccessPolicy {

    private final UserRepository users;

    public ReviewerAccessPolicy(UserRepository users) {
        this.users = users;
    }

    public User loadReviewer(UUID reviewerId) {
        return users.findById(reviewerId)
                .filter(User::isActive)
                .orElseThrow(() -> new ForbiddenException("Usuário sem permissão de avaliação."));
    }

    public void checkCanAccess(User reviewer, Solicitation solicitation) {
        if (solicitation.getStatus() == SolicitationStatus.DRAFT) {
            throw new NotFoundException("Solicitação", solicitation.getId());
        }
        Uf uf = solicitation.getAddress().getState();
        if (!reviewer.covers(uf)) {
            throw new ForbiddenException("A UF %s não está no seu coverage.".formatted(uf));
        }
    }

    /** ANALYST: coverage ∩ UFs pedidas (nunca "sem filtro"). ADMIN: as UFs pedidas, ou todas. */
    public StateFilter searchableStates(User reviewer, Set<Uf> requested) {
        Set<Uf> asked = requested == null ? Set.of() : requested;
        if (reviewer.getRole() == Role.ADMIN) {
            return asked.isEmpty() ? StateFilter.unrestricted() : StateFilter.only(asked);
        }
        Set<Uf> allowed = EnumSet.noneOf(Uf.class);
        allowed.addAll(reviewer.getCoverageUfs());
        if (!asked.isEmpty()) {
            allowed.retainAll(asked);
        }
        return StateFilter.only(allowed);
    }

    /** {@code states == null}: sem restrição; conjunto vazio: nenhuma UF permitida. */
    public record StateFilter(Set<Uf> states) {

        static StateFilter unrestricted() {
            return new StateFilter(null);
        }

        static StateFilter only(Set<Uf> states) {
            return new StateFilter(Set.copyOf(states));
        }

        public boolean isUnrestricted() {
            return states == null;
        }

        public boolean matchesNothing() {
            return states != null && states.isEmpty();
        }
    }
}
