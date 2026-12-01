package com.desafio.atendimento.solicitation.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.desafio.atendimento.solicitation.domain.Address;
import com.desafio.atendimento.solicitation.domain.Priority;
import com.desafio.atendimento.solicitation.domain.ServiceType;
import com.desafio.atendimento.solicitation.domain.Solicitation;
import com.desafio.atendimento.solicitation.domain.SolicitationStatus;
import com.desafio.atendimento.user.domain.Uf;

import io.swagger.v3.oas.annotations.media.Schema;

/** Visão completa da solicitação, agrupada pelas etapas do wizard. Blocos não preenchidos são omitidos. */
public record SolicitationResponse(
        UUID id,
        UUID clientId,
        SolicitationStatus status,
        @Schema(description = "Próxima etapa pendente (1-3); 4 = todas concluídas, pronta para submit")
        int currentStep,
        BasicData basicData,
        AddressData address,
        Confirmation confirmation,
        Review review,
        Instant createdAt,
        Instant updatedAt,
        Instant submittedAt) {

    public record BasicData(ServiceType serviceType, String title, String description) {
    }

    public record AddressData(String cep, String street, String number, String complement, String neighborhood,
            String city, Uf state) {
    }

    public record Confirmation(Priority priority, LocalDate preferredDate, BigDecimal estimatedValue,
            boolean termsAccepted) {
    }

    public record Review(UUID reviewerId, Instant startedAt, Instant decidedAt, String comment) {
    }

    public static SolicitationResponse from(Solicitation s) {
        BasicData basic = s.getServiceType() == null && s.getTitle() == null ? null
                : new BasicData(s.getServiceType(), s.getTitle(), s.getDescription());
        Address a = s.getAddress();
        AddressData address = a == null || a.getCep() == null ? null
                : new AddressData(a.getCep(), a.getStreet(), a.getNumber(), a.getComplement(), a.getNeighborhood(),
                        a.getCity(), a.getState());
        Confirmation confirmation = s.getPriority() == null ? null
                : new Confirmation(s.getPriority(), s.getPreferredDate(), s.getEstimatedValue(),
                        s.isTermsAccepted());
        Review review = s.getReviewerId() == null ? null
                : new Review(s.getReviewerId(), s.getReviewStartedAt(), s.getDecidedAt(), s.getDecisionComment());
        return new SolicitationResponse(s.getId(), s.getClientId(), s.getStatus(), s.getCurrentStep(), basic,
                address, confirmation, review, s.getCreatedAt(), s.getUpdatedAt(), s.getSubmittedAt());
    }
}
