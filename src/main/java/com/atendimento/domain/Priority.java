package com.atendimento.domain;

public enum Priority {
    LOW(1),
    MEDIUM(2),
    HIGH(3);

    private final int rank;

    Priority(int rank) {
        this.rank = rank;
    }

    /** Ordem de negócio usada na ordenação da busca; o nome em ordem alfabética daria HIGH, LOW, MEDIUM. */
    public int rank() {
        return rank;
    }
}
