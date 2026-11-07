package kr.ac.mjc.codemarket.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.util.List;
import kr.ac.mjc.codemarket.ai.dto.Recommendations;
import kr.ac.mjc.codemarket.ai.dto.Recommendations.CreatorPick;
import kr.ac.mjc.codemarket.ai.dto.Recommendations.ProductPick;
import kr.ac.mjc.codemarket.ai.service.AiRecommendationService;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.SellerType;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.service.WithdrawalService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/** AI 견적의 추천 상품과 제작자(스펙 7.4, 6.4): 카테고리·태그 일치, 평점순, 3개, 탈퇴·외주 불가 판매자 제외. */
class AiRecommendationTest extends IntegrationTestBase {

    @Autowired
    private AiRecommendationService recommendations;
    @Autowired
    private SellerProfileRepository sellers;
    @Autowired
    private WithdrawalService withdrawals;
    @Autowired
    private TransactionTemplate tx;

    /** 공개 상품. tech가 기술 스택, rating과 count가 평점이다. */
    private Product product(User seller, ProductCategory category, String title, List<String> tech, String rating, int count) {
        return testProducts.published(seller, ProductType.SOURCE, category, title, 10_000, p -> {
            p.updateDetails(category, title, title + " 요약", title + " 소개", null, List.of(), List.of("Windows"), tech);
            p.updateRating(new BigDecimal(rating), count);
        });
    }

    private User seller(String email, String nickname, boolean outsourcing, List<String> tech) {
        User seller = testUsers.createSeller(email, nickname);
        tx.executeWithoutResult(status -> sellers.findByUserId(seller.getId()).orElseThrow()
                .update(SellerType.INDIVIDUAL, nickname + " 한 줄 소개", "소개", null, outsourcing, null, null, tech));
        return seller;
    }

    @Test
    void productsWithTheSameCategoryOrASharedTagComeByRatingThreeAtMost() {
        User seller = seller("seller@example.com", "박지훈", true, List.of("Python"));
        product(seller, ProductCategory.MOBILE, "모바일 4.9", List.of("Python"), "4.9", 10);
        product(seller, ProductCategory.WEB_TEMPLATE, "Flutter 템플릿 4.5", List.of("Flutter", "Dart"), "4.5", 20);
        product(seller, ProductCategory.MOBILE, "모바일 4.0", List.of("Kotlin"), "4.0", 5);
        product(seller, ProductCategory.MOBILE, "모바일 3.0", List.of(), "3.0", 5);
        product(seller, ProductCategory.AUTOMATION, "관계없는 5.0", List.of("Python"), "5.0", 99);
        testProducts.published(seller, ProductType.SOURCE, ProductCategory.MOBILE, "숨긴 모바일 5.0", 10_000, p -> {
            p.updateRating(new BigDecimal("5.0"), 50);
            p.hide();
        });

        List<ProductPick> picks = recommendations.recommend(ProductCategory.MOBILE, List.of("flutter"), null).products();

        assertThat(picks).extracting(p -> p.card().title(), ProductPick::reason).containsExactly(
                tuple("모바일 4.9", "카테고리 일치: 모바일"),
                tuple("Flutter 템플릿 4.5", "태그 일치: Flutter"),
                tuple("모바일 4.0", "카테고리 일치: 모바일"));
    }

    @Test
    void withoutTagsProductsAreChosenByCategoryAlone() {
        User seller = seller("seller@example.com", "박지훈", true, List.of());
        product(seller, ProductCategory.GAME, "퍼즐 게임", List.of("Unity"), "4.2", 3);
        product(seller, ProductCategory.MOBILE, "모바일 앱", List.of("Unity"), "4.9", 3);

        Recommendations result = recommendations.recommend(ProductCategory.GAME, List.of(), null);

        assertThat(result.products()).extracting(p -> p.card().title(), ProductPick::reason)
                .containsExactly(tuple("퍼즐 게임", "카테고리 일치: 게임"));
        assertThat(recommendations.recommend(ProductCategory.PLUGIN, List.of("Rust"), null).products()).isEmpty();
    }

    @Test
    void creatorsShareATagTakeOutsourcingAndComeByRatingThenTheCategoryFillsTheRest() {
        User fourEight = seller("a@example.com", "가영", true, List.of("Flutter", "Firebase"));
        product(fourEight, ProductCategory.UTILITY, "가영 상품", List.of(), "4.8", 10);
        User fourNine = seller("b@example.com", "나영", true, List.of("flutter"));
        product(fourNine, ProductCategory.UTILITY, "나영 상품", List.of(), "4.9", 10);
        User noReviews = seller("c@example.com", "다영", true, List.of("Flutter"));
        User notTakingWork = seller("d@example.com", "라영", false, List.of("Flutter"));
        product(notTakingWork, ProductCategory.MOBILE, "라영 상품", List.of(), "5.0", 10);
        User withdrawn = seller("e@example.com", "마영", true, List.of("Flutter"));
        withdrawals.withdraw(withdrawn.getId(), TestUsers.PASSWORD);
        User otherTech = seller("f@example.com", "바영", true, List.of("React"));
        product(otherTech, ProductCategory.MOBILE, "바영 모바일", List.of(), "4.1", 3);

        List<CreatorPick> tagged = recommendations.recommend(ProductCategory.MOBILE, List.of("Flutter"), null).creators();

        assertThat(tagged).extracting(c -> c.card().nickname(), CreatorPick::reason).containsExactly(
                tuple("나영", "태그 일치: flutter"),
                tuple("가영", "태그 일치: Flutter"),
                tuple("다영", "태그 일치: Flutter"));
        assertThat(tagged.get(0).card().ratingAvg()).isEqualByComparingTo("4.9");
        assertThat(tagged.get(2).card().ratingAvg()).isNull();

        List<CreatorPick> filled = recommendations.recommend(ProductCategory.MOBILE, List.of("Firebase"), null).creators();

        assertThat(filled).extracting(c -> c.card().nickname(), CreatorPick::reason).containsExactly(
                tuple("가영", "태그 일치: Firebase"),
                tuple("바영", "카테고리 일치: 모바일"));
    }

    @Test
    void theViewerIsNotRecommendedToThemselves() {
        User me = seller("me@example.com", "나", true, List.of("Flutter"));
        User other = seller("other@example.com", "남", true, List.of("Flutter"));
        product(me, ProductCategory.MOBILE, "내 모바일", List.of(), "4.9", 10);

        List<CreatorPick> picks = recommendations.recommend(ProductCategory.MOBILE, List.of("Flutter"), me.getId()).creators();

        assertThat(picks).extracting(c -> c.card().userId()).containsExactly(other.getId());
        assertThat(recommendations.recommend(ProductCategory.MOBILE, List.of("Flutter"), null).creators()).hasSize(2);
    }
}
