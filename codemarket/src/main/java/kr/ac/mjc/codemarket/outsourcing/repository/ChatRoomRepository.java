package kr.ac.mjc.codemarket.outsourcing.repository;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {

    /** 방 행을 잠그고 읽는다. 같은 방에 동시에 쓰는 요청이 줄을 서게 한다(메시지를 넣기 전에 방을 잠그는 순서). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ChatRoom> findWithLockById(Long id);

    /** 요청 없이 문의만 하는 방. 같은 의뢰인과 판매자 사이에 하나만 둔다(ChatRoomService가 회원 행을 잠그고 찾는다). */
    Optional<ChatRoom> findFirstByClientIdAndSellerIdAndRequestIsNullOrderByIdAsc(Long clientId, Long sellerId);

    /** 대화 목록: 내가 의뢰인이거나 판매자인 방을 최근 메시지 순으로. */
    @Query("""
            select r from ChatRoom r
            where r.client.id = :userId or r.seller.id = :userId
            order by coalesce(r.lastMessageAt, r.createdAt) desc, r.id desc
            """)
    List<ChatRoom> findForMember(@Param("userId") Long userId, Pageable pageable);

    /** 마지막 메시지 시각. 두 사람이 동시에 보내도 서로 덮어쓰지 않게 엔티티 대신 UPDATE 한 줄로 바꾼다. */
    @Modifying(flushAutomatically = true)
    @Query("update ChatRoom r set r.lastMessageAt = :now where r.id = :roomId")
    int touch(@Param("roomId") Long roomId, @Param("now") LocalDateTime now);

    /** 읽은 위치는 앞으로만 움직인다. 상대의 읽은 위치와 마지막 메시지 시각을 덮어쓰지 않게 이 칸만 바꾼다. */
    @Modifying(flushAutomatically = true)
    @Query("""
            update ChatRoom r set r.clientLastReadId = :messageId
            where r.id = :roomId and (r.clientLastReadId is null or r.clientLastReadId < :messageId)
            """)
    int markClientRead(@Param("roomId") Long roomId, @Param("messageId") Long messageId);

    @Modifying(flushAutomatically = true)
    @Query("""
            update ChatRoom r set r.sellerLastReadId = :messageId
            where r.id = :roomId and (r.sellerLastReadId is null or r.sellerLastReadId < :messageId)
            """)
    int markSellerRead(@Param("roomId") Long roomId, @Param("messageId") Long messageId);
}
