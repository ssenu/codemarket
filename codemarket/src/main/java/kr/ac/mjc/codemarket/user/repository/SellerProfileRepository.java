package kr.ac.mjc.codemarket.user.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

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
}
