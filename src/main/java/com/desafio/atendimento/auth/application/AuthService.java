package com.desafio.atendimento.auth.application;

import java.time.Clock;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.desafio.atendimento.audit.Audit;
import com.desafio.atendimento.audit.AuditAction;
import com.desafio.atendimento.auth.api.AuthDtos.LoginRequest;
import com.desafio.atendimento.auth.api.AuthDtos.RegisterRequest;
import com.desafio.atendimento.auth.api.AuthDtos.TokenResponse;
import com.desafio.atendimento.common.exception.ConflictException;
import com.desafio.atendimento.common.security.TokenService;
import com.desafio.atendimento.user.domain.User;
import com.desafio.atendimento.user.domain.UserRepository;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final Clock clock;
    /** Hash usado quando o e-mail não existe, para o tempo de resposta não revelar quais e-mails existem. */
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, TokenService tokenService,
            Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode("timing-attack-dummy-password");
    }

    /** Auto-cadastro: sempre cria CLIENT, independentemente do que vier no corpo. */
    @Transactional
    @Audit(action = AuditAction.AUTH_REGISTER, resourceId = "#result?.id")
    public User register(RegisterRequest request) {
        if (users.existsByEmail(User.normalizeEmail(request.email()))) {
            throw new ConflictException("EMAIL_ALREADY_REGISTERED", "E-mail já cadastrado.");
        }
        return users.save(User.newClient(request.name(), request.email(),
                passwordEncoder.encode(request.password()), clock.instant()));
    }

    @Transactional(readOnly = true)
    @Audit(action = AuditAction.AUTH_LOGIN, resourceId = "#result?.userId()", details = "#request.email()")
    public TokenResponse login(LoginRequest request) {
        User user = users.findByEmail(User.normalizeEmail(request.email())).orElse(null);
        String hash = user != null ? user.getPasswordHash() : dummyHash;
        boolean passwordMatches = passwordEncoder.matches(request.password(), hash);
        if (user == null || !passwordMatches || !user.isActive()) {
            // Mesma mensagem para todos os casos: não revela se o e-mail existe
            throw new BadCredentialsException("Credenciais inválidas");
        }
        TokenService.IssuedToken token = tokenService.issue(user);
        return new TokenResponse(token.value(), "Bearer", token.expiresInSeconds(), user.getId(), user.getRole());
    }
}
