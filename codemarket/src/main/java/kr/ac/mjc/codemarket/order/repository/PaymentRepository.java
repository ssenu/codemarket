package kr.ac.mjc.codemarket.order.repository;

import java.util.Optional;
import kr.ac.mjc.codemarket.order.model.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByOrderId(Long orderId);

    Optional<Payment> findByContractId(Long contractId);
}
