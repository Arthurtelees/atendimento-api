package com.desafio.atendimento.cep;

import java.util.Optional;

public interface CepLookup {

    /**
     * @param cep 8 dígitos, sem máscara
     * @return endereço, ou vazio se o CEP não existir
     * @throws CepServiceUnavailableException se o provedor falhar (timeout, 5xx, rede)
     */
    Optional<CepAddress> lookup(String cep);
}
