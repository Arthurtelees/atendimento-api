package com.atendimento.controller;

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

import com.atendimento.config.OpenApiConfig;
import com.atendimento.domain.Role;
import com.atendimento.dto.CreateUserRequest;
import com.atendimento.dto.PageResponse;
import com.atendimento.dto.UpdateActiveRequest;
import com.atendimento.dto.UpdateCoverageRequest;
import com.atendimento.dto.UserResponse;
import com.atendimento.security.CurrentUserProvider;
import com.atendimento.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/admin/users")
@Tag(name = "Admin - Usuários")
@SecurityRequirement(name = OpenApiConfig.BEARER)
public class AdminUserController {

    private final UserService service;
    private final CurrentUserProvider currentUser;

    public AdminUserController(UserService service, CurrentUserProvider currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @PostMapping
    @Operation(summary = "Cria usuário interno (ANALYST/ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Usuário criado"),
            @ApiResponse(responseCode = "409", description = "E-mail já cadastrado"),
            @ApiResponse(responseCode = "422", description = "Role CLIENT ou ANALYST sem coverage") })
    public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest request) {
        UserResponse body = UserResponse.from(service.create(request));
        return ResponseEntity.created(URI.create("/admin/users/" + body.id())).body(body);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalha um usuário")
    public UserResponse get(@PathVariable UUID id) {
        return UserResponse.from(service.get(id));
    }

    @PutMapping("/{id}/coverage")
    @Operation(summary = "Define as UFs atendidas por um ANALYST")
    @ApiResponses({
            @ApiResponse(responseCode = "200",
                    description = "Coverage atualizado (vale imediatamente, sem novo login)"),
            @ApiResponse(responseCode = "422", description = "Usuário não é ANALYST ou lista de UFs vazia") })
    public UserResponse updateCoverage(@PathVariable UUID id, @Valid @RequestBody UpdateCoverageRequest request) {
        return UserResponse.from(service.updateCoverage(id, request.coverageUfs()));
    }

    @PutMapping("/{id}/active")
    @Operation(summary = "Ativa ou desativa um usuário; os tokens já emitidos para ele deixam de valer")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Status atualizado"),
            @ApiResponse(responseCode = "422", description = "Admin tentando desativar a si mesmo") })
    public UserResponse updateActive(@PathVariable UUID id, @Valid @RequestBody UpdateActiveRequest request) {
        return UserResponse.from(service.updateActive(currentUser.require().id(), id, request.active()));
    }

    @GetMapping
    @Operation(summary = "Lista usuários (filtro opcional por role)")
    public PageResponse<UserResponse> list(@RequestParam(required = false) Role role,
            @ParameterObject
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.from(service.list(role, pageable), UserResponse::from);
    }
}
