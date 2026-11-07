package kr.ac.mjc.codemarket.order.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.payment.PaymentGateway;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.order.model.License;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.model.Payment;
import kr.ac.mjc.codemarket.order.repository.LicenseRepository;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.order.repository.PaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 구매 확정과 환불(스펙 7.2의 3, 4단계). 확정은 첫 다운로드, 라이선스 키 보기, 결제 후 7일 중 가장 빠른 때 일어나고,
 * 환불은 확정 전에만 된다. 다운로드에서의 확정은 DownloadService가 한다.
 */
@Service
public class PurchaseService {

    /** 결제 후 이 기간이 지나면 자동으로 구매가 확정되어 환불할 수 없다. */
    public static final Duration CONFIRM_AFTER = Duration.ofDays(7);

    private static final Logger log = LoggerFactory.getLogger(PurchaseService.class);

    private final OrderRepository orders;
    private final LicenseRepository licenses;
    private final PaymentRepository payments;
    private final ProductRepository products;
    private final PaymentGateway gateway;
    private final TransactionTemplate tx;
    private final Clock clock;

    public PurchaseService(OrderRepository orders, LicenseRepository licenses, PaymentRepository payments, ProductRepository products,
            PaymentGateway gateway, TransactionTemplate tx, Clock clock) {
        this.orders = orders;
        this.licenses = licenses;
        this.payments = payments;
        this.products = products;
        this.gateway = gateway;
        this.tx = tx;
        this.clock = clock;
    }

    /** 키를 보여 주면 구매가 확정된다. 이미 확정된 주문은 다시 봐도 된다. */
    @Transactional
    public String revealLicense(long orderId, long buyerId) {
        Order order = ownOrder(orderId, buyerId);
        // 7일이 지난 뒤에 처음 열어도 확정 시각은 7일째로 한다(정산 주 계산이 어긋나지 않게).
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime mark = order.getPaidAt() == null ? now : order.getPaidAt().plus(CONFIRM_AFTER);
        order.confirm(now.isBefore(mark) ? now : mark);
        return licenses.findByOrderId(orderId)
                .filter(license -> !license.isRevoked())
                .map(License::getLicenseKey)
                .orElseThrow(() -> BusinessException.conflict("사용할 수 없는 라이선스입니다."));
    }

    @Transactional
    public void refund(long orderId, long buyerId) {
        Order order = ownOrder(orderId, buyerId);
        if (order.getStatus() == OrderStatus.REFUNDED) {
            throw BusinessException.conflict("이미 환불한 주문입니다.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        // 자동 확정 작업이 아직 돌지 않았어도 7일이 지났으면 환불하지 않는다. 결제한 적 있는 주문(PAID, CONFIRMED)만 기준 시각이 있다.
        boolean paid = order.getStatus() == OrderStatus.PAID || order.getStatus() == OrderStatus.CONFIRMED;
        LocalDateTime mark = paid ? order.getPaidAt().plus(CONFIRM_AFTER) : null;
        boolean pastMark = order.getStatus() == OrderStatus.PAID && !now.isBefore(mark);
        boolean autoConfirmed = order.getStatus() == OrderStatus.CONFIRMED && !order.getConfirmedAt().isBefore(mark);
        if (pastMark || autoConfirmed) {
            throw BusinessException.conflict("결제 후 7일이 지나 구매가 확정되었습니다. 환불할 수 없습니다.");
        }
        order.refund(now);
        licenses.findByOrderId(orderId).ifPresent(license -> license.revoke(now));
        Payment payment = payments.findByOrderId(orderId)
                .orElseThrow(() -> new IllegalStateException("Paid order has no payment: " + orderId));
        payment.markRefunded(now);
        products.decreaseSales(order.getProduct().getId());
        // 돈을 돌려주는 호출은 마지막에 한다. 그 전에 DB 변경을 먼저 내보내 제약 위반이나 낙관적 잠금 실패를
        // 여기서 드러내고, 돈을 돌려준 뒤 커밋이 실패하는 일이 없게 한다. 이 호출이 실패하면 트랜잭션이 롤백된다.
        orders.flush();
        gateway.refund(payment.getGatewayTxId(), payment.getAmount());
    }

    /** 결제 후 7일이 지난 PAID 주문을 확정하고 건수를 돌려준다. 한 건씩 따로 트랜잭션을 써서 한 건의 실패가 나머지를 막지 않는다. */
    public int confirmOverdue() {
        LocalDateTime cutoff = LocalDateTime.now(clock).minus(CONFIRM_AFTER);
        int confirmed = 0;
        for (Long id : orders.findIdsByStatusPaidBefore(OrderStatus.PAID, cutoff)) {
            try {
                Boolean done = tx.execute(status -> orders.findWithLockById(id)
                        .filter(order -> order.getStatus() == OrderStatus.PAID)
                        .map(order -> {
                            order.confirm(order.getPaidAt().plus(CONFIRM_AFTER));
                            return true;
                        })
                        .orElse(false));
                if (Boolean.TRUE.equals(done)) {
                    confirmed++;
                }
            } catch (RuntimeException e) {
                log.warn("Order auto-confirm failed: id={}", id, e);
            }
        }
        return confirmed;
    }

    private Order ownOrder(long orderId, long buyerId) {
        return orders.findWithLockById(orderId)
                .filter(order -> order.isBoughtBy(buyerId))
                .orElseThrow(() -> BusinessException.notFound("주문을 찾을 수 없습니다."));
    }
}
