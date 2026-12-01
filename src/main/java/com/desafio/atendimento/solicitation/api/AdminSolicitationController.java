package com.desafio.atendimento.solicitation.api;

import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.desafio.atendimento.common.config.OpenApiConfig;
import com.desafio.atendimento.common.web.PageResponse;
import com.desafio.atendimento.solicitation.application.AdminSolicitationService;
import com.desafio.atendimento.solicitation.domain.SolicitationStatus;
import com.desafio.atendimento.user.domain.Uf;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/admin/solicitations")
@Tag(name = "Admin - Solicitações")
@SecurityRequirement(name = OpenApiConfig.BEARER)
public class AdminSolicitationController {

    private final AdminSolicitationService service;

    public AdminSolicitationController(AdminSolicitationService service) {
        this.service = service;
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalha qualquer solicitação, inclusive rascunhos (somente leitura)")
    public SolicitationResponse get(@PathVariable UUID id) {
        return SolicitationResponse.from(service.get(id));
    }

    @GetMapping
    @Operation(summary = "Lista todas as solicitações a partir do PostgreSQL, inclusive rascunhos")
    public PageResponse<SolicitationResponse> list(@RequestParam(required = false) SolicitationStatus status,
            @RequestParam(required = false) UUID clientId,
            @RequestParam(required = false) Uf state,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.from(service.list(status, clientId, state, pageable), SolicitationResponse::from);
    }
}
