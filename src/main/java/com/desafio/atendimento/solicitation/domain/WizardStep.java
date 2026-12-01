package com.desafio.atendimento.solicitation.domain;

public enum WizardStep {
    BASIC_DATA(1),
    ADDRESS(2),
    CONFIRMATION(3);

    public static final int ALL_COMPLETED = 4;

    private final int number;

    WizardStep(int number) {
        this.number = number;
    }

    public int number() {
        return number;
    }
}
