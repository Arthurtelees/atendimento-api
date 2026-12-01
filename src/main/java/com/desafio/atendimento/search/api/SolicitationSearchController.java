package com.desafio.atendimento.search.api;

import java.time.LocalDate;
import java.util.Set;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.desafio.atendimento.common.config.OpenApiConfig;
import com.desafio.atendimento.common.security.CurrentUserProvider;
import com.desafio.atendimento.common.web.PageResponse;
import com.desafio.atendimento.search.SearchCriteria;
import com.desafio.atendimento.search.SolicitationSearchService;
import com.desafio.atendimento.search.SolicitationSummary;
import com.desafio.atendimento.solicitation.domain.Priority;
import com.desafio.atendimento.solicitation.domain.ServiceType;
import com.desafio.atendimento.solicitation.domain.SolicitationStatus;
import com.desafio.atendimento.user.domain.Uf;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/analyst/solicitations")
@Tag(name = "Analista - Solicitações")
@SecurityRequirement(name = OpenApiConfig.BEARER)
public class SolicitationSearchController {

    private final SolicitationSearchService service;
    private final CurrentUserProvider currentUser;

    public SolicitationSearchController(SolicitationSearchService service, CurrentUserProvider currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GetMapping("/search")
    @Operation(summary = "Busca no Elasticsearch com filtros e paginação",
            description = "Para ANALYST, o filtro de UF é sempre limitado ao coverage, mesmo que outro state seja enviado.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Página de resultados (items, page, size, total)"),
            @ApiResponse(responseCode = "503", description = "Elasticsearch indisponível") })
    public PageResponse<SolicitationSummary> search(
            @Parameter(description = "Texto livre em título, descrição e endereço (tolera erros de digitação)")
            @RequestParam(required = false) @Size(max = 200, message = "deve ter no máximo 200 caracteres") String q,
            @RequestParam(required = false) SolicitationStatus status,
            @RequestParam(required = false) ServiceType serviceType,
            @RequestParam(required = false) Priority priority,
            @Parameter(description = "Uma ou mais UFs (state=SP&state=RJ ou state=SP,RJ)")
            @RequestParam(required = false) Set<Uf> state,
            @Parameter(description = "Data de criação inicial (inclusiva), yyyy-MM-dd")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @Parameter(description = "Data de criação final (inclusiva), yyyy-MM-dd")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "deve ser maior ou igual a 0") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "deve ser entre 1 e 100")
            @Max(value = 100, message = "deve ser entre 1 e 100") int size,
            @Parameter(description = "campo[,asc|desc]. Campos: createdAt, updatedAt, submittedAt, preferredDate, "
                    + "estimatedValue, priority, title, relevance. Padrão: relevância se houver q, senão createdAt,desc")
            @RequestParam(required = false) String sort) {
        SearchCriteria criteria = new SearchCriteria(q, status, serviceType, priority, state, dateFrom, dateTo);
        return service.search(currentUser.require().id(), criteria, page, size, sort);
    }
}
