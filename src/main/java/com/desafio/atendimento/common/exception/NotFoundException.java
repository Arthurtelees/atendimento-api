package com.desafio.atendimento.common.exception;

import org.springframework.http.HttpStatus;

public class NotFoundException extends ApiException {

    public NotFoundException(String resource, Object id) {
        super(HttpStatus.NOT_FOUND, "NOT_FOUND", "Registro não encontrado: %s %s.".formatted(resource, id));
    }
}
