package kr.ac.mjc.codemarket.outsourcing.service;

import kr.ac.mjc.codemarket.outsourcing.repository.MessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 상단 메뉴의 💬 표시(스펙 7.7 "일반 채팅 메시지는 💬 표시로만 알린다"). 안 읽은 메시지가 있는 방의 수다. */
@Service
public class UnreadChats {

    private final MessageRepository messages;

    public UnreadChats(MessageRepository messages) {
        this.messages = messages;
    }

    @Transactional(readOnly = true)
    public long rooms(long userId) {
        return messages.countRoomsWithUnread(userId);
    }
}
