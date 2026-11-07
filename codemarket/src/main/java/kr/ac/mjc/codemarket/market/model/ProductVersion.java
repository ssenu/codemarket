package kr.ac.mjc.codemarket.market.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.model.BaseEntity;

@Entity
@Table(name = "product_version", uniqueConstraints = @UniqueConstraint(columnNames = {"product_id", "version"}))
public class ProductVersion extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false, length = 30)
    private String version;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String changelog;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "file_id", nullable = false)
    private StoredFile file;

    /** 관리자 심사를 거쳐 상품이 공개될 때 찍힌다. NULL이면 심사 전이라 구매자에게 열리지 않는다. */
    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    protected ProductVersion() {
    }

    public ProductVersion(Product product, String version, String changelog, StoredFile file) {
        this.product = product;
        this.version = version;
        this.changelog = changelog;
        this.file = file;
    }

    /** 이미 승인된 버전은 승인 시각을 바꾸지 않는다. */
    public void approve(LocalDateTime now) {
        if (approvedAt == null) {
            approvedAt = now;
        }
    }

    public boolean isApproved() {
        return approvedAt != null;
    }

    public LocalDateTime getApprovedAt() {
        return approvedAt;
    }

    public Product getProduct() {
        return product;
    }

    public String getVersion() {
        return version;
    }

    public String getChangelog() {
        return changelog;
    }

    public StoredFile getFile() {
        return file;
    }
}
