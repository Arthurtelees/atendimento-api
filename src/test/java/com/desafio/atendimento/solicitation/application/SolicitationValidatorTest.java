package com.desafio.atendimento.solicitation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.desafio.atendimento.common.exception.ApiFieldError;
import com.desafio.atendimento.common.exception.ValidationException;
import com.desafio.atendimento.solicitation.api.AddressRequest;
import com.desafio.atendimento.solicitation.api.BasicDataRequest;
import com.desafio.atendimento.solicitation.api.ConfirmationRequest;
import com.desafio.atendimento.solicitation.domain.Priority;
import com.desafio.atendimento.solicitation.domain.ServiceType;
import com.desafio.atendimento.solicitation.domain.Solicitation;
import com.desafio.atendimento.solicitation.domain.WizardStep;
import com.desafio.atendimento.support.TestData;
import com.desafio.atendimento.user.domain.Uf;

/** Regras das etapas (anotações dos DTOs) com o Validator real e relógio fixo. */
class SolicitationValidatorTest {

    private final SolicitationValidator validator = new SolicitationValidator(TestData.validator());

    private static final String VALID_DESCRIPTION = "Instalar split de 12000 BTUs na sala.";

    @Nested
    class Etapa1 {

        @Test
        void aplicaTrimAntesDeValidarOTamanho() {
            var request = new BasicDataRequest(ServiceType.INSTALLATION, "  ab  ", VALID_DESCRIPTION);

            assertThat(request.title()).isEqualTo("ab");
            assertThat(errorsOf(WizardStep.BASIC_DATA, request))
                    .containsExactly(new ApiFieldError(1, "title", "deve ter entre 3 e 80 caracteres"));
        }

        @Test
        void aceitaLimitesDeTamanho() {
            var request = new BasicDataRequest(ServiceType.INSPECTION, "abc", "x".repeat(20));

            assertThatCode(() -> validator.validateStep(WizardStep.BASIC_DATA, request)).doesNotThrowAnyException();
        }

        @Test
        void descricaoAcimaDe1000Caracteres() {
            var request = new BasicDataRequest(ServiceType.INSPECTION, "Vistoria", "x".repeat(1001));

            assertThat(errorsOf(WizardStep.BASIC_DATA, request)).extracting(ApiFieldError::field)
                    .containsExactly("description");
        }
    }

    @Nested
    class Etapa2 {

        @ParameterizedTest
        @ValueSource(strings = { "01001-000", "01001000" })
        void aceitaCepComOuSemMascara(String cep) {
            var request = new AddressRequest(cep, "12A", null, null, null);

            assertThatCode(() -> validator.validateStep(WizardStep.ADDRESS, request)).doesNotThrowAnyException();
            assertThat(request.cepDigits()).isEqualTo("01001000");
        }

        @ParameterizedTest
        @ValueSource(strings = { "1234-567", "abcde-fgh", "010010000" })
        void recusaCepMalformado(String cep) {
            assertThat(errorsOf(WizardStep.ADDRESS, new AddressRequest(cep, "1", null, null, null)))
                    .extracting(ApiFieldError::field).containsExactly("cep");
        }

        @Test
        void numeroEntre1e20Caracteres() {
            assertThat(errorsOf(WizardStep.ADDRESS, new AddressRequest("01001000", " ", null, null, null)))
                    .extracting(ApiFieldError::field).containsExactly("number");
            assertThat(errorsOf(WizardStep.ADDRESS, new AddressRequest("01001000", "1".repeat(21), null, null, null)))
                    .extracting(ApiFieldError::field).containsExactly("number");
        }
    }

    @Nested
    class Etapa3 {

        @Test
        void prioridadeHighExigeValorMinimoDe100() {
            var request = confirmation(Priority.HIGH, TestData.TODAY, "99.99", true);

            assertThat(errorsOf(WizardStep.CONFIRMATION, request)).containsExactly(new ApiFieldError(3,
                    "estimatedValue", "deve ser maior ou igual a 100 quando a prioridade é HIGH"));
        }

        @Test
        void prioridadeHighCom100EhValida() {
            assertThatCode(() -> validator.validateStep(WizardStep.CONFIRMATION,
                    confirmation(Priority.HIGH, TestData.TODAY, "100.00", true))).doesNotThrowAnyException();
        }

        @Test
        void prioridadeBaixaAceitaValorZero() {
            assertThatCode(() -> validator.validateStep(WizardStep.CONFIRMATION,
                    confirmation(Priority.LOW, TestData.TODAY, "0", true))).doesNotThrowAnyException();
        }

        @Test
        void dataNoPassadoEhRecusadaMasHojeNao() {
            assertThat(errorsOf(WizardStep.CONFIRMATION,
                    confirmation(Priority.LOW, TestData.TODAY.minusDays(1), "10", true)))
                    .extracting(ApiFieldError::field).containsExactly("preferredDate");
            assertThatCode(() -> validator.validateStep(WizardStep.CONFIRMATION,
                    confirmation(Priority.LOW, TestData.TODAY, "10", true))).doesNotThrowAnyException();
        }

        @Test
        void valorNegativoETermosNaoAceitos() {
            assertThat(errorsOf(WizardStep.CONFIRMATION, confirmation(Priority.LOW, TestData.TODAY, "-1", false)))
                    .extracting(ApiFieldError::field).containsExactly("estimatedValue", "termsAccepted");
        }
    }

    @Nested
    class Submit {

        @Test
        void rascunhoVazioApontaTodasAsEtapasECampos() {
            var ex = catchThrowableOfType(IncompleteSolicitationException.class,
                    () -> validator.validateForSubmit(TestData.draft()));

            assertThat(ex.getProperties()).containsEntry("incompleteSteps", java.util.Set.of(1, 2, 3));
            assertThat(ex.getErrors()).allSatisfy(e -> assertThat(e.step()).isNotNull());
            assertThat(ex.getErrors()).extracting(ApiFieldError::field).contains(
                    "serviceType", "title", "description", "cep", "number",
                    "priority", "preferredDate", "estimatedValue", "termsAccepted");
            assertThat(ex.getErrors()).extracting(ApiFieldError::step).isSorted();
        }

        @Test
        void rascunhoCompletoPassa() {
            assertThatCode(() -> validator.validateForSubmit(TestData.completeDraft(Uf.SP)))
                    .doesNotThrowAnyException();
        }

        @Test
        void revalidaRegrasDependentesDoTempo() {
            // Etapa 3 salva com data válida; o submit acontece 1 ano depois → a data virou passado
            Solicitation s = TestData.completeDraft(Uf.SP);
            var aYearLater = new SolicitationValidator(
                    TestData.validator(Clock.offset(TestData.CLOCK, Duration.ofDays(365))));

            var ex = catchThrowableOfType(IncompleteSolicitationException.class, () -> aYearLater.validateForSubmit(s));

            assertThat(ex.getErrors()).containsExactly(new ApiFieldError(3, "preferredDate", "não pode estar no passado"));
        }
    }

    private java.util.List<ApiFieldError> errorsOf(WizardStep step, Object request) {
        var ex = catchThrowableOfType(ValidationException.class, () -> validator.validateStep(step, request));
        assertThat(ex).as("esperava erro de validação").isNotNull();
        return ex.getErrors();
    }

    private static ConfirmationRequest confirmation(Priority p, LocalDate date, String value, boolean terms) {
        return new ConfirmationRequest(p, date, new BigDecimal(value), terms);
    }
}
