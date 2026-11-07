package kr.ac.mjc.codemarket.outsourcing.repository;

import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OutsourcingRequestRepository extends JpaRepository<OutsourcingRequest, Long> {

    List<OutsourcingRequest> findByClientIdAndStatus(Long clientId, RequestStatus status);
}
