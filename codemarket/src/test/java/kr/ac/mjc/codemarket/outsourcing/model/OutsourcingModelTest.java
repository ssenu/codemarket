package kr.ac.mjc.codemarket.outsourcing.model;

import static kr.ac.mjc.codemarket.support.Entities.NOW;
import static kr.ac.mjc.codemarket.support.Entities.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import org.junit.jupiter.api.Test;

class OutsourcingModelTest {

    private OutsourcingRequest request() {
        return new OutsourcingRequest(user(1), null, "제목", "본문", Platform.WEB, 100_000L, 200_000L, LocalDate.of(2026, 12, 1), null);
    }

    @Test
    void requestWithoutTargetIsPublic() {
        assertThat(request().isPublicRequest()).isTrue();
        OutsourcingRequest targeted = new OutsourcingRequest(user(1), user(2), "제목", "본문", Platform.WEB, null, null, null, null);
        assertThat(targeted.isPublicRequest()).isFalse();
    }

    @Test
    void budgetRangeIsChecked() {
        assertThatThrownBy(() -> new OutsourcingRequest(user(1), null, "제목", "본문", Platform.WEB, 200L, 100L, null, null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void openRequestBecomesMatched() {
        OutsourcingRequest request = request();
        request.markMatched();
        assertThat(request.getStatus()).isEqualTo(RequestStatus.MATCHED);
    }

    @Test
    void matchedRequestStaysMatchedWhenMatchedAgain() {
        OutsourcingRequest request = request();
        request.markMatched();
        request.markMatched();
        assertThat(request.getStatus()).isEqualTo(RequestStatus.MATCHED);
    }

    @Test
    void matchedRequestCanBeClosed() {
        OutsourcingRequest request = request();
        request.markMatched();
        request.close();
        assertThat(request.getStatus()).isEqualTo(RequestStatus.CLOSED);
    }

    @Test
    void closedRequestStaysClosedWhenMatched() {
        OutsourcingRequest request = request();
        request.close();
        request.markMatched();
        assertThat(request.getStatus()).isEqualTo(RequestStatus.CLOSED);
    }

    @Test
    void closingTwiceIsConflict() {
        OutsourcingRequest request = request();
        request.close();
        assertThatThrownBy(request::close).isInstanceOf(BusinessException.class);
    }

    @Test
    void clientCannotProposeOnOwnRequest() {
        assertThatThrownBy(() -> new Proposal(request(), user(1), 100_000, "제안")).isInstanceOf(BusinessException.class);
    }

    @Test
    void proposalNeedsOpenPublicRequest() {
        OutsourcingRequest closed = request();
        closed.close();
        assertThatThrownBy(() -> new Proposal(closed, user(2), 100_000, "제안")).isInstanceOf(BusinessException.class);

        OutsourcingRequest targeted = new OutsourcingRequest(user(1), user(2), "제목", "본문", Platform.WEB, null, null, null, null);
        assertThatThrownBy(() -> new Proposal(targeted, user(2), 100_000, "제안")).isInstanceOf(BusinessException.class);
    }

    @Test
    void proposalIsSelected() {
        Proposal proposal = new Proposal(request(), user(2), 100_000, "제안");
        assertThat(proposal.getStatus()).isEqualTo(ProposalStatus.SUBMITTED);
        proposal.select();
        assertThat(proposal.getStatus()).isEqualTo(ProposalStatus.SELECTED);
    }

    @Test
    void roomTracksMembersAndReads() {
        ChatRoom room = new ChatRoom(user(1), user(2), null);
        assertThat(room.isMember(1)).isTrue();
        assertThat(room.isMember(3)).isFalse();

        room.markRead(1, 10L);
        room.markRead(2, 7L);
        assertThat(room.getClientLastReadId()).isEqualTo(10L);
        assertThat(room.getSellerLastReadId()).isEqualTo(7L);

        room.markRead(1, 5L);
        assertThat(room.getClientLastReadId()).isEqualTo(10L);

        room.touch(NOW);
        assertThat(room.getLastMessageAt()).isEqualTo(NOW);
    }

    @Test
    void messageFactoriesSetTypes() {
        ChatRoom room = new ChatRoom(user(1), user(2), null);
        assertThat(Message.text(room, user(1), "안녕하세요", false).getType()).isEqualTo(MessageType.TEXT);
        Message system = Message.system(room, "계약이 시작되었습니다.");
        assertThat(system.getType()).isEqualTo(MessageType.SYSTEM);
        assertThat(system.getSender()).isNull();
    }

    @Test
    void deliveryNeedsContent() {
        ChatRoom room = new ChatRoom(user(1), user(2), null);
        Quote quote = new Quote(room, user(2), 1_000, "[]", 1, "앱");
        Contract contract = Contract.fromQuote(quote, room, "제목", "약관", java.util.List.of(new QuoteMilestone("단계", "", 1_000, null)));
        Milestone milestone = contract.getMilestones().getFirst();

        assertThatThrownBy(() -> new Delivery(milestone, " ", null, null)).isInstanceOf(BusinessException.class);

        Delivery delivery = new Delivery(milestone, "1차 결과물입니다.", null, null);
        delivery.recordRevisionReason("색상을 바꿔 주세요.");
        assertThat(delivery.getRevisionReason()).isEqualTo("색상을 바꿔 주세요.");
    }
}
