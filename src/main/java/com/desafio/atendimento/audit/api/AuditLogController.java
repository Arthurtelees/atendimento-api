package com.desafio.atendimento.audit.api;

import java.time.Instant;
import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.desafio.atendimento.audit.AuditAction;
import com.desafio.atendimento.audit.AuditLog;
import com.desafio.atendimento.audit.AuditLogRepository;
import com.desafio.atendimento.common.config.OpenApiConfig;
import com.desafio.atendimento.common.web.PageResponse;
import com.desafio.atendimento.user.domain.Role;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Consulta da trilha de auditoria (somente leitura, somente ADMIN via /admin/**). */
@RestController
@RequestMapping("/admin/audit-logs")
@Tag(name = "Admin - Auditoria")
@SecurityRequirement(name = OpenApiConfig.BEARER)
public class AuditLogController {

    private final AuditLogRepository repository;

    public AuditLogController(AuditLogRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "Lista registros de auditoria (filtros opcionais, mais recentes primeiro)")
    public PageResponse<AuditLogResponse> list(
            @RequestParam(required = false) AuditAction action,
            @RequestParam(required = false) String resourceId,
            @RequestParam(required = false) UUID actorId,
            @RequestParam(required = false) AuditLog.Outcome outcome,
            @ParameterObject @PageableDefault(size = 50, sort = "occurredAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.from(
                repository.findAll(AuditLogRepository.filter(action, resourceId, actorId, outcome), pageable),
                AuditLogResponse::from);
    }

    public record AuditLogResponse(UUID id, Instant occurredAt, UUID actorId, Role actorRole, AuditAction action,
            String resourceType, String resourceId, AuditLog.Outcome outcome, String errorCode, String details) {

        static AuditLogResponse from(AuditLog a) {
            return new AuditLogResponse(a.getId(), a.getOccurredAt(), a.getActorId(), a.getActorRole(),
                    a.getAction(), a.getResourceType(), a.getResourceId(), a.getOutcome(), a.getErrorCode(),
                    a.getDetails());
        }
    }
}
