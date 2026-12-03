package kr.ac.mjc.codemarket.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kr.ac.mjc.codemarket.support.Signatures;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.issue.service.IssueService;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.model.Quote;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteMilestone;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.QuoteRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.dto.CreatorProfile;
import kr.ac.mjc.codemarket.user.model.SellerType;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.service.WithdrawalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/** 제작자 프로필(O01): 누구나 보고, 판매자가 아니거나 탈퇴했으면 404, 회원이 쓴 소개와 주소는 안전하게 그린다. */
class CreatorPageTest extends IntegrationTestBase {

    @Autowired
    private SellerProfileRepository sellers;
    @Autowired
    private ProductRepository products;
    @Autowired
    private IssueService issueService;
    @Autowired
    private WithdrawalService withdrawals;
    @Autowired
    private OutsourcingRequestRepository requests;
    @Autowired
    private ChatRoomRepository rooms;
    @Autowired
    private QuoteRepository quotes;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private TransactionTemplate tx;

    private User seller;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        updateProfile(SellerType.INDIVIDUAL, "업무 자동화 · 데스크톱 앱 개발 8년",
                "## 이런 작업을 잘해요\n- **엑셀** 자동화\n\n<script>alert(1)</script>\n\n[위험](javascript:alert(1))",
                "https://github.com/jihun", true, 500_000L, 5_000_000L, List.of("Python", "C#"));
    }

    /** 기술 스택이 지연 로딩 컬렉션이라 트랜잭션 안에서 고친다. */
    private void updateProfile(SellerType type, String headline, String bio, String portfolioUrl, boolean outsourcing, Long priceMin,
            Long priceMax, List<String> techStack) {
        tx.executeWithoutResult(status -> sellers.findByUserId(seller.getId()).orElseThrow()
                .update(type, headline, bio, portfolioUrl, outsourcing, priceMin, priceMax, techStack));
    }

    private String path(User user) {
        return "/creators/" + user.getId();
    }

    private CreatorProfile profile(User viewer) throws Exception {
        var request = get(path(seller));
        if (viewer != null) {
            request = request.with(user(testUsers.principal(viewer)));
        }
        return (CreatorProfile) mvc.perform(request).andExpect(status().isOk()).andReturn().getModelAndView().getModel().get("creator");
    }

    /** 계약을 결제하고 하나뿐인 마일스톤을 took 뒤에 승인해 끝낸다. 진행 중으로 남기려면 took을 null로 준다. */
    private void contract(User client, Platform platform, long total, Duration took) {
        tx.executeWithoutResult(status -> {
            LocalDateTime now = LocalDateTime.now(clock);
            OutsourcingRequest request = requests.save(new OutsourcingRequest(client, seller, "의뢰인의 비공개 프로젝트", "요구사항", platform,
                    null, null, null, null));
            ChatRoom room = rooms.save(new ChatRoom(client, seller, request));
            Quote quote = quotes.save(new Quote(room, seller, total, "[]", 2, "결과물"));
            quote.accept();
            Contract contract = contracts.save(Contract.fromQuote(quote, room, request.getTitle(), "약관",
                    List.of(new QuoteMilestone("전체", "설명", total, LocalDate.now(clock)))));
            contract.agree(client.getId(), Signatures.drawn(), now);
            contract.agree(seller.getId(), Signatures.drawn(), now);
            contract.markPaid(new BigDecimal("0.10"), now);
            if (took != null) {
                Milestone milestone = contract.getMilestones().getFirst();
                milestone.deliver(now.plus(took));
                contract.approveMilestone(milestone, false, now.plus(took));
            }
        });
    }

    @Test
    void anyoneSeesTheProfileWithProductsRatingAndSafeBio() throws Exception {
        testProducts.published(seller, ProductType.EXECUTABLE, ProductCategory.AUTOMATION, "ExcelBot Pro", 29_000,
                p -> p.updateRating(new BigDecimal("4.0"), 10));
        testProducts.published(seller, ProductType.SOURCE, ProductCategory.UTILITY, "파일 정리 도우미", 12_000,
                p -> p.updateRating(new BigDecimal("5.0"), 30));
        Product hidden = testProducts.published(seller, "숨긴 상품", 9_000);
        hidden.hide();
        products.save(hidden);

        mvc.perform(get(path(seller)))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("<title>박지훈 — 제작자 프로필"),
                        containsString("업무 자동화 · 데스크톱 앱 개발 8년"),
                        containsString("개인 판매자"), containsString("status-dot"), containsString("</span>외주 가능"), containsString("가입 2026.11"),
                        containsString("#i-star"), containsString("icon icon-fill"), containsString("평점 </span>4.8"), containsString("리뷰 40개"),
                        containsString("ExcelBot Pro"), containsString("파일 정리 도우미"), not(containsString("숨긴 상품")),
                        containsString("<h2>이런 작업을 잘해요</h2>"), containsString("<strong>엑셀</strong>"),
                        containsString("&lt;script&gt;"), not(containsString("<script>alert")), not(containsString("javascript:")),
                        containsString("href=\"https://github.com/jihun\""),
                        containsString("₩500,000 ~ ₩5,000,000"),
                        containsString("<span class=\"tag\">Python</span>"),
                        containsString("data-seller-id=\"" + seller.getId() + "\""),
                        containsString("/js/review.js"),
                        not(containsString("본인인증")), not(containsString("평균 응답")),
                        not(containsString("프로필 수정")))));
    }

    @Test
    void portfolioLinkIsOnlyForWebAddressesAndEmptyProfileHasFallbacks() throws Exception {
        updateProfile(SellerType.BUSINESS, "웹 에이전시", null, "javascript:alert(document.cookie)", false, null, null, List.of());

        mvc.perform(get(path(seller)))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        not(containsString("javascript:")),
                        containsString("사업자 판매자"), containsString("외주 받지 않음"), containsString("협의"),
                        containsString("아직 소개를 쓰지 않았습니다."), containsString("지금 판매 중인 상품이 없습니다."),
                        containsString("아직 끝낸 외주가 없습니다."), containsString("아직 리뷰가 없습니다"))));
        assertThat(profile(null).portfolioUrl()).isNull();
    }

    @Test
    void nonSellersWithdrawnSellersAndUnknownIdsAreNotFound() throws Exception {
        mvc.perform(get(path(testUsers.create("buyer@example.com", "김민준")))).andExpect(status().isNotFound());
        mvc.perform(get("/creators/999999")).andExpect(status().isNotFound());
        mvc.perform(get("/creators/abc")).andExpect(status().isNotFound());

        withdrawals.withdraw(seller.getId(), TestUsers.PASSWORD);
        mvc.perform(get(path(seller))).andExpect(status().isNotFound());
    }

    @Test
    void outsourcingHistoryShowsFinishedWorkWithoutTheClientsProjectName() throws Exception {
        User client = testUsers.create("client@example.com", "김민준");
        contract(client, Platform.MOBILE, 3_800_000, Duration.ofDays(25));
        contract(client, Platform.WEB, 800_000, Duration.ofDays(3));
        contract(client, Platform.PC, 12_000_000, null);

        CreatorProfile profile = profile(null);
        assertThat(profile.completedCount()).isEqualTo(2);
        assertThat(profile.inProgressCount()).isEqualTo(1);
        assertThat(profile.history()).extracting(CreatorProfile.History::title, CreatorProfile.History::meta).containsExactly(
                tuple("모바일 앱 외주", "4주 · 300만원대 · 2026.12 완료"),
                tuple("웹 외주", "1주 · 100만원 미만 · 2026.11 완료"));
        mvc.perform(get(path(seller))).andExpect(content().string(allOf(
                containsString("2건"), containsString("진행 중 1건"), not(containsString("의뢰인의 비공개 프로젝트")))));
    }

    @Test
    void ownerSeesEditLinkAndIssueMetricsAppear() throws Exception {
        Product product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        User buyer = testIssues.buyer(product, "buyer@example.com", "김민준");
        long answered = testIssues.open(product, buyer, IssueType.BUG, "답한 이슈");
        issueService.comment(answered, seller.getId(), false, "확인했습니다.");
        testIssues.open(product, buyer, IssueType.QUESTION, "새 질문");

        mvc.perform(get(path(seller)).with(user(testUsers.principal(seller))))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("href=\"/me#settings\""),
                        containsString("답한 이슈 1 / 대상 1"),
                        containsString("width:100%"),
                        containsString("2개"))));
        assertThat(profile(buyer).own()).isFalse();
        assertThat(profile(null).issueStats().responseRate()).isEqualTo(100);
    }
}
