package kr.ac.mjc.codemarket.market.dto;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;

/** 마켓 목록 화면에 필요한 값. 필터 선택지, 결과, 선택한 조건 태그, 페이지 링크를 담는다. */
public record MarketPage(MarketQuery query, List<ProductCard> products, long total, List<FacetOption> categories,
        List<FacetOption> types, List<FacetOption> operatingSystems, List<FacetOption> techStack, List<FacetOption> sorts,
        List<ActiveFilter> activeFilters, List<PageLink> pages, String previousUrl, String nextUrl) {

    /** 필터 선택지. icon은 홈의 카테고리 칸에서만 쓴다. */
    public record FacetOption(String value, String label, String icon, long count, boolean checked) {
    }

    public record ActiveFilter(String label, String removeUrl) {
    }

    public record PageLink(int number, String url, boolean active) {
    }

    /** 좁은 화면 필터 버튼에 붙는 적용 개수: 체크한 카테고리·유형·OS·기술 스택 수 + 가격 조건(최소·최대 합쳐 1) + "무료만". 검색어와 정렬은 세지 않는다. */
    public int filterCount() {
        long checked = Stream.of(categories, types, operatingSystems, techStack)
                .flatMap(List::stream).filter(FacetOption::checked).count();
        return (int) checked + (query.minPrice() != null || query.maxPrice() != null ? 1 : 0)
                + (query.free() ? 1 : 0);
    }

    public static MarketPage of(MarketQuery query, List<ProductCard> products, long total, int totalPages,
            Map<ProductCategory, Long> categoryCounts, List<String> popularTech) {
        List<FacetOption> categories = categoryOptions(categoryCounts, query.categories());
        List<FacetOption> types = new ArrayList<>();
        for (ProductType type : ProductType.values()) {
            types.add(new FacetOption(type.name(), ProductOptions.typeLabel(type), null, 0, query.types().contains(type)));
        }
        List<FacetOption> systems = ProductOptions.OPERATING_SYSTEMS.stream()
                .map(os -> new FacetOption(os, os, null, 0, query.operatingSystems().contains(os))).toList();
        Set<String> techValues = new LinkedHashSet<>(query.techStack());
        techValues.addAll(popularTech);
        List<FacetOption> tech = techValues.stream()
                .map(t -> new FacetOption(t, t, null, 0, query.techStack().contains(t))).toList();
        List<FacetOption> sorts = new ArrayList<>();
        for (MarketQuery.SortOption sort : MarketQuery.SortOption.values()) {
            sorts.add(new FacetOption(sort.getParam(), sort.getLabel(), null, 0, query.sort() == sort));
        }

        List<ActiveFilter> active = new ArrayList<>();
        if (query.q() != null) {
            active.add(new ActiveFilter("검색: " + query.q(), query.urlWithout("q", query.q())));
        }
        query.categories().forEach(c -> active.add(new ActiveFilter(c.getLabel(), query.urlWithout("category", c.name()))));
        query.types().forEach(t -> active.add(new ActiveFilter(ProductOptions.typeLabel(t), query.urlWithout("type", t.name()))));
        if (query.minPrice() != null) {
            active.add(new ActiveFilter("%,d원 이상".formatted(query.minPrice()), query.urlWithout("minPrice", query.minPrice().toString())));
        }
        if (query.maxPrice() != null) {
            active.add(new ActiveFilter("%,d원 이하".formatted(query.maxPrice()), query.urlWithout("maxPrice", query.maxPrice().toString())));
        }
        if (query.free()) {
            active.add(new ActiveFilter("무료", query.urlWithout("free", "true")));
        }
        query.operatingSystems().forEach(os -> active.add(new ActiveFilter(os, query.urlWithout("os", os))));
        query.techStack().forEach(t -> active.add(new ActiveFilter(t, query.urlWithout("tech", t))));

        List<PageLink> pages = new ArrayList<>();
        int first = Math.max(1, Math.min(query.page() - 2, totalPages - 4));
        int last = Math.min(totalPages, first + 4);
        for (int number = first; number <= last; number++) {
            pages.add(new PageLink(number, query.urlForPage(number), number == query.page()));
        }
        String previous = query.page() > 1 && totalPages > 0 ? query.urlForPage(Math.min(query.page() - 1, totalPages)) : null;
        String next = query.page() < totalPages ? query.urlForPage(query.page() + 1) : null;
        return new MarketPage(query, products, total, categories, types, systems, tech, sorts, active, pages, previous, next);
    }

    /** 카테고리 8개와 공개 상품 수. 홈의 카테고리 칸도 이 값을 쓴다. */
    public static List<FacetOption> categoryOptions(Map<ProductCategory, Long> counts, List<ProductCategory> checked) {
        List<FacetOption> options = new ArrayList<>();
        for (ProductCategory category : ProductCategory.values()) {
            options.add(new FacetOption(category.name(), category.getLabel(), ProductOptions.categoryIcon(category),
                    counts.getOrDefault(category, 0L), checked.contains(category)));
        }
        return options;
    }
}
