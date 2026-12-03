package kr.ac.mjc.codemarket.outsourcing.model;

import static kr.ac.mjc.codemarket.support.Entities.NOW;
import static kr.ac.mjc.codemarket.support.Entities.user;
import static kr.ac.mjc.codemarket.support.Signatures.drawn;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import org.junit.jupiter.api.Test;

class ContractTest {

    private static final long CLIENT = 1;
    private static final long SELLER = 2;
    private static final BigDecimal FEE = new BigDecimal("0.10");
    private static final LocalDate DUE = LocalDate.of(2026, 12, 1);

    private Contract draft() {
        ChatRoom room = new ChatRoom(user(CLIENT), user(SELLER), null);
        Quote quote = new Quote(room, user(SELLER), 3_800_000, "[]", 2, "앱");
        List<QuoteMilestone> items = List.of(
                new QuoteMilestone("기획", "", 600_000, DUE),
                new QuoteMilestone("개발", "", 1_600_000, DUE),
                new QuoteMilestone("연동", "", 1_100_000, DUE),
                new QuoteMilestone("마무리", "", 500_000, DUE));
        return Contract.fromQuote(quote, room, "미용실 예약 관리 앱", "약관", items);
    }

    private Contract inProgress() {
        Contract contract = draft();
        contract.agree(CLIENT, drawn(), NOW);
        contract.agree(SELLER, drawn(), NOW);
        contract.markPaid(FEE, NOW);
        return contract;
    }

    private void deliverAndApprove(Contract contract, int index) {
        Milestone milestone = contract.getMilestones().get(index);
        milestone.deliver(NOW);
        contract.approveMilestone(milestone, false, NOW);
    }

    @Test
    void contractCopiesQuote() {
        Contract contract = draft();
        assertThat(contract.getStatus()).isEqualTo(ContractStatus.DRAFT);
        assertThat(contract.getTotal()).isEqualTo(3_800_000);
        assertThat(contract.getRevisionLimit()).isEqualTo(2);
        assertThat(contract.getMilestones()).hasSize(4);
        assertThat(contract.getMilestones().get(1).getSeq()).isEqualTo(2);
        assertThat(contract.getMilestones()).allMatch(m -> m.getStatus() == MilestoneStatus.PENDING);
    }

    @Test
    void bothPartiesMustAgreeBeforePayment() {
        Contract contract = draft();
        contract.agree(CLIENT, drawn(), NOW);
        assertThat(contract.getStatus()).isEqualTo(ContractStatus.DRAFT);
        assertThatThrownBy(() -> contract.markPaid(FEE, NOW)).isInstanceOf(BusinessException.class);

        contract.agree(SELLER, drawn(), NOW);
        assertThat(contract.getStatus()).isEqualTo(ContractStatus.PENDING_PAYMENT);
    }

    @Test
    void strangerCannotAgree() {
        assertThatThrownBy(() -> draft().agree(99, drawn(), NOW)).isInstanceOf(BusinessException.class);
    }

    @Test
    void paymentStartsFirstMilestoneAndKeepsFeeRate() {
        Contract contract = inProgress();
        assertThat(contract.getStatus()).isEqualTo(ContractStatus.IN_PROGRESS);
        assertThat(contract.getFeeRate()).isEqualByComparingTo("0.10");
        assertThat(contract.getMilestones().get(0).getStatus()).isEqualTo(MilestoneStatus.IN_PROGRESS);
        assertThat(contract.getMilestones().get(1).getStatus()).isEqualTo(MilestoneStatus.PENDING);
    }

    @Test
    void agreeingAfterCancellationOrAfterBothAgreedSaysWhy() {
        Contract cancelled = draft();
        cancelled.cancel();
        Contract agreed = draft();
        agreed.agree(CLIENT, drawn(), NOW);
        agreed.agree(SELLER, drawn(), NOW);

        assertThatThrownBy(() -> cancelled.agree(CLIENT, drawn(), NOW)).isInstanceOf(BusinessException.class).hasMessage("취소된 계약입니다.");
        assertThatThrownBy(() -> agreed.agree(CLIENT, drawn(), NOW)).isInstanceOf(BusinessException.class).hasMessage("이미 서명이 끝난 계약입니다.");
    }

    @Test
    void cancelOnlyBeforePayment() {
        Contract contract = draft();
        contract.cancel();
        assertThat(contract.getStatus()).isEqualTo(ContractStatus.CANCELLED);
        assertThatThrownBy(() -> inProgress().cancel()).isInstanceOf(BusinessException.class);
    }

    @Test
    void approveMustFollowDelivery() {
        Contract contract = inProgress();
        Milestone first = contract.getMilestones().get(0);
        assertThatThrownBy(() -> contract.approveMilestone(first, false, NOW)).isInstanceOf(BusinessException.class);
    }

    @Test
    void approvalStartsNextMilestoneAndUpdatesAmounts() {
        Contract contract = inProgress();
        assertThat(contract.heldAmount()).isEqualTo(3_800_000);
        assertThat(contract.paidOutAmount()).isZero();

        deliverAndApprove(contract, 0);

        assertThat(contract.getMilestones().get(0).getStatus()).isEqualTo(MilestoneStatus.APPROVED);
        assertThat(contract.getMilestones().get(1).getStatus()).isEqualTo(MilestoneStatus.IN_PROGRESS);
        assertThat(contract.heldAmount()).isEqualTo(3_200_000);
        assertThat(contract.paidOutAmount()).isEqualTo(600_000);
    }

    @Test
    void unpaidContractHoldsNothing() {
        assertThat(draft().heldAmount()).isZero();
    }

    @Test
    void lastApprovalCompletesContract() {
        Contract contract = inProgress();
        for (int i = 0; i < 4; i++) {
            deliverAndApprove(contract, i);
        }
        assertThat(contract.getStatus()).isEqualTo(ContractStatus.COMPLETED);
        assertThat(contract.getCompletedAt()).isEqualTo(NOW);
        assertThat(contract.heldAmount()).isZero();
    }

    @Test
    void revisionGoesBackToWork() {
        Contract contract = inProgress();
        Milestone first = contract.getMilestones().get(0);
        first.deliver(NOW);
        first.requestRevision();
        assertThat(first.getStatus()).isEqualTo(MilestoneStatus.REVISION_REQUESTED);
        assertThatThrownBy(() -> first.deliver(NOW)).isInstanceOf(BusinessException.class);

        first.startRevision();
        assertThat(first.getStatus()).isEqualTo(MilestoneStatus.IN_PROGRESS);
        first.deliver(NOW.plusDays(1));
        assertThat(first.getDeliveredAt()).isEqualTo(NOW.plusDays(1));
    }

    @Test
    void autoApprovalIsMarked() {
        Contract contract = inProgress();
        Milestone first = contract.getMilestones().get(0);
        first.deliver(NOW);
        contract.approveMilestone(first, true, NOW.plusDays(7));
        assertThat(first.isAutoApproved()).isTrue();
        assertThat(first.getApprovedAt()).isEqualTo(NOW.plusDays(7));
    }

    @Test
    void partyCheck() {
        assertThat(draft().isParty(CLIENT)).isTrue();
        assertThat(draft().isParty(SELLER)).isTrue();
        assertThat(draft().isParty(99)).isFalse();
    }

    @Test
    void eachPartysSignatureIsKeptInTheirOwnPlace() {
        Contract contract = draft();
        Signature clientSignature = Signature.typed("회원1", "회원1");
        contract.agree(CLIENT, clientSignature, NOW);

        assertThat(contract.getClientSignature()).isSameAs(clientSignature);
        assertThat(contract.getSellerSignature()).isNull();

        Signature sellerSignature = drawn();
        contract.agree(SELLER, sellerSignature, NOW);
        assertThat(contract.getSellerSignature()).isSameAs(sellerSignature);
        assertThat(contract.getStatus()).isEqualTo(ContractStatus.PENDING_PAYMENT);
    }

    @Test
    void aSignatureIsRequired() {
        assertThatThrownBy(() -> draft().agree(CLIENT, null, NOW)).isInstanceOf(NullPointerException.class);
    }
}
