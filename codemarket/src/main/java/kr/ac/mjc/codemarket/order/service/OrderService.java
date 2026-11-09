package kr.ac.mjc.codemarket.order.service;

import java.sql.Connection;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.payment.PaymentCompensation;
import kr.ac.mjc.codemarket.common.payment.PaymentGateway;
import kr.ac.mjc.codemarket.common.payment.PaymentRequest;
import kr.ac.mjc.codemarket.common.payment.PaymentResult;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.order.model.License;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.model.Payment;
import kr.ac.mjc.codemarket.order.repository.LicenseRepository;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.order.repository.PaymentRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** 주문 생성과 모의 결제(스펙 7.2의 1, 2단계). */
@Service
public class OrderService {

    public static final String ALREADY_BOUGHT = "이미 구매한 상품입니다. 내 정보에서 내려받을 수 있습니다.";

    public static final String FREE_USES_CLAIM = "무료 라이선스는 결제 없이 '무료로 받기'로 받을 수 있습니다.";

    private static final List<OrderStatus> PURCHASED = List.of(OrderStatus.PAID, OrderStatus.CONFIRMED);

    private final OrderRepository orders;
    private final LicenseTierRepository tiers;
    private final ProductRepository products;
    private final PaymentRepository payments;
    private final LicenseRepository licenses;
    private final LicenseKeyGenerator licenseKeys;
    private final PaymentGateway gateway;
    private final PaymentCompensation compensation;
    private final NotificationService notifications;
    private final UserRepository users;
    private final AppProperties properties;
    private final Clock clock;

    public OrderService(OrderRepository orders, LicenseTierRepository tiers, ProductRepository products, PaymentRepository payments,
            LicenseRepository licenses, LicenseKeyGenerator licenseKeys, PaymentGateway gateway, PaymentCompensation compensation,
            NotificationService notifications, UserRepository users, AppProperties properties, Clock clock) {
        this.orders = orders;
        this.tiers = tiers;
        this.products = products;
        this.payments = payments;
        this.licenses = licenses;
        this.licenseKeys = licenseKeys;
        this.gateway = gateway;
        this.compensation = compensation;
        this.notifications = notifications;
        this.users = users;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * 결제 전 주문을 만든다. 같은 등급의 결제 전 주문이 있고 가격이 그대로면 그 주문을 다시 쓴다.
     * 가격이 바뀌었으면 새 주문을 만든다. 결제하지 않은 옛 주문은 그대로 두어도 해가 없다.
     */
    @Transactional
    public long create(long buyerId, long licenseTierId) {
        LicenseTier tier = tiers.findById(licenseTierId).orElseThrow(() -> BusinessException.notFound("라이선스를 찾을 수 없습니다."));
        Product product = tier.getProduct();
        if (product.getStatus() != ProductStatus.PUBLISHED && !product.isOwnedBy(buyerId)) {
            throw BusinessException.notFound("상품을 찾을 수 없습니다.");
        }
        if (tier.isFree()) {
            throw BusinessException.badRequest(FREE_USES_CLAIM);
        }
        if (orders.existsByBuyerIdAndProductIdAndStatusIn(buyerId, product.getId(), PURCHASED)) {
            throw BusinessException.conflict(ALREADY_BOUGHT);
        }
        Optional<Order> pending = orders.findFirstByBuyerIdAndLicenseTierIdAndStatusOrderByIdDesc(buyerId, licenseTierId, OrderStatus.PENDING_PAYMENT);
        if (pending.isPresent() && tier.isActive() && pending.get().getAmount() == tier.getPrice()) {
            return pending.get().getId();
        }
        // 본인 상품(403)과 판매를 멈춘 등급(409)은 Order가 거절한다. 공개되지 않은 상품은 위에서 이미 404로 걸러진다.
        return orders.save(new Order(users.getReferenceById(buyerId), tier)).getId();
    }

    /**
     * 환불 제한 고지에 동의한 시각을 남기고 결제한다. 수수료율 저장, 라이선스 발급, 판매 수 증가를 한 트랜잭션에서 한다.
     * 주문 행을 잠가 같은 주문을 두 번 결제하지 않는다.
     * READ COMMITTED로 실행한다. 아래 '이미 구매했는지' 확인이 잠금 없는 일반 조회인데도, 상품 행 UPDATE를 기다린 뒤에는
     * 매번 새 스냅샷을 읽어 먼저 커밋된 다른 결제의 PAID 주문을 보기 때문이다(REPEATABLE READ는 첫 읽기 시점 스냅샷을 계속 쓴다).
     * 바깥 트랜잭션에 합류하면 이 격리 수준이 적용되지 않아 같은 구매자의 이중 결제를 놓칠 수 있으므로, 호출하는 쪽은 트랜잭션 밖에서 불러야 한다.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void pay(long orderId, long buyerId, boolean refundPolicyAgreed) {
        Integer isolation = TransactionSynchronizationManager.getCurrentTransactionIsolationLevel();
        if (isolation == null || isolation != Connection.TRANSACTION_READ_COMMITTED) {
            throw new IllegalStateException("OrderService.pay must start its own READ COMMITTED transaction");
        }
        if (!refundPolicyAgreed) {
            throw BusinessException.badRequest("환불 안내에 동의해 주세요.");
        }
        Order order = orders.findWithLockById(orderId)
                .filter(o -> o.isBoughtBy(buyerId))
                .orElseThrow(() -> BusinessException.notFound("주문을 찾을 수 없습니다."));
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw BusinessException.conflict(order.getStatus() == OrderStatus.REFUNDED
                    ? "환불된 주문입니다. 다시 구매하려면 상품 화면에서 주문해 주세요."
                    : "이미 결제한 주문입니다.");
        }
        // 결제 전 주문을 다시 쓸 때도 등급과 가격을 다시 확인한다.
        LicenseTier tier = order.getLicenseTier();
        if (!tier.isActive()) {
            throw BusinessException.conflict("판매를 멈춘 라이선스입니다. 상품 페이지에서 다시 골라 주세요.");
        }
        if (tier.getPrice() != order.getAmount()) {
            throw BusinessException.conflict("가격이 바뀌었습니다. 상품 페이지에서 다시 구매해 주세요.");
        }
        Product product = order.getProduct();
        // 공개 상품일 때만 판매 수가 오른다. 탈퇴로 숨겨졌거나 재심사 중이면 0행이고 결제하지 않는다.
        if (products.increaseSalesIfPublished(product.getId()) == 0) {
            throw BusinessException.conflict("지금은 판매하지 않는 상품입니다.");
        }
        // 위 UPDATE가 상품 행의 X 잠금을 잡았으므로 같은 상품의 결제는 여기서 줄을 선다. 반드시 UPDATE '뒤'에 확인해야 한다.
        // 기다린 뒤 READ COMMITTED의 새 스냅샷으로 읽으므로 앞선 결제가 커밋한 PAID 주문을 놓치지 않는다.
        // 일부러 잠금 읽기를 쓰지 않는다. 주문 행을 더 잠그면 환불(주문 행 -> 상품 행)과 순서가 뒤집혀 교착이 난다.
        // 지금 결제하는 주문은 아직 PENDING_PAYMENT라 걸리지 않는다.
        if (orders.existsByBuyerIdAndProductIdAndStatusIn(buyerId, product.getId(), PURCHASED)) {
            throw BusinessException.conflict(ALREADY_BOUGHT);
        }

        PaymentCompensation.requireFeeRate(properties.fee().market(), "app.fee.market");
        LocalDateTime now = LocalDateTime.now(clock);
        PaymentResult result = gateway.confirm(new PaymentRequest("order-" + order.getId(), order.getAmount()));
        compensation.cancelIfRolledBack(result.transactionId(), order.getAmount(), "order-" + order.getId());
        order.pay(properties.fee().market(), now);
        payments.save(Payment.forOrder(order, result.method(), result.gateway(), result.transactionId(), now));
        licenses.save(new License(order, licenseKeys.generate()));
        notifications.notify(product.getSeller().getId(), NotificationType.ORDER_RECEIVED,
                "'%s' 주문이 들어왔습니다.".formatted(product.getTitle()), "/seller/products");
        // 제약 위반 같은 SQL 오류를 트랜잭션 본문에서 확정한다. 남는 불확실성은 COMMIT 자체의 실패뿐이다.
        payments.flush();
    }

    /**
     * 0원 라이선스를 결제 없이 받는다. 0원 주문을 만들어 바로 구매 확정하고 라이선스를 발급한다(결제 기록은 남기지 않는다).
     * 가격이 0원이 아닌 등급은 어떤 경우에도 여기서 받을 수 없다(400). 같은 상품을 이미 가졌으면 409다.
     * pay와 같은 이유로 READ_COMMITTED 트랜잭션을 직접 시작하고, 상품 행 UPDATE 뒤에 '이미 가졌는지'를 다시 확인한다.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public long claimFree(long buyerId, long licenseTierId) {
        Integer isolation = TransactionSynchronizationManager.getCurrentTransactionIsolationLevel();
        if (isolation == null || isolation != Connection.TRANSACTION_READ_COMMITTED) {
            throw new IllegalStateException("OrderService.claimFree must start its own READ COMMITTED transaction");
        }
        LicenseTier tier = tiers.findById(licenseTierId).orElseThrow(() -> BusinessException.notFound("라이선스를 찾을 수 없습니다."));
        Product product = tier.getProduct();
        if (product.getStatus() != ProductStatus.PUBLISHED && !product.isOwnedBy(buyerId)) {
            throw BusinessException.notFound("상품을 찾을 수 없습니다.");
        }
        if (!tier.isFree()) {
            throw BusinessException.badRequest("무료가 아닌 라이선스입니다. 결제 화면에서 구매해 주세요.");
        }
        if (orders.existsByBuyerIdAndProductIdAndStatusIn(buyerId, product.getId(), PURCHASED)) {
            throw BusinessException.conflict(ALREADY_BOUGHT);
        }
        // 본인 상품(403)과 판매를 멈춘 등급(409)은 Order가 거절하고, 금액이 0원이 아니면 claimFree가 다시 거절한다.
        Order order = new Order(users.getReferenceById(buyerId), tier);
        order.claimFree(LocalDateTime.now(clock));
        if (products.increaseSalesIfPublished(product.getId()) == 0) {
            throw BusinessException.conflict("지금은 판매하지 않는 상품입니다.");
        }
        // 상품 행 잠금 뒤에 가격을 DB에서 다시 읽는다(캐시된 엔티티가 아니라 스칼라 조회). 그 사이 값이 올랐다면 무료로 줄 수 없다.
        if (tiers.findPriceById(licenseTierId).orElse(-1L) != 0L) {
            throw BusinessException.conflict("가격이 바뀌었습니다. 상품 페이지에서 다시 확인해 주세요.");
        }
        // 상품 행 잠금 뒤에 다시 확인한다(pay와 같은 이유). 아직 저장하지 않은 이 주문은 걸리지 않는다.
        if (orders.existsByBuyerIdAndProductIdAndStatusIn(buyerId, product.getId(), PURCHASED)) {
            throw BusinessException.conflict(ALREADY_BOUGHT);
        }
        orders.save(order);
        licenses.save(new License(order, licenseKeys.generate()));
        notifications.notify(product.getSeller().getId(), NotificationType.ORDER_RECEIVED,
                "'%s'을(를) 무료로 받아 갔습니다.".formatted(product.getTitle()), "/seller/products");
        orders.flush();
        return order.getId();
    }
}
