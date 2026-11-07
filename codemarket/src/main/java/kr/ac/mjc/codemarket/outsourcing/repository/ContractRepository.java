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

    /** 제작자 프로필(O01)의 외주 완료·진행 중 건수. */
    long countBySellerIdAndStatus(Long sellerId, ContractStatus status);

    /** 제작자 프로필(O01)의 외주 이력: 최근에 끝난 계약 20건. */
    List<Contract> findTop20BySellerIdAndStatusOrderByCompletedAtDesc(Long sellerId, ContractStatus status);

    /** 결제가 끝난 계약(ContractStatus.PAID)이 있는 방인지. 있으면 채팅의 연락처를 가리지 않는다. */
    boolean existsByRoomIdAndStatusIn(Long roomId, Collection<ContractStatus> statuses);

    /** 대화 목록과 채팅 옆 칸의 계약 요약: 방마다 취소되지 않은 계약을 새것부터. */
    List<Contract> findByRoomIdInAndStatusNotOrderByIdDesc(Collection<Long> roomIds, ContractStatus status);
}
