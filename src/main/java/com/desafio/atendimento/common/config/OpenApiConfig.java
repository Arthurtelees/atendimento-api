package com.desafio.atendimento.common.config;

import java.util.List;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.DateTimeSchema;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;

@Configuration
@OpenAPIDefinition(info = @Info(
        title = "API de Solicitações de Atendimento",
        version = "1.0.0",
        description = """
                Fluxo: CLIENT cria a solicitação em 3 etapas (rascunho) e submete;
                ANALYST (restrito às UFs do seu coverage) inicia a análise e decide.

                Faça login em /auth/login e use o token no botão "Authorize".

                Todos os erros seguem a RFC 7807 (application/problem+json), com `code` estável
                para tratamento programático e `errors[]` com `{step, field, message}`."""))
@SecurityScheme(name = OpenApiConfig.BEARER, type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {

    public static final String BEARER = "bearerAuth";
    private static final String PROBLEM_REF = "#/components/schemas/Problem";

    /**
     * Documenta o formato de erro em todas as operações, sem repetir anotação em cada controller:
     * registra o schema {@code Problem}, acrescenta 400/401/403/404 conforme a operação e
     * define o corpo de todo 4xx/5xx declarado nos controllers (409, 422, 503...).
     */
    @Bean
    public OpenApiCustomizer problemDetailCustomizer() {
        return openApi -> {
            openApi.getComponents().addSchemas("Problem", problemSchema());
            openApi.getPaths().forEach((path, item) -> item.readOperations().forEach(op -> {
                ApiResponses responses = op.getResponses();
                if (op.getRequestBody() != null || hasParameters(op)) {
                    responses.putIfAbsent("400", error("Dados ou parâmetros inválidos (ver errors[])"));
                }
                if (op.getSecurity() != null && !op.getSecurity().isEmpty()) {
                    responses.putIfAbsent("401", error("Token ausente, inválido ou expirado"));
                    responses.putIfAbsent("403", error("Perfil sem permissão para este recurso"));
                }
                if (path.contains("{id}")) {
                    responses.putIfAbsent("404", error("Recurso não encontrado (ou não pertence ao usuário)"));
                }
                // Sempre sobrescreve: o springdoc infere o corpo dos @ApiResponse pelo tipo de retorno
                // do método (o de sucesso), o que estaria errado para 4xx/5xx
                responses.forEach((code, response) -> {
                    if (code.startsWith("4") || code.startsWith("5")) {
                        response.setContent(problemContent());
                    }
                });
            }));
        };
    }

    private static boolean hasParameters(Operation op) {
        return op.getParameters() != null && !op.getParameters().isEmpty();
    }

    private static ApiResponse error(String description) {
        return new ApiResponse().description(description).content(problemContent());
    }

    private static Content problemContent() {
        return new Content().addMediaType("application/problem+json",
                new MediaType().schema(new Schema<>().$ref(PROBLEM_REF)));
    }

    @SuppressWarnings("rawtypes")
    private static Schema problemSchema() {
        ObjectSchema fieldError = new ObjectSchema();
        fieldError.addProperty("step", new IntegerSchema().description("Etapa do wizard (1-3), quando aplicável"));
        fieldError.addProperty("field", new StringSchema().example("title"));
        fieldError.addProperty("message", new StringSchema().example("deve ter entre 3 e 80 caracteres"));

        ObjectSchema problem = new ObjectSchema();
        problem.description("Erro no formato RFC 7807 (ProblemDetail)");
        problem.addProperty("type", new StringSchema().example("about:blank"));
        problem.addProperty("title", new StringSchema().example("Unprocessable Entity"));
        problem.addProperty("status", new IntegerSchema().example(422));
        problem.addProperty("detail", new StringSchema()
                .example("A solicitação não pode ser submetida: há pendências na(s) etapa(s) 2, 3."));
        problem.addProperty("instance", new StringSchema().example("/solicitations/{id}/submit"));
        problem.addProperty("code", new StringSchema().example("SOLICITATION_INCOMPLETE")
                .description("Código estável para tratamento programático"));
        problem.addProperty("timestamp", new DateTimeSchema());
        problem.addProperty("errors", new ArraySchema().items(fieldError));
        problem.addProperty("incompleteSteps", new ArraySchema().items(new IntegerSchema())
                .description("Somente no submit recusado").example(List.of(2, 3)));
        problem.required(List.of("title", "status", "code"));
        return problem;
    }
}
