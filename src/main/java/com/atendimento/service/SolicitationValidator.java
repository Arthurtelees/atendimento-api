package com.atendimento.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Component;

import com.atendimento.domain.Solicitation;
import com.atendimento.domain.WizardStep;
import com.atendimento.dto.AddressRequest;
import com.atendimento.dto.BasicDataRequest;
import com.atendimento.dto.ConfirmationRequest;
import com.atendimento.exception.ApiFieldError;
import com.atendimento.exception.IncompleteSolicitationException;
import com.atendimento.exception.ValidationException;

import jakarta.validation.Validator;

/**
 * As regras ficam nas anotações dos DTOs das etapas. No submit, as etapas são reconstruídas
 * a partir do estado salvo e revalidadas, o que inclui regras dependentes do tempo.
 */
@Component
public class SolicitationValidator {

    private static final Comparator<ApiFieldError> BY_STEP_THEN_FIELD = Comparator
            .comparing(ApiFieldError::step).thenComparing(ApiFieldError::field)
            .thenComparing(ApiFieldError::message);

    private final Validator validator;

    public SolicitationValidator(Validator validator) {
        this.validator = validator;
    }

    public void validateStep(WizardStep step, Object stepRequest) {
        List<ApiFieldError> errors = errorsOf(step, stepRequest);
        if (!errors.isEmpty()) {
            throw new ValidationException("Dados inválidos na etapa %d.".formatted(step.number()), errors);
        }
    }

    public void validateForSubmit(Solicitation solicitation) {
        List<ApiFieldError> errors = new ArrayList<>();
        errors.addAll(errorsOf(WizardStep.BASIC_DATA, BasicDataRequest.from(solicitation)));
        errors.addAll(errorsOf(WizardStep.ADDRESS, AddressRequest.from(solicitation)));
        errors.addAll(errorsOf(WizardStep.CONFIRMATION, ConfirmationRequest.from(solicitation)));
        if (!errors.isEmpty()) {
            throw new IncompleteSolicitationException(errors);
        }
    }

    private List<ApiFieldError> errorsOf(WizardStep step, Object stepRequest) {
        return validator.validate(stepRequest).stream()
                .map(v -> new ApiFieldError(step.number(), v.getPropertyPath().toString(), v.getMessage()))
                .sorted(BY_STEP_THEN_FIELD)
                .toList();
    }
}
