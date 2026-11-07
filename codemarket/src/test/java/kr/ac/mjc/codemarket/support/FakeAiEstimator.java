package kr.ac.mjc.codemarket.support;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import kr.ac.mjc.codemarket.ai.model.Difficulty;
import kr.ac.mjc.codemarket.ai.service.AiAnalysis;
import kr.ac.mjc.codemarket.ai.service.AiAnalysis.Factor;
import kr.ac.mjc.codemarket.ai.service.AiAnalysis.Feature;
import kr.ac.mjc.codemarket.ai.service.AiEstimator;
import kr.ac.mjc.codemarket.ai.service.AiUnavailableException;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;

/**
 * 테스트용 AI. 실제로 호출하지 않고, 정해 둔 답을 돌려주며 받은 입력을 기록한다. 여러 스레드에서 불러도 안전하다.
 * 기본 답은 shop(): 기능 5개, 공수 24일(570만~1,010만 원, 4~7주), 웹 템플릿, 태그 Next.js·MySQL.
 */
public class FakeAiEstimator implements AiEstimator {

    public record Call(String input, Platform platform) {
    }

    private final List<Call> calls = new CopyOnWriteArrayList<>();
    private volatile Supplier<AiAnalysis> answer = FakeAiEstimator::shop;
    private volatile CountDownLatch entered;
    private volatile CountDownLatch release;

    /** 쇼핑몰 견적: 상 1, 중 2, 하 2 = 24일. */
    public static AiAnalysis shop() {
        return AiAnalysis.estimated(
                List.of(new Feature("상품 관리", "상품 등록과 재고", Difficulty.HIGH),
                        new Feature("장바구니", "담기와 수량 변경", Difficulty.MEDIUM),
                        new Feature("결제", "카드 결제 연동", Difficulty.MEDIUM),
                        new Feature("회원", "가입과 로그인", Difficulty.LOW),
                        new Feature("주문 알림", "주문 메일 보내기", Difficulty.LOW)),
                List.of(new Factor("디자인 수준", "맞춤 디자인이면 늘어납니다.")),
                ProductCategory.WEB_TEMPLATE,
                List.of("Next.js", "MySQL"));
    }

    @Override
    public AiAnalysis analyze(String input, Platform platform) {
        calls.add(new Call(input, platform));
        CountDownLatch enteredLatch = entered;
        CountDownLatch releaseLatch = release;
        if (enteredLatch != null && releaseLatch != null) {
            enteredLatch.countDown();
            try {
                if (!releaseLatch.await(30, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("release 되지 않았습니다");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
        return answer.get();
    }

    /** 다음 호출부터 이 답을 돌려준다. */
    public void answer(AiAnalysis analysis) {
        this.answer = () -> analysis;
    }

    /** 다음 호출부터 키가 없는 것처럼 실패한다(아무것도 보내지 않음). */
    public void failNotConfigured() {
        this.answer = () -> {
            throw AiUnavailableException.notConfigured();
        };
    }

    /** 다음 호출부터 보낸 뒤 실패한 것처럼 실패한다(시간 초과 등). */
    public void failCall() {
        this.answer = () -> {
            throw AiUnavailableException.callFailed("fake failure", null);
        };
    }

    /** 다음 호출이 entered를 내리고 release가 내려갈 때까지 기다리게 한다. 동시 요청 테스트가 쓴다. */
    public void hold(CountDownLatch entered, CountDownLatch release) {
        this.entered = entered;
        this.release = release;
    }

    public List<Call> calls() {
        return List.copyOf(calls);
    }

    public void reset() {
        calls.clear();
        answer = FakeAiEstimator::shop;
        entered = null;
        release = null;
    }
}
