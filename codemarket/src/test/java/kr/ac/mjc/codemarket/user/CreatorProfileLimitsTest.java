package kr.ac.mjc.codemarket.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kr.ac.mjc.codemarket.support.Signatures;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import kr.ac.mjc.codemarket.market.dto.ProductCard;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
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
import kr.ac.mjc.codemarket.user.dto.CreatorProfile;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;

/** O01은 판매 상품을 판매량 순 20개, 외주 이력을 최근 20건까지만 싣는다. 탭의 수와 평균 별점은 전체로 세고, 잘린 것은 화면에 알린다. */
class CreatorProfileLimitsTest extends IntegrationTestBase {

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
    }

    private MvcResult open() throws Exception {
        return mvc.perform(get("/creators/" + seller.getId())).andExpect(status().isOk()).andReturn();
    }

    private static CreatorProfile profile(MvcResult result) {
        return (CreatorProfile) result.getModelAndView().getModel().get("creator");
    }

    private static String html(MvcResult result) throws Exception {
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    /** 판매 수가 index만큼인 공개 상품. */
    private void product(int index, BigDecimal rating, int reviews) {
        testProducts.published(seller, ProductType.SOURCE, ProductCategory.UTILITY, "상품 " + index, 10_000, p -> {
            for (int i = 0; i < index; i++) {
                p.increaseSales();
            }
            if (reviews > 0) {
                p.updateRating(rating, reviews);
            }
        });
    }

    /** 의뢰인과 count건의 외주를 끝낸다(한 단계짜리 계약을 결제하고 바로 승인). */
    private void completedContracts(int count) {
        User client = testUsers.create("client@example.com", "김민준");
        tx.executeWithoutResult(status -> {
            for (int i = 0; i < count; i++) {
                LocalDateTime now = LocalDateTime.now(clock).plusMinutes(i);
                OutsourcingRequest request = requests.save(new OutsourcingRequest(client, seller, "프로젝트 " + i, "요구사항", Platform.WEB,
                        null, null, null, null));
                ChatRoom room = rooms.save(new ChatRoom(client, seller, request));
                Quote quote = quotes.save(new Quote(room, seller, 1_000_000, "[]", 1, "결과물"));
                quote.accept();
                Contract contract = contracts.save(Contract.fromQuote(quote, room, request.getTitle(), "약관",
                        List.of(new QuoteMilestone("전체", "설명", 1_000_000, LocalDate.now(clock)))));
                contract.agree(client.getId(), Signatures.drawn(), now);
                contract.agree(seller.getId(), Signatures.drawn(), now);
                contract.markPaid(new BigDecimal("0.10"), now);
                Milestone milestone = contract.getMilestones().getFirst();
                milestone.deliver(now);
                contract.approveMilestone(milestone, false, now);
            }
        });
    }

    @Test
    void onlyTheTwentyBestSellersAppearWhileTheCountAndRatingCoverEveryProduct() throws Exception {
        product(0, new BigDecimal("1.0"), 10);
        for (int i = 1; i < 20; i++) {
            product(i, null, 0);
        }
        product(20, new BigDecimal("5.0"), 10);

        MvcResult result = open();

        CreatorProfile profile = profile(result);
        assertThat(profile.products()).hasSize(20).extracting(ProductCard::title).startsWith("상품 20").doesNotContain("상품 0");
        assertThat(profile.productCount()).isEqualTo(21);
        assertThat(profile.ratingCount()).isEqualTo(20);
        assertThat(profile.ratingAvg()).isEqualByComparingTo("3.0");
        assertThat(html(result)).contains("판매 상품 <span class=\"count\">21</span>", "판매량 순으로 20개만 보입니다.", "href=\"/market\"");
    }

    @Test
    void theHistoryShowsTheLatestTwentyAndSaysSo() throws Exception {
        completedContracts(21);

        MvcResult result = open();

        CreatorProfile profile = profile(result);
        assertThat(profile.history()).hasSize(20);
        assertThat(profile.completedCount()).isEqualTo(21);
        assertThat(html(result)).contains("외주 이력 <span class=\"count\">21</span>", "최근 20건만 보입니다.");
    }

    @Test
    void aSmallShopShowsEverythingWithoutNotes() throws Exception {
        product(1, new BigDecimal("4.0"), 2);
        completedContracts(1);

        MvcResult result = open();

        assertThat(profile(result).products()).hasSize(1);
        assertThat(profile(result).productCount()).isEqualTo(1);
        assertThat(html(result)).contains("판매 상품 <span class=\"count\">1</span>").doesNotContain("개만 보입니다.", "건만 보입니다.");
    }
}
