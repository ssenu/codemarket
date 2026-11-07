package kr.ac.mjc.codemarket.common.payment;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 결제 승인 뒤의 보상. 승인한 다음 DB가 롤백되면 승인을 취소해 돈만 빠져나가는 일이 없게 한다. 커밋 결과를 알 수 없으면 취소하지 않고
 * 사람이 대사할 수 있게 기록만 한다. 상품 주문(OrderService.pay)과 외주 계약(ContractService.pay)이 같은 규칙을 쓴다.
 * 결제 트랜잭션 안에서, 승인(PaymentGateway.confirm) 바로 뒤에 부른다.
 */
@Component
public class PaymentCompensation {

    private static final Logger log = LoggerFactory.getLogger(PaymentCompensation.class);

    private final PaymentGateway gateway;

    public PaymentCompensation(PaymentGateway gateway) {
        this.gateway = gateway;
    }

    /** paymentKey는 가맹점 주문 번호("order-{id}", "contract-{id}")이고 기록에만 쓴다. */
    public void cancelIfRolledBack(String transactionId, long amount, String paymentKey) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_UNKNOWN) {
                    // 커밋 결과를 알 수 없다. 환불하지 않고 사람이 대사할 수 있게 남긴다.
                    log.error("Payment outcome unknown, reconcile manually: tx={}, key={}", transactionId, paymentKey);
                    return;
                }
                if (status != STATUS_ROLLED_BACK) {
                    return;
                }
                try {
                    gateway.refund(transactionId, amount);
                } catch (RuntimeException e) {
                    log.error("Payment cancel after rollback failed: tx={}", transactionId, e);
                }
            }
        });
    }
}
