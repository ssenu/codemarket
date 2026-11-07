package kr.ac.mjc.codemarket.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** AI 호출 보조 제한: 하루 기준 넘기기, 한 사람 한 번에 하나, 사이트 전체 동시 호출 수와 하루 호출 수. */
class AiCallGuardTest {

    private static final LocalDate D = LocalDate.of(2026, 11, 8);

    private static void assertRefused(Runnable action, String message) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(BusinessException.class, e -> {
            assertThat(e.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
            assertThat(e.getMessage()).isEqualTo(message);
        });
    }

    @Test
    void theDayOnlyMovesForwardSoALateRecordOfYesterdayStillCountsToday() {
        AiCallGuard guard = new AiCallGuard(4, 300);
        guard.enter("ip:a", D.plusDays(1), 1).close();

        guard.recordUnsaved("ip:a", D);

        assertRefused(() -> guard.enter("ip:a", D.plusDays(1), 1), AiCallGuard.TOO_MANY_UNSAVED);
    }

    @Test
    void theRunningSlotIsTakenBeforeTheUnsavedCountSoBusyWinsAndNoSlotLeaks() {
        AiCallGuard guard = new AiCallGuard(4, 300);
        AiCallGuard.Permit first = guard.enter("ip:a", D, 2);
        guard.recordUnsaved("ip:a", D);
        guard.recordUnsaved("ip:a", D);

        assertRefused(() -> guard.enter("ip:a", D, 2), AiCallGuard.BUSY);

        first.close();
        assertRefused(() -> guard.enter("ip:a", D, 2), AiCallGuard.TOO_MANY_UNSAVED);
        // 거절된 시도가 진행 중 표시를 남기지 않았다: 한도가 늘면 바로 들어올 수 있다.
        guard.enter("ip:a", D, 3).close();
    }

    @Test
    void atMostMaxConcurrentCallsRunAtOnceAcrossEveryoneAndEverySlotIsReleased() {
        AiCallGuard guard = new AiCallGuard(2, 300);
        AiCallGuard.Permit a = guard.enter("ip:a", D, 3);
        AiCallGuard.Permit b = guard.enter("ip:b", D, 3);

        assertRefused(() -> guard.enter("ip:c", D, 3), AiCallGuard.CROWDED);

        a.close();
        a.close();
        AiCallGuard.Permit c = guard.enter("ip:c", D, 3);
        // 한도에 걸려 거절된 사람은 칸을 쓰지 않았다.
        guard.recordUnsaved("ip:d", D);
        assertRefused(() -> guard.enter("ip:d", D, 1), AiCallGuard.TOO_MANY_UNSAVED);
        assertRefused(() -> guard.enter("ip:e", D, 3), AiCallGuard.CROWDED);
        b.close();
        c.close();
        guard.enter("ip:e", D, 3).close();
        guard.enter("ip:f", D, 3).close();
    }

    @Test
    void theSiteStopsAfterTheDailyTotalOfAttemptedCallsAndStartsAgainTomorrow() {
        AiCallGuard guard = new AiCallGuard(4, 2);
        guard.enter("ip:a", D, 3).close();
        guard.recordCall(D);
        guard.recordCall(D);

        assertThat(guard.callsToday()).isEqualTo(2);
        assertRefused(() -> guard.enter("ip:b", D, 3), AiCallGuard.DAILY_TOTAL_REACHED);

        guard.enter("ip:b", D.plusDays(1), 3).close();
        assertThat(guard.callsToday()).isZero();
    }

    @Test
    void bothBoundsMustBePositive() {
        assertThatThrownBy(() -> new AiCallGuard(0, 300)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new AiCallGuard(4, 0)).isInstanceOf(IllegalStateException.class);
    }
}
