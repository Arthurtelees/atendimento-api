package com.atendimento.service;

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

import com.atendimento.domain.Uf;
import com.atendimento.domain.User;
import com.atendimento.exception.ForbiddenException;
import com.atendimento.exception.NotFoundException;
import com.atendimento.repository.UserRepository;
import com.atendimento.service.ReviewerAccessPolicy.StateFilter;
import com.atendimento.support.TestData;

class ReviewerAccessPolicyTest {

    private final UserRepository users = mock(UserRepository.class);
    private final ReviewerAccessPolicy policy = new ReviewerAccessPolicy(users);

    @Nested
    class LoadReviewer {

        @Test
        void missingOrInactiveUserCannotReview() {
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
    class SolicitationAccess {

        @Test
        void analystAccessesCoveredState() {
            assertThatCode(() -> policy.checkCanAccess(TestData.analyst(Uf.SP, Uf.RJ), TestData.submitted(Uf.RJ)))
                    .doesNotThrowAnyException();
        }

        @Test
        void analystCannotAccessUncoveredState() {
            assertThatThrownBy(() -> policy.checkCanAccess(TestData.analyst(Uf.SP), TestData.submitted(Uf.MG)))
                    .isInstanceOf(ForbiddenException.class)
                    .hasMessageContaining("MG");
        }

        @Test
        void adminAccessesAnyState() {
            assertThatCode(() -> policy.checkCanAccess(TestData.admin(), TestData.submitted(Uf.AM)))
                    .doesNotThrowAnyException();
        }

        @Test
        void draftIsHiddenFromReviewFlowEvenForAdmin() {
            assertThatThrownBy(() -> policy.checkCanAccess(TestData.admin(), TestData.completeDraft(Uf.SP)))
                    .isInstanceOf(NotFoundException.class);
        }
    }

    @Nested
    class SearchStateFilter {

        @Test
        void analystWithoutFilterSeesOnlyCoverage() {
            StateFilter f = policy.searchableStates(TestData.analyst(Uf.SP, Uf.RJ), Set.of());

            assertThat(f.states()).containsExactlyInAnyOrder(Uf.SP, Uf.RJ);
        }

        @Test
        void analystRequestingUncoveredStateGetsNothing() {
            StateFilter f = policy.searchableStates(TestData.analyst(Uf.SP), Set.of(Uf.MG));

            assertThat(f.matchesNothing()).isTrue();
            assertThat(f.isUnrestricted()).isFalse();
        }

        @Test
        void analystMixedRequestIsIntersectedWithCoverage() {
            StateFilter f = policy.searchableStates(TestData.analyst(Uf.SP, Uf.RJ), Set.of(Uf.MG, Uf.SP));

            assertThat(f.states()).containsExactly(Uf.SP);
        }

        @Test
        void adminWithoutFilterIsUnrestricted() {
            assertThat(policy.searchableStates(TestData.admin(), null).isUnrestricted()).isTrue();
        }

        @Test
        void adminWithFilterUsesRequestedStates() {
            assertThat(policy.searchableStates(TestData.admin(), Set.of(Uf.MG)).states()).containsExactly(Uf.MG);
        }
    }
}
