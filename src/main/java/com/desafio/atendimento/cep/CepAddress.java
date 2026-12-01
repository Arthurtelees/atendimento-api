package com.desafio.atendimento.cep;

import com.desafio.atendimento.user.domain.Uf;

/** {@code street} e {@code neighborhood} vêm vazios em CEPs gerais de cidade. */
public record CepAddress(String cep, String street, String neighborhood, String city, Uf state) {
}
