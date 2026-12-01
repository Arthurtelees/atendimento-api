package com.desafio.atendimento.cep;

import java.util.Optional;

/**
 * Porta de consulta de CEP. O domínio depende desta abstração, não do ViaCEP (DIP):
 * trocar de provedor ou simular em teste não afeta o service.
 */
public interface CepLookup {

    /**
     * @param cep 8 dígitos, sem máscara
     * @return endereço, ou vazio se o CEP não existir
     * @throws CepServiceUnavailableException se o provedor falhar (timeout, 5xx, rede)
     */
    Optional<CepAddress> lookup(String cep);
}
