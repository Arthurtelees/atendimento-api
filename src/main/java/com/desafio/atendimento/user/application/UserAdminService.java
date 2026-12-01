package com.desafio.atendimento.user.application;

import java.time.Clock;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.desafio.atendimento.audit.Audit;
import com.desafio.atendimento.audit.AuditAction;
import com.desafio.atendimento.common.exception.ApiFieldError;
import com.desafio.atendimento.common.exception.BusinessRuleException;
import com.desafio.atendimento.common.exception.ConflictException;
import com.desafio.atendimento.common.exception.NotFoundException;
import com.desafio.atendimento.user.api.CreateUserRequest;
import com.desafio.atendimento.user.domain.Role;
import com.desafio.atendimento.user.domain.Uf;
import com.desafio.atendimento.user.domain.User;
import com.desafio.atendimento.user.domain.UserRepository;

@Service
public class UserAdminService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public UserAdminService(UserRepository users, PasswordEncoder passwordEncoder, Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Transactional
    @Audit(action = AuditAction.USER_CREATE, resourceId = "#result?.id", details = "#request.role()")
    public User create(CreateUserRequest request) {
        if (request.role() == Role.CLIENT) {
            throw new BusinessRuleException("INVALID_ROLE", "CLIENT se cadastra via /auth/register.",
                    List.of(ApiFieldError.of("role", "deve ser ANALYST ou ADMIN")));
        }
        if (request.role() == Role.ANALYST && (request.coverageUfs() == null || request.coverageUfs().isEmpty())) {
            throw new BusinessRuleException("COVERAGE_REQUIRED", "ANALYST precisa cobrir ao menos uma UF.",
                    List.of(ApiFieldError.of("coverageUfs", "deve conter ao menos uma UF")));
        }
        ensureEmailAvailable(request.email());
        User user = User.newStaff(request.name(), request.email(), passwordEncoder.encode(request.password()),
                request.role(), request.coverageUfs(), clock.instant());
        return users.save(user);
    }

    @Transactional
    @Audit(action = AuditAction.USER_COVERAGE_UPDATE, resourceId = "#userId", details = "#ufs")
    public User updateCoverage(UUID userId, Set<Uf> ufs) {
        User user = users.findById(userId).orElseThrow(() -> new NotFoundException("Usuário", userId));
        if (user.getRole() != Role.ANALYST) {
            throw new BusinessRuleException("NOT_AN_ANALYST", "Apenas usuários ANALYST possuem coverage de UFs.");
        }
        user.replaceCoverage(ufs);
        return user;
    }

    @Transactional(readOnly = true)
    public User get(UUID id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("Usuário", id));
    }

    @Transactional(readOnly = true)
    public Page<User> list(Role role, Pageable pageable) {
        return role == null ? users.findAll(pageable) : users.findByRole(role, pageable);
    }

    void ensureEmailAvailable(String email) {
        if (users.existsByEmail(User.normalizeEmail(email))) {
            throw new ConflictException("EMAIL_ALREADY_REGISTERED", "E-mail já cadastrado.");
        }
    }
}
