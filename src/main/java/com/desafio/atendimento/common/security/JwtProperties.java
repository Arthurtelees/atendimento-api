package com.desafio.atendimento.common.security;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Falha no startup se o segredo não for informado ou for curto demais para HS256. */
@Validated
@ConfigurationProperties(prefix = "app.security.jwt")
public record JwtProperties(
        @NotBlank @Size(min = 32, message = "JWT_SECRET deve ter ao menos 32 caracteres (HS256)") String secret,
        @NotBlank String issuer,
        @NotNull Duration expiration) {
}
