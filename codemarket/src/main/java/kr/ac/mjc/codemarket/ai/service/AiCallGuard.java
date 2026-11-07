package kr.ac.mjc.codemarket.ai.service;

import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import org.springframework.stereotype.Component;

/**
 * AI 호출 비용을 지키는 메모리 안의 보조 제한. 스펙 7.4의 하루 횟수(저장된 견적 수)만으로는 막지 못하는 두 경우를 막는다.
 * <ul>
 *   <li>동시에 여러 번: 횟수는 호출이 끝나 저장한 뒤에 늘어나므로, 한꺼번에 보낸 요청은 모두 검사를 통과한다.
 *       그래서 한 사람(회원 id 또는 IP 해시)의 호출은 한 번에 하나만 받는다.</li>
 *   <li>저장되지 않는 호출의 반복: 관련 없는 설명, AI의 거절, 보낸 뒤의 실패는 저장하지 않아 횟수에 들어가지 않지만 요금은 나간다.
 *       그래서 하루에 하루 횟수만큼만 받는다. 키가 없어 보내지 않은 호출(고정 예시)은 세지 않는다.</li>
 * </ul>
 * 서버 한 대의 메모리에 둔다. 재시작하면 지워지고, 서버를 여러 대로 늘리면 공유 저장소로 옮겨야 한다(스펙 15장).
 */
@Component
public class AiCallGuard {

    public static final String BUSY = "앞선 견적을 아직 만들고 있습니다. 끝난 뒤에 다시 시도해 주세요.";
    public static final String TOO_MANY_UNSAVED = "견적을 낼 수 없는 요청이 많아 오늘은 더 받을 수 없습니다. 내일 다시 이용해 주세요.";

    /** try-with-resources로 쓴다. 닫으면 다음 호출을 받는다. */
    public interface Permit extends AutoCloseable {
        @Override
        void close();
    }

    private final Set<String> running = ConcurrentHashMap.newKeySet();
    private final Map<String, Integer> unsaved = new ConcurrentHashMap<>();
    private LocalDate day;

    /** subject는 "user:{id}" 또는 "ip:{해시}". 저장되지 않은 호출이 오늘 limit번이 되었거나 진행 중인 호출이 있으면 429. */
    public Permit enter(String subject, LocalDate today, int limit) {
        rollOver(today);
        if (unsaved.getOrDefault(subject, 0) >= limit) {
            throw BusinessException.tooManyRequests(TOO_MANY_UNSAVED);
        }
        if (!running.add(subject)) {
            throw BusinessException.tooManyRequests(BUSY);
        }
        return () -> running.remove(subject);
    }

    public void recordUnsaved(String subject, LocalDate today) {
        rollOver(today);
        unsaved.merge(subject, 1, Integer::sum);
    }

    /** 테스트가 쓴다. 진행 중인 호출과 오늘의 기록을 비운다. */
    public synchronized void clear() {
        running.clear();
        unsaved.clear();
        day = null;
    }

    private synchronized void rollOver(LocalDate today) {
        if (!today.equals(day)) {
            unsaved.clear();
            day = today;
        }
    }
}
