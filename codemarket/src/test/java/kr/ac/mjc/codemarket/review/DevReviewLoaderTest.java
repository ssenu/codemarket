package kr.ac.mjc.codemarket.review;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.service.ProductService;
import kr.ac.mjc.codemarket.order.service.OrderQueryService;
import kr.ac.mjc.codemarket.review.dev.DevReviewLoader;
import kr.ac.mjc.codemarket.review.model.Review;
import kr.ac.mjc.codemarket.review.repository.ReviewAuthorRepository;
import kr.ac.mjc.codemarket.review.repository.ReviewRepository;
import kr.ac.mjc.codemarket.review.repository.ReviewTargetRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/** dev 샘플 리뷰는 실제로 결제한 조합에만, review 테이블이 비어 있을 때 한 번만 들어간다. 넣은 상품의 평점은 리뷰 기준으로 다시 센다. */
class DevReviewLoaderTest extends IntegrationTestBase {

    @Autowired
    private ReviewRepository reviews;
    @Autowired
    private ReviewTargetRepository products;
    @Autowired
    private ReviewAuthorRepository users;
    @Autowired
    private OrderQueryService orderQueries;
    @Autowired
    private ProductService productService;
    @Autowired
    private ProductRepository productRows;
    @Autowired
    private TransactionTemplate tx;

    private DevReviewLoader loader;

    @BeforeEach
    void setUp() {
        // 테스트는 dev 프로필이 아니라 빈이 없으므로 직접 만든다. load()는 트랜잭션 안에서 부른다.
        loader = new DevReviewLoader(reviews, products, users, orderQueries, productService, clock);
    }

    private void load() {
        tx.executeWithoutResult(status -> loader.load());
    }

    @Test
    void addsReviewsOnlyForPurchasedSampleProductsOnce() {
        User jihun = testUsers.createSeller("jihun@example.com", "박지훈");
        User seoyeon = testUsers.createSeller("seoyeon@example.com", "이서연");
        Product excel = testProducts.published(jihun, "ExcelBot Pro", 29_000);
        testProducts.published(seoyeon, "Next.js 쇼핑몰 스타터", 89_000);
        // 김민준은 ExcelBot Pro만 샀다. 사지 않은 쇼핑몰 스타터에는 리뷰가 생기지 않아야 한다.
        User minjun = testIssues.buyer(excel, "minjun@example.com", "김민준");

        load();
        load();

        List<Review> all = tx.execute(status -> reviews.findByProduct(excel.getId()));
        assertThat(reviews.count()).isEqualTo(1);
        assertThat(all).singleElement().satisfies(r -> {
            assertThat(r.getRating()).isEqualTo(5);
            assertThat(r.getSellerReply()).isNotBlank();
        });
        assertThat(reviews.existsByProductIdAndAuthorId(excel.getId(), minjun.getId())).isTrue();
        // 상품의 별점은 리뷰 탭과 같은 숫자다.
        Product saved = productRows.findById(excel.getId()).orElseThrow();
        assertThat(saved.getRatingCount()).isEqualTo(1);
        assertThat(saved.getRatingAvg()).isEqualByComparingTo(new BigDecimal("5.0"));
    }

    @Test
    void doesNothingWithoutSampleAccounts() {
        load();
        assertThat(reviews.count()).isZero();
    }
}
