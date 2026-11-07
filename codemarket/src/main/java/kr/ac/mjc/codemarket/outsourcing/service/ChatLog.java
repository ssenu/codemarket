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
 * 호출하는 쪽의 트랜잭션 안에서 쓴다.
 * <p>
 * <b>잠금 순서(외주 전체): 계약 → 요청 → 채팅방 → 회원 행.</b> 회원 행은 대개 끝의 메시지·알림 INSERT의 외래 키 검사가 잡는 공유 잠금이다.
 * <ul>
 *   <li>결제: 계약 → 요청(markMatched) → 방(post의 touch)</li>
 *   <li>계약 동의·취소, 마일스톤, 자동 승인: 계약 → 방(post의 touch)</li>
 *   <li>제안 고르기: 요청 → 새 방(이미 고른 제안이면 방을 건드리지 않고 돌아간다)</li>
 *   <li>공개 요청 제안(propose): 요청 → 회원 행(제안·알림 INSERT의 외래 키)</li>
 *   <li>메시지, 견적 보내기·거절: 방(ChatAccess.lockedRoom)만</li>
 *   <li>견적 수락: 방 → 새 계약(요청 행에는 외래 키 공유 잠금)</li>
 *   <li>문의: 두 회원 행을 id가 작은 쪽부터(ChatRoomService)</li>
 * </ul>
 * 예외는 탈퇴(WithdrawalService)로, 자기 회원 행 → 상품 → 계약 → 요청 순으로 잠가 이 순서와 반대다.
 * 의뢰인의 탈퇴가 그 요청에 대한 제안(propose)과 겹치면 교착할 수 있고, 결과는 안전하다(InnoDB가 한쪽만 409로 돌려보낸다).
 * 방을 잠근 뒤에는 계약이나 요청을 잠그지 않는다. 계약을 잠근 쪽은 방을 따로 잠그지 않고 post의 touch로만 방을 잡는다.
 * 방을 먼저 잠그고 계약을 잠그는 코드를 더하면 마일스톤 처리(계약 → 방)와 교착한다. 계약 없이 방에 쓰는 쪽(채팅, 견적)은
 * 같은 방의 요청이 줄을 서도록 방 행을 먼저 잠그고(ChatAccess.lockedRoom) 부른다.
 * <p>
 * touch와 읽은 위치는 UPDATE 한 줄로 바꾸므로 이 트랜잭션에서 이미 읽은 ChatRoom 엔티티는 새로 고쳐지지 않는다. 서비스는
 * ChatRoom.markRead/touch를 부르지 않는다(엔티티를 바꾸지 않으면 Hibernate가 낡은 값으로 덮어쓰지 않는다).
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
