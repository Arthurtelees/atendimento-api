package com.atendimento.domain;

import static com.atendimento.support.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.atendimento.exception.BusinessRuleException;
import com.atendimento.exception.ConflictException;
import com.atendimento.support.TestData;

class SolicitationTest {

    private static final UUID ANALYST = UUID.randomUUID();

    @Nested
    class Wizard {

        @Test
        void newDraftStartsAtStepOne() {
            Solicitation s = TestData.draft();

            assertThat(s.getStatus()).isEqualTo(SolicitationStatus.DRAFT);
            assertThat(s.getCurrentStep()).isEqualTo(1);
        }

        @Test
        void cannotSkipStep() {
            Solicitation s = TestData.draft();

            assertThatThrownBy(() -> s.saveAddress(TestData.address(Uf.SP), NOW))
                    .isInstanceOf(BusinessRuleException.class)
                    .extracting("code").isEqualTo("STEP_NOT_AVAILABLE");
            assertThat(s.getAddress()).isNull();
        }

        @Test
        void currentStepAdvancesOnEachCompletedStep() {
            Solicitation s = TestData.draft();

            s.saveBasicData(ServiceType.MAINTENANCE, "Manutenção", "Manutenção preventiva do equipamento.", NOW);
            assertThat(s.getCurrentStep()).isEqualTo(2);
            s.saveAddress(TestData.address(Uf.SP), NOW);
            assertThat(s.getCurrentStep()).isEqualTo(3);
            s.saveConfirmation(Priority.LOW, TestData.TODAY, BigDecimal.ZERO, true, NOW);
            assertThat(s.getCurrentStep()).isEqualTo(WizardStep.ALL_COMPLETED);
        }

        @Test
        void editingPreviousStepDoesNotMoveWizardBack() {
            Solicitation s = TestData.completeDraft(Uf.SP);

            s.saveBasicData(ServiceType.INSPECTION, "Vistoria", "Vistoria completa da instalação elétrica.", NOW);

            assertThat(s.getCurrentStep()).isEqualTo(WizardStep.ALL_COMPLETED);
            assertThat(s.getServiceType()).isEqualTo(ServiceType.INSPECTION);
        }

        @Test
        void cannotEditAfterSubmit() {
            Solicitation s = TestData.submitted(Uf.SP);

            assertThatThrownBy(() -> s.saveBasicData(ServiceType.INSPECTION, "Outro", "Outra descrição qualquer aqui.", NOW))
                    .isInstanceOf(ConflictException.class)
                    .extracting("code").isEqualTo("INVALID_STATUS");
        }
    }

    @Nested
    class Transitions {

        @Test
        void submitMovesToSubmitted() {
            Solicitation s = TestData.completeDraft(Uf.SP);

            s.submit(NOW);

            assertThat(s.getStatus()).isEqualTo(SolicitationStatus.SUBMITTED);
            assertThat(s.getSubmittedAt()).isEqualTo(NOW);
        }

        @Test
        void cannotSubmitBeforeAllStepsAreSaved() {
            Solicitation s = TestData.draft();
            s.saveBasicData(ServiceType.MAINTENANCE, "Manutenção", "Manutenção preventiva do equipamento.", NOW);

            assertThatThrownBy(() -> s.submit(NOW))
                    .isInstanceOf(BusinessRuleException.class)
                    .extracting("code").isEqualTo("SOLICITATION_INCOMPLETE");
            assertThat(s.getStatus()).isEqualTo(SolicitationStatus.DRAFT);
        }

        @Test
        void cannotSubmitTwice() {
            Solicitation s = TestData.submitted(Uf.SP);

            assertThatThrownBy(() -> s.submit(NOW)).isInstanceOf(ConflictException.class);
        }

        @Test
        void cannotStartReviewOfDraft() {
            Solicitation s = TestData.completeDraft(Uf.SP);

            assertThatThrownBy(() -> s.startReview(ANALYST, NOW)).isInstanceOf(ConflictException.class);
        }

        @Test
        void cannotDecideBeforeReviewStarts() {
            Solicitation s = TestData.submitted(Uf.SP);

            assertThatThrownBy(() -> s.decide(Decision.APPROVE, "Comentário válido.", ANALYST, NOW))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("IN_REVIEW");
        }

        @ParameterizedTest(name = "{0} → {1}")
        @CsvSource({ "APPROVE, APPROVED", "REJECT, REJECTED" })
        void decisionLeadsToFinalStatus(Decision decision, SolicitationStatus expected) {
            Solicitation s = TestData.submitted(Uf.SP);
            s.startReview(ANALYST, NOW);

            s.decide(decision, "Análise concluída com sucesso.", ANALYST, NOW);

            assertThat(s.getStatus()).isEqualTo(expected);
            assertThat(s.getDecisionComment()).isEqualTo("Análise concluída com sucesso.");
            assertThat(s.getReviewerId()).isEqualTo(ANALYST);
            assertThat(s.getDecidedAt()).isEqualTo(NOW);
        }

        @Test
        void cannotDecideTwice() {
            Solicitation s = TestData.submitted(Uf.SP);
            s.startReview(ANALYST, NOW);
            s.decide(Decision.APPROVE, "Aprovado na primeira análise.", ANALYST, NOW);

            assertThatThrownBy(() -> s.decide(Decision.REJECT, "Mudança de ideia.", ANALYST, NOW))
                    .isInstanceOf(ConflictException.class);
        }
    }
}
