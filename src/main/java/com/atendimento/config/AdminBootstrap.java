package com.atendimento.config;

import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.atendimento.domain.Role;
import com.atendimento.service.UserService;

/** Cria o primeiro ADMIN a partir de variáveis de ambiente, se ainda não houver nenhum. */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserService users;
    private final BootstrapAdminProperties admin;

    public AdminBootstrap(UserService users, BootstrapAdminProperties admin) {
        this.users = users;
        this.admin = admin;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.hasAdmin()) {
            return;
        }
        if (!admin.isConfigured()) {
            log.warn("Nenhum ADMIN cadastrado e BOOTSTRAP_ADMIN_EMAIL/PASSWORD não informados.");
            return;
        }
        users.createStaff(admin.name(), admin.email(), admin.password(), Role.ADMIN, Set.of());
        log.info("ADMIN inicial criado: {}", admin.email());
    }
}
