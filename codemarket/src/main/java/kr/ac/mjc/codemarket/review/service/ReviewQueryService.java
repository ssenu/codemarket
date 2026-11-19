package kr.ac.mjc.codemarket.review.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.order.service.OrderQueryService;
import kr.ac.mjc.codemarket.review.dto.ReviewList;
import kr.ac.mjc.codemarket.review.dto.ReviewView;
import kr.ac.mjc.codemarket.review.model.Review;
import kr.ac.mjc.codemarket.review.repository.ReviewRepository;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 리뷰 탭(M02 상품 상세, O01 제작자 프로필)에 보낼 목록과 요약. 조회는 누구나 한다. */
@Service
@Transactional(readOnly = true)
public class ReviewQueryService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final ReviewRepository reviews;
    private final ReviewTargets targets;
    private final OrderQueryService orderQueries;

    public ReviewQueryService(ReviewRepository reviews, ReviewTargets targets, OrderQueryService orderQueries) {
        this.reviews = reviews;
        this.targets = targets;
        this.orderQueries = orderQueries;
    }

    public ReviewList forProduct(long productId, UserPrincipal viewer) {
        Long viewerId = viewer == null ? null : viewer.getId();
        Product product = targets.viewableProduct(productId, viewerId, viewer != null && viewer.isAdmin());
        List<Review> list = reviews.findByProduct(productId);
        Set<Long> verified = orderQueries.purchasedAmong(productId, authorIds(list));

        boolean canWrite = viewerId != null && !product.isOwnedBy(viewerId)
                && list.stream().noneMatch(r -> r.isWrittenBy(viewerId))
                && targets.hasPurchased(viewerId, productId);
        return summarize(list.stream().map(r -> view(r, verified, viewerId)).toList(), canWrite, viewer != null);
    }

    /** 판매자의 공개 상품에 달린 리뷰를 모은다. {@code sellerId}는 회원 id(users.id)로, /creators/{userId}와 같다. */
    public ReviewList forSeller(long sellerId, UserPrincipal viewer) {
        Long viewerId = viewer == null ? null : viewer.getId();
        List<Review> list = reviews.findBySeller(sellerId, ProductStatus.PUBLISHED);

        // 구매 인증 표시는 상품마다 한 번에 조회한다.
        Map<Long, List<Review>> byProduct = list.stream().collect(Collectors.groupingBy(r -> r.getProduct().getId()));
        Set<Long> verifiedReviews = new HashSet<>();
        byProduct.forEach((productId, group) -> {
            Set<Long> buyers = orderQueries.purchasedAmong(productId, authorIds(group));
            group.stream().filter(r -> buyers.contains(r.getAuthor().getId())).forEach(r -> verifiedReviews.add(r.getId()));
        });

        List<ReviewView> views = list.stream()
                .map(r -> view(r, verifiedReviews.contains(r.getId()) ? Set.of(r.getAuthor().getId()) : Set.of(), viewerId))
                .toList();
        return summarize(views, false, viewer != null);
    }

    /** 리뷰 하나를 화면용으로 바꾼다. 작성·수정·답글 API의 응답에도 쓴다. */
    public ReviewView view(Review review, Set<Long> verifiedAuthors, Long viewerId) {
        Product product = review.getProduct();
        User author = review.getAuthor();
        boolean mine = viewerId != null && review.isWrittenBy(viewerId);
        boolean seller = viewerId != null && product.isOwnedBy(viewerId);
        return new ReviewView(
                review.getId(),
                product.getId(),
                product.getTitle(),
                maskName(author),
                review.getRating(),
                review.getBody(),
                review.getCreatedAt() == null ? null : review.getCreatedAt().format(DATE),
                review.getEditedAt() != null,
                verifiedAuthors.contains(author.getId()),
                mine,
                product.getSeller().getNickname(),
                review.getSellerReply(),
                review.getSellerRepliedAt() == null ? null : review.getSellerRepliedAt().format(DATE),
                seller && review.getSellerReply() == null);
    }

    /** 닉네임은 첫 글자만 보인다. 탈퇴한 회원은 그대로 "탈퇴한 회원"이다. */
    static String maskName(User author) {
        String nickname = author.getNickname();
        if (!author.isActive() || nickname == null || nickname.isEmpty()) {
            return User.WITHDRAWN_NICKNAME;
        }
        return nickname.substring(0, nickname.offsetByCodePoints(0, 1)) + "**";
    }

    private static ReviewList summarize(List<ReviewView> views, boolean canWrite, boolean loggedIn) {
        List<Integer> distribution = new ArrayList<>(List.of(0, 0, 0, 0, 0));
        int sum = 0;
        for (ReviewView v : views) {
            distribution.set(Review.MAX_RATING - v.rating(), distribution.get(Review.MAX_RATING - v.rating()) + 1);
            sum += v.rating();
        }
        BigDecimal average = views.isEmpty() ? BigDecimal.ZERO
                : BigDecimal.valueOf(sum).divide(BigDecimal.valueOf(views.size()), 1, RoundingMode.HALF_UP);
        return new ReviewList(average, views.size(), distribution, views, canWrite, loggedIn);
    }

    private static Collection<Long> authorIds(List<Review> list) {
        return list.stream().map(r -> r.getAuthor().getId()).collect(Collectors.toSet());
    }
}
