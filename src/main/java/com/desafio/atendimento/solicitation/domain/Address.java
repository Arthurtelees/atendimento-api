package com.desafio.atendimento.solicitation.domain;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.desafio.atendimento.user.domain.Uf;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** Value object imutável do endereço (etapa 2). Rua/bairro/cidade/UF vêm do ViaCEP. */
@Embeddable
public class Address {

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "cep", length = 8)
    private String cep;

    @Column(name = "street", length = 200)
    private String street;

    @Column(name = "neighborhood", length = 120)
    private String neighborhood;

    @Column(name = "city", length = 120)
    private String city;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "state", length = 2)
    private Uf state;

    @Column(name = "address_number", length = 20)
    private String number;

    @Column(name = "complement", length = 120)
    private String complement;

    protected Address() {
        // JPA
    }

    public Address(String cep, String street, String neighborhood, String city, Uf state, String number,
            String complement) {
        this.cep = cep;
        this.street = street;
        this.neighborhood = neighborhood;
        this.city = city;
        this.state = state;
        this.number = number;
        this.complement = complement;
    }

    public String getCep() {
        return cep;
    }

    public String getStreet() {
        return street;
    }

    public String getNeighborhood() {
        return neighborhood;
    }

    public String getCity() {
        return city;
    }

    public Uf getState() {
        return state;
    }

    public String getNumber() {
        return number;
    }

    public String getComplement() {
        return complement;
    }
}
