package kr.ac.mjc.codemarket.order.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.common.money.Money;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.user.model.User;

@Entity
@Table(name = "orders", indexes = {
        @Index(columnList = "buyer_id, status"),
        @Index(columnList = "product_id, status")
})
public class Order extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "buyer_id", nullable = false)
    private User buyer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "license_tier_id", nullable = false)
    private LicenseTier licenseTier;

    @Column(nullable = false)
    private long amount;

    @Column(precision = 5, scale = 4)
    private BigDecimal feeRate;

    private Long feeAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private OrderStatus status = OrderStatus.PENDING_PAYMENT;

    private LocalDateTime refundPolicyAgreedAt;

    private LocalDateTime paidAt;

    private LocalDateTime confirmedAt;

    private LocalDateTime refundedAt;

    @Version
    private long version;

    protected Order() {
    }

    public Order(User buyer, LicenseTier licenseTier) {
        Product product = licenseTier.getProduct();
        if (Objects.equals(buyer.getId(), product.getSeller().getId())) {
            throw BusinessException.forbidden("본인 상품은 구매할 수 없습니다.");
        }
        if (!licenseTier.isActive()) {
            throw BusinessException.conflict("판매하지 않는 라이선스입니다.");
        }
        if (product.getStatus() != ProductStatus.PUBLISHED) {
            throw BusinessException.conflict("판매 중인 상품이 아닙니다.");
        }
        this.buyer = buyer;
        this.product = product;
        this.licenseTier = licenseTier;
        this.amount = licenseTier.getPrice();
    }

    /** 환불 제한 고지에 동의하고 결제했을 때 호출한다. 수수료율은 결제 시점의 값을 남긴다. */
    public void pay(BigDecimal feeRate, LocalDateTime now) {
        if (status != OrderStatus.PENDING_PAYMENT) {
            throw BusinessException.conflict("이미 결제했거나 취소된 주문입니다.");
        }
        if (amount == 0) {
            throw BusinessException.badRequest("무료 라이선스는 결제하지 않고 '무료로 받기'로 받습니다.");
        }
        this.feeRate = feeRate;
        this.feeAmount = Money.floor(amount, feeRate);
        this.refundPolicyAgreedAt = now;
        this.paidAt = now;
        this.status = OrderStatus.PAID;
    }

    /**
     * 0원 라이선스를 결제 없이 받는다. 결제 전 주문이 곧바로 구매 확정이 된다. 결제 기록, 환불 동의, 수수료는 없고
     * 환불할 수 없다(확정 상태). 유료 주문이 이 길로 들어오지 못하도록 금액이 0원인지 여기서도 확인한다.
     */
    public void claimFree(LocalDateTime now) {
        if (amount != 0) {
            throw BusinessException.badRequest("무료가 아닌 라이선스입니다. 결제 화면에서 구매해 주세요.");
        }
        if (status != OrderStatus.PENDING_PAYMENT) {
            throw BusinessException.conflict("이미 받았거나 취소된 주문입니다.");
        }
        this.feeRate = BigDecimal.ZERO;
        this.feeAmount = 0L;
        this.paidAt = now;
        this.confirmedAt = now;
        this.status = OrderStatus.CONFIRMED;
    }

    /** 첫 다운로드, 키 보기, 결제 후 7일 경과 때 호출한다. 여러 번 호출해도 안전하다. */
    public void confirm(LocalDateTime now) {
        if (status == OrderStatus.CONFIRMED) {
            return;
        }
        if (status != OrderStatus.PAID) {
            throw BusinessException.conflict("결제가 끝난 주문만 구매 확정할 수 있습니다.");
        }
        this.status = OrderStatus.CONFIRMED;
        this.confirmedAt = now;
    }

    public void refund(LocalDateTime now) {
        if (amount == 0) {
            throw BusinessException.conflict("무료 라이선스는 환불 대상이 아닙니다.");
        }
        if (status != OrderStatus.PAID) {
            throw BusinessException.conflict("다운로드나 라이선스 키 확인 전에만 환불할 수 있습니다.");
        }
        this.status = OrderStatus.REFUNDED;
        this.refundedAt = now;
    }

    public boolean isBoughtBy(long userId) {
        return buyer.getId() == userId;
    }

    public User getBuyer() {
        return buyer;
    }

    public Product getProduct() {
        return product;
    }

    public LicenseTier getLicenseTier() {
        return licenseTier;
    }

    public long getAmount() {
        return amount;
    }

    public BigDecimal getFeeRate() {
        return feeRate;
    }

    public Long getFeeAmount() {
        return feeAmount;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public LocalDateTime getRefundPolicyAgreedAt() {
        return refundPolicyAgreedAt;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }

    public LocalDateTime getConfirmedAt() {
        return confirmedAt;
    }

    public LocalDateTime getRefundedAt() {
        return refundedAt;
    }
}
