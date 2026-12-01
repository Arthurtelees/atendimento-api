package com.desafio.atendimento.solicitation.domain;

/** Etapas do wizard. O número é o que aparece em {@code currentStep} e no campo {@code step} dos erros. */
public enum WizardStep {
    BASIC_DATA(1),
    ADDRESS(2),
    CONFIRMATION(3);

    /** Valor de {@code currentStep} quando todas as etapas foram concluídas. */
    public static final int ALL_COMPLETED = 4;

    private final int number;

    WizardStep(int number) {
        this.number = number;
    }

    public int number() {
        return number;
    }
}
