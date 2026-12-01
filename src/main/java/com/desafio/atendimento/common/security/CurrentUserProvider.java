package com.desafio.atendimento.common.security;

import java.util.Optional;
import java.util.UUID;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import com.desafio.atendimento.user.domain.Role;

@Component
public class CurrentUserProvider {

    public CurrentUser require() {
        return current().orElseThrow(
                () -> new AuthenticationCredentialsNotFoundException("Usuário não autenticado"));
    }

    public Optional<CurrentUser> current() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken token) {
            Jwt jwt = token.getToken();
            return Optional.of(new CurrentUser(
                    UUID.fromString(jwt.getSubject()),
                    jwt.getClaimAsString(TokenService.CLAIM_EMAIL),
                    Role.valueOf(jwt.getClaimAsString(TokenService.CLAIM_ROLE))));
        }
        return Optional.empty();
    }
}
