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

    private static final long MIN_PRICE = 1_000;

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
        if (price < MIN_PRICE) {
            throw BusinessException.badRequest("가격은 1,000원 이상이어야 합니다.");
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

    public boolean isActive() {
        return active;
    }
}
