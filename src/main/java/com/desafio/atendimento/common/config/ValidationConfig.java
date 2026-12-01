package com.desafio.atendimento.common.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

/**
 * Validator do Bean Validation usando o {@link Clock} da aplicação, para que
 * {@code @FutureOrPresent} respeite o mesmo relógio do domínio (e seja controlável em testes).
 */
@Configuration
public class ValidationConfig {

    @Bean
    public LocalValidatorFactoryBean defaultValidator(Clock clock) {
        LocalValidatorFactoryBean factory = new LocalValidatorFactoryBean();
        factory.setConfigurationInitializer(configuration -> configuration.clockProvider(() -> clock));
        return factory;
    }
}
