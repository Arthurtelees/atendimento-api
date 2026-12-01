package com.desafio.atendimento.common.validation;

public final class Trim {

    private Trim() {
    }

    public static String of(String value) {
        return value == null ? null : value.strip();
    }

    public static String toNullIfBlank(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
