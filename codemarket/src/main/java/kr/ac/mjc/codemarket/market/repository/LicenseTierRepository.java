package kr.ac.mjc.codemarket.market.repository;

import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LicenseTierRepository extends JpaRepository<LicenseTier, Long> {

    interface ProductTierCount {
        Long getProductId();

        long getCount();
    }

    List<LicenseTier> findByProductId(Long productId);

    @Query("""
            select t.product.id as productId, count(t) as count from LicenseTier t
            where t.product.id in :productIds and t.active = true group by t.product.id
            """)
    List<ProductTierCount> countActiveByProductIds(@Param("productIds") Collection<Long> productIds);
}
