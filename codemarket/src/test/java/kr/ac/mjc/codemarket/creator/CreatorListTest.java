package kr.ac.mjc.codemarket.creator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import kr.ac.mjc.codemarket.creator.dto.CreatorCard;
import kr.ac.mjc.codemarket.creator.dto.CreatorListView;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.SellerType;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;

class CreatorListTest extends IntegrationTestBase {

    @Autowired
    private SellerProfileRepository sellers;
    @Autowired
    private UserRepository users;
    @Autowired
    private TransactionTemplate tx;

    private User seller(String email, String nickname, String headline, boolean available, List<String> tech) {
        User user = testUsers.createSeller(email, nickname);
        tx.executeWithoutResult(status -> {
            SellerProfile profile = sellers.findByUserId(user.getId()).orElseThrow();
            profile.update(SellerType.INDIVIDUAL, headline, "소개", null, available, null, null, tech);
        });
        return user;
    }

    private CreatorListView list(String query) throws Exception {
        MvcResult result = mvc.perform(get("/creators" + query)).andExpect(status().isOk()).andReturn();
        return (CreatorListView) result.getModelAndView().getModel().get("creators");
    }

    private static List<String> nicknames(CreatorListView view) {
        return view.creators().stream().map(CreatorCard::nickname).toList();
    }

    @Test
    void guestCanOpenCreatorList() throws Exception {
        seller("jihun@example.com", "박지훈", "업무 자동화", true, List.of("Python"));
        testUsers.create("buyer@example.com", "구매자");

        CreatorListView view = list("");

        assertThat(nicknames(view)).containsExactly("박지훈");
        CreatorCard card = view.creators().getFirst();
        assertThat(card.headline()).isEqualTo("업무 자동화");
        assertThat(card.techStack()).containsExactly("Python");
        assertThat(card.outsourcingAvailable()).isTrue();
    }

    @Test
    void withdrawnSellerIsHidden() throws Exception {
        seller("jihun@example.com", "박지훈", "업무 자동화", true, List.of("Python"));
        User gone = seller("gone@example.com", "떠난 판매자", "웹", true, List.of("Java"));
        gone.withdraw(LocalDateTime.now(clock));
        users.save(gone);

        CreatorListView view = list("");

        assertThat(nicknames(view)).containsExactly("박지훈");
        assertThat(view.total()).isEqualTo(1);
    }

    @Test
    void filtersByKeywordTechAndAvailability() throws Exception {
        seller("a@example.com", "자동화장인", "엑셀 매크로", true, List.of("Python"));
        seller("b@example.com", "웹개발자", "쇼핑몰 제작", true, List.of("Java", "Spring"));
        seller("c@example.com", "바쁜개발자", "쇼핑몰 유지보수", false, List.of("Java"));

        assertThat(nicknames(list("?q=쇼핑몰"))).containsExactlyInAnyOrder("웹개발자", "바쁜개발자");
        assertThat(nicknames(list("?q=자동화"))).containsExactly("자동화장인");
        assertThat(nicknames(list("?tech=Java"))).containsExactlyInAnyOrder("웹개발자", "바쁜개발자");
        assertThat(nicknames(list("?tech=Java&available=true"))).containsExactly("웹개발자");
        assertThat(list("").techOptions()).containsExactly("Java", "Python", "Spring");
    }

    @Test
    void emptyResultShowsMessage() throws Exception {
        seller("a@example.com", "자동화장인", "엑셀 매크로", true, List.of("Python"));

        MvcResult result = mvc.perform(get("/creators").param("q", "없는검색어")).andExpect(status().isOk()).andReturn();

        assertThat(result.getResponse().getContentAsString()).contains("조건에 맞는 제작자가 없습니다");
    }

    @Test
    void ratingIsWeightedAverageOfPublishedProductsOnly() throws Exception {
        User user = seller("a@example.com", "자동화장인", "엑셀 매크로", true, List.of("Python"));
        testProducts.published(user, ProductType.SOURCE, ProductCategory.AUTOMATION, "상품1", 10_000,
                p -> p.updateRating(new BigDecimal("4.0"), 1));
        testProducts.published(user, ProductType.SOURCE, ProductCategory.AUTOMATION, "상품2", 10_000,
                p -> p.updateRating(new BigDecimal("5.0"), 3));
        testProducts.published(user, ProductType.SOURCE, ProductCategory.AUTOMATION, "숨긴 상품", 10_000, p -> {
            p.updateRating(new BigDecimal("1.0"), 10);
            p.hide();
        });
        seller("b@example.com", "새판매자", "웹", true, List.of("Java"));

        List<CreatorCard> cards = list("").creators();

        CreatorCard rated = cards.stream().filter(c -> c.nickname().equals("자동화장인")).findFirst().orElseThrow();
        // (4.0 × 1 + 5.0 × 3) / 4 = 4.75
        assertThat(rated.ratingAvg()).isEqualByComparingTo("4.8");
        assertThat(rated.ratingCount()).isEqualTo(4);
        assertThat(rated.productCount()).isEqualTo(2);
        CreatorCard unrated = cards.stream().filter(c -> c.nickname().equals("새판매자")).findFirst().orElseThrow();
        assertThat(unrated.ratingAvg()).isNull();
    }

    @Test
    void listIsPagedBy12() throws Exception {
        for (int i = 0; i < 13; i++) {
            seller("s" + i + "@example.com", "판매자" + i, "소개", true, List.of("Python"));
        }

        CreatorListView first = list("?tech=Python");
        CreatorListView second = list("?tech=Python&page=2");

        assertThat(first.creators()).hasSize(12);
        assertThat(first.total()).isEqualTo(13);
        assertThat(first.nextUrl()).isEqualTo("/creators?tech=Python&page=2");
        assertThat(second.creators()).hasSize(1);
    }
}
