package com.desafio.atendimento.solicitation.application;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.desafio.atendimento.common.exception.ForbiddenException;
import com.desafio.atendimento.common.exception.NotFoundException;
import com.desafio.atendimento.solicitation.domain.Solicitation;
import com.desafio.atendimento.solicitation.domain.SolicitationStatus;
import com.desafio.atendimento.user.domain.Role;
import com.desafio.atendimento.user.domain.Uf;
import com.desafio.atendimento.user.domain.User;
import com.desafio.atendimento.user.domain.UserRepository;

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
