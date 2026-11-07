package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.CreateRequest;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.outsourcing.service.OutsourcingRequestService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.service.WithdrawalService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 판매자가 탈퇴하면 그를 지정한 열린 요청도 마감되고, 결제 전 계약은 취소된다(스펙 6.4). 다른 제작자를 지정한 요청은 그대로다. */
class OutsourcingWithdrawalTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private OutsourcingRequestService requestService;
    @Autowired
    private OutsourcingRequestRepository requests;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private WithdrawalService withdrawals;

    @Test
    void aSellersWithdrawalClosesTheOpenRequestsWaitingForThemAndCancelsUnpaidContracts() {
        User client = testUsers.create("client@example.com", "김민준");
        User seller = testUsers.createSeller("seller@example.com", "이서연");
        long waiting = requestService.create(client.getId(), new CreateRequest("기다리는 요청", "내용", Platform.WEB, null, null, null,
                seller.getId(), null), List.of()).id();
        long draftRoom = outsourcing.requestRoom(client, seller, "계약서까지 간 요청");
        long draft = outsourcing.draftContract(draftRoom);
        long other = requestService.create(client.getId(), new CreateRequest("다른 제작자에게", "내용", Platform.WEB, null, null, null,
                testUsers.createSeller("other@example.com", "박지훈").getId(), null), List.of()).id();

        withdrawals.withdraw(seller.getId(), TestUsers.PASSWORD);

        assertThat(requests.findById(waiting).orElseThrow().getStatus()).isEqualTo(RequestStatus.CLOSED);
        assertThat(contracts.findById(draft).orElseThrow().getStatus()).isEqualTo(ContractStatus.CANCELLED);
        assertThat(requests.findById(other).orElseThrow().getStatus()).isEqualTo(RequestStatus.OPEN);
    }
}
