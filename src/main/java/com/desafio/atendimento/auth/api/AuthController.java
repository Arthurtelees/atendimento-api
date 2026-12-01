package com.desafio.atendimento.auth.api;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.desafio.atendimento.auth.api.AuthDtos.LoginRequest;
import com.desafio.atendimento.auth.api.AuthDtos.RegisterRequest;
import com.desafio.atendimento.auth.api.AuthDtos.TokenResponse;
import com.desafio.atendimento.auth.application.AuthService;
import com.desafio.atendimento.user.api.UserResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/auth")
@Tag(name = "Autenticação")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @Operation(summary = "Auto-cadastro (cria apenas CLIENT)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "CLIENT criado"),
            @ApiResponse(responseCode = "409", description = "E-mail já cadastrado") })
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        UserResponse body = UserResponse.from(authService.register(request));
        return ResponseEntity.created(URI.create("/users/" + body.id())).body(body);
    }

    @PostMapping("/login")
    @Operation(summary = "Autentica e retorna um JWT")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Token emitido"),
            @ApiResponse(responseCode = "401", description = "Credenciais inválidas") })
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }
}
