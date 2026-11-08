package kr.ac.mjc.codemarket.outsourcing.dto;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.StringJoiner;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.JpaSort;

/**
 * 외주 게시판(O02)의 검색 조건. 주소의 값을 너그럽게 읽어 모르는 값은 버리고, 같은 조건의 주소를 다시 만든다.
 * platforms가 비면 모든 플랫폼이다. 기본은 모집 중인 요청만(openOnly) 최신순이다.
 */
public record BoardQuery(List<Platform> platforms, Budget budget, boolean openOnly, SortOption sort, int page) {

    public static final int PAGE_SIZE = 20;
    private static final int MAX_PAGE = 1000;

    /**
     * 예산 범위(양 끝 포함). 요청의 최대 예산으로 나누고, 최소만 적은 요청("₩X 이상")은 그 최소로 나눈다.
     * 최소도 최대도 없는 "협의" 요청은 "전체"에서만 보인다.
     */
    public enum Budget {
        ALL("all", "전체", null, null),
        UNDER_1M("under1m", "100만원 미만", null, 999_999L),
        FROM_1M_TO_5M("1m-5m", "100 ~ 500만원", 1_000_000L, 5_000_000L),
        OVER_5M("over5m", "500만원 초과", 5_000_001L, null);

        private final String param;
        private final String label;
        private final Long min;
        private final Long max;

        Budget(String param, String label, Long min, Long max) {
            this.param = param;
            this.label = label;
            this.min = min;
            this.max = max;
        }

        public String getParam() {
            return param;
        }

        public String getLabel() {
            return label;
        }

        public Long getMin() {
            return min;
        }

        public Long getMax() {
            return max;
        }

        static Budget from(String param) {
            return Arrays.stream(values()).filter(b -> b.param.equals(param)).findFirst().orElse(ALL);
        }
    }

    /**
     * 예산 높은순은 예산 범위와 같은 값(최대 예산, 없으면 최소)으로 정렬하고 "협의"는 뒤로 보낸다(MySQL은 내림차순에서 NULL을 뒤에 둔다).
     * 마감 임박순은 마감일이 없는 요청을 뒤로 보낸다.
     */
    public enum SortOption {
        LATEST("latest", "최신순", Sort.by(Sort.Order.desc("id"))),
        BUDGET("budget", "예산 높은순", JpaSort.unsafe(Sort.Direction.DESC, "coalesce(r.budgetMax, r.budgetMin)").and(Sort.by(Sort.Order.desc("id")))),
        DUE("due", "마감 임박순", Sort.by(Sort.Order.asc("dueDate").nullsLast(), Sort.Order.desc("id")));

        private final String param;
        private final String label;
        private final Sort sort;

        SortOption(String param, String label, Sort sort) {
            this.param = param;
            this.label = label;
            this.sort = sort;
        }

        public String getParam() {
            return param;
        }

        public String getLabel() {
            return label;
        }

        public Sort getSort() {
            return sort;
        }

        static SortOption from(String param) {
            return Arrays.stream(values()).filter(s -> s.param.equals(param)).findFirst().orElse(LATEST);
        }
    }

    public static BoardQuery from(List<String> platform, String budget, String status, String sort, String page) {
        List<Platform> platforms = new ArrayList<>();
        if (platform != null) {
            for (String value : platform) {
                Arrays.stream(Platform.values()).filter(p -> p.name().equals(value) && !platforms.contains(p)).forEach(platforms::add);
            }
        }
        int number = 1;
        try {
            number = page == null ? 1 : Math.clamp(Integer.parseInt(page.strip()), 1, MAX_PAGE);
        } catch (NumberFormatException e) {
            number = 1;
        }
        return new BoardQuery(List.copyOf(platforms), Budget.from(budget), !"all".equals(status), SortOption.from(sort), number);
    }

    /** 검색에 넘길 플랫폼. 고르지 않았으면 모두다(빈 IN 목록을 만들지 않는다). */
    public List<Platform> searchPlatforms() {
        return platforms.isEmpty() ? List.of(Platform.values()) : platforms;
    }

    /** 좁은 화면 조건 버튼에 붙는 적용 개수: 고른 플랫폼 수 + 예산 조건 + 마감 요청 포함. 정렬은 세지 않는다. */
    public int filterCount() {
        return platforms.size() + (budget != Budget.ALL ? 1 : 0) + (openOnly ? 0 : 1);
    }

    public boolean selected(Platform platform) {
        return platforms.contains(platform);
    }

    /** 같은 조건에서 page만 바꾼 주소. */
    public String url(int pageNumber) {
        StringJoiner query = new StringJoiner("&");
        platforms.forEach(p -> query.add("platform=" + p.name()));
        if (budget != Budget.ALL) {
            query.add("budget=" + budget.param);
        }
        if (!openOnly) {
            query.add("status=all");
        }
        if (sort != SortOption.LATEST) {
            query.add("sort=" + sort.param);
        }
        if (pageNumber > 1) {
            query.add("page=" + pageNumber);
        }
        return query.length() == 0 ? "/outsourcing" : "/outsourcing?" + query;
    }
}
