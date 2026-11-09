package kr.ac.mjc.codemarket.market.repository;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.ArrayList;
import java.util.List;
import kr.ac.mjc.codemarket.market.dto.MarketQuery;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import org.springframework.data.jpa.domain.Specification;

/** 마켓 목록 검색 조건. 공개 상품만 찾는다. 같은 필터 안의 값은 하나라도 맞으면 되고, 필터끼리는 모두 맞아야 한다. */
public final class ProductSearch {

    private ProductSearch() {
    }

    public static Specification<Product> matching(MarketQuery query) {
        return (root, criteria, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("status"), ProductStatus.PUBLISHED));
            if (query.q() != null) {
                // MySQL 기본 정렬은 대소문자를 구분하지 않는다. 사용자가 입력한 %와 _는 글자 그대로 찾는다.
                String pattern = "%" + escapeLike(query.q()) + "%";
                predicates.add(cb.or(cb.like(root.get("title"), pattern, '\\'), cb.like(root.get("summary"), pattern, '\\')));
            }
            if (!query.categories().isEmpty()) {
                predicates.add(root.get("category").in(query.categories()));
            }
            if (!query.types().isEmpty()) {
                predicates.add(root.get("type").in(query.types()));
            }
            if (query.minPrice() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("minPrice"), query.minPrice()));
            }
            if (query.maxPrice() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("minPrice"), query.maxPrice()));
            }
            if (query.free()) {
                // minPrice는 판매 중인 등급 가운데 가장 싼 가격이다. 0이면 무료 등급이 있다.
                predicates.add(cb.equal(root.get("minPrice"), 0L));
            }
            if (!query.operatingSystems().isEmpty()) {
                predicates.add(hasAny(root, criteria, cb, "operatingSystems", query.operatingSystems()));
            }
            if (!query.techStack().isEmpty()) {
                predicates.add(hasAny(root, criteria, cb, "techStack", query.techStack()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static Predicate hasAny(Root<Product> root, CriteriaQuery<?> criteria, CriteriaBuilder cb, String collection, List<String> values) {
        Subquery<Long> sub = criteria.subquery(Long.class);
        Root<Product> product = sub.from(Product.class);
        Join<Product, String> value = product.join(collection);
        sub.select(product.get("id")).where(cb.equal(product.get("id"), root.get("id")), value.in(values));
        return cb.exists(sub);
    }

    private static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
