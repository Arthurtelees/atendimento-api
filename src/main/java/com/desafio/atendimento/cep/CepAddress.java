package com.desafio.atendimento.cep;

import com.desafio.atendimento.user.domain.Uf;

/** Endereço retornado pelo provedor de CEP. Rua e bairro podem vir vazios em CEPs gerais de cidade. */
public record CepAddress(String cep, String street, String neighborhood, String city, Uf state) {
}
