package kr.ac.mjc.codemarket.market.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 관리자 심사와 평점 갱신. 팀원이 호출한다. 판매자의 등록, 수정, 심사 요청, 숨기기는 SellerProductService가 맡는다. */
@Service
public class ProductService {

    private final ProductRepository products;
    private final NotificationService notifications;
    private final ProductVersionApprover versionApprover;
    private final Clock clock;

    public ProductService(ProductRepository products, NotificationService notifications, ProductVersionApprover versionApprover,
            Clock clock) {
        this.products = products;
        this.notifications = notifications;
        this.versionApprover = versionApprover;
        this.clock = clock;
    }

    /** 관리자 승인. 팀원 3이 호출한다. */
    @Transactional
    public void approve(long productId) {
        Product product = get(productId);
        LocalDateTime now = LocalDateTime.now(clock);
        product.approve(now);
        // 심사를 기다리던 새 버전이 이 순간 기존 구매자에게 열린다.
        versionApprover.approvePendingIfPublished(product, now);
        notifications.notify(product.getSeller().getId(), NotificationType.PRODUCT_APPROVED,
                "'%s' 상품이 승인되어 공개되었습니다.".formatted(product.getTitle()), "/products/" + productId);
    }

    /** 관리자 반려. 팀원 3이 호출한다. */
    @Transactional
    public void reject(long productId, String reason) {
        Product product = get(productId);
        product.reject(reason);
        notifications.notify(product.getSeller().getId(), NotificationType.PRODUCT_REJECTED,
                "'%s' 상품이 반려되었습니다. 사유를 확인해 주세요.".formatted(product.getTitle()), "/seller/products/" + productId + "/edit");
    }

    /** 리뷰가 바뀌면 호출한다. 평균은 소수 첫째 자리로 반올림한다. 팀원 1이 호출한다. */
    @Transactional
    public void updateRating(long productId, BigDecimal average, int count) {
        if (average == null) {
            throw BusinessException.badRequest("평점 값이 올바르지 않습니다.");
        }
        get(productId).updateRating(average.setScale(1, RoundingMode.HALF_UP), count);
    }

    private Product get(long productId) {
        return products.findById(productId).orElseThrow(() -> BusinessException.notFound("상품을 찾을 수 없습니다."));
    }
}
