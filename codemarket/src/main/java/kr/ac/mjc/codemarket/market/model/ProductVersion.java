package kr.ac.mjc.codemarket.market.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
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

    protected ProductVersion() {
    }

    public ProductVersion(Product product, String version, String changelog, StoredFile file) {
        this.product = product;
        this.version = version;
        this.changelog = changelog;
        this.file = file;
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
