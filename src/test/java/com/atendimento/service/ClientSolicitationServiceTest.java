package com.atendimento.service;

import static com.atendimento.support.TestData.CLIENT_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.support.TransactionOperations;

import com.atendimento.client.CepAddress;
import com.atendimento.client.CepClient;
import com.atendimento.domain.ServiceType;
import com.atendimento.domain.Solicitation;
import com.atendimento.domain.SolicitationChangedEvent;
import com.atendimento.domain.SolicitationChangedEvent.ChangeType;
import com.atendimento.domain.SolicitationStatus;
import com.atendimento.domain.Uf;
import com.atendimento.dto.AddressRequest;
import com.atendimento.exception.BusinessRuleException;
import com.atendimento.exception.CepServiceUnavailableException;
import com.atendimento.exception.IncompleteSolicitationException;
import com.atendimento.exception.NotFoundException;
import com.atendimento.exception.ValidationException;
import com.atendimento.repository.SolicitationRepository;
import com.atendimento.support.TestData;

class ClientSolicitationServiceTest {

    private final SolicitationRepository repository = mock(SolicitationRepository.class);
    private final CepClient cepClient = mock(CepClient.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final ClientSolicitationService service = new ClientSolicitationService(repository,
            new SolicitationValidator(TestData.validator()), cepClient, TestData.CLOCK, events,
            TransactionOperations.withoutTransaction());

    private static final CepAddress SE = new CepAddress("01001000", "Praça da Sé", "Sé", "São Paulo", Uf.SP);

    @Test
    void createDraftPublishesCreatedEvent() {
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Solicitation s = service.createDraft(CLIENT_ID);

        assertThat(s.getClientId()).isEqualTo(CLIENT_ID);
        assertThat(publishedType()).isEqualTo(ChangeType.CREATED);
    }

    @Test
    void otherClientsSolicitationIsNotFound() {
        UUID id = UUID.randomUUID();
        when(repository.findByIdAndClientId(id, CLIENT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(CLIENT_ID, id)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void addressIsFilledFromViaCep() {
        Solicitation s = draftOnStep2();
        when(cepClient.lookup("01001000")).thenReturn(Optional.of(SE));

        service.saveAddress(CLIENT_ID, s.getId(), new AddressRequest("01001-000", "12A", " Apto 3 ", "Rua X", "Bairro Y"));

        assertThat(s.getAddress().getStreet()).as("ViaCEP wins over client input").isEqualTo("Praça da Sé");
        assertThat(s.getAddress().getState()).isEqualTo(Uf.SP);
        assertThat(s.getAddress().getComplement()).isEqualTo("Apto 3");
        assertThat(s.getCurrentStep()).isEqualTo(3);
        assertThat(publishedType()).isEqualTo(ChangeType.STEP_SAVED);
    }

    @Test
    void unknownCepDoesNotCompleteStep() {
        Solicitation s = draftOnStep2();
        when(cepClient.lookup(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.saveAddress(CLIENT_ID, s.getId(),
                new AddressRequest("99999999", "1", null, null, null)))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("CEP_NOT_FOUND");
        assertStepNotConcluded(s);
    }

    @Test
    void viaCepOutageDoesNotCompleteStep() {
        Solicitation s = draftOnStep2();
        when(cepClient.lookup(anyString())).thenThrow(new CepServiceUnavailableException(new RuntimeException("timeout")));

        assertThatThrownBy(() -> service.saveAddress(CLIENT_ID, s.getId(),
                new AddressRequest("01001000", "1", null, null, null)))
                .isInstanceOf(CepServiceUnavailableException.class);
        assertStepNotConcluded(s);
    }

    @Test
    void cityWideCepUsesProvidedStreetAndNeighborhood() {
        Solicitation s = draftOnStep2();
        when(cepClient.lookup(anyString())).thenReturn(Optional.of(new CepAddress("38400000", "", "", "Uberlândia", Uf.MG)));

        service.saveAddress(CLIENT_ID, s.getId(), new AddressRequest("38400-000", "100", null, "Rua das Flores", "Centro"));

        assertThat(s.getAddress().getStreet()).isEqualTo("Rua das Flores");
        assertThat(s.getAddress().getNeighborhood()).isEqualTo("Centro");
    }

    @Test
    void cityWideCepWithoutStreetIsRejected() {
        Solicitation s = draftOnStep2();
        when(cepClient.lookup(anyString())).thenReturn(Optional.of(new CepAddress("38400000", null, null, "Uberlândia", Uf.MG)));

        assertThatThrownBy(() -> service.saveAddress(CLIENT_ID, s.getId(),
                new AddressRequest("38400000", "100", null, null, null)))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("ADDRESS_INCOMPLETE");
        assertStepNotConcluded(s);
    }

    @Test
    void malformedCepNeverReachesViaCep() {
        Solicitation s = draftOnStep2();

        assertThatThrownBy(() -> service.saveAddress(CLIENT_ID, s.getId(), new AddressRequest("123", "1", null, null, null)))
                .isInstanceOf(ValidationException.class);
        verifyNoInteractions(cepClient);
    }

    @Test
    void incompleteSubmitKeepsStatusAndPublishesNothing() {
        Solicitation s = owned(TestData.draft());

        assertThatThrownBy(() -> service.submit(CLIENT_ID, s.getId()))
                .isInstanceOf(IncompleteSolicitationException.class);
        assertThat(s.getStatus()).isEqualTo(SolicitationStatus.DRAFT);
        verify(events, never()).publishEvent(any());
    }

    @Test
    void completeSubmitPublishesSubmittedEvent() {
        Solicitation s = owned(TestData.completeDraft(Uf.SP));

        service.submit(CLIENT_ID, s.getId());

        assertThat(s.getStatus()).isEqualTo(SolicitationStatus.SUBMITTED);
        assertThat(publishedType()).isEqualTo(ChangeType.SUBMITTED);
    }

    private Solicitation draftOnStep2() {
        Solicitation s = TestData.draft();
        s.saveBasicData(ServiceType.INSTALLATION, "Instalação", "Instalação de ar-condicionado split.", TestData.NOW);
        return owned(s);
    }

    private Solicitation owned(Solicitation s) {
        when(repository.findByIdAndClientId(s.getId(), CLIENT_ID)).thenReturn(Optional.of(s));
        return s;
    }

    private void assertStepNotConcluded(Solicitation s) {
        assertThat(s.getAddress()).isNull();
        assertThat(s.getCurrentStep()).isEqualTo(2);
        verify(events, never()).publishEvent(any());
    }

    private ChangeType publishedType() {
        ArgumentCaptor<SolicitationChangedEvent> captor = ArgumentCaptor.forClass(SolicitationChangedEvent.class);
        verify(events).publishEvent(captor.capture());
        return captor.getValue().type();
    }
}
