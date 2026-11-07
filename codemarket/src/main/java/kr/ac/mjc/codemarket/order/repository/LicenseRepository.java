package kr.ac.mjc.codemarket.order.repository;

import java.util.Optional;
import kr.ac.mjc.codemarket.order.model.License;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LicenseRepository extends JpaRepository<License, Long> {

    Optional<License> findByOrderId(Long orderId);
}
