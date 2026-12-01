package com.desafio.atendimento.solicitation.domain;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SolicitationRepository extends JpaRepository<Solicitation, UUID> {

    /** Busca já filtrando pelo dono: recurso de outro cliente é indistinguível de inexistente (404). */
    Optional<Solicitation> findByIdAndClientId(UUID id, UUID clientId);

    Page<Solicitation> findByClientId(UUID clientId, Pageable pageable);

    Page<Solicitation> findByClientIdAndStatus(UUID clientId, SolicitationStatus status, Pageable pageable);
}
