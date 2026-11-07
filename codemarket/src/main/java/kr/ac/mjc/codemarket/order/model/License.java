package kr.ac.mjc.codemarket.order.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.model.BaseEntity;

@Entity
@Table(name = "license")
public class License extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, unique = true)
    private Order order;

    @Column(nullable = false, unique = true, length = 19)
    private String licenseKey;

    private Integer deviceLimit;

    private LocalDateTime revokedAt;

    protected License() {
    }

    public License(Order order, String licenseKey) {
        this.order = order;
        this.licenseKey = licenseKey;
        this.deviceLimit = order.getLicenseTier().getDeviceLimit();
    }

    public void revoke(LocalDateTime now) {
        this.revokedAt = now;
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public Order getOrder() {
        return order;
    }

    public String getLicenseKey() {
        return licenseKey;
    }

    public Integer getDeviceLimit() {
        return deviceLimit;
    }
}
