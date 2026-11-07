package kr.ac.mjc.codemarket.outsourcing.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import kr.ac.mjc.codemarket.ai.model.AiEstimate;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.user.model.User;

@Entity
@Table(name = "outsourcing_request")
public class OutsourcingRequest extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private User client;

    /** null이면 공개 요청이다. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_seller_id")
    private User targetSeller;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private Platform platform;

    private Long budgetMin;

    private Long budgetMax;

    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private RequestStatus status = RequestStatus.OPEN;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ai_estimate_id")
    private AiEstimate aiEstimate;

    protected OutsourcingRequest() {
    }

    public OutsourcingRequest(User client, User targetSeller, String title, String body, Platform platform,
            Long budgetMin, Long budgetMax, LocalDate dueDate, AiEstimate aiEstimate) {
        if (budgetMin != null && budgetMax != null && budgetMin > budgetMax) {
            throw BusinessException.badRequest("예산 최소 금액이 최대 금액보다 큽니다.");
        }
        this.client = client;
        this.targetSeller = targetSeller;
        this.title = title;
        this.body = body;
        this.platform = platform;
        this.budgetMin = budgetMin;
        this.budgetMax = budgetMax;
        this.dueDate = dueDate;
        this.aiEstimate = aiEstimate;
    }

    public boolean isPublicRequest() {
        return targetSeller == null;
    }

    /** 의뢰인이 마감한 뒤 결제해도 결제를 막지 않는다. 마감 상태는 그대로 둔다. */
    public void markMatched() {
        if (status == RequestStatus.OPEN) {
            status = RequestStatus.MATCHED;
        }
    }

    public void close() {
        if (status == RequestStatus.CLOSED) {
            throw BusinessException.conflict("이미 마감된 요청입니다.");
        }
        status = RequestStatus.CLOSED;
    }

    public User getClient() {
        return client;
    }

    public User getTargetSeller() {
        return targetSeller;
    }

    public String getTitle() {
        return title;
    }

    public String getBody() {
        return body;
    }

    public Platform getPlatform() {
        return platform;
    }

    public Long getBudgetMin() {
        return budgetMin;
    }

    public Long getBudgetMax() {
        return budgetMax;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public RequestStatus getStatus() {
        return status;
    }

    public AiEstimate getAiEstimate() {
        return aiEstimate;
    }
}
