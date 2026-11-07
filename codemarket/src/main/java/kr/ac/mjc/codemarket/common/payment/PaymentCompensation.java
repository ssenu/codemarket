package kr.ac.mjc.codemarket.common.payment;

import java.math.BigDecimal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 결제 승인 뒤의 보상. 승인한 다음 DB가 롤백되면 승인을 취소해 돈만 빠져나가는 일이 없게 한다. 취소는 항상 WARN으로 남긴다.
 * 결제 메서드는 끝에서 flush하므로 제약 위반 같은 SQL 오류는 트랜잭션 본문에서 확정된다. 그 뒤에 COMMIT 자체가 실패하면
 * 스프링은 이를 롤백으로 알려 주는데(STATUS_UNKNOWN은 이 스택에서 오지 않는다), MySQL이 실제로는 커밋했을 수도 있다.
 * 그래도 취소한다. 기록은 두 경우를 함께 적어("DB rolled back (or commit outcome uncertain)") 흔한 확정 롤백(중복 결제 409 등)을
 * 조사거리로 잘못 알리지 않으면서, 드문 COMMIT 실패는 사람이 대사할 수 있게 한다. 실제 PG에는 대사 절차가 필요하다(스펙 15장).
 * 상품 주문(OrderService.pay)과 외주 계약(ContractService.pay)이 같은 규칙을 쓴다.
 * 결제 트랜잭션 안에서, 승인(PaymentGateway.confirm) 바로 뒤에 부른다.
 */
@Component
public class PaymentCompensation {

    private static final Logger log = LoggerFactory.getLogger(PaymentCompensation.class);

    private final PaymentGateway gateway;

    public PaymentCompensation(PaymentGateway gateway) {
        this.gateway = gateway;
    }

    /** 수수료율이 0 이상 1 미만인지 승인 전에 확인한다. 설정 오류면 결제하지 않는다. */
    public static void requireFeeRate(BigDecimal rate, String name) {
        if (rate == null || rate.signum() < 0 || rate.compareTo(BigDecimal.ONE) >= 0) {
            throw new IllegalStateException("Fee rate " + name + " must be at least 0 and below 1");
        }
    }

    /** paymentKey는 가맹점 주문 번호("order-{id}", "contract-{id}")이고 기록에만 쓴다. */
    public void cancelIfRolledBack(String transactionId, long amount, String paymentKey) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) {
                    return;
                }
                log.warn("Payment compensation: DB rolled back (or commit outcome uncertain), refunding: key={}, tx={}, amount={}",
                        paymentKey, transactionId, amount);
                try {
                    gateway.refund(transactionId, amount);
                } catch (RuntimeException e) {
                    log.error("Payment compensation refund FAILED, refund manually: key={}, tx={}, amount={}",
                            paymentKey, transactionId, amount, e);
                }
            }
        });
    }
}
