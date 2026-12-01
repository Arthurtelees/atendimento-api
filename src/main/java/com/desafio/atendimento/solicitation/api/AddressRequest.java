package com.desafio.atendimento.solicitation.api;

import com.desafio.atendimento.common.validation.Trim;
import com.desafio.atendimento.solicitation.domain.Address;
import com.desafio.atendimento.solicitation.domain.Solicitation;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Etapa 2. O cliente informa só CEP, número e complemento; rua, bairro, cidade e UF vêm do ViaCEP.
 * {@code street}/{@code neighborhood} só são usados quando o CEP é geral de cidade (ViaCEP sem logradouro).
 */
public record AddressRequest(
        @NotBlank(message = "é obrigatório")
        @Pattern(regexp = "^\\d{5}-?\\d{3}$", message = "deve ter 8 dígitos (ex.: 01001-000)")
        @Schema(example = "01001-000")
        String cep,

        @NotBlank(message = "é obrigatório")
        @Size(max = 20, message = "deve ter entre 1 e 20 caracteres")
        @Schema(example = "12A")
        String number,

        @Size(max = 120, message = "deve ter no máximo 120 caracteres")
        @Schema(example = "Apto 31")
        String complement,

        @Size(max = 200, message = "deve ter no máximo 200 caracteres")
        @Schema(description = "Só usado se o CEP não tiver logradouro (CEP geral de cidade)")
        String street,

        @Size(max = 120, message = "deve ter no máximo 120 caracteres")
        @Schema(description = "Só usado se o CEP não tiver bairro (CEP geral de cidade)")
        String neighborhood) {

    public AddressRequest {
        cep = Trim.of(cep);
        number = Trim.of(number);
        complement = Trim.toNullIfBlank(complement);
        street = Trim.toNullIfBlank(street);
        neighborhood = Trim.toNullIfBlank(neighborhood);
    }

    public String cepDigits() {
        return cep == null ? null : cep.replace("-", "");
    }

    public static AddressRequest from(Solicitation s) {
        Address a = s.getAddress();
        if (a == null) {
            return new AddressRequest(null, null, null, null, null);
        }
        return new AddressRequest(a.getCep(), a.getNumber(), a.getComplement(), a.getStreet(), a.getNeighborhood());
    }
}
