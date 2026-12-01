package com.atendimento.exception;

public class CepServiceUnavailableException extends ServiceUnavailableException {

    public CepServiceUnavailableException(Throwable cause) {
        super("CEP_SERVICE_UNAVAILABLE",
                "Serviço de consulta de CEP indisponível no momento. A etapa de endereço não foi salva; tente novamente.");
        initCause(cause);
    }
}
