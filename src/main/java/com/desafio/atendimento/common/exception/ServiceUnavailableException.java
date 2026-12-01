package com.desafio.atendimento.common.exception;

import org.springframework.http.HttpStatus;

/** Dependência externa indisponível (HTTP 503). */
public class ServiceUnavailableException extends ApiException {

    public ServiceUnavailableException(String code, String message) {
        super(HttpStatus.SERVICE_UNAVAILABLE, code, message);
    }
}
