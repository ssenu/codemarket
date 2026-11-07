package kr.ac.mjc.codemarket.market.repository;

import java.util.List;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductVersionRepository extends JpaRepository<ProductVersion, Long> {

    List<ProductVersion> findByProductIdOrderByIdDesc(Long productId);

    boolean existsByProductIdAndVersion(Long productId, String version);

    long countByProductId(Long productId);
}
