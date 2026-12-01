package com.desafio.atendimento.solicitation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.desafio.atendimento.common.exception.ForbiddenException;
import com.desafio.atendimento.common.exception.NotFoundException;
import com.desafio.atendimento.solicitation.application.ReviewerAccessPolicy.StateFilter;
import com.desafio.atendimento.support.TestData;
import com.desafio.atendimento.user.domain.Uf;
import com.desafio.atendimento.user.domain.User;
import com.desafio.atendimento.user.domain.UserRepository;

/** A regra de segurança central: role + coverage de UF. */
class ReviewerAccessPolicyTest {

    private final UserRepository users = mock(UserRepository.class);
    private final ReviewerAccessPolicy policy = new ReviewerAccessPolicy(users);

    @Nested
    class CarregarAvaliador {

        @Test
        void usuarioInexistenteOuDesativadoNaoAvalia() {
            User inactive = TestData.analyst(Uf.SP);
            ReflectionTestUtils.setField(inactive, "active", false);
            when(users.findById(inactive.getId())).thenReturn(Optional.of(inactive));
            UUID ghost = UUID.randomUUID();
            when(users.findById(ghost)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> policy.loadReviewer(inactive.getId())).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> policy.loadReviewer(ghost)).isInstanceOf(ForbiddenException.class);
        }
    }

    @Nested
    class AcessoASolicitacao {

        @Test
        void analistaAcessaUfDoCoverage() {
            assertThatCode(() -> policy.checkCanAccess(TestData.analyst(Uf.SP, Uf.RJ), TestData.submitted(Uf.RJ)))
                    .doesNotThrowAnyException();
        }

        @Test
        void analistaNaoAcessaUfForaDoCoverage() {
            assertThatThrownBy(() -> policy.checkCanAccess(TestData.analyst(Uf.SP), TestData.submitted(Uf.MG)))
                    .isInstanceOf(ForbiddenException.class)
                    .hasMessageContaining("MG");
        }

        @Test
        void adminAcessaQualquerUf() {
            assertThatCode(() -> policy.checkCanAccess(TestData.admin(), TestData.submitted(Uf.AM)))
                    .doesNotThrowAnyException();
        }

        @Test
        void rascunhoEhInvisivelAteParaAdmin() {
            assertThatThrownBy(() -> policy.checkCanAccess(TestData.admin(), TestData.completeDraft(Uf.SP)))
                    .isInstanceOf(NotFoundException.class);
        }
    }

    @Nested
    class FiltroDeUfNaBusca {

        @Test
        void analistaSemFiltroVeSoOCoverage() {
            StateFilter f = policy.searchableStates(TestData.analyst(Uf.SP, Uf.RJ), Set.of());

            assertThat(f.states()).containsExactlyInAnyOrder(Uf.SP, Uf.RJ);
        }

        @Test
        void analistaPedindoUfForaDoCoverageNaoRecebeNada() {
            StateFilter f = policy.searchableStates(TestData.analyst(Uf.SP), Set.of(Uf.MG));

            assertThat(f.matchesNothing()).isTrue();
            assertThat(f.isUnrestricted()).isFalse();
        }

        @Test
        void analistaPedidoMistoEhIntersecaoComCoverage() {
            StateFilter f = policy.searchableStates(TestData.analyst(Uf.SP, Uf.RJ), Set.of(Uf.MG, Uf.SP));

            assertThat(f.states()).containsExactly(Uf.SP);
        }

        @Test
        void adminSemFiltroNaoTemRestricao() {
            assertThat(policy.searchableStates(TestData.admin(), null).isUnrestricted()).isTrue();
        }

        @Test
        void adminComFiltroUsaOPedido() {
            assertThat(policy.searchableStates(TestData.admin(), Set.of(Uf.MG)).states()).containsExactly(Uf.MG);
        }
    }
}
