package com.desafio.atendimento.solicitation.api;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.desafio.atendimento.common.config.OpenApiConfig;
import com.desafio.atendimento.common.security.CurrentUserProvider;
import com.desafio.atendimento.solicitation.application.AnalystSolicitationService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** Rotas /analyst/** exigem ANALYST ou ADMIN (SecurityConfig); a UF é checada no service. */
@RestController
@RequestMapping("/analyst/solicitations")
@Tag(name = "Analista - Solicitações")
@SecurityRequirement(name = OpenApiConfig.BEARER)
public class AnalystSolicitationController {

    private final AnalystSolicitationService service;
    private final CurrentUserProvider currentUser;

    public AnalystSolicitationController(AnalystSolicitationService service, CurrentUserProvider currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalha uma solicitação (somente se a UF estiver no coverage do analista)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "403", description = "Perfil sem permissão ou UF fora do coverage") })
    public SolicitationResponse get(@PathVariable UUID id) {
        return SolicitationResponse.from(service.get(reviewerId(), id));
    }

    @PostMapping("/{id}/start")
    @Operation(summary = "Inicia a análise: SUBMITTED → IN_REVIEW")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Em análise"),
            @ApiResponse(responseCode = "403", description = "Perfil sem permissão ou UF fora do coverage"),
            @ApiResponse(responseCode = "409", description = "Status diferente de SUBMITTED ou modificação concorrente") })
    public SolicitationResponse start(@PathVariable UUID id) {
        return SolicitationResponse.from(service.startReview(reviewerId(), id));
    }

    @PostMapping("/{id}/decide")
    @Operation(summary = "Decide: IN_REVIEW → APPROVED/REJECTED, com comentário (10 a 1000 caracteres)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Decidida"),
            @ApiResponse(responseCode = "403", description = "Perfil sem permissão ou UF fora do coverage"),
            @ApiResponse(responseCode = "409", description = "Status diferente de IN_REVIEW ou modificação concorrente") })
    public SolicitationResponse decide(@PathVariable UUID id, @Valid @RequestBody DecisionRequest request) {
        return SolicitationResponse.from(service.decide(reviewerId(), id, request.decision(), request.comment()));
    }

    private UUID reviewerId() {
        return currentUser.require().id();
    }
}
