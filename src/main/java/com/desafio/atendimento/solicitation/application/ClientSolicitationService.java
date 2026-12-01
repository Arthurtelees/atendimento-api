package com.desafio.atendimento.solicitation.application;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.desafio.atendimento.audit.Audit;
import com.desafio.atendimento.audit.AuditAction;
import com.desafio.atendimento.cep.CepAddress;
import com.desafio.atendimento.cep.CepLookup;
import com.desafio.atendimento.common.exception.ApiFieldError;
import com.desafio.atendimento.common.exception.BusinessRuleException;
import com.desafio.atendimento.common.exception.NotFoundException;
import com.desafio.atendimento.solicitation.api.AddressRequest;
import com.desafio.atendimento.solicitation.api.BasicDataRequest;
import com.desafio.atendimento.solicitation.api.ConfirmationRequest;
import com.desafio.atendimento.solicitation.domain.Address;
import com.desafio.atendimento.solicitation.domain.Solicitation;
import com.desafio.atendimento.solicitation.domain.SolicitationChangedEvent;
import com.desafio.atendimento.solicitation.domain.SolicitationChangedEvent.ChangeType;
import com.desafio.atendimento.solicitation.domain.SolicitationRepository;
import com.desafio.atendimento.solicitation.domain.SolicitationStatus;
import com.desafio.atendimento.solicitation.domain.WizardStep;

/**
 * Casos de uso do CLIENT. Toda operação recebe o id do cliente autenticado e só enxerga
 * as solicitações dele: de outro cliente → 404 (não revela que o id existe).
 */
@Service
public class ClientSolicitationService {

    private static final int STEP_ADDRESS = WizardStep.ADDRESS.number();

    private final SolicitationRepository solicitations;
    private final SolicitationValidator validator;
    private final CepLookup cepLookup;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public ClientSolicitationService(SolicitationRepository solicitations, SolicitationValidator validator,
            CepLookup cepLookup, Clock clock, ApplicationEventPublisher events) {
        this.solicitations = solicitations;
        this.validator = validator;
        this.cepLookup = cepLookup;
        this.clock = clock;
        this.events = events;
    }

    @Transactional
    @Audit(action = AuditAction.SOLICITATION_CREATE, resourceId = "#result?.id")
    public Solicitation createDraft(UUID clientId) {
        return changed(solicitations.save(Solicitation.newDraft(clientId, clock.instant())), ChangeType.CREATED);
    }

    @Transactional
    public Solicitation saveBasicData(UUID clientId, UUID id, BasicDataRequest request) {
        Solicitation s = findOwned(clientId, id);
        s.beginStep(WizardStep.BASIC_DATA);
        validator.validateStep(WizardStep.BASIC_DATA, request);
        s.saveBasicData(request.serviceType(), request.title(), request.description(), clock.instant());
        return changed(s, ChangeType.STEP_SAVED);
    }

    /**
     * Consulta o ViaCEP antes de alterar qualquer coisa: se o CEP for inválido (422) ou o serviço
     * falhar (503), a exceção desfaz a transação e a etapa não é concluída.
     */
    @Transactional
    public Solicitation saveAddress(UUID clientId, UUID id, AddressRequest request) {
        Solicitation s = findOwned(clientId, id);
        s.beginStep(WizardStep.ADDRESS); // falha rápido antes de chamar o serviço externo
        validator.validateStep(WizardStep.ADDRESS, request);

        CepAddress found = cepLookup.lookup(request.cepDigits())
                .orElseThrow(() -> new BusinessRuleException("CEP_NOT_FOUND", "CEP não encontrado.",
                        List.of(new ApiFieldError(STEP_ADDRESS, "cep", "CEP inexistente"))));

        String street = firstNonBlank(found.street(), request.street());
        String neighborhood = firstNonBlank(found.neighborhood(), request.neighborhood());
        List<ApiFieldError> missing = new ArrayList<>();
        if (street == null) {
            missing.add(new ApiFieldError(STEP_ADDRESS, "street", "é obrigatório: o CEP informado não tem logradouro"));
        }
        if (neighborhood == null) {
            missing.add(new ApiFieldError(STEP_ADDRESS, "neighborhood", "é obrigatório: o CEP informado não tem bairro"));
        }
        if (!missing.isEmpty()) {
            throw new BusinessRuleException("ADDRESS_INCOMPLETE",
                    "CEP geral de cidade: informe rua e bairro manualmente.", missing);
        }

        Address address = new Address(found.cep(), street, neighborhood, found.city(), found.state(),
                request.number(), request.complement());
        s.saveAddress(address, clock.instant());
        return changed(s, ChangeType.STEP_SAVED);
    }

    @Transactional
    public Solicitation saveConfirmation(UUID clientId, UUID id, ConfirmationRequest request) {
        Solicitation s = findOwned(clientId, id);
        s.beginStep(WizardStep.CONFIRMATION);
        validator.validateStep(WizardStep.CONFIRMATION, request);
        s.saveConfirmation(request.priority(), request.preferredDate(), request.estimatedValue(),
                request.termsAccepted(), clock.instant());
        return changed(s, ChangeType.STEP_SAVED);
    }

    @Transactional
    @Audit(action = AuditAction.SOLICITATION_SUBMIT, resourceId = "#id")
    public Solicitation submit(UUID clientId, UUID id) {
        Solicitation s = findOwned(clientId, id);
        if (s.getStatus() == SolicitationStatus.DRAFT) {
            validator.validateForSubmit(s);
        }
        s.submit(clock.instant()); // garante a transição (status != DRAFT → 409)
        return changed(s, ChangeType.SUBMITTED);
    }

    @Transactional(readOnly = true)
    public Solicitation get(UUID clientId, UUID id) {
        return findOwned(clientId, id);
    }

    @Transactional(readOnly = true)
    public Page<Solicitation> listMine(UUID clientId, SolicitationStatus status, Pageable pageable) {
        return status == null
                ? solicitations.findByClientId(clientId, pageable)
                : solicitations.findByClientIdAndStatus(clientId, status, pageable);
    }

    private Solicitation findOwned(UUID clientId, UUID id) {
        return solicitations.findByIdAndClientId(id, clientId)
                .orElseThrow(() -> new NotFoundException("Solicitação", id));
    }

    /** Publica a mudança; a indexação só acontece se a transação for commitada. */
    private Solicitation changed(Solicitation s, ChangeType type) {
        events.publishEvent(new SolicitationChangedEvent(s, type));
        return s;
    }

    private static String firstNonBlank(String preferred, String fallback) {
        if (preferred != null && !preferred.isBlank()) {
            return preferred.strip();
        }
        return fallback;
    }
}
