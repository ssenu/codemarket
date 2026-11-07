package kr.ac.mjc.codemarket.issue.dto;

import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.model.IssueType;

/**
 * M03 이슈 목록의 조건. state는 open(기본, 열림·확인됨·진행 중), closed(해결됨·반려), all이다. type은 여럿 고를 수 있고
 * 고르지 않으면 전체다. 주소의 값을 너그럽게 읽어 모르는 값은 버리고, 같은 조건의 주소를 다시 만든다.
 */
public record IssueQuery(long productId, String state, List<IssueType> types, int page) {

    public static final int PAGE_SIZE = 20;
    public static final List<String> STATES = List.of("open", "closed", "all");
    private static final int MAX_PAGE = 1000;

    public static IssueQuery from(long productId, String state, List<String> type, String page) {
        String safeState = state != null && STATES.contains(state) ? state : "open";
        List<IssueType> types = new ArrayList<>();
        for (String value : type == null ? List.<String>of() : type) {
            for (IssueType candidate : IssueType.values()) {
                if (candidate.name().equals(value) && !types.contains(candidate)) {
                    types.add(candidate);
                }
            }
        }
        types.sort(null);
        return new IssueQuery(productId, safeState, List.copyOf(types), pageNumber(page));
    }

    private static int pageNumber(String page) {
        if (page == null) {
            return 1;
        }
        try {
            long parsed = Long.parseLong(page.strip());
            return parsed < 1 ? 1 : (int) Math.min(parsed, MAX_PAGE);
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    public List<IssueStatus> statuses() {
        return switch (state) {
            case "closed" -> IssueLabels.CLOSED_STATUSES;
            case "all" -> List.of(IssueStatus.values());
            default -> IssueLabels.OPEN_STATUSES;
        };
    }

    /** 고른 유형이 없으면 모든 유형. 저장소 쿼리에 넘긴다. */
    public List<IssueType> typesOrAll() {
        return types.isEmpty() ? List.of(IssueType.values()) : types;
    }

    public String listUrl() {
        return base() + query(state, types, page);
    }

    public String urlForPage(int targetPage) {
        return base() + query(state, types, targetPage);
    }

    public String urlForState(String targetState) {
        return base() + query(targetState, types, 1);
    }

    /** 유형 하나를 켜거나 끈 주소. 페이지는 처음으로 돌아간다. */
    public String urlToggling(IssueType type) {
        List<IssueType> next = new ArrayList<>(types);
        if (!next.remove(type)) {
            next.add(type);
        }
        next.sort(null);
        return base() + query(state, next, 1);
    }

    /** 이슈 상세 주소. 목록의 조건과 페이지를 그대로 이어 간다. */
    public String issueUrl(long issueId) {
        return base() + "/" + issueId + query(state, types, page);
    }

    private String base() {
        return "/products/" + productId + "/issues";
    }

    private static String query(String state, List<IssueType> types, int page) {
        StringJoiner query = new StringJoiner("&");
        if (!"open".equals(state)) {
            query.add("state=" + state);
        }
        types.forEach(type -> query.add("type=" + type.name()));
        if (page > 1) {
            query.add("page=" + page);
        }
        return query.length() == 0 ? "" : "?" + query;
    }
}
