package com.desafio.atendimento.user.domain;

import java.time.Instant;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 160, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_coverage_ufs", joinColumns = @JoinColumn(name = "user_id"))
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.CHAR) // coluna CHAR(2) na migration
    @Column(name = "uf", length = 2, nullable = false)
    private Set<Uf> coverageUfs = new HashSet<>();

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected User() {
        // JPA
    }

    private User(String name, String email, String passwordHash, Role role, Set<Uf> coverage, Instant now) {
        this.name = name.strip();
        this.email = normalizeEmail(email);
        this.passwordHash = passwordHash;
        this.role = role;
        this.createdAt = now;
        replaceCoverageInternal(coverage);
    }

    /** CLIENT: criado via auto-cadastro, sem coverage. */
    public static User newClient(String name, String email, String passwordHash, Instant now) {
        return new User(name, email, passwordHash, Role.CLIENT, Set.of(), now);
    }

    /** ANALYST/ADMIN: criados apenas por um ADMIN. ANALYST exige ao menos uma UF. */
    public static User newStaff(String name, String email, String passwordHash, Role role, Set<Uf> coverage,
            Instant now) {
        if (role == Role.CLIENT) {
            throw new IllegalArgumentException("CLIENT não é um perfil interno");
        }
        return new User(name, email, passwordHash, role, coverage, now);
    }

    public void replaceCoverage(Set<Uf> ufs) {
        if (role != Role.ANALYST) {
            throw new IllegalStateException("Apenas ANALYST possui coverage de UFs");
        }
        replaceCoverageInternal(ufs);
    }

    private void replaceCoverageInternal(Set<Uf> ufs) {
        Set<Uf> safe = ufs == null ? Set.of() : ufs;
        if (role == Role.ANALYST && safe.isEmpty()) {
            throw new IllegalArgumentException("ANALYST deve cobrir ao menos uma UF");
        }
        coverageUfs.clear();
        if (role == Role.ANALYST) {
            coverageUfs.addAll(safe);
        }
    }

    /** ADMIN cobre todas as UFs; ANALYST apenas as do seu coverage; CLIENT nenhuma. */
    public boolean covers(Uf uf) {
        return switch (role) {
            case ADMIN -> true;
            case ANALYST -> uf != null && coverageUfs.contains(uf);
            case CLIENT -> false;
        };
    }

    public static String normalizeEmail(String email) {
        return email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public Set<Uf> getCoverageUfs() {
        return coverageUfs.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(coverageUfs));
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
