package kr.ac.mjc.codemarket.market.service;

import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import org.springframework.stereotype.Component;

/**
 * 버전 승인 규칙을 한곳에 둔다. 상품이 공개되는 순간(관리자 승인, 자동 승인, 숨김 해제) 심사를 기다리던 버전이
 * 같은 시각으로 승인되어 기존 구매자에게 열린다. 호출하는 쪽의 트랜잭션 안에서 쓴다.
 */
@Component
public class ProductVersionApprover {

    private final ProductVersionRepository versions;

    public ProductVersionApprover(ProductVersionRepository versions) {
        this.versions = versions;
    }

    public void approvePendingIfPublished(Product product, LocalDateTime now) {
        if (product.getStatus() != ProductStatus.PUBLISHED) {
            return;
        }
        versions.findByProductIdAndApprovedAtIsNull(product.getId()).forEach(version -> version.approve(now));
    }
}
