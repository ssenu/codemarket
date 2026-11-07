package kr.ac.mjc.codemarket.order.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.ac.mjc.codemarket.market.dto.ProductOptions;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.dto.PurchaseView;
import kr.ac.mjc.codemarket.order.model.License;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.repository.LicenseRepository;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 내 정보(U01)의 구매 내역. 결제 전 주문은 보이지 않는다. */
@Service
public class MyPurchaseService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final List<OrderStatus> SHOWN = List.of(OrderStatus.PAID, OrderStatus.CONFIRMED, OrderStatus.REFUNDED);

    private final OrderRepository orders;
    private final LicenseRepository licenses;
    private final ProductVersionRepository versions;
    private final Clock clock;

    public MyPurchaseService(OrderRepository orders, LicenseRepository licenses, ProductVersionRepository versions, Clock clock) {
        this.orders = orders;
        this.licenses = licenses;
        this.versions = versions;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<PurchaseView> purchases(long buyerId) {
        List<Order> list = orders.findByBuyerIdAndStatusInOrderByIdDesc(buyerId, SHOWN);
        if (list.isEmpty()) {
            return List.of();
        }
        Map<Long, ProductVersion> latest = versions.findLatestApprovedByProductIds(list.stream().map(o -> o.getProduct().getId()).distinct().toList())
                .stream().collect(Collectors.toMap(v -> v.getProduct().getId(), Function.identity()));
        Map<Long, License> keys = licenses.findByOrderIdIn(list.stream().map(Order::getId).toList()).stream()
                .collect(Collectors.toMap(l -> l.getOrder().getId(), Function.identity()));
        LocalDateTime now = LocalDateTime.now(clock);
        return list.stream().map(order -> view(order, latest.get(order.getProduct().getId()), keys.get(order.getId()), now)).toList();
    }

    private PurchaseView view(Order order, ProductVersion latest, License license, LocalDateTime now) {
        Product product = order.getProduct();
        LicenseTier tier = order.getLicenseTier();
        boolean refunded = order.getStatus() == OrderStatus.REFUNDED;
        LocalDateTime confirmBy = order.getPaidAt().plus(PurchaseService.CONFIRM_AFTER);
        boolean refundable = order.getStatus() == OrderStatus.PAID && now.isBefore(confirmBy);
        String maskedKey = refunded || license == null || license.isRevoked() ? null : PurchaseView.mask(license.getLicenseKey());
        boolean downloadable = !refunded && latest != null;
        String thumbUrl = product.getScreenshotFileIds().isEmpty() ? null : "/files/" + product.getScreenshotFileIds().getFirst();
        return new PurchaseView(order.getId(), product.getId(), product.getTitle(), product.getStatus() == ProductStatus.PUBLISHED,
                ProductOptions.typeLabel(product.getType()), product.getType() == ProductType.EXECUTABLE, ProductOptions.keyLabel(product.getType()),
                ProductOptions.tierLabel(tier.getTier(), tier.getDeviceLimit()), product.getSeller().getNickname(), order.getAmount(),
                order.getStatus().name(), statusLabel(order.getStatus()), order.getPaidAt().format(DATE), confirmBy.format(DATE), maskedKey,
                refundable, downloadable ? latest.getId() : null, downloadable ? latest.getVersion() : null,
                latest != null && latest.getCreatedAt().isAfter(order.getPaidAt()), thumbUrl, "th-" + (product.getId() % 6 + 1),
                ProductOptions.categoryIcon(product.getCategory()));
    }

    private static String statusLabel(OrderStatus status) {
        return switch (status) {
            case PAID -> "구매 확정 전";
            case CONFIRMED -> "구매 확정";
            case REFUNDED -> "환불됨";
            case PENDING_PAYMENT -> "결제 대기";
        };
    }
}
