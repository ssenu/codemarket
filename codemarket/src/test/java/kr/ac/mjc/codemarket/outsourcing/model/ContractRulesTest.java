package kr.ac.mjc.codemarket.outsourcing.model;

import static kr.ac.mjc.codemarket.support.Entities.NOW;
import static kr.ac.mjc.codemarket.support.Entities.user;
import static kr.ac.mjc.codemarket.support.Signatures.drawn;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** 외주 단계에서 Contract에 더한 규칙: 한 사람은 한 번만 서명하고, 수수료율은 0 이상 1 미만이며, 마일스톤 목록은 밖에서 고칠 수 없다. */
class ContractRulesTest {

    private static Contract draft() {
        ChatRoom room = new ChatRoom(user(1), user(2), null);
        Quote quote = new Quote(room, user(2), 1_000_000, "[]", 1, "소스코드");
        return Contract.fromQuote(quote, room, "외주", "약관",
                List.of(new QuoteMilestone("설계", null, 600_000, null), new QuoteMilestone("개발", null, 400_000, null)));
    }

    @Test
    void aPartyAgreesOnlyOnceAndKeepsTheFirstTime() {
        Contract contract = draft();
        Signature first = Signature.typed("회원1", "회원1");
        contract.agree(1, first, NOW);

        assertThatThrownBy(() -> contract.agree(1, drawn(), NOW.plusHours(1)))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(e.getMessage()).isEqualTo("이미 서명했습니다.");
                });
        assertThat(contract.getClientAgreedAt()).isEqualTo(NOW);
        assertThat(contract.getClientSignature()).isSameAs(first);
        assertThat(contract.getStatus()).isEqualTo(ContractStatus.DRAFT);
    }

    @Test
    void theFeeRateMustBeAtLeastZeroAndBelowOne() {
        for (BigDecimal wrong : new BigDecimal[] {null, new BigDecimal("-0.01"), BigDecimal.ONE}) {
            Contract contract = draft();
            contract.agree(1, drawn(), NOW);
            contract.agree(2, drawn(), NOW);
            assertThatThrownBy(() -> contract.markPaid(wrong, NOW)).isInstanceOf(IllegalArgumentException.class);
            assertThat(contract.getStatus()).isEqualTo(ContractStatus.PENDING_PAYMENT);
        }
        Contract free = draft();
        free.agree(1, drawn(), NOW);
        free.agree(2, drawn(), NOW);
        free.markPaid(BigDecimal.ZERO, NOW);
        assertThat(free.getStatus()).isEqualTo(ContractStatus.IN_PROGRESS);
    }

    @Test
    void milestonesCannotBeChangedThroughTheGetter() {
        Contract contract = draft();

        assertThatThrownBy(() -> contract.getMilestones().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThat(contract.getMilestones()).hasSize(2);
    }
}
