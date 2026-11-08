package kr.ac.mjc.codemarket.outsourcing.service;

import kr.ac.mjc.codemarket.outsourcing.repository.MessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 상단 메뉴의 💬 표시(스펙 7.7 "일반 채팅 메시지는 💬 표시로만 알린다"). 안 읽은 메시지가 있는 방의 수다.
 * 의뢰인으로 연 방과 제작자로 받은 방을 따로 센다. 둘을 OR로 묶으면 인덱스를 쓰지 못해 메시지를 모두 읽게 된다.
 * 한 방에서 의뢰인과 제작자가 같은 사람일 수는 없으므로(본인에게 문의·요청할 수 없다) 두 수를 더해도 겹치지 않는다.
 */
@Service
public class UnreadChats {

    private final MessageRepository messages;

    public UnreadChats(MessageRepository messages) {
        this.messages = messages;
    }

    @Transactional(readOnly = true)
    public long rooms(long userId) {
        return messages.countClientRoomsWithUnread(userId) + messages.countSellerRoomsWithUnread(userId);
    }
}
