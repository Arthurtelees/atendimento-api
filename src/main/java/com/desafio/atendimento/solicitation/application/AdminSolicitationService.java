package com.desafio.atendimento.solicitation.application;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.desafio.atendimento.common.exception.NotFoundException;
import com.desafio.atendimento.solicitation.domain.Solicitation;
import com.desafio.atendimento.solicitation.domain.SolicitationRepository;
import com.desafio.atendimento.solicitation.domain.SolicitationStatus;
import com.desafio.atendimento.user.domain.Uf;

/** Leitura de qualquer solicitação, inclusive rascunhos. Alterações seguem pelos fluxos do cliente e do analista. */
@Service
@Transactional(readOnly = true)
public class AdminSolicitationService {

    private final SolicitationRepository solicitations;

    public AdminSolicitationService(SolicitationRepository solicitations) {
        this.solicitations = solicitations;
    }

    public Solicitation get(UUID id) {
        return solicitations.findById(id).orElseThrow(() -> new NotFoundException("Solicitação", id));
    }

    public Page<Solicitation> list(SolicitationStatus status, UUID clientId, Uf state, Pageable pageable) {
        return solicitations.findAll(SolicitationRepository.filter(status, clientId, state), pageable);
    }
}
