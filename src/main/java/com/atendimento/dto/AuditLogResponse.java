package com.atendimento.dto;

import java.time.Instant;
import java.util.UUID;

import com.atendimento.domain.AuditAction;
import com.atendimento.domain.AuditLog;
import com.atendimento.domain.Role;

public record AuditLogResponse(UUID id, Instant occurredAt, UUID actorId, Role actorRole, AuditAction action,
        String resourceType, String resourceId, AuditLog.Outcome outcome, String errorCode, String details) {

    public static AuditLogResponse from(AuditLog a) {
        return new AuditLogResponse(a.getId(), a.getOccurredAt(), a.getActorId(), a.getActorRole(),
                a.getAction(), a.getResourceType(), a.getResourceId(), a.getOutcome(), a.getErrorCode(),
                a.getDetails());
    }
}
