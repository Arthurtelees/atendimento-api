package com.atendimento.client;

import com.atendimento.domain.Uf;

/** {@code street} e {@code neighborhood} vêm vazios em CEPs gerais de cidade. */
public record CepAddress(String cep, String street, String neighborhood, String city, Uf state) {
}
