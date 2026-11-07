package kr.ac.mjc.codemarket.support;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import kr.ac.mjc.codemarket.common.payment.PaymentGateway;
import kr.ac.mjc.codemarket.common.payment.PaymentRequest;
import kr.ac.mjc.codemarket.common.payment.PaymentResult;

/** 테스트용 결제. 승인과 취소 요청을 기록한다. 여러 스레드에서 불러도 안전하다. */
public class FakePaymentGateway implements PaymentGateway {

    public record Refund(String transactionId, long amount) {
    }

    private final List<PaymentRequest> confirms = new CopyOnWriteArrayList<>();
    private final List<Refund> refunds = new CopyOnWriteArrayList<>();
    private final AtomicInteger sequence = new AtomicInteger();
    private volatile String fixedTransactionId;
    private volatile boolean failNextRefund;

    @Override
    public PaymentResult confirm(PaymentRequest request) {
        confirms.add(request);
        String transactionId = fixedTransactionId != null ? fixedTransactionId : "fake-" + sequence.incrementAndGet();
        return new PaymentResult("fake", "MOCK", transactionId);
    }

    @Override
    public void refund(String transactionId, long amount) {
        if (failNextRefund) {
            failNextRefund = false;
            throw new IllegalStateException("fake gateway refund failure");
        }
        refunds.add(new Refund(transactionId, amount));
    }

    /** 다음 승인부터 같은 거래 번호를 돌려준다. 결제 기록 저장이 실패하는 상황을 만들 때 쓴다. */
    public void useTransactionId(String transactionId) {
        this.fixedTransactionId = transactionId;
    }

    /** 다음 취소 요청 한 번을 실패시킨다. */
    public void failNextRefund() {
        this.failNextRefund = true;
    }

    public List<PaymentRequest> confirms() {
        return List.copyOf(confirms);
    }

    public List<Refund> refunds() {
        return List.copyOf(refunds);
    }

    public void clear() {
        confirms.clear();
        refunds.clear();
        fixedTransactionId = null;
        failNextRefund = false;
    }
}
