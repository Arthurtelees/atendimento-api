package com.desafio.atendimento.common.exception;

import java.util.List;

import org.springframework.http.HttpStatus;

public class ValidationException extends ApiException {

    public ValidationException(String message, List<ApiFieldError> errors) {
        super(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message, errors);
    }
}
