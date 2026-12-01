package com.atendimento.service;

import java.time.Clock;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.atendimento.audit.Audit;
import com.atendimento.domain.AuditAction;
import com.atendimento.domain.Decision;
import com.atendimento.domain.Solicitation;
import com.atendimento.domain.SolicitationChangedEvent;
import com.atendimento.domain.SolicitationChangedEvent.ChangeType;
import com.atendimento.domain.User;
import com.atendimento.exception.NotFoundException;
import com.atendimento.repository.SolicitationRepository;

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
