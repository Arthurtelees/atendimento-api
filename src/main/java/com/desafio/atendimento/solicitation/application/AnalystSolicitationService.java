package com.desafio.atendimento.solicitation.application;

import java.time.Clock;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.desafio.atendimento.audit.Audit;
import com.desafio.atendimento.audit.AuditAction;
import com.desafio.atendimento.common.exception.NotFoundException;
import com.desafio.atendimento.solicitation.domain.Decision;
import com.desafio.atendimento.solicitation.domain.Solicitation;
import com.desafio.atendimento.solicitation.domain.SolicitationChangedEvent;
import com.desafio.atendimento.solicitation.domain.SolicitationChangedEvent.ChangeType;
import com.desafio.atendimento.solicitation.domain.SolicitationRepository;
import com.desafio.atendimento.user.domain.User;

@Service
public class AnalystSolicitationService {

    private final SolicitationRepository solicitations;
    private final ReviewerAccessPolicy accessPolicy;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public AnalystSolicitationService(SolicitationRepository solicitations, ReviewerAccessPolicy accessPolicy,
            Clock clock, ApplicationEventPublisher events) {
        this.solicitations = solicitations;
        this.accessPolicy = accessPolicy;
        this.clock = clock;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public Solicitation get(UUID reviewerId, UUID id) {
        return loadAccessible(reviewerId, id);
    }

    @Transactional
    @Audit(action = AuditAction.SOLICITATION_START_REVIEW, resourceId = "#id")
    public Solicitation startReview(UUID reviewerId, UUID id) {
        Solicitation s = loadAccessible(reviewerId, id);
        s.startReview(reviewerId, clock.instant());
        events.publishEvent(new SolicitationChangedEvent(s, ChangeType.REVIEW_STARTED));
        return s;
    }

    @Transactional
    @Audit(action = AuditAction.SOLICITATION_DECIDE, resourceId = "#id", details = "#decision")
    public Solicitation decide(UUID reviewerId, UUID id, Decision decision, String comment) {
        Solicitation s = loadAccessible(reviewerId, id);
        s.decide(decision, comment, reviewerId, clock.instant());
        events.publishEvent(new SolicitationChangedEvent(s, ChangeType.DECIDED));
        return s;
    }

    private Solicitation loadAccessible(UUID reviewerId, UUID id) {
        User reviewer = accessPolicy.loadReviewer(reviewerId);
        Solicitation s = solicitations.findById(id).orElseThrow(() -> new NotFoundException("Solicitação", id));
        accessPolicy.checkCanAccess(reviewer, s);
        return s;
    }
}
