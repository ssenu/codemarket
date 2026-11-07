package kr.ac.mjc.codemarket.market.repository;

import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductVersionRepository extends JpaRepository<ProductVersion, Long> {

    List<ProductVersion> findByProductIdOrderByIdDesc(Long productId);

    boolean existsByProductIdAndVersion(Long productId, String version);

    long countByProductId(Long productId);

    /** 상품마다 가장 최근에 올린 버전 하나씩. 목록 화면에서 한 번에 읽는다. */
    @Query("""
            select v from ProductVersion v
            where v.id in (select max(v2.id) from ProductVersion v2 where v2.product.id in :productIds group by v2.product.id)
            """)
    List<ProductVersion> findLatestByProductIds(@Param("productIds") Collection<Long> productIds);
}
