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

/**
 * Métricas de negócio, alimentadas pelos mesmos eventos da indexação e só após o commit:
 * contam o que de fato aconteceu, não tentativas que sofreram rollback.
 * <p>
 * Tags de baixa cardinalidade (enums: tipo, prioridade, UF, decisão). Nunca ids, para não explodir
 * o número de séries no Prometheus.
 * <ul>
 * <li>{@code solicitations_drafts_total}: rascunhos criados</li>
 * <li>{@code solicitations_submitted_total{service_type, priority, state}}</li>
 * <li>{@code solicitations_review_started_total{state}}</li>
 * <li>{@code solicitations_decided_total{decision, service_type, state}}</li>
 * <li>{@code solicitations_decision_lead_time_seconds{decision}}: do submit até a decisão</li>
 * </ul>
 */
@Component
public class SolicitationMetrics {

    private final MeterRegistry registry;
    private final Counter created;

    public SolicitationMetrics(MeterRegistry registry) {
        this.registry = registry;
        // Não usar o sufixo ".created": o Prometheus (OpenMetrics) o reserva e o remove do nome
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
                // etapas salvas não viram métrica de negócio (o volume já aparece em http_server_requests)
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
