package kr.ac.mjc.codemarket.user.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SellerProfileRepository extends JpaRepository<SellerProfile, Long> {

    /** 판매자별 공개 상품 통계. ratingSum은 상품 평점 × 리뷰 수의 합이다. */
    interface SellerStats {
        Long getUserId();

        Number getProductCount();

        Number getSalesCount();

        Number getRatingSum();

        Number getRatingCount();
    }

    boolean existsByUserId(Long userId);

    Optional<SellerProfile> findByUserId(Long userId);

    List<SellerProfile> findByUserIdIn(Collection<Long> userIds);

    /** 외주를 받는 활동 중인 판매자를 공개 상품 판매 수 순으로. 탈퇴한 판매자는 외주를 받지 않고 상태도 WITHDRAWN이라 빠진다. */
    @Query("""
            select u.id as userId, count(p.id) as productCount, coalesce(sum(p.salesCount), 0) as salesCount,
                   coalesce(sum(p.ratingAvg * p.ratingCount), 0) as ratingSum, coalesce(sum(p.ratingCount), 0) as ratingCount
            from SellerProfile sp join sp.user u
            left join Product p on p.seller = u and p.status = kr.ac.mjc.codemarket.market.model.ProductStatus.PUBLISHED
            where sp.outsourcingAvailable = true and u.status = kr.ac.mjc.codemarket.user.model.UserStatus.ACTIVE
            group by u.id
            order by coalesce(sum(p.salesCount), 0) desc, u.id asc
            """)
    List<SellerStats> findPopularOutsourcingSellers(Pageable pageable);

    /**
     * AI 견적의 추천 제작자(스펙 7.4, 6.4): 외주를 받는 활동 중인 판매자 중 기술 태그가 겹치는 사람을 평점순으로.
     * 평점은 공개 상품 평점을 리뷰 수로 가중 평균한 값이고, 리뷰가 없는 판매자는 뒤로 간다(MySQL은 내림차순에서 NULL을 마지막에 둔다).
     */
    @Query("""
            select u.id as userId, count(p.id) as productCount, coalesce(sum(p.salesCount), 0) as salesCount,
                   coalesce(sum(p.ratingAvg * p.ratingCount), 0) as ratingSum, coalesce(sum(p.ratingCount), 0) as ratingCount
            from SellerProfile sp join sp.user u
            left join Product p on p.seller = u and p.status = kr.ac.mjc.codemarket.market.model.ProductStatus.PUBLISHED
            where sp.outsourcingAvailable = true and u.status = kr.ac.mjc.codemarket.user.model.UserStatus.ACTIVE
              and u.id not in :excludedUserIds
              and exists (select t from SellerProfile tagged join tagged.techStack t where tagged = sp and t in :tags)
            group by u.id
            order by coalesce(sum(p.ratingAvg * p.ratingCount), 0) / nullif(coalesce(sum(p.ratingCount), 0), 0) desc,
                     coalesce(sum(p.ratingCount), 0) desc, u.id asc
            """)
    List<SellerStats> findRecommendedByTags(@Param("tags") Collection<String> tags,
            @Param("excludedUserIds") Collection<Long> excludedUserIds, Pageable pageable);

    /** 태그로 다 채우지 못했을 때: 그 카테고리의 공개 상품이 있는, 외주를 받는 활동 중인 판매자를 평점순으로. */
    @Query("""
            select u.id as userId, count(p.id) as productCount, coalesce(sum(p.salesCount), 0) as salesCount,
                   coalesce(sum(p.ratingAvg * p.ratingCount), 0) as ratingSum, coalesce(sum(p.ratingCount), 0) as ratingCount
            from SellerProfile sp join sp.user u
            left join Product p on p.seller = u and p.status = kr.ac.mjc.codemarket.market.model.ProductStatus.PUBLISHED
            where sp.outsourcingAvailable = true and u.status = kr.ac.mjc.codemarket.user.model.UserStatus.ACTIVE
              and u.id not in :excludedUserIds
              and exists (select c from Product c where c.seller = u
                          and c.status = kr.ac.mjc.codemarket.market.model.ProductStatus.PUBLISHED and c.category = :category)
            group by u.id
            order by coalesce(sum(p.ratingAvg * p.ratingCount), 0) / nullif(coalesce(sum(p.ratingCount), 0), 0) desc,
                     coalesce(sum(p.ratingCount), 0) desc, u.id asc
            """)
    List<SellerStats> findRecommendedByCategory(@Param("category") ProductCategory category,
            @Param("excludedUserIds") Collection<Long> excludedUserIds, Pageable pageable);
}
