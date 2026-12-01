package com.desafio.atendimento.common.exception;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Erro de campo padronizado. {@code step} é preenchido quando o erro pertence a uma etapa do wizard.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiFieldError(Integer step, String field, String message) {

    public static ApiFieldError of(String field, String message) {
        return new ApiFieldError(null, field, message);
    }
}
