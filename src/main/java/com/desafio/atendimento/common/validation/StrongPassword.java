package com.desafio.atendimento.common.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Política de senha reutilizável (composição de constraints).
 * Máximo de 72 porque o BCrypt ignora bytes além disso.
 */
@NotBlank(message = "é obrigatória")
@Size(min = 8, max = 72, message = "deve ter entre 8 e 72 caracteres")
@Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).*$", message = "deve conter ao menos uma letra e um número")
@Constraint(validatedBy = {})
@Documented
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT })
@Retention(RetentionPolicy.RUNTIME)
public @interface StrongPassword {

    String message() default "senha inválida";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
