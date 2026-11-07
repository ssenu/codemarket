package kr.ac.mjc.codemarket.outsourcing.repository;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContractRepository extends JpaRepository<Contract, Long> {

    /** 계약 행을 잠근다. 같은 계약의 동의, 결제, 취소, 마일스톤 처리와 자동 승인이 줄을 서서 서로 덮어쓰지 않게 한다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Contract> findWithLockById(Long id);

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

    /** 내 정보(U01)의 내 외주: 내가 의뢰인이거나 제작자인 계약을 새것부터. */
    @Query("select c from Contract c where c.client.id = :userId or c.seller.id = :userId order by c.id desc")
    List<Contract> findForParty(@Param("userId") Long userId, Pageable pageable);

    /** 결제가 끝난 계약(ContractStatus.PAID)이 있는 방인지. 있으면 채팅의 연락처를 가리지 않는다. */
    boolean existsByRoomIdAndStatusIn(Long roomId, Collection<ContractStatus> statuses);

    /** 대화 목록과 채팅 옆 칸의 계약 요약: 방마다 취소되지 않은 계약을 새것부터. */
    List<Contract> findByRoomIdInAndStatusNotOrderByIdDesc(Collection<Long> roomIds, ContractStatus status);
}
