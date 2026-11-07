package kr.ac.mjc.codemarket.outsourcing.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.user.model.User;

@Entity
@Table(name = "contract")
public class Contract extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quote_id", nullable = false, unique = true)
    private Quote quote;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private User client;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seller_id", nullable = false)
    private User seller;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private ChatRoom room;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "request_id")
    private OutsourcingRequest request;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false)
    private long total;

    @Column(precision = 5, scale = 4)
    private BigDecimal feeRate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private ContractStatus status = ContractStatus.DRAFT;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String termsSnapshot;

    @Column(nullable = false)
    private int revisionLimit;

    private LocalDateTime clientAgreedAt;

    private LocalDateTime sellerAgreedAt;

    private LocalDateTime paidAt;

    private LocalDateTime completedAt;

    @Version
    private long version;

    @OneToMany(mappedBy = "contract", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("seq ASC")
    private List<Milestone> milestones = new ArrayList<>();

    protected Contract() {
    }

    public static Contract fromQuote(Quote quote, ChatRoom room, String title, String terms, List<QuoteMilestone> items) {
        QuoteMilestone.validate(items, quote.getTotal());
        Contract contract = new Contract();
        contract.quote = quote;
        contract.client = room.getClient();
        contract.seller = room.getSeller();
        contract.room = room;
        contract.request = room.getRequest();
        contract.title = title;
        contract.total = quote.getTotal();
        contract.termsSnapshot = terms;
        contract.revisionLimit = quote.getRevisionLimit();
        for (int i = 0; i < items.size(); i++) {
            contract.milestones.add(new Milestone(contract, i + 1, items.get(i)));
        }
        return contract;
    }

    /** 한 사람은 한 번만 동의한다. 다시 동의해 동의 시각이 바뀌지 않게 한다. */
    public void agree(long userId, LocalDateTime now) {
        if (status != ContractStatus.DRAFT) {
            throw BusinessException.conflict(status == ContractStatus.CANCELLED ? "취소된 계약입니다." : "이미 동의가 끝난 계약입니다.");
        }
        if (client.getId() == userId) {
            requireNotAgreed(clientAgreedAt);
            clientAgreedAt = now;
        } else if (seller.getId() == userId) {
            requireNotAgreed(sellerAgreedAt);
            sellerAgreedAt = now;
        } else {
            throw BusinessException.forbidden("계약 당사자만 동의할 수 있습니다.");
        }
        if (clientAgreedAt != null && sellerAgreedAt != null) {
            status = ContractStatus.PENDING_PAYMENT;
        }
    }

    public void markPaid(BigDecimal feeRate, LocalDateTime now) {
        if (status != ContractStatus.PENDING_PAYMENT) {
            throw BusinessException.conflict("양측이 동의한 계약만 결제할 수 있습니다.");
        }
        if (feeRate == null || feeRate.signum() < 0 || feeRate.compareTo(BigDecimal.ONE) >= 0) {
            throw new IllegalArgumentException("Fee rate must be at least 0 and below 1: " + feeRate);
        }
        this.feeRate = feeRate;
        this.paidAt = now;
        this.status = ContractStatus.IN_PROGRESS;
        milestones.getFirst().start();
    }

    public void cancel() {
        if (status != ContractStatus.DRAFT && status != ContractStatus.PENDING_PAYMENT) {
            throw BusinessException.conflict("결제 전 계약만 취소할 수 있습니다.");
        }
        status = ContractStatus.CANCELLED;
    }

    /** 수동 승인과 자동 승인의 유일한 입구. 다음 마일스톤을 시작하거나 계약을 끝낸다. */
    public void approveMilestone(Milestone milestone, boolean auto, LocalDateTime now) {
        if (status != ContractStatus.IN_PROGRESS || !milestones.contains(milestone)) {
            throw BusinessException.conflict("진행 중인 계약의 마일스톤만 승인할 수 있습니다.");
        }
        milestone.approve(auto, now);
        milestones.stream()
                .filter(next -> next.getStatus() == MilestoneStatus.PENDING)
                .findFirst()
                .ifPresentOrElse(Milestone::start, () -> {
                    status = ContractStatus.COMPLETED;
                    completedAt = now;
                });
    }

    /** 승인된 마일스톤 금액의 합. */
    public long paidOutAmount() {
        return milestones.stream()
                .filter(milestone -> milestone.getStatus() == MilestoneStatus.APPROVED)
                .mapToLong(Milestone::getAmount)
                .sum();
    }

    /** 보관 중인 금액. 저장하지 않고 계산한다. */
    public long heldAmount() {
        return paidAt == null ? 0 : total - paidOutAmount();
    }

    private static void requireNotAgreed(LocalDateTime agreedAt) {
        if (agreedAt != null) {
            throw BusinessException.conflict("이미 동의했습니다.");
        }
    }

    public boolean isParty(long userId) {
        return client.getId() == userId || seller.getId() == userId;
    }

    public Quote getQuote() {
        return quote;
    }

    public User getClient() {
        return client;
    }

    public User getSeller() {
        return seller;
    }

    public ChatRoom getRoom() {
        return room;
    }

    public OutsourcingRequest getRequest() {
        return request;
    }

    public String getTitle() {
        return title;
    }

    public long getTotal() {
        return total;
    }

    public BigDecimal getFeeRate() {
        return feeRate;
    }

    public ContractStatus getStatus() {
        return status;
    }

    public String getTermsSnapshot() {
        return termsSnapshot;
    }

    public int getRevisionLimit() {
        return revisionLimit;
    }

    public LocalDateTime getClientAgreedAt() {
        return clientAgreedAt;
    }

    public LocalDateTime getSellerAgreedAt() {
        return sellerAgreedAt;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    /** 순서대로의 마일스톤. 고칠 수 없는 목록이다(상태는 approveMilestone 같은 메서드로만 바꾼다). */
    public List<Milestone> getMilestones() {
        return Collections.unmodifiableList(milestones);
    }
}
