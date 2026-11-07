package kr.ac.mjc.codemarket.ai.controller;

import jakarta.servlet.http.HttpSession;
import java.util.ArrayList;
import java.util.List;
import org.springframework.web.util.WebUtils;

/**
 * 이 세션에서 만든 견적 id(최근 20개). 스펙 7.4의 "본인 것이거나 현재 세션에서 만든 견적"에서 "현재 세션"을 판단한다.
 * 비회원은 이 목록으로 방금 만든 결과(/ai/estimate?result={id})를 보고, 로그인한 뒤에도 외주 요청서(/outsourcing/new?estimateId=)로
 * 가져갈 수 있다. 로그인할 때 Spring Security는 세션 id만 바꾸고 속성은 옮기므로 목록이 남는다. 로그아웃하면 사라진다.
 */
public final class AiSessionEstimates {

    static final String ATTRIBUTE = AiSessionEstimates.class.getName();
    static final int MAX = 20;

    private AiSessionEstimates() {
    }

    public static void remember(HttpSession session, long estimateId) {
        synchronized (WebUtils.getSessionMutex(session)) {
            List<Long> ids = new ArrayList<>(ids(session));
            ids.remove(Long.valueOf(estimateId));
            ids.add(estimateId);
            while (ids.size() > MAX) {
                ids.removeFirst();
            }
            session.setAttribute(ATTRIBUTE, ids);
        }
    }

    /** 세션이 없으면 빈 목록. */
    public static List<Long> ids(HttpSession session) {
        if (session == null) {
            return List.of();
        }
        Object value = session.getAttribute(ATTRIBUTE);
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        return list.stream().filter(Long.class::isInstance).map(Long.class::cast).toList();
    }
}
