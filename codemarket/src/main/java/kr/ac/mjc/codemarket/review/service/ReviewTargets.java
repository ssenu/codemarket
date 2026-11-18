package kr.ac.mjc.codemarket.review.service;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.order.service.OrderQueryService;
import kr.ac.mjc.codemarket.review.repository.ReviewAuthorRepository;
import kr.ac.mjc.codemarket.review.repository.ReviewTargetRepository;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 핵심 테이블(상품, 회원)을 읽기 전용으로 찾는다. 리뷰를 쓰는 쪽은 호출한 트랜잭션에 합류한다.
 * 상품을 볼 수 있는 사람은 이슈와 같다: 공개 상품은 누구나, 숨김·심사 중인 상품은 판매자, 관리자, 산 사람만.
 * 볼 수 없는 상품은 있는지조차 알리지 않는다(404).
 */
@Component
@Transactional(readOnly = true)
public class ReviewTargets {

    private final ReviewTargetRepository products;
    private final ReviewAuthorRepository users;
    private final OrderQueryService orderQueries;

    public ReviewTargets(ReviewTargetRepository products, ReviewAuthorRepository users, OrderQueryService orderQueries) {
        this.products = products;
        this.users = users;
        this.orderQueries = orderQueries;
    }

    public Product viewableProduct(long productId, Long viewerId, boolean admin) {
        Product product = products.findProduct(productId).orElseThrow(ReviewTargets::productNotFound);
        if (!canView(product, viewerId, admin)) {
            throw productNotFound();
        }
        return product;
    }

    public User user(long userId) {
        return users.findUser(userId).orElseThrow(() -> BusinessException.notFound("회원을 찾을 수 없습니다."));
    }

    public boolean hasPurchased(long userId, long productId) {
        return orderQueries.hasPurchased(userId, productId);
    }

    private boolean canView(Product product, Long viewerId, boolean admin) {
        if (product.getStatus() == ProductStatus.PUBLISHED || admin) {
            return true;
        }
        return viewerId != null && (product.isOwnedBy(viewerId) || orderQueries.hasPurchased(viewerId, product.getId()));
    }

    private static BusinessException productNotFound() {
        return BusinessException.notFound("상품을 찾을 수 없습니다.");
    }
}
