package kr.ac.mjc.codemarket.outsourcing.service;

import java.time.Clock;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.Message;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.MessageRepository;
import org.springframework.stereotype.Component;

/**
 * 채팅방에 메시지를 남기는 유일한 곳. 메시지를 저장하고 방의 마지막 메시지 시각을 바꾼다.
 * 요청, 견적, 계약, 납품처럼 대화 밖에서 일어난 일도 시스템 메시지와 카드로 이곳을 거쳐 남긴다.
 * actorId는 그 일을 한 사람이다. 자기가 한 일의 메시지는 읽은 것으로 남겨 안 읽은 수에 들지 않게 한다(자동 처리는 null).
 * 호출하는 쪽의 트랜잭션 안에서 쓴다. 같은 방에 쓰는 요청이 줄을 서도록 방 행을 먼저 잠그고(ChatAccess.lockedRoom) 부른다.
 */
@Component
public class ChatLog {

    private final MessageRepository messages;
    private final ChatRoomRepository rooms;
    private final Clock clock;

    public ChatLog(MessageRepository messages, ChatRoomRepository rooms, Clock clock) {
        this.messages = messages;
        this.rooms = rooms;
        this.clock = clock;
    }

    public Message post(Message message, Long actorId) {
        // 방 행을 먼저 갱신(배타 잠금)한 뒤 메시지를 넣는다. 거꾸로 하면 메시지의 외래 키 검사가 방 행에 공유 잠금을 잡아
        // 두 요청이 서로의 잠금 승격을 기다리다 교착한다.
        rooms.touch(message.getRoom().getId(), LocalDateTime.now(clock));
        Message saved = messages.save(message);
        if (actorId != null) {
            markRead(message.getRoom(), actorId, saved.getId());
        }
        return saved;
    }

    public Message system(ChatRoom room, String body, Long actorId) {
        return post(Message.system(room, body), actorId);
    }

    /** userId가 messageId까지 읽은 것으로 남긴다. 읽은 위치는 앞으로만 움직인다. */
    public void markRead(ChatRoom room, long userId, long messageId) {
        if (room.getClient().getId() == userId) {
            rooms.markClientRead(room.getId(), messageId);
        } else if (room.getSeller().getId() == userId) {
            rooms.markSellerRead(room.getId(), messageId);
        }
    }
}
