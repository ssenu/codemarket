package kr.ac.mjc.codemarket.seller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.order.service.PurchaseService;
import kr.ac.mjc.codemarket.outsourcing.dto.MilestoneRequests.DeliverRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.service.MilestoneService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/** 판매자 대시보드(P01)와 정산(P03): 권한, 본인 데이터만 보이기, 정산 금액. */
class SellerPagesTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing testOutsourcing;
    @Autowired
    private MilestoneService milestoneService;
    @Autowired
    private PurchaseService purchaseService;
    @Autowired
    private ContractRepository contractRepository;
    @Autowired
    private TransactionTemplate tx;

    @Test
    void regularMemberCannotOpenSellerPages() throws Exception {
        User member = testUsers.create("member@example.com", "김민준");

        mvc.perform(get("/seller").with(user(testUsers.principal(member)))).andExpect(status().isForbidden());
        mvc.perform(get("/seller/settlements").with(user(testUsers.principal(member)))).andExpect(status().isForbidden());
    }

    @Test
    void newSellerSeesEmptyStates() throws Exception {
        User seller = testUsers.createSeller("seller@example.com", "이서연");

        mvc.perform(get("/seller").with(user(testUsers.principal(seller))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("아직 들어온 주문이 없습니다.")))
                .andExpect(content().string(containsString("답하지 않은 이슈가 없습니다.")));
        mvc.perform(get("/seller/settlements").with(user(testUsers.principal(seller))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("아직 정산할 내역이 없습니다.")));
    }

    @Test
    void dashboardShowsOnlyOwnOrdersAndIssues() throws Exception {
        User sellerA = testUsers.createSeller("a@example.com", "판매자에이");
        User sellerB = testUsers.createSeller("b@example.com", "판매자비");
        Product mine = testProducts.published(sellerA, "에이의 엑셀 매크로", 29_000);
        Product theirs = testProducts.published(sellerB, "비의 PDF 변환기", 15_000);
        User buyerA = testIssues.buyer(mine, "buyer1@example.com", "구매자일");
        testIssues.buyer(theirs, "buyer2@example.com", "구매자이");
        testIssues.open(mine, buyerA, IssueType.BUG, "에이 상품 실행 오류");
        User buyerB = testIssues.buyer(theirs, "buyer3@example.com", "구매자삼");
        testIssues.open(theirs, buyerB, IssueType.QUESTION, "비 상품 설치 문의");

        mvc.perform(get("/seller").with(user(testUsers.principal(sellerA))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("에이의 엑셀 매크로")))
                .andExpect(content().string(containsString("에이 상품 실행 오류")))
                .andExpect(content().string(containsString("₩29,000")))
                .andExpect(content().string(not(containsString("비의 PDF 변환기"))))
                .andExpect(content().string(not(containsString("비 상품 설치 문의"))))
                .andExpect(content().string(not(containsString("구매자이"))));
    }

    @Test
    void settlementAddsConfirmedOrderAndApprovedMilestone() throws Exception {
        User seller = testUsers.createSeller("seller@example.com", "이서연");
        User other = testUsers.createSeller("other@example.com", "다른판매자");
        Product product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        User buyer = testUsers.create("buyer@example.com", "김민준");
        long orderId = testIssues.pay(product, buyer);
        purchaseService.revealLicense(orderId, buyer.getId());
        // 다른 판매자의 확정 주문은 섞이지 않아야 한다.
        Product otherProduct = testProducts.published(other, "남의 상품", 99_000);
        User otherBuyer = testUsers.create("buyer2@example.com", "정하은");
        purchaseService.revealLicense(testIssues.pay(otherProduct, otherBuyer), otherBuyer.getId());

        User client = testUsers.create("client@example.com", "박지민");
        long contractId = testOutsourcing.startedContract(testOutsourcing.requestRoom(client, seller, "미용실 예약 앱"));
        List<Long> milestones = tx.execute(status -> contractRepository.findById(contractId).orElseThrow().getMilestones()
                .stream().map(Milestone::getId).toList());
        milestoneService.deliver(milestones.getFirst(), seller.getId(), new DeliverRequest("납품 설명", null, null));
        milestoneService.approve(milestones.getFirst(), client.getId());

        // 주문 29,000(수수료 15% 4,350) + 설계 단계 600,000(수수료 10% 60,000) = 매출 629,000, 수수료 64,350
        // 원천징수 (629,000 - 64,350) × 3.3% = 18,633.45 → 18,633, 지급액 546,017. 11/16 주는 11/25(수)에 지급 예정이다.
        mvc.perform(get("/seller/settlements").with(user(testUsers.principal(seller))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("₩629,000")))
                .andExpect(content().string(containsString("−₩64,350")))
                .andExpect(content().string(containsString("−₩18,633")))
                .andExpect(content().string(containsString("₩546,017")))
                .andExpect(content().string(containsString("2026-11-25(수) 지급 예정")))
                .andExpect(content().string(containsString("미용실 예약 앱")))
                .andExpect(content().string(not(containsString("남의 상품"))));

        mvc.perform(get("/seller").with(user(testUsers.principal(seller))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("정산 예정 (11/25 수)")))
                .andExpect(content().string(containsString("₩546,017")))
                .andExpect(content().string(containsString("₩629,000")));
    }
}
