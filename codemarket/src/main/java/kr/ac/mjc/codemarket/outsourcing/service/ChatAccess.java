package kr.ac.mjc.codemarket.outsourcing.service;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.stereotype.Component;

/**
 * 채팅방은 대화 당사자(의뢰인과 판매자)만 연다. 관리자도 아니다. 남의 방은 있는지조차 알리지 않는다(404, 스펙 8.3).
 * 호출하는 쪽의 트랜잭션 안에서 쓴다.
 */
@Component
public class ChatAccess {

    private final ChatRoomRepository rooms;

    public ChatAccess(ChatRoomRepository rooms) {
        this.rooms = rooms;
    }

    public ChatRoom room(long roomId, long viewerId) {
        return rooms.findById(roomId).filter(room -> room.isMember(viewerId)).orElseThrow(ChatAccess::notFound);
    }

    /** room과 같지만 방 행을 먼저 잠근다. 방에 메시지를 남기는 요청은 이것으로 시작해 같은 방의 쓰기끼리 줄을 서게 한다. */
    public ChatRoom lockedRoom(long roomId, long viewerId) {
        return rooms.findWithLockById(roomId).filter(room -> room.isMember(viewerId)).orElseThrow(ChatAccess::notFound);
    }

    /** 대화 상대. 의뢰인이면 판매자를, 판매자면 의뢰인을 돌려준다. */
    public static User counterpart(ChatRoom room, long viewerId) {
        return room.getClient().getId() == viewerId ? room.getSeller() : room.getClient();
    }

    public static User self(ChatRoom room, long viewerId) {
        return room.getClient().getId() == viewerId ? room.getClient() : room.getSeller();
    }

    static BusinessException notFound() {
        return BusinessException.notFound("대화방을 찾을 수 없습니다.");
    }
}
