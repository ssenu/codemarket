package kr.ac.mjc.codemarket.review.dev;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.service.ProductService;
import kr.ac.mjc.codemarket.order.service.OrderQueryService;
import kr.ac.mjc.codemarket.review.model.Review;
import kr.ac.mjc.codemarket.review.repository.ReviewAuthorRepository;
import kr.ac.mjc.codemarket.review.repository.ReviewRepository;
import kr.ac.mjc.codemarket.review.repository.ReviewTargetRepository;
import kr.ac.mjc.codemarket.user.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * dev 프로필의 샘플 리뷰(팀원 1). 시연에서 리뷰 탭의 요약, 구매 인증, 판매자 답글이 보이게 한다.
 *
 * <ul>
 *   <li>리뷰 규칙을 샘플도 지킨다: 샘플 데이터(DevDataLoader)에서 실제로 결제한 조합(김민준의 ExcelBot Pro, Next.js 쇼핑몰 스타터)에만 쓴다.
 *       구매 기록이 없으면 건너뛴다. 리뷰를 늘리려고 주문을 새로 만들지 않는다(판매 수, 정산, 알림 샘플이 바뀐다).</li>
 *   <li>샘플 상품에는 지어낸 평점이 없다. 리뷰를 넣은 상품은 ReviewService와 같은 방식으로 review 테이블에서 평균과 개수를 세어
 *       ProductService.updateRating을 부른다. 그래서 상품 화면의 별점과 리뷰 탭의 숫자가 처음부터 같다.</li>
 *   <li>DevDataLoader(ApplicationRunner)가 끝난 뒤에 돌도록 ApplicationReadyEvent에서 실행한다. review 테이블이 비어 있을 때만 넣는다.</li>
 * </ul>
 */
@Component
@Profile("dev")
public class DevReviewLoader {

    private static final Logger log = LoggerFactory.getLogger(DevReviewLoader.class);

    private final ReviewRepository reviews;
    private final ReviewTargetRepository products;
    private final ReviewAuthorRepository users;
    private final OrderQueryService orderQueries;
    private final ProductService productService;
    private final Clock clock;

    public DevReviewLoader(ReviewRepository reviews, ReviewTargetRepository products, ReviewAuthorRepository users,
            OrderQueryService orderQueries, ProductService productService, Clock clock) {
        this.reviews = reviews;
        this.products = products;
        this.users = users;
        this.orderQueries = orderQueries;
        this.productService = productService;
        this.clock = clock;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void load() {
        if (reviews.count() > 0) {
            return;
        }
        Optional<User> minjun = users.findByEmail("minjun@example.com");
        if (minjun.isEmpty()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now(clock);
        int added = 0;

        Review excel = write(minjun.get(), "ExcelBot Pro", 5,
                "매달 30개 지점 매출 파일 합치는 데 반나절 걸리던 걸 5분으로 줄였어요. 녹화 기능이 정말 직관적입니다.");
        if (excel != null) {
            excel.reply("좋은 리뷰 감사합니다! 다음 버전에 지점별 자동 분류 기능도 추가할 예정이에요.", now);
            added++;
        }
        // 답글이 없는 리뷰도 하나 둔다. 시연에서 판매자(이서연)가 직접 답글을 달아 볼 수 있다.
        if (write(minjun.get(), "Next.js 쇼핑몰 스타터", 4,
                "결제 연동까지 되어 있어서 바로 시작할 수 있었어요. 관리자 화면 설명이 조금 더 자세하면 좋겠습니다.") != null) {
            added++;
        }
        if (added > 0) {
            log.info("개발용 샘플 리뷰 {}개를 넣었습니다.", added);
        }
    }

    /** 그 상품을 실제로 산 경우에만 리뷰를 저장한다. 없으면 null. */
    private Review write(User buyer, String productTitle, int rating, String body) {
        List<Product> found = products.findByTitle(productTitle);
        if (found.isEmpty() || !orderQueries.hasPurchased(buyer.getId(), found.getFirst().getId())) {
            return null;
        }
        Review review = reviews.saveAndFlush(new Review(found.getFirst(), buyer, rating, body));
        refreshRating(found.getFirst().getId());
        return review;
    }

    /** ReviewService.refreshRating과 같다. 상품의 평점은 review 테이블 기준으로만 정한다. */
    private void refreshRating(long productId) {
        ReviewRepository.RatingStats stats = reviews.stats(productId);
        BigDecimal average = stats.getAverage() == null ? BigDecimal.ZERO : BigDecimal.valueOf(stats.getAverage());
        productService.updateRating(productId, average, (int) stats.getCount());
    }
}
