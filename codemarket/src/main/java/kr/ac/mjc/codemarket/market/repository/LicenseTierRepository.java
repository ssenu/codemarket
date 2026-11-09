package kr.ac.mjc.codemarket.market.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LicenseTierRepository extends JpaRepository<LicenseTier, Long> {

    interface ProductTierCount {
        Long getProductId();

        long getCount();
    }

    /** 영속성 컨텍스트에 캐시된 엔티티가 아니라 DB의 현재 가격을 읽는다(잠금 뒤 재확인용). */
    @Query("select t.price from LicenseTier t where t.id = :id")
    Optional<Long> findPriceById(@Param("id") long id);

    List<LicenseTier> findByProductId(Long productId);

    @Query("""
            select t.product.id as productId, count(t) as count from LicenseTier t
            where t.product.id in :productIds and t.active = true group by t.product.id
            """)
    List<ProductTierCount> countActiveByProductIds(@Param("productIds") Collection<Long> productIds);
}
