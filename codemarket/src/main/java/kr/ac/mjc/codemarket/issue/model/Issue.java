package kr.ac.mjc.codemarket.issue.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.user.model.User;

@Entity
@Table(name = "issue", indexes = @Index(columnList = "product_id, status"))
public class Issue extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private IssueType type;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    @Column(length = 100)
    private String environment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private IssueStatus status = IssueStatus.OPEN;

    @Column(name = "is_private", nullable = false)
    private boolean privateIssue;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "affected_version_id")
    private ProductVersion affectedVersion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resolved_version_id")
    private ProductVersion resolvedVersion;

    @Column(length = 500)
    private String rejectReason;

    @Column(nullable = false)
    private boolean reopened;

    private LocalDateTime firstSellerReplyAt;

    private LocalDateTime resolvedAt;

    protected Issue() {
    }

    public Issue(Product product, User author, IssueType type, String title, String body, String environment, ProductVersion affectedVersion) {
        this.product = product;
        this.author = author;
        this.type = type;
        this.title = title;
        this.body = body;
        this.environment = environment;
        this.affectedVersion = affectedVersion;
    }

    public void acknowledge() {
        require(IssueStatus.OPEN);
        status = IssueStatus.ACKNOWLEDGED;
    }

    public void startProgress() {
        require(IssueStatus.ACKNOWLEDGED);
        status = IssueStatus.IN_PROGRESS;
    }

    public void resolve(ProductVersion version, LocalDateTime now) {
        require(IssueStatus.IN_PROGRESS);
        if (version == null) {
            throw BusinessException.badRequest("해결된 버전을 선택해 주세요.");
        }
        status = IssueStatus.RESOLVED;
        resolvedVersion = version;
        resolvedAt = now;
    }

    public void reject(String reason) {
        if (status == IssueStatus.RESOLVED || status == IssueStatus.REJECTED) {
            throw BusinessException.conflict("이미 닫힌 이슈입니다.");
        }
        if (reason == null || reason.isBlank()) {
            throw BusinessException.badRequest("반려 사유를 입력해 주세요.");
        }
        status = IssueStatus.REJECTED;
        rejectReason = reason;
    }

    public void reopen(long userId) {
        if (author.getId() != userId) {
            throw BusinessException.forbidden("작성자만 다시 열 수 있습니다.");
        }
        if (status != IssueStatus.RESOLVED && status != IssueStatus.REJECTED) {
            throw BusinessException.conflict("닫힌 이슈만 다시 열 수 있습니다.");
        }
        if (reopened) {
            throw BusinessException.conflict("이슈는 한 번만 다시 열 수 있습니다.");
        }
        reopened = true;
        status = IssueStatus.OPEN;
        resolvedVersion = null;
        resolvedAt = null;
        rejectReason = null;
    }

    public void recordSellerReply(LocalDateTime now) {
        if (firstSellerReplyAt == null) {
            firstSellerReplyAt = now;
        }
    }

    public void changePrivacy(boolean privateIssue) {
        this.privateIssue = privateIssue;
    }

    public boolean canView(long userId, boolean admin) {
        return !privateIssue || admin || author.getId() == userId || product.isOwnedBy(userId);
    }

    private void require(IssueStatus expected) {
        if (status != expected) {
            throw BusinessException.conflict("이슈 상태를 이 순서로 바꿀 수 없습니다.");
        }
    }

    public Product getProduct() {
        return product;
    }

    public User getAuthor() {
        return author;
    }

    public IssueType getType() {
        return type;
    }

    public String getTitle() {
        return title;
    }

    public String getBody() {
        return body;
    }

    public String getEnvironment() {
        return environment;
    }

    public IssueStatus getStatus() {
        return status;
    }

    public boolean isPrivateIssue() {
        return privateIssue;
    }

    public ProductVersion getAffectedVersion() {
        return affectedVersion;
    }

    public ProductVersion getResolvedVersion() {
        return resolvedVersion;
    }

    public String getRejectReason() {
        return rejectReason;
    }

    public boolean isReopened() {
        return reopened;
    }

    public LocalDateTime getFirstSellerReplyAt() {
        return firstSellerReplyAt;
    }

    public LocalDateTime getResolvedAt() {
        return resolvedAt;
    }
}
