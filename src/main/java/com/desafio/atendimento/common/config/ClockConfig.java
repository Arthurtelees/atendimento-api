package com.desafio.atendimento.common.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Relógio injetável: regras dependentes de tempo (ex.: preferredDate não pode estar no passado)
 * ficam determinísticas em teste.
 */
@Configuration
public class ClockConfig {

    /** Fuso usado para regras de "data de calendário" (o domínio é nacional). */
    public static final ZoneId BUSINESS_ZONE = ZoneId.of("America/Sao_Paulo");

    @Bean
    public Clock clock() {
        return Clock.system(BUSINESS_ZONE);
    }
}
