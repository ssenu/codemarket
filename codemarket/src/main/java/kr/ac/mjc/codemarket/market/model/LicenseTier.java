package kr.ac.mjc.codemarket.market.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.model.BaseEntity;

@Entity
@Table(name = "license_tier")
public class LicenseTier extends BaseEntity {

    /** 0원(무료)이거나 이 금액 이상이어야 한다. */
    public static final long MIN_PAID_PRICE = 1_000;
    public static final String PRICE_RULE = "가격은 0원(무료)이거나 1,000원 이상이어야 합니다.";

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private LicenseTierType tier;

    @Column(nullable = false)
    private long price;

    /** KEY 등급의 기기 수. null이면 무제한이다. */
    private Integer deviceLimit;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    protected LicenseTier() {
    }

    public LicenseTier(Product product, LicenseTierType tier, long price, Integer deviceLimit) {
        boolean keyProduct = product.getType() == ProductType.EXECUTABLE;
        if (keyProduct != (tier == LicenseTierType.KEY)) {
            throw BusinessException.badRequest("실행파일은 라이선스 키, 소스코드는 개인용·상업용·확장 등급만 쓸 수 있습니다.");
        }
        validatePrice(price);
        this.product = product;
        this.tier = tier;
        this.price = price;
        this.deviceLimit = deviceLimit;
    }

    public void changePrice(long price) {
        validatePrice(price);
        this.price = price;
    }

    public void deactivate() {
        this.active = false;
    }

    /** 판매를 멈췄던 등급을 다시 판다. */
    public void activate() {
        this.active = true;
    }

    private static void validatePrice(long price) {
        // 0원은 무료 라이선스다. 1~999원은 결제 수수료를 감당하지 못하므로 막는다.
        if (price < 0 || (price > 0 && price < MIN_PAID_PRICE)) {
            throw BusinessException.badRequest(PRICE_RULE);
        }
    }

    public Product getProduct() {
        return product;
    }

    public LicenseTierType getTier() {
        return tier;
    }

    public long getPrice() {
        return price;
    }

    public Integer getDeviceLimit() {
        return deviceLimit;
    }

    public boolean isFree() {
        return price == 0;
    }

    public boolean isActive() {
        return active;
    }
}
