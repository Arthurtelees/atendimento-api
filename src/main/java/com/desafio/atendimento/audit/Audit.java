package com.desafio.atendimento.audit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca um método de service como ação crítica auditada. Sucesso e falha são registrados em
 * {@code audit_logs} pelo {@link AuditAspect}.
 * <p>
 * As expressões são SpEL sobre os parâmetros do método ({@code #id}) e o retorno ({@code #result}).
 * Em falha, {@code #result} é nulo: use navegação segura ({@code #result?.id}).
 * <p>
 * Só funciona em métodos públicos chamados de fora do bean (proxy do Spring AOP).
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Audit {

    AuditAction action();

    /** Id do recurso afetado, ex.: {@code "#id"} ou {@code "#result?.id"}. */
    String resourceId() default "";

    /** Contexto adicional curto, ex.: {@code "#decision"}. Nunca inclua senhas ou tokens. */
    String details() default "";
}
