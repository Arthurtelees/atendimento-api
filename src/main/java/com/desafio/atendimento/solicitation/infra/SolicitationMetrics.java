package com.desafio.atendimento.solicitation.infra;

import java.time.Duration;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.desafio.atendimento.solicitation.domain.Solicitation;
import com.desafio.atendimento.solicitation.domain.SolicitationChangedEvent;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

/** Alimentadas após o commit. Tags apenas com enums, para manter baixa a cardinalidade. */
@Component
public class SolicitationMetrics {

    private final MeterRegistry registry;
    private final Counter created;

    public SolicitationMetrics(MeterRegistry registry) {
        this.registry = registry;
        // sem sufixo ".created": o OpenMetrics o reserva e o remove do nome do contador
        this.created = Counter.builder("solicitations.drafts")
                .description("Rascunhos criados")
                .register(registry);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onChanged(SolicitationChangedEvent event) {
        Solicitation s = event.solicitation();
        switch (event.type()) {
            case CREATED -> created.increment();
            case SUBMITTED -> Counter.builder("solicitations.submitted")
                    .description("Solicitações submetidas para análise")
                    .tag("service_type", String.valueOf(s.getServiceType()))
                    .tag("priority", String.valueOf(s.getPriority()))
                    .tag("state", state(s))
                    .register(registry).increment();
            case REVIEW_STARTED -> Counter.builder("solicitations.review.started")
                    .description("Análises iniciadas")
                    .tag("state", state(s))
                    .register(registry).increment();
            case DECIDED -> recordDecision(s);
            case STEP_SAVED -> {
                // coberto por http_server_requests
            }
        }
    }

    private void recordDecision(Solicitation s) {
        String decision = s.getStatus().name();
        Counter.builder("solicitations.decided")
                .description("Solicitações decididas (APPROVED/REJECTED)")
                .tag("decision", decision)
                .tag("service_type", String.valueOf(s.getServiceType()))
                .tag("state", state(s))
                .register(registry).increment();
        if (s.getSubmittedAt() != null && s.getDecidedAt() != null) {
            Timer.builder("solicitations.decision.lead.time")
                    .description("Tempo entre o submit e a decisão")
                    .tag("decision", decision)
                    .publishPercentiles(0.5, 0.95)
                    .register(registry)
                    .record(Duration.between(s.getSubmittedAt(), s.getDecidedAt()));
        }
    }

    private static String state(Solicitation s) {
        return s.getAddress() == null || s.getAddress().getState() == null ? "UNKNOWN" : s.getAddress().getState().name();
    }
}
