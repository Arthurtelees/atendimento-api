package com.desafio.atendimento.user.application;

import java.time.Clock;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.desafio.atendimento.user.domain.Role;
import com.desafio.atendimento.user.domain.User;
import com.desafio.atendimento.user.domain.UserRepository;

/** Cria o primeiro ADMIN a partir de variáveis de ambiente, se ainda não houver nenhum. */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final BootstrapAdminProperties admin;

    public AdminBootstrap(UserRepository users, PasswordEncoder passwordEncoder, Clock clock,
            BootstrapAdminProperties admin) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.admin = admin;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByRole(Role.ADMIN)) {
            return;
        }
        if (!admin.isConfigured()) {
            log.warn("Nenhum ADMIN cadastrado e BOOTSTRAP_ADMIN_EMAIL/PASSWORD não informados.");
            return;
        }
        users.save(User.newStaff(admin.name(), admin.email(), passwordEncoder.encode(admin.password()), Role.ADMIN,
                Set.of(), clock.instant()));
        log.info("ADMIN inicial criado: {}", admin.email());
    }
}
