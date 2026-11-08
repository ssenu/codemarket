package kr.ac.mjc.codemarket.market.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    interface CategoryCount {
        ProductCategory getCategory();

        long getCount();
    }

    interface TechCount {
        String getTech();

        long getCount();
    }

    /** 판매자 상품들의 리뷰 수 합과 (평점 × 리뷰 수) 합. 리뷰 수로 가중한 평균 평점을 낸다. */
    interface RatingTotals {
        Number getRatingCount();

        Number getRatingSum();
    }

    List<Product> findBySellerIdAndStatusIn(Long sellerId, Collection<ProductStatus> statuses);

    long countBySellerIdAndStatus(Long sellerId, ProductStatus status);

    /** 제작자 프로필(O01)의 판매 상품: 그 판매자의 공개 상품을 판매 수 순으로 20개까지. 전체 수는 countBySellerIdAndStatus로 센다. */
    List<Product> findTop20BySellerIdAndStatusOrderBySalesCountDescIdDesc(Long sellerId, ProductStatus status);

    /** 제작자 프로필(O01)의 평균 별점 재료. 화면에 보이는 20개가 아니라 그 상태의 상품 전부를 센다. */
    @Query("""
            select coalesce(sum(p.ratingCount), 0) as ratingCount, coalesce(sum(p.ratingAvg * p.ratingCount), 0) as ratingSum
            from Product p where p.seller.id = :sellerId and p.status = :status
            """)
    RatingTotals ratingTotals(@Param("sellerId") Long sellerId, @Param("status") ProductStatus status);

    /** 상품 상세의 "함께 보면 좋은 상품": 같은 카테고리의 다른 공개 상품을 판매 수 순으로. */
    List<Product> findTop4ByStatusAndCategoryAndIdNotOrderBySalesCountDescIdDesc(ProductStatus status, ProductCategory category, Long id);

    /**
     * AI 견적의 추천 상품(스펙 7.4): 공개 상품 중 카테고리가 같거나 기술 태그가 하나라도 겹치는 것을 평점순으로.
     * 태그 비교는 컬럼 정렬 규칙(utf8mb4_0900_ai_ci)을 따라 대소문자를 가리지 않는다. 탈퇴한 판매자의 상품은 숨김이 되지만,
     * 판매자 상태도 함께 본다. tags가 비어 있으면 카테고리로만 고른다.
     */
    @Query("""
            select distinct p from Product p left join p.techStack t
            where p.status = kr.ac.mjc.codemarket.market.model.ProductStatus.PUBLISHED
              and p.seller.status = kr.ac.mjc.codemarket.user.model.UserStatus.ACTIVE
              and (p.category = :category or t in :tags)
            order by p.ratingAvg desc, p.ratingCount desc, p.id desc
            """)
    List<Product> findRecommended(@Param("category") ProductCategory category, @Param("tags") Collection<String> tags, Pageable pageable);

    @Query("select p.category as category, count(p) as count from Product p where p.status = :status group by p.category")
    List<CategoryCount> countByCategory(@Param("status") ProductStatus status);

    @Query("select t as tech, count(p) as count from Product p join p.techStack t where p.status = :status group by t order by count(p) desc, t asc")
    List<TechCount> countByTech(@Param("status") ProductStatus status, Pageable pageable);

    /** 최근 판매가 많은 공개 상품. 이번 주 판매가 같으면 전체 판매 수로 정렬한다. */
    @Query("""
            select p from Product p
            where p.status = kr.ac.mjc.codemarket.market.model.ProductStatus.PUBLISHED
            order by (select count(o) from Order o where o.product = p and o.status in :paid and o.paidAt >= :since) desc,
                     p.salesCount desc, p.id desc
            """)
    List<Product> findPopularSince(@Param("paid") Collection<OrderStatus> paid, @Param("since") LocalDateTime since, Pageable pageable);

    /**
     * 공개 상품이면 판매 수를 1 올리고 바뀐 행 수를 돌려준다. 엔티티의 @Version 검사 대신 조건부 UPDATE를 써서
     * 같은 상품을 동시에 산 사람끼리 409로 충돌하지 않는다. version도 올려, 그사이 상품을 숨기거나 고친 요청
     * (탈퇴 처리 포함)은 낙관적 잠금으로 실패하게 한다.
     */
    @Modifying
    @Query("""
            update Product p set p.salesCount = p.salesCount + 1, p.version = p.version + 1
            where p.id = :id and p.status = kr.ac.mjc.codemarket.market.model.ProductStatus.PUBLISHED
            """)
    int increaseSalesIfPublished(@Param("id") long id);

    /**
     * 환불하면 판매 수를 1 줄인다. 0 밑으로 내려가지 않는다. version도 올려, 환불 전에 상품을 읽어 둔 요청이
     * 나중에 엔티티를 저장하며 옛 판매 수를 덮어쓰지 못하게 한다(낙관적 잠금으로 실패한다).
     */
    @Modifying
    @Query("update Product p set p.salesCount = p.salesCount - 1, p.version = p.version + 1 where p.id = :id and p.salesCount > 0")
    int decreaseSales(@Param("id") long id);
}
