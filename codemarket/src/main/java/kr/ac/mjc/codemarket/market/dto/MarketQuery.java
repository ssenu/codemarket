package kr.ac.mjc.codemarket.market.dto;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import org.springframework.data.domain.Sort;

/** 마켓 목록의 검색 조건. 주소의 값을 너그럽게 읽어 모르는 값은 버리고, 같은 조건의 주소를 다시 만든다. */
public record MarketQuery(String q, List<ProductCategory> categories, List<ProductType> types, Long minPrice, Long maxPrice,
        boolean free, List<String> operatingSystems, List<String> techStack, SortOption sort, int page) {

    public static final int PAGE_SIZE = 20;
    private static final int MAX_QUERY_LENGTH = 100;
    private static final int MAX_PAGE = 1000;

    public enum SortOption {
        POPULAR("popular", "인기순", Sort.by(Sort.Order.desc("salesCount"), Sort.Order.desc("id"))),
        LATEST("latest", "최신순", Sort.by(Sort.Order.desc("publishedAt"), Sort.Order.desc("id"))),
        RATING("rating", "평점순", Sort.by(Sort.Order.desc("ratingAvg"), Sort.Order.desc("ratingCount"), Sort.Order.desc("id"))),
        PRICE("price", "낮은 가격", Sort.by(Sort.Order.asc("minPrice"), Sort.Order.desc("id")));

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
            for (SortOption option : values()) {
                if (option.param.equals(param)) {
                    return option;
                }
            }
            return POPULAR;
        }
    }

    public static MarketQuery from(String q, List<String> category, List<String> type, String minPrice, String maxPrice,
            List<String> os, List<String> tech, String sort, String page) {
        return from(q, category, type, minPrice, maxPrice, os, tech, sort, page, null);
    }

    /** free가 "true"일 때만 무료 상품으로 좁힌다. */
    public static MarketQuery from(String q, List<String> category, List<String> type, String minPrice, String maxPrice,
            List<String> os, List<String> tech, String sort, String page, String free) {
        String text = q == null ? "" : q.strip();
        if (text.length() > MAX_QUERY_LENGTH) {
            text = text.substring(0, MAX_QUERY_LENGTH);
        }
        List<ProductCategory> categories = new ArrayList<>();
        for (String value : nonNull(category)) {
            for (ProductCategory candidate : ProductCategory.values()) {
                if (candidate.name().equals(value) && !categories.contains(candidate)) {
                    categories.add(candidate);
                }
            }
        }
        List<ProductType> types = new ArrayList<>();
        for (String value : nonNull(type)) {
            for (ProductType candidate : ProductType.values()) {
                if (candidate.name().equals(value) && !types.contains(candidate)) {
                    types.add(candidate);
                }
            }
        }
        List<String> systems = nonNull(os).stream().filter(ProductOptions.OPERATING_SYSTEMS::contains).distinct().toList();
        List<String> stacks = nonNull(tech).stream().map(String::strip).filter(v -> !v.isEmpty() && v.length() <= 50)
                .distinct().limit(10).toList();
        Long pageNumber = number(page);
        int safePage = pageNumber == null || pageNumber < 1 ? 1 : (int) Math.min(pageNumber, MAX_PAGE);
        return new MarketQuery(text.isEmpty() ? null : text, List.copyOf(categories), List.copyOf(types), number(minPrice),
                number(maxPrice), "true".equals(free), systems, stacks, SortOption.from(sort), safePage);
    }

    public static MarketQuery empty() {
        return from(null, null, null, null, null, null, null, null, null, null);
    }

    private static List<String> nonNull(List<String> values) {
        return values == null ? List.of() : values.stream().filter(v -> v != null).toList();
    }

    private static Long number(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            long parsed = Long.parseLong(value.strip());
            return parsed < 0 ? null : parsed;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public String url() {
        return url(page, null, null);
    }

    public String urlForPage(int targetPage) {
        return url(targetPage, null, null);
    }

    /** 조건 하나를 뺀 주소. 페이지는 처음으로 돌아간다. */
    public String urlWithout(String name, String value) {
        return url(1, name, value);
    }

    private String url(int targetPage, String dropName, String dropValue) {
        StringJoiner query = new StringJoiner("&");
        add(query, "q", q, dropName, dropValue);
        categories.forEach(c -> add(query, "category", c.name(), dropName, dropValue));
        types.forEach(t -> add(query, "type", t.name(), dropName, dropValue));
        add(query, "minPrice", minPrice == null ? null : minPrice.toString(), dropName, dropValue);
        add(query, "maxPrice", maxPrice == null ? null : maxPrice.toString(), dropName, dropValue);
        add(query, "free", free ? "true" : null, dropName, dropValue);
        operatingSystems.forEach(os -> add(query, "os", os, dropName, dropValue));
        techStack.forEach(tech -> add(query, "tech", tech, dropName, dropValue));
        if (sort != SortOption.POPULAR) {
            add(query, "sort", sort.getParam(), null, null);
        }
        if (targetPage > 1) {
            add(query, "page", String.valueOf(targetPage), null, null);
        }
        return query.length() == 0 ? "/market" : "/market?" + query;
    }

    private static void add(StringJoiner query, String name, String value, String dropName, String dropValue) {
        if (value == null || (name.equals(dropName) && value.equals(dropValue))) {
            return;
        }
        query.add(name + "=" + URLEncoder.encode(value, StandardCharsets.UTF_8));
    }
}
