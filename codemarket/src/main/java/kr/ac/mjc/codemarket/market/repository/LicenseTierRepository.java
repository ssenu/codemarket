package kr.ac.mjc.codemarket.market.repository;

import java.util.List;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LicenseTierRepository extends JpaRepository<LicenseTier, Long> {

    List<LicenseTier> findByProductId(Long productId);
}
