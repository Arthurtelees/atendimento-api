package com.desafio.atendimento.common.exception;

import java.util.List;

import org.springframework.http.HttpStatus;

/** Validação feita programaticamente (fora do {@code @Valid}), no mesmo formato do 400 padrão. */
public class ValidationException extends ApiException {

    public ValidationException(String message, List<ApiFieldError> errors) {
        super(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message, errors);
    }
}
