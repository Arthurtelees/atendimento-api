package com.desafio.atendimento.solicitation.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/** Se {@code priority = HIGH}, {@code estimatedValue} deve ser ≥ 100. O erro é reportado no campo estimatedValue. */
@Documented
@Constraint(validatedBy = HighPriorityMinimumValueValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface HighPriorityMinimumValue {

    String message() default "deve ser maior ou igual a 100 quando a prioridade é HIGH";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
