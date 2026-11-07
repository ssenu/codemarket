package kr.ac.mjc.codemarket.order.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

/** 감싼 타입과 @NotNull을 쓴다. 원시 타입은 값이 빠졌을 때 Jackson 3이 이유 없는 400을 내기 때문이다. */
public final class OrderRequests {

    private OrderRequests() {
    }

    public record CreateOrderRequest(@NotNull(message = "라이선스를 선택해 주세요.") Long licenseTierId) {
    }

    /** 디지털 콘텐츠 청약철회 제한 고지에 동의해야 결제한다(전자상거래법 제17조). */
    public record PayRequest(
            @NotNull(message = "환불 안내에 동의해 주세요.") @AssertTrue(message = "환불 안내에 동의해 주세요.") Boolean refundPolicyAgreed) {
    }

    public record OrderCreated(long id) {
    }
}
