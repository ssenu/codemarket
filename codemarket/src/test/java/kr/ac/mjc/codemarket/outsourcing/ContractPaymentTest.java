package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.payment.PaymentRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.MilestoneStatus;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.support.FakePaymentGateway.Refund;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.Races;
import kr.ac.mjc.codemarket.support.Signatures;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.model.UserStatus;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import kr.ac.mjc.codemarket.user.service.WithdrawalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 계약 서명, 결제, 취소(스펙 7.5): 양측 서명 → 결제 대기 → 의뢰인 결제 → 진행 중. 결제는 상품 결제와 같은 안전 규칙을 따른다
 * (행 잠금, 한 번만 결제, 승인 뒤 롤백이면 승인 취소). 판매자 탈퇴와 겹쳐도 둘 다 성공하지 않는다.
 */
@ExtendWith(OutputCaptureExtension.class)
class ContractPaymentTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private OutsourcingRequestRepository requests;
    @Autowired
    private UserRepository users;
    @Autowired
    private WithdrawalService withdrawals;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private JdbcTemplate jdbc;

    private User client;
    private User seller;
    private long roomId;
    private long contractId;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "이서연");
        roomId = outsourcing.requestRoom(client, seller, "미용실 예약 앱");
        contractId = outsourcing.draftContract(roomId);
    }

    private ResultActions act(User as, String action) throws Exception {
        return act(as, contractId, action);
    }

    private ResultActions act(User as, long id, String action) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/contracts/" + id + "/" + action).with(user(testUsers.principal(as))).with(csrf());
        if (action.equals("agree")) {
            request.contentType(MediaType.APPLICATION_JSON).content(Signatures.JSON);
        }
        return mvc.perform(request);
    }

    private void bothAgree(long id) throws Exception {
        act(client, id, "agree").andExpect(status().isOk());
        act(seller, id, "agree").andExpect(status().isOk());
    }

    private Contract contract(long id) {
        return contracts.findById(id).orElseThrow();
    }

    private List<String> notifications(String type) {
        return jdbc.queryForList("select concat(user_id, ' ', message, ' ', link) from notification where type = ? order by id",
                String.class, type);
    }

    private long payments() {
        return jdbc.queryForObject("select count(*) from payment where contract_id is not null", Long.class);
    }

    @Test
    void bothAgreeThenTheClientPaysAndTheFirstMilestoneStarts() throws Exception {
        act(client, "agree").andExpect(status().isOk());
        assertThat(contract(contractId).getStatus()).isEqualTo(ContractStatus.DRAFT);
        act(seller, "agree").andExpect(status().isOk());
        assertThat(contract(contractId).getStatus()).isEqualTo(ContractStatus.PENDING_PAYMENT);

        act(client, "pay").andExpect(status().isOk());

        tx.executeWithoutResult(status -> {
            Contract paid = contract(contractId);
            assertThat(paid.getStatus()).isEqualTo(ContractStatus.IN_PROGRESS);
            assertThat(paid.getFeeRate()).isEqualByComparingTo("0.10");
            assertThat(paid.getPaidAt()).isEqualTo(LocalDateTime.now(clock));
            assertThat(paid.getMilestones()).extracting(m -> m.getStatus())
                    .containsExactly(MilestoneStatus.IN_PROGRESS, MilestoneStatus.PENDING);
            assertThat(paid.heldAmount()).isEqualTo(1_000_000);
            assertThat(paid.getRequest().getStatus()).isEqualTo(RequestStatus.MATCHED);
        });
        assertThat(paymentGateway.confirms()).containsExactly(new PaymentRequest("contract-" + contractId, 1_000_000));
        assertThat(jdbc.queryForList("select concat(payer_id, ' ', amount, ' ', status) from payment where contract_id = ?", String.class,
                contractId)).containsExactly(client.getId() + " 1000000 PAID");
        assertThat(jdbc.queryForList("select body from message where room_id = ? and type = 'SYSTEM' order by id", String.class, roomId))
                .endsWith("김민준님이 계약서에 서명했습니다.",
                        "이서연님이 계약서에 서명했습니다. 양측이 서명해 의뢰인이 결제하면 계약이 시작됩니다.",
                        "결제가 끝나 계약이 시작되었습니다. 대금(₩1,000,000)은 단계를 승인할 때까지 보관됩니다.");
        String link = " /contracts/" + contractId;
        assertThat(notifications("CONTRACT_AGREED")).containsExactly(
                seller.getId() + " 김민준님이 '미용실 예약 앱' 계약서에 서명했습니다. 계약서를 확인하고 서명해 주세요." + link,
                client.getId() + " 양측이 '미용실 예약 앱' 계약서에 서명했습니다. 결제하면 계약이 시작됩니다." + link);
        assertThat(notifications("CONTRACT_PAID")).containsExactly(
                seller.getId() + " 김민준님이 '미용실 예약 앱' 계약을 결제했습니다. 첫 단계를 시작해 주세요." + link);
    }

    @Test
    void onlyTheClientPaysAndOnlyOnceBothHaveAgreed() throws Exception {
        act(client, "pay").andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("양측이 계약서에 서명해야 결제할 수 있습니다."));
        act(client, "agree").andExpect(status().isOk());
        act(client, "agree").andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("이미 서명했습니다."));
        act(seller, "agree").andExpect(status().isOk());

        act(seller, "pay").andExpect(status().isForbidden());
        act(testUsers.create("outsider@example.com", "윤서준"), "pay").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("계약을 찾을 수 없습니다."));
        act(testUsers.createAdmin("admin@example.com", "운영자"), "pay").andExpect(status().isNotFound());
        act(client, "pay").andExpect(status().isOk());
        act(client, "pay").andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("이미 결제한 계약입니다."));

        assertThat(paymentGateway.confirms()).hasSize(1);
        assertThat(payments()).isEqualTo(1);
    }

    @Test
    void eitherPartyCancelsBeforePaymentButNotAfter() throws Exception {
        act(seller, "agree").andExpect(status().isOk());
        act(client, "cancel").andExpect(status().isOk());

        assertThat(contract(contractId).getStatus()).isEqualTo(ContractStatus.CANCELLED);
        assertThat(notifications("CONTRACT_CANCELLED")).containsExactly(
                seller.getId() + " 김민준님이 '미용실 예약 앱' 계약을 취소했습니다. /contracts/" + contractId);
        act(client, "pay").andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("취소된 계약입니다."));
        act(seller, "agree").andExpect(status().isConflict());

        long started = outsourcing.startedContract(roomId);
        act(seller, started, "cancel").andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("결제 전 계약만 취소할 수 있습니다."));
        assertThat(contract(started).getStatus()).isEqualTo(ContractStatus.IN_PROGRESS);
    }

    @Test
    void paymentsSentAtTheSameMomentChargeOnce() throws Exception {
        bothAgree(contractId);

        List<Callable<Integer>> clicks = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            clicks.add(() -> act(client, "pay").andReturn().getResponse().getStatus());
        }
        List<Integer> statuses = Races.run(clicks);

        assertThat(statuses).containsOnlyOnce(200).filteredOn(s -> s != 200).containsOnly(409);
        assertThat(paymentGateway.confirms()).hasSize(1);
        assertThat(payments()).isEqualTo(1);
    }

    @Test
    void aFailureAfterTheApprovalCancelsTheCharge() throws Exception {
        paymentGateway.useTransactionId("same-tx");
        outsourcing.startedContract(outsourcing.requestRoom(client, seller, "다른 외주"));
        bothAgree(contractId);

        act(client, "pay").andExpect(status().isConflict());

        assertThat(contract(contractId).getStatus()).isEqualTo(ContractStatus.PENDING_PAYMENT);
        assertThat(paymentGateway.refunds()).containsExactly(new Refund("same-tx", 1_000_000));
        assertThat(payments()).isEqualTo(1);
    }

    @Test
    void aCompensationRefundIsLoggedWithTheKeyAndTheTransactionId(CapturedOutput output) throws Exception {
        paymentGateway.useTransactionId("logged-tx");
        outsourcing.startedContract(outsourcing.requestRoom(client, seller, "다른 외주"));
        bothAgree(contractId);

        act(client, "pay").andExpect(status().isConflict());

        assertThat(output.getAll()).contains("WARN").contains("key=contract-" + contractId).contains("tx=logged-tx").contains("amount=1000000");
        // 여기의 롤백은 유일 키 위반으로 확정된 것이라 "커밋 결과가 불확실하다"고만 적으면 안 된다.
        assertThat(output.getAll()).contains("DB rolled back (or commit outcome uncertain), refunding");
    }

    @Test
    void aFailedCompensationRefundIsLoggedAsAnError(CapturedOutput output) throws Exception {
        paymentGateway.useTransactionId("failed-tx");
        paymentGateway.failNextRefund();
        outsourcing.startedContract(outsourcing.requestRoom(client, seller, "다른 외주"));
        bothAgree(contractId);

        act(client, "pay").andExpect(status().isConflict());

        assertThat(output.getAll()).contains("ERROR").contains("refund FAILED").contains("tx=failed-tx");
    }

    @Test
    void paymentAndSellerWithdrawalNeverBothSucceed() throws Exception {
        bothAgree(contractId);

        List<Callable<String>> race = List.of(
                () -> {
                    try {
                        withdrawals.withdraw(seller.getId(), TestUsers.PASSWORD);
                        return "withdrawn";
                    } catch (BusinessException | org.springframework.dao.ConcurrencyFailureException e) {
                        return "kept";
                    }
                },
                () -> String.valueOf(act(client, "pay").andReturn().getResponse().getStatus()));
        List<String> results = Races.run(race);

        ContractStatus status = contract(contractId).getStatus();
        if (status == ContractStatus.IN_PROGRESS) {
            assertThat(results).containsExactly("kept", "200");
            assertThat(users.findById(seller.getId()).orElseThrow().getStatus()).isEqualTo(UserStatus.ACTIVE);
            assertThat(payments()).isEqualTo(1);
        } else {
            assertThat(status).isEqualTo(ContractStatus.CANCELLED);
            assertThat(results).containsExactly("withdrawn", "409");
            assertThat(payments()).isZero();
            assertThat(paymentGateway.refunds()).hasSameSizeAs(paymentGateway.confirms());
        }
    }

    @Test
    void aRequestTheClientClosedStaysClosedAfterPayment() throws Exception {
        tx.executeWithoutResult(s -> contract(contractId).getRequest().close());
        bothAgree(contractId);

        act(client, "pay").andExpect(status().isOk());

        tx.executeWithoutResult(s -> {
            OutsourcingRequest request = contract(contractId).getRequest();
            assertThat(request.getStatus()).isEqualTo(RequestStatus.CLOSED);
        });
    }
}
