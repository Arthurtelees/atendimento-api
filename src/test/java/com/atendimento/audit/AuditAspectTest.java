package com.atendimento.audit;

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

import com.atendimento.domain.AuditLog;
import com.atendimento.domain.Decision;
import com.atendimento.domain.Role;
import com.atendimento.exception.ConflictException;
import com.atendimento.security.CurrentUser;
import com.atendimento.security.CurrentUserProvider;
import com.atendimento.service.AuditLogService;
import com.atendimento.support.TestData;

class AuditAspectTest {

    private final AuditLogService auditLogs = mock(AuditLogService.class);
    private final CurrentUserProvider currentUser = mock(CurrentUserProvider.class);
    private final UUID actorId = UUID.randomUUID();
    private FakeService proxy;

    @BeforeEach
    void setUp() {
        when(currentUser.current()).thenReturn(Optional.of(new CurrentUser(actorId, "ana@x.com", Role.ANALYST)));
        AspectJProxyFactory factory = new AspectJProxyFactory(new FakeService());
        factory.addAspect(new AuditAspect(auditLogs, currentUser, TestData.CLOCK));
        proxy = factory.getProxy();
    }

    @Test
    void successRecordsActorActionAndResourceFromArguments() {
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
    void resourceIdCanComeFromReturnValue() {
        Created created = proxy.create();

        assertThat(captured().getResourceId()).isEqualTo(created.id().toString());
    }

    @Test
    void failureRecordsErrorCodeAndRethrowsOriginalException() {
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> proxy.decide(id, Decision.APPROVE)).isInstanceOf(ConflictException.class);

        AuditLog log = captured();
        assertThat(log.getOutcome()).isEqualTo(AuditLog.Outcome.FAILURE);
        assertThat(log.getErrorCode()).isEqualTo("INVALID_STATUS");
        assertThat(log.getResourceId()).isEqualTo(id.toString());
        assertThat(log.getDetails()).isEqualTo("APPROVE");
    }

    @Test
    void auditWriteFailureDoesNotAffectOperation() {
        doThrow(new IllegalStateException("database down")).when(auditLogs).record(any());

        assertThat(proxy.create()).isNotNull();
        assertThatThrownBy(() -> proxy.decide(UUID.randomUUID(), Decision.REJECT))
                .as("the business exception is not masked by the audit failure")
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void methodWithoutAnnotationIsNotAudited() {
        proxy.notAudited();

        verifyNoInteractions(auditLogs);
    }

    private AuditLog captured() {
        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogs).record(captor.capture());
        return captor.getValue();
    }

    record Created(UUID id) {
    }

    public static class FakeService {

        @Audit(action = AuditAction.SOLICITATION_SUBMIT, resourceId = "#id")
        public void submit(UUID id) {
        }

        @Audit(action = AuditAction.SOLICITATION_CREATE, resourceId = "#result?.id()")
        public Created create() {
            return new Created(UUID.randomUUID());
        }

        @Audit(action = AuditAction.SOLICITATION_DECIDE, resourceId = "#id", details = "#decision")
        public void decide(UUID id, Decision decision) {
            throw new ConflictException("INVALID_STATUS", "invalid status");
        }

        public void notAudited() {
        }
    }
}
