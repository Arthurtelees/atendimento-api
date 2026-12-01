package com.desafio.atendimento.user.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

@ConfigurationProperties(prefix = "app.bootstrap-admin")
public record BootstrapAdminProperties(String name, String email, String password) {

    boolean isConfigured() {
        return StringUtils.hasText(email) && StringUtils.hasText(password);
    }
}
