package com.desafio.atendimento.user.application;

import java.time.Clock;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.desafio.atendimento.user.domain.Role;
import com.desafio.atendimento.user.domain.User;
import com.desafio.atendimento.user.domain.UserRepository;

/**
 * Cria o primeiro ADMIN a partir de variáveis de ambiente, apenas se ainda não existir nenhum.
 * Evita senha fixa em migration/código-fonte.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final String name;
    private final String email;
    private final String password;

    public AdminBootstrap(UserRepository users, PasswordEncoder passwordEncoder, Clock clock,
            @Value("${app.bootstrap-admin.name}") String name,
            @Value("${app.bootstrap-admin.email:}") String email,
            @Value("${app.bootstrap-admin.password:}") String password) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.name = name;
        this.email = email;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByRole(Role.ADMIN)) {
            return;
        }
        if (!StringUtils.hasText(email) || !StringUtils.hasText(password)) {
            log.warn("Nenhum ADMIN cadastrado e BOOTSTRAP_ADMIN_EMAIL/PASSWORD não informados.");
            return;
        }
        users.save(User.newStaff(name, email, passwordEncoder.encode(password), Role.ADMIN, Set.of(),
                clock.instant()));
        log.info("ADMIN inicial criado: {}", email);
    }
}
