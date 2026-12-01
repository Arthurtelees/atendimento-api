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

/**
 * Regra de acesso de quem avalia (ANALYST/ADMIN) a uma solicitação. Centralizada aqui para que
 * detalhe, start, decide e (na busca) o filtro de UF usem exatamente a mesma regra.
 * <p>
 * O coverage é lido do banco a cada operação, não do token: se o ADMIN remover uma UF
 * do analista, o acesso cai na hora, sem esperar o JWT expirar.
 */
@Component
public class ReviewerAccessPolicy {

    private final UserRepository users;

    public ReviewerAccessPolicy(UserRepository users) {
        this.users = users;
    }

    /** Carrega o avaliador ativo; um usuário desativado depois de emitir o token perde o acesso. */
    public User loadReviewer(UUID reviewerId) {
        return users.findById(reviewerId)
                .filter(User::isActive)
                .orElseThrow(() -> new ForbiddenException("Usuário sem permissão de avaliação."));
    }

    /**
     * <ul>
     * <li>DRAFT é privado do cliente: para o avaliador, ainda não existe (404);</li>
     * <li>UF fora do coverage: 403 com mensagem explícita (usuário interno, não há o que esconder
     * sobre a existência do recurso, e a mensagem ajuda no suporte).</li>
     * </ul>
     */
    public void checkCanAccess(User reviewer, Solicitation solicitation) {
        if (solicitation.getStatus() == SolicitationStatus.DRAFT) {
            throw new NotFoundException("Solicitação", solicitation.getId());
        }
        Uf uf = solicitation.getAddress().getState();
        if (!reviewer.covers(uf)) {
            throw new ForbiddenException("A UF %s não está no seu coverage.".formatted(uf));
        }
    }

    /**
     * UFs que a busca DEVE filtrar, independentemente do que o cliente da API pediu.
     * <ul>
     * <li>ADMIN: o que foi pedido (vazio = todas);</li>
     * <li>ANALYST: coverage ∩ pedido. Pedir só UFs fora do coverage resulta em conjunto vazio,
     * ou seja, nenhum resultado. Nunca "sem filtro".</li>
     * </ul>
     *
     * @return {@link StateFilter#unrestricted()} ou o conjunto obrigatório de UFs
     */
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

    /** {@code states == null} significa sem restrição; conjunto vazio significa "nenhuma UF permitida". */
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
