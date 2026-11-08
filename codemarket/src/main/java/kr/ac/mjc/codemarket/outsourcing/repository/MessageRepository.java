package kr.ac.mjc.codemarket.outsourcing.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.outsourcing.model.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MessageRepository extends JpaRepository<Message, Long> {

    /** 방별 안 읽은 메시지 수. */
    interface RoomUnread {
        Long getRoomId();

        Number getUnread();
    }

    List<Message> findByRoomIdAndIdGreaterThanOrderByIdAsc(Long roomId, Long afterId);

    /** 방을 처음 열 때: 최근 300개(새것부터). 화면은 뒤집어서 오래된 것부터 그린다. */
    List<Message> findTop300ByRoomIdOrderByIdDesc(Long roomId);

    /** 3초마다 가져오는 새 메시지(스펙 7.5). 한 번에 300개까지, 오래된 것부터. */
    List<Message> findTop300ByRoomIdAndIdGreaterThanOrderByIdAsc(Long roomId, Long afterId);

    @Query("select max(m.id) from Message m where m.room.id = :roomId")
    Optional<Long> findMaxIdByRoomId(@Param("roomId") Long roomId);

    /** 대화 목록의 미리 보기: 방마다 마지막 메시지. */
    @Query("select m from Message m where m.id in (select max(x.id) from Message x where x.room.id in :roomIds group by x.room.id)")
    List<Message> findLatestInRooms(@Param("roomIds") Collection<Long> roomIds);

    /** 내가 마지막으로 읽은 메시지 뒤에 상대나 시스템이 남긴 메시지 수. 내가 보낸 것은 세지 않는다. */
    @Query("""
            select r.id as roomId, count(m) as unread
            from Message m join m.room r left join m.sender s
            where r.id in :roomIds and (s is null or s.id <> :userId)
              and ((r.client.id = :userId and m.id > coalesce(r.clientLastReadId, 0))
                or (r.seller.id = :userId and m.id > coalesce(r.sellerLastReadId, 0)))
            group by r.id
            """)
    List<RoomUnread> countUnread(@Param("roomIds") Collection<Long> roomIds, @Param("userId") Long userId);

    /**
     * 상단 메뉴의 💬 표시: 내가 의뢰인인 방 중 안 읽은 메시지가 있는 방의 수. 화면마다 도는 쿼리라 메시지를 세지 않고, 방마다
     * 마지막으로 읽은 메시지 뒤에 상대나 시스템의 메시지가 하나라도 있는지(EXISTS)만 본다. chat_room의 client_id 인덱스로 내 방을 고르고,
     * 방마다 message의 (room_id, id) 인덱스에서 읽은 위치 뒤의 범위만 읽는다.
     */
    @Query("""
            select count(r) from ChatRoom r
            where r.client.id = :userId
              and exists (select 1 from Message m
                          where m.room = r and m.id > coalesce(r.clientLastReadId, 0) and (m.sender is null or m.sender.id <> :userId))
            """)
    long countClientRoomsWithUnread(@Param("userId") Long userId);

    /** countClientRoomsWithUnread의 제작자 쪽: 내가 제작자인 방 중 안 읽은 메시지가 있는 방의 수. */
    @Query("""
            select count(r) from ChatRoom r
            where r.seller.id = :userId
              and exists (select 1 from Message m
                          where m.room = r and m.id > coalesce(r.sellerLastReadId, 0) and (m.sender is null or m.sender.id <> :userId))
            """)
    long countSellerRoomsWithUnread(@Param("userId") Long userId);

    /** 이 파일이 userId가 들어 있는 방의 메시지로 오갔는지. 채팅 파일 다운로드 권한(스펙 10장)에 쓴다. */
    @Query("select count(m) > 0 from Message m where m.file.id = :fileId and (m.room.client.id = :userId or m.room.seller.id = :userId)")
    boolean existsFileForMember(@Param("fileId") Long fileId, @Param("userId") Long userId);
}
