package com.atendimento.repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.atendimento.domain.Solicitation;
import com.atendimento.domain.SolicitationStatus;
import com.atendimento.domain.Uf;

import jakarta.persistence.criteria.Predicate;

public interface SolicitationRepository extends JpaRepository<Solicitation, UUID>,
        JpaSpecificationExecutor<Solicitation> {

    Optional<Solicitation> findByIdAndClientId(UUID id, UUID clientId);

    Page<Solicitation> findByClientId(UUID clientId, Pageable pageable);

    Page<Solicitation> findByClientIdAndStatus(UUID clientId, SolicitationStatus status, Pageable pageable);

    static Specification<Solicitation> filter(SolicitationStatus status, UUID clientId, Uf state) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (clientId != null) {
                predicates.add(cb.equal(root.get("clientId"), clientId));
            }
            if (state != null) {
                predicates.add(cb.equal(root.get("address").get("state"), state));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
