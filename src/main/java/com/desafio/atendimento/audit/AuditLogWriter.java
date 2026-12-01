package com.desafio.atendimento.audit;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persiste o registro numa transação própria (REQUIRES_NEW): se a operação de negócio estiver
 * dentro de uma transação que vai sofrer rollback, a tentativa (FAILURE) continua registrada.
 * <p>
 * Erros de gravação (que surgem no commit desta transação) são tratados por quem chama,
 * o {@link AuditAspect}.
 */
@Component
public class AuditLogWriter {

    private final AuditLogRepository repository;

    public AuditLogWriter(AuditLogRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void write(AuditLog entry) {
        repository.save(entry);
    }
}
