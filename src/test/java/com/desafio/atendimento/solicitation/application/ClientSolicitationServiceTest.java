package com.desafio.atendimento.solicitation.application;

import static com.desafio.atendimento.support.TestData.CLIENT_ID;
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

import com.desafio.atendimento.cep.CepAddress;
import com.desafio.atendimento.cep.CepLookup;
import com.desafio.atendimento.cep.CepServiceUnavailableException;
import com.desafio.atendimento.common.exception.BusinessRuleException;
import com.desafio.atendimento.common.exception.NotFoundException;
import com.desafio.atendimento.common.exception.ValidationException;
import com.desafio.atendimento.solicitation.api.AddressRequest;
import com.desafio.atendimento.solicitation.domain.Solicitation;
import com.desafio.atendimento.solicitation.domain.SolicitationChangedEvent;
import com.desafio.atendimento.solicitation.domain.SolicitationChangedEvent.ChangeType;
import com.desafio.atendimento.solicitation.domain.SolicitationRepository;
import com.desafio.atendimento.solicitation.domain.SolicitationStatus;
import com.desafio.atendimento.solicitation.domain.ServiceType;
import com.desafio.atendimento.support.TestData;
import com.desafio.atendimento.user.domain.Uf;

/** Orquestração do service: dono, ViaCEP, validação e publicação de eventos (colaboradores mockados). */
class ClientSolicitationServiceTest {

    private final SolicitationRepository repository = mock(SolicitationRepository.class);
    private final CepLookup cepLookup = mock(CepLookup.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final ClientSolicitationService service = new ClientSolicitationService(repository,
            new SolicitationValidator(TestData.validator()), cepLookup, TestData.CLOCK, events);

    private static final CepAddress SE = new CepAddress("01001000", "Praça da Sé", "Sé", "São Paulo", Uf.SP);

    @Test
    void criarRascunhoPublicaEventoCreated() {
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Solicitation s = service.createDraft(CLIENT_ID);

        assertThat(s.getClientId()).isEqualTo(CLIENT_ID);
        assertThat(publishedType()).isEqualTo(ChangeType.CREATED);
    }

    @Test
    void solicitacaoDeOutroClienteEhNaoEncontrada() {
        UUID id = UUID.randomUUID();
        when(repository.findByIdAndClientId(id, CLIENT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(CLIENT_ID, id)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void enderecoPreenchidoComDadosDoViaCep() {
        Solicitation s = draftOnStep2();
        when(cepLookup.lookup("01001000")).thenReturn(Optional.of(SE));

        service.saveAddress(CLIENT_ID, s.getId(), new AddressRequest("01001-000", "12A", " Apto 3 ", "Rua X", "Bairro Y"));

        assertThat(s.getAddress().getStreet()).as("ViaCEP prevalece sobre o informado").isEqualTo("Praça da Sé");
        assertThat(s.getAddress().getState()).isEqualTo(Uf.SP);
        assertThat(s.getAddress().getComplement()).isEqualTo("Apto 3");
        assertThat(s.getCurrentStep()).isEqualTo(3);
        assertThat(publishedType()).isEqualTo(ChangeType.STEP_SAVED);
    }

    @Test
    void cepInexistenteNaoConcluiAEtapa() {
        Solicitation s = draftOnStep2();
        when(cepLookup.lookup(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.saveAddress(CLIENT_ID, s.getId(),
                new AddressRequest("99999999", "1", null, null, null)))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("CEP_NOT_FOUND");
        assertStepNotConcluded(s);
    }

    @Test
    void viaCepIndisponivelNaoConcluiAEtapa() {
        Solicitation s = draftOnStep2();
        when(cepLookup.lookup(anyString())).thenThrow(new CepServiceUnavailableException(new RuntimeException("timeout")));

        assertThatThrownBy(() -> service.saveAddress(CLIENT_ID, s.getId(),
                new AddressRequest("01001000", "1", null, null, null)))
                .isInstanceOf(CepServiceUnavailableException.class);
        assertStepNotConcluded(s);
    }

    @Test
    void cepGeralDeCidadeUsaRuaEBairroInformados() {
        Solicitation s = draftOnStep2();
        when(cepLookup.lookup(anyString())).thenReturn(Optional.of(new CepAddress("38400000", "", "", "Uberlândia", Uf.MG)));

        service.saveAddress(CLIENT_ID, s.getId(), new AddressRequest("38400-000", "100", null, "Rua das Flores", "Centro"));

        assertThat(s.getAddress().getStreet()).isEqualTo("Rua das Flores");
        assertThat(s.getAddress().getNeighborhood()).isEqualTo("Centro");
    }

    @Test
    void cepGeralDeCidadeSemRuaInformadaEhRecusado() {
        Solicitation s = draftOnStep2();
        when(cepLookup.lookup(anyString())).thenReturn(Optional.of(new CepAddress("38400000", null, null, "Uberlândia", Uf.MG)));

        assertThatThrownBy(() -> service.saveAddress(CLIENT_ID, s.getId(),
                new AddressRequest("38400000", "100", null, null, null)))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("ADDRESS_INCOMPLETE");
        assertStepNotConcluded(s);
    }

    @Test
    void cepMalformadoNemChegaAoViaCep() {
        Solicitation s = draftOnStep2();

        assertThatThrownBy(() -> service.saveAddress(CLIENT_ID, s.getId(), new AddressRequest("123", "1", null, null, null)))
                .isInstanceOf(ValidationException.class);
        verifyNoInteractions(cepLookup);
    }

    @Test
    void submitIncompletoNaoMudaStatusNemPublica() {
        Solicitation s = owned(TestData.draft());

        assertThatThrownBy(() -> service.submit(CLIENT_ID, s.getId()))
                .isInstanceOf(IncompleteSolicitationException.class);
        assertThat(s.getStatus()).isEqualTo(SolicitationStatus.DRAFT);
        verify(events, never()).publishEvent(any());
    }

    @Test
    void submitCompletoPublicaEventoSubmitted() {
        Solicitation s = owned(TestData.completeDraft(Uf.SP));

        service.submit(CLIENT_ID, s.getId());

        assertThat(s.getStatus()).isEqualTo(SolicitationStatus.SUBMITTED);
        assertThat(publishedType()).isEqualTo(ChangeType.SUBMITTED);
    }

    // ---------------------------------------------------------------- helpers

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
