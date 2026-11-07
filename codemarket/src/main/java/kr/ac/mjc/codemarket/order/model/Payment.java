package kr.ac.mjc.codemarket.order.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.user.model.User;

/** order와 contract 중 하나만 값이 있다. PG를 붙이면 거래번호가 gatewayTxId에 들어간다. */
@Entity
@Table(name = "payment")
public class Payment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", unique = true)
    private Order order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contract_id", unique = true)
    private Contract contract;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payer_id", nullable = false)
    private User payer;

    @Column(nullable = false)
    private long amount;

    @Column(nullable = false, length = 20)
    private String method;

    @Column(nullable = false, length = 20)
    private String gateway;

    @Column(nullable = false, unique = true, length = 100)
    private String gatewayTxId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private PaymentStatus status = PaymentStatus.PAID;

    @Column(nullable = false)
    private LocalDateTime paidAt;

    private LocalDateTime refundedAt;

    protected Payment() {
    }

    private Payment(User payer, long amount, String method, String gateway, String gatewayTxId, LocalDateTime now) {
        this.payer = payer;
        this.amount = amount;
        this.method = method;
        this.gateway = gateway;
        this.gatewayTxId = gatewayTxId;
        this.paidAt = now;
    }

    public static Payment forOrder(Order order, String method, String gateway, String gatewayTxId, LocalDateTime now) {
        Payment payment = new Payment(order.getBuyer(), order.getAmount(), method, gateway, gatewayTxId, now);
        payment.order = order;
        return payment;
    }

    public static Payment forContract(Contract contract, String method, String gateway, String gatewayTxId, LocalDateTime now) {
        Payment payment = new Payment(contract.getClient(), contract.getTotal(), method, gateway, gatewayTxId, now);
        payment.contract = contract;
        return payment;
    }

    public void markRefunded(LocalDateTime now) {
        this.status = PaymentStatus.REFUNDED;
        this.refundedAt = now;
    }

    public Order getOrder() {
        return order;
    }

    public Contract getContract() {
        return contract;
    }

    public User getPayer() {
        return payer;
    }

    public long getAmount() {
        return amount;
    }

    public String getMethod() {
        return method;
    }

    public String getGateway() {
        return gateway;
    }

    public String getGatewayTxId() {
        return gatewayTxId;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }

    public LocalDateTime getRefundedAt() {
        return refundedAt;
    }
}
