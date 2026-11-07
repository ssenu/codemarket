package kr.ac.mjc.codemarket.outsourcing.model;

import static kr.ac.mjc.codemarket.support.Entities.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import org.junit.jupiter.api.Test;

class QuoteTest {

    private static final LocalDate DUE = LocalDate.of(2026, 12, 1);

    private QuoteMilestone item(long amount) {
        return new QuoteMilestone("단계", "설명", amount, DUE);
    }

    @Test
    void milestoneSumMustEqualTotal() {
        assertThatCode(() -> QuoteMilestone.validate(List.of(item(600_000), item(400_000)), 1_000_000)).doesNotThrowAnyException();
        assertThatThrownBy(() -> QuoteMilestone.validate(List.of(item(600_000)), 1_000_000)).isInstanceOf(BusinessException.class);
    }

    @Test
    void milestoneCountIsOneToTen() {
        assertThatThrownBy(() -> QuoteMilestone.validate(List.of(), 0)).isInstanceOf(BusinessException.class);

        List<QuoteMilestone> eleven = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            eleven.add(item(1_000));
        }
        assertThatThrownBy(() -> QuoteMilestone.validate(eleven, 11_000)).isInstanceOf(BusinessException.class);
    }

    @Test
    void amountsMustBePositive() {
        assertThatThrownBy(() -> QuoteMilestone.validate(List.of(item(1_000), item(0)), 1_000)).isInstanceOf(BusinessException.class);
    }

    @Test
    void overflowingSumIsRejected() {
        List<QuoteMilestone> items = List.of(item(Long.MAX_VALUE), item(Long.MAX_VALUE), item(3));
        assertThatThrownBy(() -> QuoteMilestone.validate(items, 1)).isInstanceOf(BusinessException.class);
    }

    @Test
    void nullListIsRejected() {
        assertThatThrownBy(() -> QuoteMilestone.validate(null, 0)).isInstanceOf(BusinessException.class);
    }

    @Test
    void nullItemIsRejected() {
        List<QuoteMilestone> items = new ArrayList<>();
        items.add(null);
        assertThatThrownBy(() -> QuoteMilestone.validate(items, 1_000)).isInstanceOf(BusinessException.class);
    }

    @Test
    void blankOrNullTitleIsRejected() {
        QuoteMilestone blank = new QuoteMilestone(" ", "설명", 1_000, DUE);
        QuoteMilestone missing = new QuoteMilestone(null, "설명", 1_000, DUE);
        assertThatThrownBy(() -> QuoteMilestone.validate(List.of(blank), 1_000)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> QuoteMilestone.validate(List.of(missing), 1_000)).isInstanceOf(BusinessException.class);
    }

    @Test
    void sumBelowTotalIsRejected() {
        assertThatThrownBy(() -> QuoteMilestone.validate(List.of(item(600_000), item(300_000)), 1_000_000))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void validListPasses() {
        assertThatCode(() -> QuoteMilestone.validate(List.of(item(600_000), item(400_000)), 1_000_000)).doesNotThrowAnyException();
    }

    @Test
    void sentQuoteCanBeAcceptedDeclinedOrSupersededOnce() {
        ChatRoom room = new ChatRoom(user(1), user(2), null);
        Quote quote = new Quote(room, user(2), 1_000, "[]", 2, "납품물");
        assertThat(quote.getStatus()).isEqualTo(QuoteStatus.SENT);
        quote.accept();
        assertThat(quote.getStatus()).isEqualTo(QuoteStatus.ACCEPTED);
        assertThatThrownBy(quote::decline).isInstanceOf(BusinessException.class);

        Quote old = new Quote(room, user(2), 1_000, "[]", 2, "납품물");
        old.supersede();
        assertThat(old.getStatus()).isEqualTo(QuoteStatus.SUPERSEDED);
        assertThatThrownBy(old::accept).isInstanceOf(BusinessException.class);
    }
}
