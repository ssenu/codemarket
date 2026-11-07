package kr.ac.mjc.codemarket.market.repository;

import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductVersionRepository extends JpaRepository<ProductVersion, Long> {

    List<ProductVersion> findByProductIdOrderByIdDesc(Long productId);

    /** 승인 전 버전. 상품이 공개될 때 한꺼번에 승인한다. */
    List<ProductVersion> findByProductIdAndApprovedAtIsNull(Long productId);

    /** 구매자와 방문자에게 보여 줄 버전 목록(최신순). */
    List<ProductVersion> findByProductIdAndApprovedAtIsNotNullOrderByIdDesc(Long productId);

    boolean existsByProductIdAndVersion(Long productId, String version);

    long countByProductId(Long productId);

    /** 상품마다 승인된 버전 중 가장 최근 것 하나씩. 목록 화면에서 한 번에 읽는다. */
    @Query("""
            select v from ProductVersion v
            where v.id in (select max(v2.id) from ProductVersion v2 where v2.product.id in :productIds and v2.approvedAt is not null group by v2.product.id)
            """)
    List<ProductVersion> findLatestApprovedByProductIds(@Param("productIds") Collection<Long> productIds);
}
