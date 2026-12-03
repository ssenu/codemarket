package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kr.ac.mjc.codemarket.outsourcing.dto.AgreeRequest;
import kr.ac.mjc.codemarket.support.Signatures;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.Delivery;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.DeliveryRepository;
import kr.ac.mjc.codemarket.outsourcing.service.ContractService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** 계약 화면(O04): 당사자만, 결제 전 동의와 결제 버튼, 보관 금액, 마일스톤과 납품 기록, 자동 승인까지 남은 날, 계약서 전문. */
class ContractPageTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private ContractService contractService;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private DeliveryRepository deliveries;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private JdbcTemplate jdbc;

    private User client;
    private User seller;
    private long roomId;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "이서연");
        roomId = outsourcing.requestRoom(client, seller, "미용실 예약 앱");
    }

    private String page(long contractId, User as) throws Exception {
        return mvc.perform(get("/contracts/" + contractId).with(user(testUsers.principal(as)))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void aDraftShowsTheAgreementButtonsAndTheTerms() throws Exception {
        long contractId = outsourcing.draftContract(roomId);

        String html = page(contractId, client);

        assertThat(html).contains("미용실 예약 앱", "서명 대기", "계약 서명 · 결제", "data-modal-open=\"sign-modal\"",
                        "data-contract-action=\"cancel\"", "· 서명 전", "결제 전", "1. 설계", "기한 11.30", "2. 개발", "₩600,000",
                        "href=\"/chat/" + roomId + "\"", "href=\"/creators/" + seller.getId() + "\"", "/js/contract.js", "/css/contract.css",
                        "/js/contract-sign.js", "계약서 전문 보기", "<li>계약명: 미용실 예약 앱</li>", "10% (제작자 부담)", "· 작성일 2026.11.16")
                .doesNotContain("pay-modal", "data-modal-open=\"pay-modal\"", "data-contract-action=\"agree\"");
    }

    @Test
    void aPartyWhoHasNotSignedGetsTheSignatureWindowWithTheirOwnName() throws Exception {
        long contractId = outsourcing.draftContract(roomId);

        String html = page(contractId, seller);

        assertThat(html).contains("id=\"sign-modal\"", "data-sign-name=\"이서연\"", "id=\"sign-canvas\"", "data-sign-mode=\"draw\"",
                "data-sign-mode=\"type\"", "계약서에 적힌 이름(이서연)을 그대로 입력하세요.", "data-sign-submit", "/js/contract-sign.js");
    }

    @Test
    void signaturesAppearInTheSignatureBoxes() throws Exception {
        long contractId = outsourcing.draftContract(roomId);
        contractService.agree(contractId, client.getId(), Signatures.request());

        assertThat(page(contractId, seller)).contains("aria-label=\"김민준 서명\"", "d=\"" + Signatures.PATH + "\"", "서명 2026.11.16",
                "서명 전", "id=\"sign-modal\"");

        contractService.agree(contractId, seller.getId(), new AgreeRequest(null, "이서연"));
        assertThat(page(contractId, client)).contains("d=\"" + Signatures.PATH + "\"", "class=\"signature-typed\">이서연<")
                .doesNotContain("id=\"sign-modal\"", "/js/contract-sign.js", "서명 없이 동의");
    }

    @Test
    void aContractAgreedBeforeSignaturesExistedSaysSo() throws Exception {
        long contractId = outsourcing.draftContract(roomId);
        contractService.agree(contractId, client.getId(), Signatures.request());
        jdbc.update("update contract set client_signature_type = null, client_signature = null where id = ?", contractId);

        assertThat(page(contractId, seller)).contains("서명 없이 동의(이전 방식)").doesNotContain("d=\"" + Signatures.PATH + "\"");
    }

    /** 단계 이름에 번호("1. 설계")가 붙으므로 타임라인의 점은 번호를 되풀이하지 않는다(승인한 단계만 체크 아이콘). */
    @Test
    void eachMilestoneIsNumberedOnceInItsRow() throws Exception {
        long contractId = outsourcing.draftContract(roomId);

        String html = page(contractId, client);

        assertThat(html).contains("1. 설계", "2. 개발").doesNotContain("class=\"step-dot\">1<", "class=\"step-dot\">2<");
    }

    @Test
    void onceBothAgreeOnlyTheClientIsOfferedPayment() throws Exception {
        long contractId = outsourcing.draftContract(roomId);
        contractService.agree(contractId, client.getId(), Signatures.request());
        contractService.agree(contractId, seller.getId(), Signatures.request());

        assertThat(page(contractId, client)).contains("결제 대기", "data-modal-open=\"pay-modal\"", "id=\"pay-modal\"",
                "테스트 결제입니다. 실제로 결제되지 않습니다.", "<b>₩1,000,000</b>을 결제합니다.").doesNotContain("sign-modal");
        assertThat(page(contractId, seller)).contains("data-contract-action=\"cancel\"").doesNotContain("pay-modal");
    }

    @Test
    void aStartedContractShowsWhatIsHeldAndWhatIsPaidOut() throws Exception {
        long contractId = outsourcing.startedContract(roomId);

        String html = page(contractId, seller);

        assertThat(html).contains("진행 중", "· 계약일 2026.11.16", "2026.11.16 결제 · 테스트 결제", "승인한 단계 0개", "₩1,000,000",
                        "0 / 2 단계 · 최종 납기 2026.11.30", "2026.11.16 ~ 2026.11.30", "단계마다 수정 1회 (안내)")
                .doesNotContain("계약 서명 · 결제", "data-contract-action");
    }

    @Test
    void aDeliveredStepShowsTheDeliveryAndTheDaysLeftBeforeAutoApproval() throws Exception {
        long contractId = outsourcing.startedContract(roomId);
        tx.executeWithoutResult(status -> {
            Contract contract = contracts.findById(contractId).orElseThrow();
            Milestone first = contract.getMilestones().getFirst();
            first.deliver(LocalDateTime.now(clock));
            deliveries.save(new Delivery(first, "설계 문서를 올렸습니다.\n확인 부탁드려요.", "https://example.com/plan", null));
        });
        clock.advance(Duration.ofDays(2));

        String html = page(contractId, client);

        assertThat(html).contains("마일스톤 1 승인 대기 중 · D-5", "2026년 11월 23일 (월) 오전 10:00까지 승인하거나 수정을 요청하지 않으면",
                "납품됨 · 승인 대기", "기한 11.30 · 납품 11.16", "#i-box", "<span>납품 11.16 10:00</span>", "설계 문서를 올렸습니다.\n확인 부탁드려요.",
                "href=\"https://example.com/plan\"", "rel=\"noopener noreferrer nofollow\"");
    }

    @Test
    void outsidersAndAdminsGetNotFoundAndVisitorsAreSentToLogin() throws Exception {
        long contractId = outsourcing.draftContract(roomId);

        mvc.perform(get("/contracts/" + contractId).with(user(testUsers.principal(testUsers.create("outsider@example.com", "윤서준")))))
                .andExpect(status().isNotFound());
        mvc.perform(get("/contracts/" + contractId).with(user(testUsers.principal(testUsers.createAdmin("admin@example.com", "운영자")))))
                .andExpect(status().isNotFound());
        mvc.perform(get("/contracts/" + contractId)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
    }
}
