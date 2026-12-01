package com.atendimento.service;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.atendimento.audit.AuditAction;
import com.atendimento.domain.AuditLog;
import com.atendimento.repository.AuditLogRepository;

@Service
public class AuditLogService {

    private final AuditLogRepository repository;

    public AuditLogService(AuditLogRepository repository) {
        this.repository = repository;
    }

    /** Transação própria: a tentativa fica registrada mesmo que a operação sofra rollback. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AuditLog entry) {
        repository.save(entry);
    }

    @Transactional(readOnly = true)
    public Page<AuditLog> find(AuditAction action, String resourceId, UUID actorId, AuditLog.Outcome outcome,
            Pageable pageable) {
        return repository.findAll(AuditLogRepository.filter(action, resourceId, actorId, outcome), pageable);
    }
}
