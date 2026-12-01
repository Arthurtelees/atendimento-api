package com.atendimento.validation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.atendimento.dto.RegisterRequest;
import com.atendimento.support.TestData;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

class StrongPasswordTest {

    private final Validator validator = TestData.validator();

    @Test
    void acceptsUpTo72Bytes() {
        assertThat(violations("a1" + "x".repeat(70))).isEmpty();
    }

    @Test
    void rejectsPasswordUnder72CharactersButOver72Bytes() {
        String accented = "a1" + "ç".repeat(40);

        assertThat(accented).hasSizeLessThan(72);
        assertThat(violations(accented)).containsExactly("deve ter no máximo 72 bytes (letras acentuadas contam como 2)");
    }

    @Test
    void requiresLetterAndDigit() {
        assertThat(violations("somenteletras")).containsExactly("deve conter ao menos uma letra e um número");
    }

    private List<String> violations(String password) {
        return validator.validate(new RegisterRequest("Maria", "maria@x.com", password)).stream()
                .map(ConstraintViolation::getMessage)
                .toList();
    }
}
