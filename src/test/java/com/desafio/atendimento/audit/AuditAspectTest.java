package com.desafio.atendimento.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;

import com.desafio.atendimento.common.exception.ConflictException;
import com.desafio.atendimento.common.security.CurrentUser;
import com.desafio.atendimento.common.security.CurrentUserProvider;
import com.desafio.atendimento.solicitation.domain.Decision;
import com.desafio.atendimento.support.TestData;
import com.desafio.atendimento.user.domain.Role;

/** Testa o aspect de verdade (proxy AspectJ), sem subir o contexto Spring. */
class AuditAspectTest {

    private final AuditLogWriter writer = mock(AuditLogWriter.class);
    private final CurrentUserProvider currentUser = mock(CurrentUserProvider.class);
    private final UUID actorId = UUID.randomUUID();
    private FakeService proxy;

    @BeforeEach
    void setUp() {
        when(currentUser.current()).thenReturn(Optional.of(new CurrentUser(actorId, "ana@x.com", Role.ANALYST)));
        AspectJProxyFactory factory = new AspectJProxyFactory(new FakeService());
        factory.addAspect(new AuditAspect(writer, currentUser, TestData.CLOCK));
        proxy = factory.getProxy();
    }

    @Test
    void sucessoRegistraAtorAcaoERecursoDosParametros() {
        UUID id = UUID.randomUUID();

        proxy.submit(id);

        AuditLog log = captured();
        assertThat(log.getOutcome()).isEqualTo(AuditLog.Outcome.SUCCESS);
        assertThat(log.getAction()).isEqualTo(AuditAction.SOLICITATION_SUBMIT);
        assertThat(log.getResourceType()).isEqualTo("SOLICITATION");
        assertThat(log.getResourceId()).isEqualTo(id.toString());
        assertThat(log.getActorId()).isEqualTo(actorId);
        assertThat(log.getActorRole()).isEqualTo(Role.ANALYST);
        assertThat(log.getOccurredAt()).isEqualTo(TestData.NOW);
    }

    @Test
    void recursoPodeVirDoRetorno() {
        Created created = proxy.create();

        assertThat(captured().getResourceId()).isEqualTo(created.id().toString());
    }

    @Test
    void falhaRegistraCodigoDoErroEPropagaAExcecaoOriginal() {
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> proxy.decide(id, Decision.APPROVE)).isInstanceOf(ConflictException.class);

        AuditLog log = captured();
        assertThat(log.getOutcome()).isEqualTo(AuditLog.Outcome.FAILURE);
        assertThat(log.getErrorCode()).isEqualTo("INVALID_STATUS");
        assertThat(log.getResourceId()).isEqualTo(id.toString());
        assertThat(log.getDetails()).isEqualTo("APPROVE");
    }

    @Test
    void falhaAoGravarAuditoriaNaoAfetaAOperacao() {
        doThrow(new IllegalStateException("banco fora")).when(writer).write(any());

        assertThat(proxy.create()).isNotNull();
        assertThatThrownBy(() -> proxy.decide(UUID.randomUUID(), Decision.REJECT))
                .as("a exceção de negócio não é mascarada pela falha da auditoria")
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void metodoSemAnotacaoNaoEhAuditado() {
        proxy.notAudited();

        verifyNoInteractions(writer);
    }

    private AuditLog captured() {
        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(writer).write(captor.capture());
        return captor.getValue();
    }

    record Created(UUID id) {
    }

    /** Alvo fictício: o aspect só depende da anotação, não do service real. */
    public static class FakeService {

        @Audit(action = AuditAction.SOLICITATION_SUBMIT, resourceId = "#id")
        public void submit(UUID id) {
            // sucesso
        }

        @Audit(action = AuditAction.SOLICITATION_CREATE, resourceId = "#result?.id()")
        public Created create() {
            return new Created(UUID.randomUUID());
        }

        @Audit(action = AuditAction.SOLICITATION_DECIDE, resourceId = "#id", details = "#decision")
        public void decide(UUID id, Decision decision) {
            throw new ConflictException("INVALID_STATUS", "status inválido");
        }

        public void notAudited() {
            // sem @Audit
        }
    }
}
