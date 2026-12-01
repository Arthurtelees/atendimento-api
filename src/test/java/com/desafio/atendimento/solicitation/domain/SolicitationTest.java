package com.desafio.atendimento.solicitation.domain;

import static com.desafio.atendimento.support.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.desafio.atendimento.common.exception.BusinessRuleException;
import com.desafio.atendimento.common.exception.ConflictException;
import com.desafio.atendimento.support.TestData;
import com.desafio.atendimento.user.domain.Uf;

/** Máquina de estados e regras do wizard, direto na entidade (sem Spring, sem banco). */
class SolicitationTest {

    private static final UUID ANALYST = UUID.randomUUID();

    @Nested
    @DisplayName("wizard (rascunho)")
    class Wizard {

        @Test
        void novoRascunhoComecaNaEtapa1() {
            Solicitation s = TestData.draft();

            assertThat(s.getStatus()).isEqualTo(SolicitationStatus.DRAFT);
            assertThat(s.getCurrentStep()).isEqualTo(1);
        }

        @Test
        void naoPermitePularEtapa() {
            Solicitation s = TestData.draft();

            assertThatThrownBy(() -> s.saveAddress(TestData.address(Uf.SP), NOW))
                    .isInstanceOf(BusinessRuleException.class)
                    .extracting("code").isEqualTo("STEP_NOT_AVAILABLE");
            assertThat(s.getAddress()).isNull();
        }

        @Test
        void currentStepAvancaACadaEtapaConcluida() {
            Solicitation s = TestData.draft();

            s.saveBasicData(ServiceType.MAINTENANCE, "Manutenção", "Manutenção preventiva do equipamento.", NOW);
            assertThat(s.getCurrentStep()).isEqualTo(2);
            s.saveAddress(TestData.address(Uf.SP), NOW);
            assertThat(s.getCurrentStep()).isEqualTo(3);
            s.saveConfirmation(Priority.LOW, TestData.TODAY, BigDecimal.ZERO, true, NOW);
            assertThat(s.getCurrentStep()).isEqualTo(WizardStep.ALL_COMPLETED);
        }

        @Test
        void reeditarEtapaAnteriorNaoFazOWizardVoltar() {
            Solicitation s = TestData.completeDraft(Uf.SP);

            s.saveBasicData(ServiceType.INSPECTION, "Vistoria", "Vistoria completa da instalação elétrica.", NOW);

            assertThat(s.getCurrentStep()).isEqualTo(WizardStep.ALL_COMPLETED);
            assertThat(s.getServiceType()).isEqualTo(ServiceType.INSPECTION);
        }

        @Test
        void naoPermiteEditarDepoisDoSubmit() {
            Solicitation s = TestData.submitted(Uf.SP);

            assertThatThrownBy(() -> s.saveBasicData(ServiceType.INSPECTION, "Outro", "Outra descrição qualquer aqui.", NOW))
                    .isInstanceOf(ConflictException.class)
                    .extracting("code").isEqualTo("INVALID_STATUS");
        }
    }

    @Nested
    @DisplayName("transições de status")
    class Transitions {

        @Test
        void submitMudaParaSubmitted() {
            Solicitation s = TestData.completeDraft(Uf.SP);

            s.submit(NOW);

            assertThat(s.getStatus()).isEqualTo(SolicitationStatus.SUBMITTED);
            assertThat(s.getSubmittedAt()).isEqualTo(NOW);
        }

        @Test
        void naoSubmeteDuasVezes() {
            Solicitation s = TestData.submitted(Uf.SP);

            assertThatThrownBy(() -> s.submit(NOW)).isInstanceOf(ConflictException.class);
        }

        @Test
        void naoIniciaAnaliseDeRascunho() {
            Solicitation s = TestData.completeDraft(Uf.SP);

            assertThatThrownBy(() -> s.startReview(ANALYST, NOW)).isInstanceOf(ConflictException.class);
        }

        @Test
        void naoDecideSemIniciarAnalise() {
            Solicitation s = TestData.submitted(Uf.SP);

            assertThatThrownBy(() -> s.decide(Decision.APPROVE, "Comentário válido.", ANALYST, NOW))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("IN_REVIEW");
        }

        @ParameterizedTest(name = "{0} → {1}")
        @CsvSource({ "APPROVE, APPROVED", "REJECT, REJECTED" })
        void decisaoLevaAoStatusFinal(Decision decision, SolicitationStatus expected) {
            Solicitation s = TestData.submitted(Uf.SP);
            s.startReview(ANALYST, NOW);

            s.decide(decision, "Análise concluída com sucesso.", ANALYST, NOW);

            assertThat(s.getStatus()).isEqualTo(expected);
            assertThat(s.getDecisionComment()).isEqualTo("Análise concluída com sucesso.");
            assertThat(s.getReviewerId()).isEqualTo(ANALYST);
            assertThat(s.getDecidedAt()).isEqualTo(NOW);
        }

        @Test
        void naoDecideDuasVezes() {
            Solicitation s = TestData.submitted(Uf.SP);
            s.startReview(ANALYST, NOW);
            s.decide(Decision.APPROVE, "Aprovado na primeira análise.", ANALYST, NOW);

            assertThatThrownBy(() -> s.decide(Decision.REJECT, "Mudança de ideia.", ANALYST, NOW))
                    .isInstanceOf(ConflictException.class);
        }
    }
}
