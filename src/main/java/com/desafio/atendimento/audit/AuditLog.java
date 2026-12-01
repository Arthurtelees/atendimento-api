package com.desafio.atendimento.audit;

import java.time.Instant;
import java.util.UUID;

import com.desafio.atendimento.user.domain.Role;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Registro imutável (sem setters): auditoria é append-only. */
@Entity
@Table(name = "audit_logs")
public class AuditLog {

    public enum Outcome {
        SUCCESS,
        FAILURE
    }

    static final int DETAILS_MAX = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @Column(name = "actor_id", updatable = false)
    private UUID actorId;

    @Enumerated(EnumType.STRING)
    @Column(name = "actor_role", length = 20, updatable = false)
    private Role actorRole;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 60, updatable = false)
    private AuditAction action;

    @Column(name = "resource_type", nullable = false, length = 40, updatable = false)
    private String resourceType;

    @Column(name = "resource_id", length = 64, updatable = false)
    private String resourceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, updatable = false)
    private Outcome outcome;

    @Column(name = "error_code", length = 60, updatable = false)
    private String errorCode;

    @Column(length = DETAILS_MAX, updatable = false)
    private String details;

    protected AuditLog() {
        // JPA
    }

    AuditLog(Instant occurredAt, UUID actorId, Role actorRole, AuditAction action, String resourceId,
            Outcome outcome, String errorCode, String details) {
        this.occurredAt = occurredAt;
        this.actorId = actorId;
        this.actorRole = actorRole;
        this.action = action;
        this.resourceType = action.resourceType();
        this.resourceId = truncate(resourceId, 64);
        this.outcome = outcome;
        this.errorCode = truncate(errorCode, 60);
        this.details = truncate(details, DETAILS_MAX);
    }

    private static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

    public UUID getId() {
        return id;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public UUID getActorId() {
        return actorId;
    }

    public Role getActorRole() {
        return actorRole;
    }

    public AuditAction getAction() {
        return action;
    }

    public String getResourceType() {
        return resourceType;
    }

    public String getResourceId() {
        return resourceId;
    }

    public Outcome getOutcome() {
        return outcome;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public String getDetails() {
        return details;
    }
}
