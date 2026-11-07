package kr.ac.mjc.codemarket.ai.service;

import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * AI 호출 비용을 지키는 메모리 안의 보조 제한. 스펙 7.4의 하루 횟수(저장된 견적 수)만으로는 막지 못하는 두 경우를 막는다.
 * <ul>
 *   <li>동시에 여러 번: 횟수는 호출이 끝나 저장한 뒤에 늘어나므로, 한꺼번에 보낸 요청은 모두 검사를 통과한다.
 *       그래서 한 사람(회원 id 또는 IP 해시)의 호출은 한 번에 하나만 받는다.</li>
 *   <li>저장되지 않는 호출의 반복: 관련 없는 설명, AI의 거절, 보낸 뒤의 실패는 저장하지 않아 횟수에 들어가지 않지만 요금은 나간다.
 *       그래서 하루에 하루 횟수만큼만 받는다. 키가 없어 보내지 않은 호출(고정 예시)은 세지 않는다.</li>
 * </ul>
 * 사람 단위 제한만으로는 계정을 여러 개 만들거나 주소를 바꿔 가며 보내는 경우를 막지 못하므로 사이트 전체 한도도 둔다.
 * <ul>
 *   <li>동시 호출 수(app.ai.max-concurrent): 호출 하나가 최대 2분쯤 요청 스레드를 붙잡으므로 동시에 받는 수를 제한한다.</li>
 *   <li>하루 호출 시도 수(app.ai.daily-limit.total): 요금이 나갈 수 있는 호출(성공, 보낸 뒤의 실패)을 센다. 키가 없어 보내지 않은 호출은 세지 않는다.</li>
 * </ul>
 * 서버 한 대의 메모리에 둔다. 재시작하면 지워지고, 서버를 여러 대로 늘리면 공유 저장소로 옮겨야 한다(스펙 15장).
 */
@Component
public class AiCallGuard {

    public static final String BUSY = "앞선 견적을 아직 만들고 있습니다. 끝난 뒤에 다시 시도해 주세요.";
    public static final String TOO_MANY_UNSAVED = "견적을 낼 수 없는 요청이 많아 오늘은 더 받을 수 없습니다. 내일 다시 이용해 주세요.";
    public static final String CROWDED = "지금 견적 요청이 많습니다. 잠시 뒤 다시 시도해 주세요.";
    public static final String DAILY_TOTAL_REACHED = "오늘 준비된 AI 견적을 모두 썼습니다. 내일 다시 시도해 주세요.";

    /** try-with-resources로 쓴다. 닫으면 다음 호출을 받는다. */
    public interface Permit extends AutoCloseable {
        @Override
        void close();
    }

    private final Set<String> running = ConcurrentHashMap.newKeySet();
    private final Map<String, Integer> unsaved = new ConcurrentHashMap<>();
    private final Semaphore slots;
    private final int maxConcurrent;
    private final int dailyTotal;
    private LocalDate day;
    private int callsToday;

    @Autowired
    public AiCallGuard(AppProperties properties) {
        this(properties.ai().maxConcurrent(), properties.ai().dailyLimit().total());
    }

    AiCallGuard(int maxConcurrent, int dailyTotal) {
        if (maxConcurrent <= 0 || dailyTotal <= 0) {
            throw new IllegalStateException("app.ai.max-concurrent와 app.ai.daily-limit.total은 0보다 커야 합니다.");
        }
        this.maxConcurrent = maxConcurrent;
        this.slots = new Semaphore(maxConcurrent);
        this.dailyTotal = dailyTotal;
    }

    /**
     * subject는 "user:{id}" 또는 "ip:{해시}". 진행 중인 호출이 있거나, 저장되지 않은 호출이 오늘 limit번이 되었거나,
     * 사이트 전체의 오늘 호출 수나 동시 호출 수가 찼으면 429. 진행 중 표시를 먼저 잡으므로 둘이 겹치면 BUSY가 이긴다.
     */
    public Permit enter(String subject, LocalDate today, int limit) {
        rollOver(today);
        if (!running.add(subject)) {
            throw BusinessException.tooManyRequests(BUSY);
        }
        boolean slotTaken = false;
        try {
            if (unsaved.getOrDefault(subject, 0) >= limit) {
                throw BusinessException.tooManyRequests(TOO_MANY_UNSAVED);
            }
            if (callsToday() >= dailyTotal) {
                throw BusinessException.tooManyRequests(DAILY_TOTAL_REACHED);
            }
            if (!slots.tryAcquire()) {
                throw BusinessException.tooManyRequests(CROWDED);
            }
            slotTaken = true;
        } finally {
            if (!slotTaken) {
                running.remove(subject);
            }
        }
        AtomicBoolean closed = new AtomicBoolean();
        return () -> {
            if (closed.compareAndSet(false, true)) {
                slots.release();
                running.remove(subject);
            }
        };
    }

    /** 저장되지 않은 채 요금이 나갔을 호출 하나를 센다. */
    public void recordUnsaved(String subject, LocalDate today) {
        rollOver(today);
        unsaved.merge(subject, 1, Integer::sum);
    }

    /** AI를 실제로 부른 시도(성공, 보낸 뒤의 실패) 하나를 사이트 전체의 하루 횟수에 센다. */
    public synchronized void recordCall(LocalDate today) {
        rollOver(today);
        callsToday++;
    }

    /** 오늘 센 호출 시도 수. */
    public synchronized int callsToday() {
        return callsToday;
    }

    /** 테스트가 쓴다. 진행 중인 호출과 오늘의 기록을 비운다. */
    public synchronized void clear() {
        running.clear();
        unsaved.clear();
        slots.drainPermits();
        slots.release(maxConcurrent);
        day = null;
        callsToday = 0;
    }

    private synchronized void rollOver(LocalDate today) {
        // 날짜는 앞으로만 간다. 늦게 도착한 어제 기록이 하루를 되돌려 오늘 기록을 지우지 못하게 한다.
        if (day == null || today.isAfter(day)) {
            unsaved.clear();
            callsToday = 0;
            day = today;
        }
    }
}
