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
import java.util.Objects;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.user.model.User;

@Entity
@Table(name = "proposal", uniqueConstraints = @UniqueConstraint(columnNames = {"request_id", "seller_id"}))
public class Proposal extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "request_id", nullable = false)
    private OutsourcingRequest request;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seller_id", nullable = false)
    private User seller;

    @Column(nullable = false)
    private long price;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private ProposalStatus status = ProposalStatus.SUBMITTED;

    protected Proposal() {
    }

    public Proposal(OutsourcingRequest request, User seller, long price, String message) {
        if (Objects.equals(request.getClient().getId(), seller.getId())) {
            throw BusinessException.forbidden("본인 요청에는 제안할 수 없습니다.");
        }
        if (!request.isPublicRequest() || request.getStatus() != RequestStatus.OPEN) {
            throw BusinessException.conflict("모집 중인 공개 요청에만 제안할 수 있습니다.");
        }
        this.request = request;
        this.seller = seller;
        this.price = price;
        this.message = message;
    }

    public void select() {
        this.status = ProposalStatus.SELECTED;
    }

    public OutsourcingRequest getRequest() {
        return request;
    }

    public User getSeller() {
        return seller;
    }

    public long getPrice() {
        return price;
    }

    public String getMessage() {
        return message;
    }

    public ProposalStatus getStatus() {
        return status;
    }
}
