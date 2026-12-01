package com.desafio.atendimento.support;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

import org.springframework.test.util.ReflectionTestUtils;

import com.desafio.atendimento.common.config.ClockConfig;
import com.desafio.atendimento.solicitation.domain.Address;
import com.desafio.atendimento.solicitation.domain.Priority;
import com.desafio.atendimento.solicitation.domain.ServiceType;
import com.desafio.atendimento.solicitation.domain.Solicitation;
import com.desafio.atendimento.user.domain.Role;
import com.desafio.atendimento.user.domain.Uf;
import com.desafio.atendimento.user.domain.User;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

/** Dados e relógio fixos para testes unitários determinísticos. */
public final class TestData {

    /** 01/12/2026 12:00 em São Paulo. */
    public static final Instant NOW = Instant.parse("2026-12-01T15:00:00Z");
    public static final ZoneId ZONE = ClockConfig.BUSINESS_ZONE;
    public static final Clock CLOCK = Clock.fixed(NOW, ZONE);
    public static final LocalDate TODAY = LocalDate.now(CLOCK);
    public static final UUID CLIENT_ID = UUID.fromString("00000000-0000-0000-0000-0000000000c1");

    private TestData() {
    }

    /** Validator real do Bean Validation, usando o relógio fixo (@FutureOrPresent). */
    public static Validator validator() {
        return validator(CLOCK);
    }

    public static Validator validator(Clock clock) {
        return Validation.byDefaultProvider().configure()
                .clockProvider(() -> clock)
                .buildValidatorFactory().getValidator();
    }

    public static Address address(Uf uf) {
        return new Address("01001000", "Praça da Sé", "Sé", "São Paulo", uf, "12A", null);
    }

    public static Solicitation draft() {
        Solicitation s = Solicitation.newDraft(CLIENT_ID, NOW);
        ReflectionTestUtils.setField(s, "id", UUID.randomUUID());
        return s;
    }

    /** Rascunho com as 3 etapas preenchidas (válidas no relógio fixo). */
    public static Solicitation completeDraft(Uf uf) {
        Solicitation s = draft();
        s.saveBasicData(ServiceType.INSTALLATION, "Instalação de ar", "Instalar split 12000 BTUs na sala.", NOW);
        s.saveAddress(address(uf), NOW);
        s.saveConfirmation(Priority.MEDIUM, TODAY.plusDays(10), new BigDecimal("150.00"), true, NOW);
        return s;
    }

    public static Solicitation submitted(Uf uf) {
        Solicitation s = completeDraft(uf);
        s.submit(NOW);
        return s;
    }

    public static User analyst(Uf... coverage) {
        Set<Uf> ufs = coverage.length == 0 ? Set.of() : EnumSet.of(coverage[0], coverage);
        return withId(User.newStaff("Ana Analista", "ana@desafio.com", "hash", Role.ANALYST, ufs, NOW));
    }

    public static User admin() {
        return withId(User.newStaff("Admin", "admin@desafio.com", "hash", Role.ADMIN, Set.of(), NOW));
    }

    private static User withId(User user) {
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        return user;
    }
}
