package com.desafio.atendimento.solicitation.validation;

import java.math.BigDecimal;

import com.desafio.atendimento.solicitation.api.ConfirmationRequest;
import com.desafio.atendimento.solicitation.domain.Priority;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class HighPriorityMinimumValueValidator
        implements ConstraintValidator<HighPriorityMinimumValue, ConfirmationRequest> {

    public static final BigDecimal HIGH_PRIORITY_MINIMUM = new BigDecimal("100");

    @Override
    public boolean isValid(ConfirmationRequest value, ConstraintValidatorContext context) {
        if (value == null || value.priority() != Priority.HIGH || value.estimatedValue() == null) {
            return true; // campos ausentes são reportados pelas próprias constraints (@NotNull)
        }
        if (value.estimatedValue().compareTo(HIGH_PRIORITY_MINIMUM) >= 0) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("estimatedValue")
                .addConstraintViolation();
        return false;
    }
}
