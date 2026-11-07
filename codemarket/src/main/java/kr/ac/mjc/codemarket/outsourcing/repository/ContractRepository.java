package kr.ac.mjc.codemarket.outsourcing.repository;

import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContractRepository extends JpaRepository<Contract, Long> {

    @Query("""
            select count(c) > 0 from Contract c
            where c.status = :status and (c.client.id = :userId or c.seller.id = :userId)
            """)
    boolean existsByStatusForUser(@Param("status") ContractStatus status, @Param("userId") Long userId);

    @Query("""
            select c from Contract c
            where c.status in :statuses and (c.client.id = :userId or c.seller.id = :userId)
            """)
    List<Contract> findByStatusInForUser(@Param("statuses") Collection<ContractStatus> statuses, @Param("userId") Long userId);
}
