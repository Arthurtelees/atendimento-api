package com.atendimento.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.atendimento.domain.Role;
import com.atendimento.domain.Uf;
import com.atendimento.domain.User;
import com.atendimento.dto.CreateUserRequest;
import com.atendimento.dto.RegisterRequest;
import com.atendimento.exception.BusinessRuleException;
import com.atendimento.exception.ConflictException;
import com.atendimento.repository.UserRepository;
import com.atendimento.support.TestData;

class UserServiceTest {

    private final UserRepository users = mock(UserRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final UserService service = new UserService(users, encoder, TestData.CLOCK);

    @BeforeEach
    void setUp() {
        when(users.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(encoder.encode(anyString())).thenReturn("hashed");
    }

    @Test
    void registrationAlwaysCreatesClientWithHashedPasswordAndNormalizedEmail() {
        User user = service.registerClient(new RegisterRequest("Maria", "  Maria@Email.com ", "Senha123"));

        assertThat(user.getRole()).isEqualTo(Role.CLIENT);
        assertThat(user.getEmail()).isEqualTo("maria@email.com");
        assertThat(user.getPasswordHash()).isEqualTo("hashed");
    }

    @Test
    void duplicateEmailIsRejectedOnEveryCreationPath() {
        when(users.existsByEmail("ana@x.com")).thenReturn(true);

        assertThatThrownBy(() -> service.registerClient(new RegisterRequest("Ana", "ana@x.com", "Senha123")))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> service.create(new CreateUserRequest("Ana", "ana@x.com", "Senha123", Role.ADMIN, null)))
                .isInstanceOf(ConflictException.class);
        verify(users, never()).save(any());
    }

    @Test
    void adminCannotCreateClients() {
        assertThatThrownBy(() -> service.create(new CreateUserRequest("C", "c@x.com", "Senha123", Role.CLIENT, null)))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("INVALID_ROLE");
    }

    @Test
    void analystNeedsAtLeastOneState() {
        assertThatThrownBy(() -> service.create(new CreateUserRequest("A", "a@x.com", "Senha123", Role.ANALYST, Set.of())))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("COVERAGE_REQUIRED");
    }

    @Test
    void analystIsCreatedWithCoverage() {
        User analyst = service.create(new CreateUserRequest("A", "a@x.com", "Senha123", Role.ANALYST, Set.of(Uf.SP)));

        assertThat(analyst.getCoverageUfs()).containsExactly(Uf.SP);
    }
}
