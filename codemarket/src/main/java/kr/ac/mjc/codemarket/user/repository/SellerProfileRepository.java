package kr.ac.mjc.codemarket.user.repository;

import java.util.Optional;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SellerProfileRepository extends JpaRepository<SellerProfile, Long> {

    boolean existsByUserId(Long userId);

    Optional<SellerProfile> findByUserId(Long userId);
}
