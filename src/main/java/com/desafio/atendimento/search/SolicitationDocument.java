package com.desafio.atendimento.search;

import java.time.Instant;
import java.time.LocalDate;

import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.DateFormat;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;
import org.springframework.data.elasticsearch.annotations.InnerField;
import org.springframework.data.elasticsearch.annotations.MultiField;
import org.springframework.data.elasticsearch.annotations.Setting;

import com.desafio.atendimento.solicitation.domain.Address;
import com.desafio.atendimento.solicitation.domain.Priority;
import com.desafio.atendimento.solicitation.domain.ServiceType;
import com.desafio.atendimento.solicitation.domain.Solicitation;
import com.desafio.atendimento.solicitation.domain.SolicitationStatus;
import com.desafio.atendimento.user.domain.Uf;

/**
 * Modelo de leitura da busca (desnormalizado, separado da entidade JPA).
 * <ul>
 * <li>Texto livre: analyzer {@code pt_folded} (stemmer PT + sem acentos);</li>
 * <li>Filtros: {@code keyword}, para match exato e barato;</li>
 * <li>{@code priorityRank}: ordenar por prioridade alfabeticamente daria HIGH &lt; LOW &lt; MEDIUM.</li>
 * </ul>
 */
@Document(indexName = SolicitationDocument.INDEX)
@Setting(settingPath = "elasticsearch/solicitation-settings.json")
public record SolicitationDocument(
        @Id String id,
        @Field(type = FieldType.Keyword) String clientId,
        @Field(type = FieldType.Keyword) SolicitationStatus status,
        @Field(type = FieldType.Integer) int currentStep,
        @Field(type = FieldType.Keyword) ServiceType serviceType,

        @MultiField(mainField = @Field(type = FieldType.Text, analyzer = "pt_folded"),
                otherFields = @InnerField(suffix = "keyword", type = FieldType.Keyword, normalizer = "folded"))
        String title,

        @Field(type = FieldType.Text, analyzer = "pt_folded") String description,

        @Field(type = FieldType.Keyword) String cep,
        @Field(type = FieldType.Text, analyzer = "pt_folded") String street,
        @Field(type = FieldType.Text, analyzer = "pt_folded") String neighborhood,

        @MultiField(mainField = @Field(type = FieldType.Text, analyzer = "pt_folded"),
                otherFields = @InnerField(suffix = "keyword", type = FieldType.Keyword, normalizer = "folded"))
        String city,

        @Field(type = FieldType.Keyword) Uf state,
        @Field(type = FieldType.Keyword) Priority priority,
        @Field(type = FieldType.Integer) Integer priorityRank,
        @Field(type = FieldType.Date, format = DateFormat.date) LocalDate preferredDate,
        @Field(type = FieldType.Scaled_Float, scalingFactor = 100) Double estimatedValue,
        @Field(type = FieldType.Keyword) String reviewerId,
        @Field(type = FieldType.Date, format = DateFormat.date_optional_time) Instant createdAt,
        @Field(type = FieldType.Date, format = DateFormat.date_optional_time) Instant updatedAt,
        @Field(type = FieldType.Date, format = DateFormat.date_optional_time) Instant submittedAt,
        @Field(type = FieldType.Date, format = DateFormat.date_optional_time) Instant decidedAt) {

    public static final String INDEX = "solicitations";

    public static SolicitationDocument from(Solicitation s) {
        Address a = s.getAddress();
        return new SolicitationDocument(
                s.getId().toString(),
                s.getClientId().toString(),
                s.getStatus(),
                s.getCurrentStep(),
                s.getServiceType(),
                s.getTitle(),
                s.getDescription(),
                a == null ? null : a.getCep(),
                a == null ? null : a.getStreet(),
                a == null ? null : a.getNeighborhood(),
                a == null ? null : a.getCity(),
                a == null ? null : a.getState(),
                s.getPriority(),
                s.getPriority() == null ? null : s.getPriority().ordinal(),
                s.getPreferredDate(),
                s.getEstimatedValue() == null ? null : s.getEstimatedValue().doubleValue(),
                s.getReviewerId() == null ? null : s.getReviewerId().toString(),
                s.getCreatedAt(),
                s.getUpdatedAt(),
                s.getSubmittedAt(),
                s.getDecidedAt());
    }
}
