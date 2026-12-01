package com.desafio.atendimento.solicitation.api;

import java.net.URI;
import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.desafio.atendimento.common.config.OpenApiConfig;
import com.desafio.atendimento.common.security.CurrentUserProvider;
import com.desafio.atendimento.common.web.PageResponse;
import com.desafio.atendimento.solicitation.application.ClientSolicitationService;
import com.desafio.atendimento.solicitation.domain.SolicitationStatus;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Wizard do CLIENT. Os corpos das etapas NÃO usam {@code @Valid}: a validação é feita no service
 * pelo {@code SolicitationValidator}, para que os erros saiam marcados com o número da etapa
 * e depois de checar dono e status (não faz sentido validar um rascunho que não pode ser editado).
 */
@RestController
@RequestMapping("/solicitations")
@Tag(name = "Cliente - Solicitações")
@SecurityRequirement(name = OpenApiConfig.BEARER)
public class ClientSolicitationController {

    private final ClientSolicitationService service;
    private final CurrentUserProvider currentUser;

    public ClientSolicitationController(ClientSolicitationService service, CurrentUserProvider currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @PostMapping
    @Operation(summary = "Cria um rascunho vazio (status DRAFT, currentStep 1)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Rascunho criado") })
    public ResponseEntity<SolicitationResponse> create() {
        SolicitationResponse body = SolicitationResponse.from(service.createDraft(clientId()));
        return ResponseEntity.created(URI.create("/solicitations/" + body.id())).body(body);
    }

    @PutMapping("/{id}/steps/basic-data")
    @Operation(summary = "Etapa 1: tipo de serviço, título e descrição")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Etapa salva; currentStep avança"),
            @ApiResponse(responseCode = "409", description = "Solicitação não está em DRAFT") })
    public SolicitationResponse saveBasicData(@PathVariable UUID id, @RequestBody BasicDataRequest request) {
        return SolicitationResponse.from(service.saveBasicData(clientId(), id, request));
    }

    @PutMapping("/{id}/steps/address")
    @Operation(summary = "Etapa 2: CEP (consultado no ViaCEP), número e complemento")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Etapa salva com endereço do ViaCEP"),
            @ApiResponse(responseCode = "409", description = "Solicitação não está em DRAFT"),
            @ApiResponse(responseCode = "422", description = "CEP inexistente, CEP sem logradouro ou etapa 1 não concluída"),
            @ApiResponse(responseCode = "503", description = "ViaCEP indisponível: etapa não concluída") })
    public SolicitationResponse saveAddress(@PathVariable UUID id, @RequestBody AddressRequest request) {
        return SolicitationResponse.from(service.saveAddress(clientId(), id, request));
    }

    @PutMapping("/{id}/steps/confirmation")
    @Operation(summary = "Etapa 3: prioridade, data preferida, valor estimado e aceite dos termos")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Etapa salva; currentStep = 4"),
            @ApiResponse(responseCode = "409", description = "Solicitação não está em DRAFT"),
            @ApiResponse(responseCode = "422", description = "Etapa 2 não concluída") })
    public SolicitationResponse saveConfirmation(@PathVariable UUID id, @RequestBody ConfirmationRequest request) {
        return SolicitationResponse.from(service.saveConfirmation(clientId(), id, request));
    }

    @PostMapping("/{id}/submit")
    @Operation(summary = "Submete o rascunho (validação completa de todas as etapas)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Submetida (status SUBMITTED)"),
            @ApiResponse(responseCode = "409", description = "Solicitação não está em DRAFT"),
            @ApiResponse(responseCode = "422", description = "Pendências: incompleteSteps + errors[] com step/field/message") })
    public SolicitationResponse submit(@PathVariable UUID id) {
        return SolicitationResponse.from(service.submit(clientId(), id));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalha uma solicitação própria (retomar o rascunho de onde parou)")
    public SolicitationResponse get(@PathVariable UUID id) {
        return SolicitationResponse.from(service.get(clientId(), id));
    }

    @GetMapping
    @Operation(summary = "Lista as minhas solicitações")
    public PageResponse<SolicitationResponse> listMine(@RequestParam(required = false) SolicitationStatus status,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.from(service.listMine(clientId(), status, pageable), SolicitationResponse::from);
    }

    private UUID clientId() {
        return currentUser.require().id();
    }
}
