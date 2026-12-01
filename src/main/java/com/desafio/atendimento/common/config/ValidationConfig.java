package com.desafio.atendimento.common.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

/** Faz o {@code @FutureOrPresent} usar o mesmo {@link Clock} da aplicação. */
@Configuration
public class ValidationConfig {

    @Bean
    public LocalValidatorFactoryBean defaultValidator(Clock clock) {
        LocalValidatorFactoryBean factory = new LocalValidatorFactoryBean();
        factory.setConfigurationInitializer(configuration -> configuration.clockProvider(() -> clock));
        return factory;
    }
}
