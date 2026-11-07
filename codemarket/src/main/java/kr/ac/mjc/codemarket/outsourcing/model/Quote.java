package kr.ac.mjc.codemarket.outsourcing.model;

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
import kr.ac.mjc.codemarket.user.model.User;

@Entity
@Table(name = "quote")
public class Quote extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private ChatRoom room;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seller_id", nullable = false)
    private User seller;

    @Column(nullable = false)
    private long total;

    /** QuoteMilestone 목록의 JSON. 서비스에서 변환한다. */
    @Column(nullable = false, columnDefinition = "json")
    private String milestones;

    @Column(nullable = false)
    private int revisionLimit;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String deliverables;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private QuoteStatus status = QuoteStatus.SENT;

    protected Quote() {
    }

    public Quote(ChatRoom room, User seller, long total, String milestones, int revisionLimit, String deliverables) {
        this.room = room;
        this.seller = seller;
        this.total = total;
        this.milestones = milestones;
        this.revisionLimit = revisionLimit;
        this.deliverables = deliverables;
    }

    public void accept() {
        requireSent();
        status = QuoteStatus.ACCEPTED;
    }

    public void decline() {
        requireSent();
        status = QuoteStatus.DECLINED;
    }

    public void supersede() {
        requireSent();
        status = QuoteStatus.SUPERSEDED;
    }

    private void requireSent() {
        if (status != QuoteStatus.SENT) {
            throw BusinessException.conflict("이미 처리된 견적입니다.");
        }
    }

    public ChatRoom getRoom() {
        return room;
    }

    public User getSeller() {
        return seller;
    }

    public long getTotal() {
        return total;
    }

    public String getMilestones() {
        return milestones;
    }

    public int getRevisionLimit() {
        return revisionLimit;
    }

    public String getDeliverables() {
        return deliverables;
    }

    public QuoteStatus getStatus() {
        return status;
    }
}
