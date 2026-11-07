package kr.ac.mjc.codemarket.outsourcing.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.LocalDate;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.model.BaseEntity;

@Entity
@Table(name = "milestone", uniqueConstraints = @UniqueConstraint(columnNames = {"contract_id", "seq"}))
public class Milestone extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contract_id", nullable = false)
    private Contract contract;

    @Column(nullable = false)
    private int seq;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private long amount;

    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private MilestoneStatus status = MilestoneStatus.PENDING;

    private LocalDateTime deliveredAt;

    private LocalDateTime approvedAt;

    @Column(nullable = false)
    private boolean autoApproved;

    @Version
    private long version;

    protected Milestone() {
    }

    Milestone(Contract contract, int seq, QuoteMilestone item) {
        this.contract = contract;
        this.seq = seq;
        this.title = item.title();
        this.description = item.description();
        this.amount = item.amount();
        this.dueDate = item.dueDate();
    }

    void start() {
        require(MilestoneStatus.PENDING);
        status = MilestoneStatus.IN_PROGRESS;
    }

    public void deliver(LocalDateTime now) {
        require(MilestoneStatus.IN_PROGRESS);
        status = MilestoneStatus.DELIVERED;
        deliveredAt = now;
    }

    public void requestRevision() {
        require(MilestoneStatus.DELIVERED);
        status = MilestoneStatus.REVISION_REQUESTED;
    }

    public void startRevision() {
        require(MilestoneStatus.REVISION_REQUESTED);
        status = MilestoneStatus.IN_PROGRESS;
    }

    /** 다음 마일스톤 시작까지 함께 처리해야 하므로 Contract.approveMilestone으로만 호출한다. */
    void approve(boolean auto, LocalDateTime now) {
        require(MilestoneStatus.DELIVERED);
        status = MilestoneStatus.APPROVED;
        approvedAt = now;
        autoApproved = auto;
    }

    private void require(MilestoneStatus expected) {
        if (status != expected) {
            throw BusinessException.conflict("마일스톤 상태를 이 순서로 바꿀 수 없습니다.");
        }
    }

    public Contract getContract() {
        return contract;
    }

    public int getSeq() {
        return seq;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public long getAmount() {
        return amount;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public MilestoneStatus getStatus() {
        return status;
    }

    public LocalDateTime getDeliveredAt() {
        return deliveredAt;
    }

    public LocalDateTime getApprovedAt() {
        return approvedAt;
    }

    public boolean isAutoApproved() {
        return autoApproved;
    }
}
