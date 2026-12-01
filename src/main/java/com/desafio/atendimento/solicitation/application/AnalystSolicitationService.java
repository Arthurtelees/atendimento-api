package com.desafio.atendimento.solicitation.application;

import java.time.Clock;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.desafio.atendimento.common.exception.NotFoundException;
import com.desafio.atendimento.solicitation.domain.Decision;
import com.desafio.atendimento.solicitation.domain.Solicitation;
import com.desafio.atendimento.solicitation.domain.SolicitationRepository;
import com.desafio.atendimento.user.domain.User;

/**
 * Casos de uso de quem avalia. Toda operação passa pela {@link ReviewerAccessPolicy} antes de
 * tocar no agregado; as transições de status em si são validadas pela entidade.
 */
@Service
public class AnalystSolicitationService {

    private final SolicitationRepository solicitations;
    private final ReviewerAccessPolicy accessPolicy;
    private final Clock clock;

    public AnalystSolicitationService(SolicitationRepository solicitations, ReviewerAccessPolicy accessPolicy,
            Clock clock) {
        this.solicitations = solicitations;
        this.accessPolicy = accessPolicy;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Solicitation get(UUID reviewerId, UUID id) {
        return loadAccessible(reviewerId, id);
    }

    /** SUBMITTED → IN_REVIEW. Dois analistas ao mesmo tempo: o segundo recebe 409 (lock otimista). */
    @Transactional
    public Solicitation startReview(UUID reviewerId, UUID id) {
        Solicitation s = loadAccessible(reviewerId, id);
        s.startReview(reviewerId, clock.instant());
        return s;
    }

    /** IN_REVIEW → APPROVED/REJECTED, com comentário obrigatório. */
    @Transactional
    public Solicitation decide(UUID reviewerId, UUID id, Decision decision, String comment) {
        Solicitation s = loadAccessible(reviewerId, id);
        s.decide(decision, comment, reviewerId, clock.instant());
        return s;
    }

    private Solicitation loadAccessible(UUID reviewerId, UUID id) {
        User reviewer = accessPolicy.loadReviewer(reviewerId);
        Solicitation s = solicitations.findById(id).orElseThrow(() -> new NotFoundException("Solicitação", id));
        accessPolicy.checkCanAccess(reviewer, s);
        return s;
    }
}
