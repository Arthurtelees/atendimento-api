package com.atendimento.audit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import com.atendimento.domain.AuditAction;

/**
 * Ação crítica registrada em {@code audit_logs}, com sucesso ou falha.
 * Expressões SpEL sobre os parâmetros ({@code #id}) e o retorno ({@code #result}, nulo em caso de falha).
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Audit {

    AuditAction action();

    String resourceId() default "";

    /** Contexto curto; não incluir dados sensíveis. */
    String details() default "";
}
