package com.desafio.atendimento.solicitation.application;

import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.stream.Collectors;

import com.desafio.atendimento.common.exception.ApiFieldError;
import com.desafio.atendimento.common.exception.BusinessRuleException;

/**
 * Submit recusado: o corpo diz quais etapas ({@code incompleteSteps}) e quais campos ({@code errors}) faltam.
 */
public class IncompleteSolicitationException extends BusinessRuleException {

    private final SortedSet<Integer> incompleteSteps;

    public IncompleteSolicitationException(List<ApiFieldError> errors) {
        this(errors, SolicitationValidator.stepsOf(errors));
    }

    private IncompleteSolicitationException(List<ApiFieldError> errors, SortedSet<Integer> steps) {
        super("SOLICITATION_INCOMPLETE",
                "A solicitação não pode ser submetida: há pendências na(s) etapa(s) %s."
                        .formatted(steps.stream().map(String::valueOf).collect(Collectors.joining(", "))),
                errors);
        this.incompleteSteps = steps;
    }

    @Override
    public Map<String, Object> getProperties() {
        return Map.of("incompleteSteps", incompleteSteps);
    }
}
