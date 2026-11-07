package kr.ac.mjc.codemarket.order.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.order.model.License;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LicenseRepository extends JpaRepository<License, Long> {

    Optional<License> findByOrderId(Long orderId);

    List<License> findByOrderIdIn(Collection<Long> orderIds);
}
