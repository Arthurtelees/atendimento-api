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
 * Aplica as regras de cada etapa. As regras vivem nas anotações dos DTOs (fonte única):
 * <ul>
 * <li>ao salvar uma etapa, valida o DTO recebido;</li>
 * <li>no submit, reconstrói os 3 DTOs a partir do estado salvo e valida todos de novo.
 * Isso pega também regras que dependem do tempo (a data preferida pode ter virado passado).</li>
 * </ul>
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

    /** Valida uma etapa isolada; lança 400 com os erros marcados com o número da etapa. */
    public void validateStep(WizardStep step, Object stepRequest) {
        List<ApiFieldError> errors = errorsOf(step, stepRequest);
        if (!errors.isEmpty()) {
            throw new ValidationException("Dados inválidos na etapa %d.".formatted(step.number()), errors);
        }
    }

    /** Validação completa do submit: todas as etapas, erros agrupados por etapa. */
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
