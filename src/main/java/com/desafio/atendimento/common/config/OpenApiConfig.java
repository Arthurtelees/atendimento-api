package com.desafio.atendimento.common.config;

import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;

@Configuration
@OpenAPIDefinition(info = @Info(
        title = "API de Solicitações de Atendimento",
        version = "1.0.0",
        description = """
                Fluxo: CLIENT cria a solicitação em 3 etapas (rascunho) e submete;
                ANALYST (restrito às UFs do seu coverage) inicia a análise e decide.
                Faça login em /auth/login e use o token no botão "Authorize"."""))
@SecurityScheme(name = OpenApiConfig.BEARER, type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {

    public static final String BEARER = "bearerAuth";
}
