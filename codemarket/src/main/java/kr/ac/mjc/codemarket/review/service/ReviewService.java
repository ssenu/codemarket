package kr.ac.mjc.codemarket.review.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Set;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.service.ProductService;
import kr.ac.mjc.codemarket.review.dto.ReplyRequest;
import kr.ac.mjc.codemarket.review.dto.ReviewRequest;
import kr.ac.mjc.codemarket.review.dto.ReviewView;
import kr.ac.mjc.codemarket.review.model.Review;
import kr.ac.mjc.codemarket.review.repository.ReviewRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 리뷰 작성, 수정, 삭제와 판매자 답글(스펙 7.11).
 * 리뷰가 바뀌면 review 테이블로 평균과 개수를 다시 세어 ProductService.updateRating에 넘긴다.
 * 핵심 테이블은 직접 바꾸지 않는다.
 */
@Service
@Transactional
public class ReviewService {

    private final ReviewRepository reviews;
    private final ReviewTargets targets;
    private final ReviewQueryService queries;
    private final ProductService productService;
    private final Clock clock;

    public ReviewService(ReviewRepository reviews, ReviewTargets targets, ReviewQueryService queries,
            ProductService productService, Clock clock) {
        this.reviews = reviews;
        this.targets = targets;
        this.queries = queries;
        this.productService = productService;
        this.clock = clock;
    }

    /** 결제했고 환불하지 않은 구매자만, 상품마다 하나씩 쓴다. */
    public ReviewView create(long productId, long userId, ReviewRequest request) {
        Product product = targets.viewableProduct(productId, userId, false);
        if (!targets.hasPurchased(userId, productId)) {
            throw BusinessException.forbidden("구매한 회원만 리뷰를 쓸 수 있습니다.");
        }
        if (reviews.existsByProductIdAndAuthorId(productId, userId)) {
            throw alreadyWritten();
        }
        Review review;
        try {
            review = reviews.saveAndFlush(new Review(product, targets.user(userId), request.rating(), request.body().strip()));
        } catch (DataIntegrityViolationException e) {
            // 같은 사람이 동시에 두 번 보낸 경우. 유일 키가 하나만 남긴다.
            throw alreadyWritten();
        }
        refreshRating(productId);
        return queries.view(review, Set.of(userId), userId);
    }

    /** 작성자만 고친다. */
    public ReviewView update(long reviewId, long userId, ReviewRequest request) {
        Review review = ownReview(reviewId, userId);
        review.update(request.rating(), request.body().strip(), now());
        reviews.flush();
        refreshRating(review.getProduct().getId());
        return queries.view(review, verified(review), userId);
    }

    /** 작성자만 지운다. */
    public void delete(long reviewId, long userId) {
        Review review = ownReview(reviewId, userId);
        long productId = review.getProduct().getId();
        reviews.delete(review);
        reviews.flush();
        refreshRating(productId);
    }

    /** 그 상품의 판매자만, 리뷰마다 답글 하나를 단다. */
    public ReviewView reply(long reviewId, long userId, ReplyRequest request) {
        Review review = reviews.findWithProductById(reviewId).orElseThrow(ReviewService::reviewNotFound);
        if (!review.getProduct().isOwnedBy(userId)) {
            throw BusinessException.forbidden("이 상품의 판매자만 답글을 쓸 수 있습니다.");
        }
        review.reply(request.body().strip(), now());
        return queries.view(review, verified(review), userId);
    }

    private Review ownReview(long reviewId, long userId) {
        Review review = reviews.findWithProductById(reviewId).orElseThrow(ReviewService::reviewNotFound);
        if (!review.isWrittenBy(userId)) {
            throw BusinessException.forbidden("내가 쓴 리뷰만 고치거나 지울 수 있습니다.");
        }
        return review;
    }

    private void refreshRating(long productId) {
        ReviewRepository.RatingStats stats = reviews.stats(productId);
        BigDecimal average = stats.getAverage() == null ? BigDecimal.ZERO : BigDecimal.valueOf(stats.getAverage());
        productService.updateRating(productId, average, (int) stats.getCount());
    }

    private Set<Long> verified(Review review) {
        long authorId = review.getAuthor().getId();
        return targets.hasPurchased(authorId, review.getProduct().getId()) ? Set.of(authorId) : Set.of();
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    private static BusinessException alreadyWritten() {
        return BusinessException.conflict("이 상품에는 이미 리뷰를 썼습니다. 내 리뷰를 고쳐 주세요.");
    }

    private static BusinessException reviewNotFound() {
        return BusinessException.notFound("리뷰를 찾을 수 없습니다.");
    }
}
