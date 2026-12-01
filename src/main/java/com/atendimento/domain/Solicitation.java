package com.atendimento.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.atendimento.exception.BusinessRuleException;
import com.atendimento.exception.ConflictException;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "solicitations")
public class Solicitation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "client_id", nullable = false, updatable = false)
    private UUID clientId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SolicitationStatus status;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    @Column(name = "current_step", nullable = false)
    private int currentStep;

    @Enumerated(EnumType.STRING)
    @Column(name = "service_type", length = 20)
    private ServiceType serviceType;

    @Column(length = 80)
    private String title;

    @Column(length = 1000)
    private String description;

    @Embedded
    private Address address;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private Priority priority;

    @Column(name = "preferred_date")
    private LocalDate preferredDate;

    @Column(name = "estimated_value", precision = 12, scale = 2)
    private BigDecimal estimatedValue;

    @Column(name = "terms_accepted", nullable = false)
    private boolean termsAccepted;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "reviewer_id")
    private UUID reviewerId;

    @Column(name = "review_started_at")
    private Instant reviewStartedAt;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "decision_comment", length = 1000)
    private String decisionComment;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected Solicitation() {
        // JPA
    }

    public static Solicitation newDraft(UUID clientId, Instant now) {
        Solicitation s = new Solicitation();
        s.clientId = clientId;
        s.status = SolicitationStatus.DRAFT;
        s.currentStep = WizardStep.BASIC_DATA.number();
        s.createdAt = now;
        s.updatedAt = now;
        return s;
    }

    public void saveBasicData(ServiceType serviceType, String title, String description, Instant now) {
        beginStep(WizardStep.BASIC_DATA);
        this.serviceType = serviceType;
        this.title = title;
        this.description = description;
        completeStep(WizardStep.BASIC_DATA, now);
    }

    public void saveAddress(Address address, Instant now) {
        beginStep(WizardStep.ADDRESS);
        this.address = address;
        completeStep(WizardStep.ADDRESS, now);
    }

    public void saveConfirmation(Priority priority, LocalDate preferredDate, BigDecimal estimatedValue,
            boolean termsAccepted, Instant now) {
        beginStep(WizardStep.CONFIRMATION);
        this.priority = priority;
        this.preferredDate = preferredDate;
        this.estimatedValue = estimatedValue;
        this.termsAccepted = termsAccepted;
        completeStep(WizardStep.CONFIRMATION, now);
    }

    public void beginStep(WizardStep step) {
        requireStatus(SolicitationStatus.DRAFT, "editar");
        if (step.number() > currentStep) {
            throw new BusinessRuleException("STEP_NOT_AVAILABLE",
                    "Conclua a etapa %d antes da etapa %d.".formatted(currentStep, step.number()));
        }
    }

    private void completeStep(WizardStep step, Instant now) {
        // reeditar uma etapa anterior não faz o wizard voltar
        currentStep = Math.max(currentStep, step.number() + 1);
        updatedAt = now;
    }

    /** O service revalida cada campo antes; aqui a entidade garante que todas as etapas foram salvas. */
    public void submit(Instant now) {
        requireStatus(SolicitationStatus.DRAFT, "submeter");
        if (currentStep != WizardStep.ALL_COMPLETED) {
            throw new BusinessRuleException("SOLICITATION_INCOMPLETE",
                    "Conclua todas as etapas antes de submeter (próxima etapa: %d).".formatted(currentStep));
        }
        status = SolicitationStatus.SUBMITTED;
        currentStep = WizardStep.ALL_COMPLETED;
        submittedAt = now;
        updatedAt = now;
    }

    public void startReview(UUID analystId, Instant now) {
        requireStatus(SolicitationStatus.SUBMITTED, "iniciar a análise de");
        status = SolicitationStatus.IN_REVIEW;
        reviewerId = analystId;
        reviewStartedAt = now;
        updatedAt = now;
    }

    public void decide(Decision decision, String comment, UUID analystId, Instant now) {
        requireStatus(SolicitationStatus.IN_REVIEW, "decidir");
        status = decision.resultingStatus();
        decisionComment = comment;
        reviewerId = analystId;
        decidedAt = now;
        updatedAt = now;
    }

    private void requireStatus(SolicitationStatus expected, String action) {
        if (status != expected) {
            throw new ConflictException("INVALID_STATUS",
                    "Não é possível %s uma solicitação com status %s (esperado: %s)."
                            .formatted(action, status, expected));
        }
    }

    public boolean isOwnedBy(UUID userId) {
        return clientId.equals(userId);
    }

    public UUID getId() {
        return id;
    }

    public UUID getClientId() {
        return clientId;
    }

    public SolicitationStatus getStatus() {
        return status;
    }

    public int getCurrentStep() {
        return currentStep;
    }

    public ServiceType getServiceType() {
        return serviceType;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public Address getAddress() {
        return address;
    }

    public Priority getPriority() {
        return priority;
    }

    public LocalDate getPreferredDate() {
        return preferredDate;
    }

    public BigDecimal getEstimatedValue() {
        return estimatedValue;
    }

    public boolean isTermsAccepted() {
        return termsAccepted;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public UUID getReviewerId() {
        return reviewerId;
    }

    public Instant getReviewStartedAt() {
        return reviewStartedAt;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public String getDecisionComment() {
        return decisionComment;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public long getVersion() {
        return version;
    }
}
