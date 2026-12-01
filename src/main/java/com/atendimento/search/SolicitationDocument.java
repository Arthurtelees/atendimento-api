package com.atendimento.search;

import java.math.BigDecimal;
import java.math.RoundingMode;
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

import com.atendimento.domain.Address;
import com.atendimento.domain.Priority;
import com.atendimento.domain.ServiceType;
import com.atendimento.domain.Solicitation;
import com.atendimento.domain.SolicitationStatus;
import com.atendimento.domain.Uf;
import com.atendimento.dto.SolicitationSummary;

/**
 * {@code priorityRank} existe porque a ordem alfabética de {@link Priority} não é a ordem de negócio.
 * A versão do documento é a versão JPA (externa): uma escrita mais antiga nunca sobrescreve uma mais nova.
 */
@Document(indexName = SolicitationDocument.INDEX, versionType = Document.VersionType.EXTERNAL_GTE)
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
                s.getPriority() == null ? null : s.getPriority().rank(),
                s.getPreferredDate(),
                s.getEstimatedValue() == null ? null : s.getEstimatedValue().doubleValue(),
                s.getReviewerId() == null ? null : s.getReviewerId().toString(),
                s.getCreatedAt(),
                s.getUpdatedAt(),
                s.getSubmittedAt(),
                s.getDecidedAt());
    }

    public SolicitationSummary toSummary() {
        return new SolicitationSummary(id, title, serviceType, status, priority, city, state, preferredDate,
                estimatedValue == null ? null : BigDecimal.valueOf(estimatedValue).setScale(2, RoundingMode.HALF_UP),
                createdAt, submittedAt);
    }
}
