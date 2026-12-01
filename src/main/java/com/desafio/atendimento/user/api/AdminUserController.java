package com.desafio.atendimento.user.api;

import java.net.URI;
import java.util.UUID;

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
import com.desafio.atendimento.common.web.PageResponse;
import com.desafio.atendimento.user.application.UserAdminService;
import com.desafio.atendimento.user.domain.Role;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/admin/users")
@Tag(name = "Admin - Usuários")
@SecurityRequirement(name = OpenApiConfig.BEARER)
public class AdminUserController {

    private final UserAdminService service;

    public AdminUserController(UserAdminService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "Cria usuário interno (ANALYST/ADMIN)")
    public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest request) {
        UserResponse body = UserResponse.from(service.create(request));
        return ResponseEntity.created(URI.create("/admin/users/" + body.id())).body(body);
    }

    @PutMapping("/{id}/coverage")
    @Operation(summary = "Define as UFs atendidas por um ANALYST")
    public UserResponse updateCoverage(@PathVariable UUID id, @Valid @RequestBody UpdateCoverageRequest request) {
        return UserResponse.from(service.updateCoverage(id, request.coverageUfs()));
    }

    @GetMapping
    @Operation(summary = "Lista usuários (filtro opcional por role)")
    public PageResponse<UserResponse> list(@RequestParam(required = false) Role role,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.from(service.list(role, pageable), UserResponse::from);
    }
}
