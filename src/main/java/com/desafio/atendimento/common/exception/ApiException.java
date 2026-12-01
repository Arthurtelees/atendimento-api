package com.desafio.atendimento.common.exception;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;

/** Exceção mapeada para ProblemDetail com status HTTP e {@code code} estável. */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final transient List<ApiFieldError> errors;

    protected ApiException(HttpStatus status, String code, String message) {
        this(status, code, message, List.of());
    }

    protected ApiException(HttpStatus status, String code, String message, List<ApiFieldError> errors) {
        super(message);
        this.status = status;
        this.code = code;
        this.errors = List.copyOf(errors);
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public List<ApiFieldError> getErrors() {
        return errors;
    }

    public Map<String, Object> getProperties() {
        return Map.of();
    }
}
