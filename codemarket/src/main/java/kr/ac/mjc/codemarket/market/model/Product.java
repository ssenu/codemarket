package kr.ac.mjc.codemarket.market.model;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.user.model.User;

@Entity
@Table(name = "product", indexes = @Index(columnList = "status, category"))
public class Product extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seller_id", nullable = false)
    private User seller;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private ProductType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private ProductCategory category;

    @Column(nullable = false, length = 60)
    private String title;

    @Column(nullable = false, length = 120)
    private String summary;

    @Column(nullable = false, columnDefinition = "MEDIUMTEXT")
    private String description;

    @Column(length = 500)
    private String demoUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private ProductStatus status = ProductStatus.DRAFT;

    @Column(length = 500)
    private String rejectReason;

    @Column(nullable = false)
    private long minPrice;

    @Column(nullable = false, precision = 2, scale = 1)
    private BigDecimal ratingAvg = BigDecimal.ZERO;

    @Column(nullable = false)
    private int ratingCount;

    @Column(nullable = false)
    private int salesCount;

    private LocalDateTime publishedAt;

    @Version
    private long version;

    @ElementCollection
    @CollectionTable(name = "product_screenshot", joinColumns = @JoinColumn(name = "product_id"))
    @OrderColumn(name = "sort_order")
    @Column(name = "file_id", nullable = false)
    private List<Long> screenshotFileIds = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "product_os", joinColumns = @JoinColumn(name = "product_id"))
    @Column(name = "os", nullable = false, length = 50)
    private List<String> operatingSystems = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "product_tech_stack", joinColumns = @JoinColumn(name = "product_id"))
    @Column(name = "tech", nullable = false, length = 50)
    private List<String> techStack = new ArrayList<>();

    protected Product() {
    }

    public Product(User seller, ProductType type, ProductCategory category, String title, String summary, String description) {
        this.seller = seller;
        this.type = type;
        this.category = category;
        this.title = title;
        this.summary = summary;
        this.description = description;
    }

    public void updateDetails(ProductCategory category, String title, String summary, String description, String demoUrl,
            List<Long> screenshotFileIds, List<String> operatingSystems, List<String> techStack) {
        this.category = category;
        this.title = title;
        this.summary = summary;
        this.description = description;
        this.demoUrl = demoUrl;
        replace(this.screenshotFileIds, screenshotFileIds);
        replace(this.operatingSystems, operatingSystems);
        replace(this.techStack, techStack);
    }

    private static <T> void replace(List<T> target, List<T> values) {
        target.clear();
        target.addAll(values);
    }

    public void submit(boolean autoApprove, LocalDateTime now) {
        if (status != ProductStatus.DRAFT) {
            throw BusinessException.conflict("임시 저장 상태에서만 심사를 요청할 수 있습니다.");
        }
        status = ProductStatus.IN_REVIEW;
        if (autoApprove) {
            approve(now);
        }
    }

    public void approve(LocalDateTime now) {
        if (status != ProductStatus.IN_REVIEW) {
            throw BusinessException.conflict("심사 중인 상품만 승인할 수 있습니다.");
        }
        status = ProductStatus.PUBLISHED;
        rejectReason = null;
        if (publishedAt == null) {
            publishedAt = now;
        }
    }

    public void reject(String reason) {
        if (status != ProductStatus.IN_REVIEW) {
            throw BusinessException.conflict("심사 중인 상품만 반려할 수 있습니다.");
        }
        if (reason == null || reason.isBlank()) {
            throw BusinessException.badRequest("반려 사유를 입력해 주세요.");
        }
        String stripped = reason.strip();
        if (stripped.length() > 500) {
            throw BusinessException.badRequest("반려 사유는 500자 이내로 입력해 주세요.");
        }
        status = ProductStatus.REJECTED;
        rejectReason = stripped;
    }

    public void hide() {
        if (status != ProductStatus.PUBLISHED) {
            throw BusinessException.conflict("공개 중인 상품만 숨길 수 있습니다.");
        }
        status = ProductStatus.HIDDEN;
    }

    public void publish() {
        if (status != ProductStatus.HIDDEN) {
            throw BusinessException.conflict("숨긴 상품만 다시 공개할 수 있습니다.");
        }
        status = ProductStatus.PUBLISHED;
    }

    /** 탈퇴한 판매자의 상품이 심사를 통과해 공개되지 않도록 심사 중인 상품도 숨긴다. */
    public void hideForWithdrawal() {
        if (status == ProductStatus.PUBLISHED || status == ProductStatus.IN_REVIEW) {
            status = ProductStatus.HIDDEN;
        }
    }

    /** 내용이나 버전을 고친 뒤 호출한다. 공개 상품은 재심사로 돌아간다. */
    public void markEdited(boolean autoApprove, LocalDateTime now) {
        switch (status) {
            case IN_REVIEW -> throw BusinessException.conflict("심사 중인 상품은 수정할 수 없습니다.");
            case REJECTED -> {
                status = ProductStatus.DRAFT;
                rejectReason = null;
            }
            case PUBLISHED, HIDDEN -> {
                status = ProductStatus.IN_REVIEW;
                if (autoApprove) {
                    approve(now);
                }
            }
            case DRAFT -> {
            }
        }
    }

    public void updateRating(BigDecimal avg, int count) {
        if (avg == null || avg.signum() < 0 || avg.compareTo(BigDecimal.valueOf(5)) > 0 || count < 0) {
            throw BusinessException.badRequest("평점 값이 올바르지 않습니다.");
        }
        this.ratingAvg = avg;
        this.ratingCount = count;
    }

    public void updateMinPrice(long minPrice) {
        this.minPrice = minPrice;
    }

    public void increaseSales() {
        salesCount++;
    }

    public void decreaseSales() {
        salesCount = Math.max(0, salesCount - 1);
    }

    public boolean isOwnedBy(long userId) {
        return seller.getId() == userId;
    }

    public User getSeller() {
        return seller;
    }

    public ProductType getType() {
        return type;
    }

    public ProductCategory getCategory() {
        return category;
    }

    public String getTitle() {
        return title;
    }

    public String getSummary() {
        return summary;
    }

    public String getDescription() {
        return description;
    }

    public String getDemoUrl() {
        return demoUrl;
    }

    public ProductStatus getStatus() {
        return status;
    }

    public String getRejectReason() {
        return rejectReason;
    }

    public long getMinPrice() {
        return minPrice;
    }

    public BigDecimal getRatingAvg() {
        return ratingAvg;
    }

    public int getRatingCount() {
        return ratingCount;
    }

    public int getSalesCount() {
        return salesCount;
    }

    public LocalDateTime getPublishedAt() {
        return publishedAt;
    }

    public List<Long> getScreenshotFileIds() {
        return screenshotFileIds;
    }

    public List<String> getOperatingSystems() {
        return operatingSystems;
    }

    public List<String> getTechStack() {
        return techStack;
    }
}
