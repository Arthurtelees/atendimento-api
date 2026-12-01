package com.atendimento.service;

import java.time.Clock;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.atendimento.audit.Audit;
import com.atendimento.domain.AuditAction;
import com.atendimento.domain.Role;
import com.atendimento.domain.Uf;
import com.atendimento.domain.User;
import com.atendimento.dto.CreateUserRequest;
import com.atendimento.dto.RegisterRequest;
import com.atendimento.exception.BusinessRuleException;
import com.atendimento.exception.ConflictException;
import com.atendimento.exception.NotFoundException;
import com.atendimento.repository.UserRepository;

@Service
public class UserService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public UserService(UserRepository users, PasswordEncoder passwordEncoder, Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Transactional
    @Audit(action = AuditAction.AUTH_REGISTER, resourceId = "#result?.id")
    public User registerClient(RegisterRequest request) {
        ensureEmailAvailable(request.email());
        return users.save(User.newClient(request.name(), request.email(),
                passwordEncoder.encode(request.password()), clock.instant()));
    }

    @Transactional
    @Audit(action = AuditAction.USER_CREATE, resourceId = "#result?.id", details = "#request.role()")
    public User create(CreateUserRequest request) {
        return createStaff(request.name(), request.email(), request.password(), request.role(), request.coverageUfs());
    }

    /** Também usado na criação do admin inicial; as regras de role e coverage ficam em {@link User}. */
    @Transactional
    @Audit(action = AuditAction.USER_CREATE, resourceId = "#result?.id", details = "#role")
    public User createStaff(String name, String email, String rawPassword, Role role, Set<Uf> coverage) {
        ensureEmailAvailable(email);
        return users.save(User.newStaff(name, email, passwordEncoder.encode(rawPassword), role, coverage,
                clock.instant()));
    }

    @Transactional
    @Audit(action = AuditAction.USER_COVERAGE_UPDATE, resourceId = "#userId", details = "#ufs")
    public User updateCoverage(UUID userId, Set<Uf> ufs) {
        User user = get(userId);
        user.replaceCoverage(ufs);
        return user;
    }

    /** O token do usuário desativado deixa de valer na próxima requisição (ver {@code SecurityConfig}). */
    @Transactional
    @Audit(action = AuditAction.USER_STATUS_UPDATE, resourceId = "#userId", details = "'active=' + #active")
    public User updateActive(UUID actorId, UUID userId, boolean active) {
        if (!active && userId.equals(actorId)) {
            throw new BusinessRuleException("CANNOT_DEACTIVATE_SELF", "Um admin não pode desativar a si mesmo.");
        }
        User user = get(userId);
        if (active) {
            user.activate();
        } else {
            user.deactivate();
        }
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

    @Transactional(readOnly = true)
    public boolean hasAdmin() {
        return users.existsByRole(Role.ADMIN);
    }

    private void ensureEmailAvailable(String email) {
        if (users.existsByEmail(User.normalizeEmail(email))) {
            throw new ConflictException("EMAIL_ALREADY_REGISTERED", "E-mail já cadastrado.");
        }
    }
}
