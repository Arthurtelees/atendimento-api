package com.desafio.atendimento.solicitation.application;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;

import org.springframework.stereotype.Component;

import com.desafio.atendimento.common.exception.ApiFieldError;
import com.desafio.atendimento.common.exception.ValidationException;
import com.desafio.atendimento.solicitation.api.AddressRequest;
import com.desafio.atendimento.solicitation.api.BasicDataRequest;
import com.desafio.atendimento.solicitation.api.ConfirmationRequest;
import com.desafio.atendimento.solicitation.domain.Solicitation;
import com.desafio.atendimento.solicitation.domain.WizardStep;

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

    static SortedSet<Integer> stepsOf(List<ApiFieldError> errors) {
        SortedSet<Integer> steps = new TreeSet<>();
        errors.forEach(e -> steps.add(e.step()));
        return steps;
    }
}
