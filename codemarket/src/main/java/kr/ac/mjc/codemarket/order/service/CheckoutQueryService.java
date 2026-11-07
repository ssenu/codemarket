package kr.ac.mjc.codemarket.order.service;

import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.market.dto.ProductOptions;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.dto.CheckoutView;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CheckoutQueryService {

    private final OrderRepository orders;
    private final ProductVersionRepository versions;

    public CheckoutQueryService(OrderRepository orders, ProductVersionRepository versions) {
        this.orders = orders;
        this.versions = versions;
    }

    /** 주문자 본인만 본다. 남의 주문은 있는지조차 알리지 않는다(404). */
    @Transactional(readOnly = true)
    public CheckoutView checkout(long orderId, long buyerId) {
        Order order = orders.findById(orderId)
                .filter(o -> o.isBoughtBy(buyerId))
                .orElseThrow(() -> BusinessException.notFound("주문을 찾을 수 없습니다."));
        Product product = order.getProduct();
        LicenseTier tier = order.getLicenseTier();
        String latest = versions.findByProductIdAndApprovedAtIsNotNullOrderByIdDesc(product.getId()).stream().findFirst().map(ProductVersion::getVersion).orElse(null);
        String thumbUrl = product.getScreenshotFileIds().isEmpty() ? null : "/files/" + product.getScreenshotFileIds().getFirst();
        long amount = order.getAmount();
        long vat = amount / 11;
        return new CheckoutView(order.getId(), order.getStatus().name(), product.getId(), product.getTitle(),
                ProductOptions.typeLabel(product.getType()), product.getType() == ProductType.EXECUTABLE, latest,
                product.getSeller().getNickname(), thumbUrl, "th-" + (product.getId() % 6 + 1), ProductOptions.categoryIcon(product.getCategory()),
                ProductOptions.tierLabel(tier.getTier(), tier.getDeviceLimit()), ProductOptions.tierDescription(tier.getTier(), tier.getDeviceLimit()),
                amount, amount - vat, vat, notice(buyerId, product, tier, amount));
    }

    /** 결제 API가 거절할 상황을 화면에서 먼저 알린다. */
    private String notice(long buyerId, Product product, LicenseTier tier, long amount) {
        if (orders.existsByBuyerIdAndProductIdAndStatusIn(buyerId, product.getId(), List.of(OrderStatus.PAID, OrderStatus.CONFIRMED))) {
            return "이미 구매한 상품입니다. 내 정보에서 내려받을 수 있습니다.";
        }
        if (product.getStatus() != ProductStatus.PUBLISHED) {
            return "지금은 판매하지 않는 상품입니다.";
        }
        if (!tier.isActive()) {
            return "판매를 멈춘 라이선스입니다. 상품 페이지에서 다시 골라 주세요.";
        }
        if (tier.getPrice() != amount) {
            return "가격이 바뀌었습니다. 상품 페이지에서 다시 구매해 주세요.";
        }
        return null;
    }
}
