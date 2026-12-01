package com.atendimento.service;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.atendimento.audit.Audit;
import com.atendimento.audit.AuditAction;
import com.atendimento.domain.User;
import com.atendimento.dto.LoginRequest;
import com.atendimento.dto.TokenResponse;
import com.atendimento.repository.UserRepository;
import com.atendimento.security.TokenService;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    /** Comparado quando o e-mail não existe, para o tempo de resposta não revelar quais e-mails estão cadastrados. */
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, TokenService tokenService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.dummyHash = passwordEncoder.encode("timing-attack-dummy-password");
    }

    @Transactional(readOnly = true)
    @Audit(action = AuditAction.AUTH_LOGIN, resourceId = "#result?.userId()", details = "#request.email()")
    public TokenResponse login(LoginRequest request) {
        User user = users.findByEmail(User.normalizeEmail(request.email())).orElse(null);
        String hash = user != null ? user.getPasswordHash() : dummyHash;
        boolean passwordMatches = passwordEncoder.matches(request.password(), hash);
        if (user == null || !passwordMatches || !user.isActive()) {
            throw new BadCredentialsException("Credenciais inválidas");
        }
        TokenService.IssuedToken token = tokenService.issue(user);
        return new TokenResponse(token.value(), "Bearer", token.expiresInSeconds(), user.getId(), user.getRole());
    }
}
