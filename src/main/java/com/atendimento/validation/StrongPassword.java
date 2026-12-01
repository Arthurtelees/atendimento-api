package com.atendimento.validation;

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

/** O limite real é de 72 bytes: o BCrypt não aceita senhas maiores, e letras acentuadas ocupam 2 bytes. */
@NotBlank(message = "é obrigatória")
@Size(min = 8, max = 72, message = "deve ter entre 8 e 72 caracteres")
@Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).*$", message = "deve conter ao menos uma letra e um número")
@Constraint(validatedBy = StrongPasswordValidator.class)
@Documented
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT })
@Retention(RetentionPolicy.RUNTIME)
public @interface StrongPassword {

    String message() default "deve ter no máximo 72 bytes (letras acentuadas contam como 2)";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
