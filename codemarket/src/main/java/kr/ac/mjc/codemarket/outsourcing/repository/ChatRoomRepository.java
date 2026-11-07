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

    /** 요청 없이 문의만 하는 방. 같은 의뢰인과 판매자 사이에 하나만 둔다(ChatRoomService가 회원 행을 잠그고 찾는다). */
    Optional<ChatRoom> findFirstByClientIdAndSellerIdAndRequestIsNullOrderByIdAsc(Long clientId, Long sellerId);

    /** 요청에서 열린 방. 공개 요청은 고른 제안마다, 지정 요청은 하나다. */
    List<ChatRoom> findByRequestIdOrderByIdAsc(Long requestId);

    /** 같은 의뢰인·제작자·요청이면 기존 방을 다시 쓴다(스펙 5.2). 요청 행을 잠그고 찾는다. */
    Optional<ChatRoom> findFirstByRequestIdAndSellerIdOrderByIdAsc(Long requestId, Long sellerId);

    /** 방 행을 잠근다. 같은 방의 견적 보내기, 수락, 거절이 줄을 서서 서로 덮어쓰지 않게 한다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ChatRoom> findWithLockById(Long id);

    /** 대화 목록: 내가 의뢰인이거나 판매자인 방을 최근 메시지 순으로. */
    @Query("""
            select r from ChatRoom r
            where r.client.id = :userId or r.seller.id = :userId
            order by coalesce(r.lastMessageAt, r.createdAt) desc, r.id desc
            """)
    List<ChatRoom> findForMember(@Param("userId") Long userId, Pageable pageable);

    /**
     * 마지막 메시지 시각. 두 사람이 동시에 보내도 서로 덮어쓰지 않게 엔티티 대신 UPDATE 한 줄로 바꾼다.
     * <p>
     * 이 UPDATE는 조건 없이 기본 키로만 찾아야 한다(lastMessageAt &lt; :now 같은 조건을 붙이지 않는다). ChatLog.post는 이 UPDATE가 잡는
     * 방 행의 배타 잠금으로 같은 방에 쓰는 요청을 줄 세워, 방마다 메시지 id가 커밋 순서대로 붙게 한다(chat.js의 after=lastId가 빠뜨리지 않는다).
     * READ COMMITTED에서 InnoDB는 WHERE에 맞지 않은 행의 잠금을 바로 풀기 때문에, 조건을 붙여 행이 맞지 않으면 아무 잠금 없이
     * 지나가 쓰는 요청이 줄을 서지 않는다.
     */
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
