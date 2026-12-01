package com.atendimento.controller;

import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.atendimento.audit.AuditLogService;
import com.atendimento.config.OpenApiConfig;
import com.atendimento.domain.AuditAction;
import com.atendimento.domain.AuditLog;
import com.atendimento.dto.AuditLogResponse;
import com.atendimento.dto.PageResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/admin/audit-logs")
@Tag(name = "Admin - Auditoria")
@SecurityRequirement(name = OpenApiConfig.BEARER)
public class AdminAuditLogController {

    private final AuditLogService service;

    public AdminAuditLogController(AuditLogService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lista registros de auditoria (filtros opcionais, mais recentes primeiro)")
    public PageResponse<AuditLogResponse> list(
            @RequestParam(required = false) AuditAction action,
            @RequestParam(required = false) String resourceId,
            @RequestParam(required = false) UUID actorId,
            @RequestParam(required = false) AuditLog.Outcome outcome,
            @ParameterObject
            @PageableDefault(size = 50, sort = "occurredAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.from(service.find(action, resourceId, actorId, outcome, pageable), AuditLogResponse::from);
    }
}
