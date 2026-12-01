package com.atendimento.exception;

import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.Collectors;

public class IncompleteSolicitationException extends BusinessRuleException {

    private final SortedSet<Integer> incompleteSteps;

    public IncompleteSolicitationException(List<ApiFieldError> errors) {
        this(errors, errors.stream().map(ApiFieldError::step).collect(Collectors.toCollection(TreeSet::new)));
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
