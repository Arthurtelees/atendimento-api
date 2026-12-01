package com.desafio.atendimento.common.exception;

import java.util.List;

import org.springframework.http.HttpStatus;

/** Requisição bem-formada, mas que viola uma regra de negócio (HTTP 422). */
public class BusinessRuleException extends ApiException {

    public BusinessRuleException(String code, String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, code, message);
    }

    public BusinessRuleException(String code, String message, List<ApiFieldError> errors) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, code, message, errors);
    }
}
