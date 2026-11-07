package kr.ac.mjc.codemarket.outsourcing.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.model.MilestoneStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MilestoneRepository extends JpaRepository<Milestone, Long> {

    /** 마일스톤의 계약 id만 읽는다. 계약 행을 잠근 뒤에 마일스톤을 읽기 위해서다(엔티티를 먼저 읽으면 잠금 전의 값이 남는다). */
    @Query("select m.contract.id from Milestone m where m.id = :id")
    Optional<Long> findContractIdById(@Param("id") Long id);

    /** 자동 승인 대상: cutoff 이전에 납품되어 아직 승인을 기다리는 마일스톤의 id(스펙 7.6). */
    @Query("select m.id from Milestone m where m.status = :status and m.deliveredAt <= :cutoff order by m.id")
    List<Long> findIdsByStatusDeliveredBefore(@Param("status") MilestoneStatus status, @Param("cutoff") LocalDateTime cutoff);
}
