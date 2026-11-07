package kr.ac.mjc.codemarket.outsourcing.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.user.model.User;

/** 분쟁 증거가 되므로 수정·삭제 메서드를 두지 않는다. */
@Entity
@Table(name = "message", indexes = @Index(columnList = "room_id, id"))
public class Message extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private ChatRoom room;

    /** 시스템 메시지면 null이다. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_id")
    private User sender;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private MessageType type;

    @Column(columnDefinition = "TEXT")
    private String body;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "file_id")
    private StoredFile file;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quote_id")
    private Quote quote;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contract_id")
    private Contract contract;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "delivery_id")
    private Delivery delivery;

    @Column(nullable = false)
    private boolean masked;

    protected Message() {
    }

    private Message(ChatRoom room, User sender, MessageType type, String body) {
        this.room = room;
        this.sender = sender;
        this.type = type;
        this.body = body;
    }

    public static Message text(ChatRoom room, User sender, String body, boolean masked) {
        Message message = new Message(room, sender, MessageType.TEXT, body);
        message.masked = masked;
        return message;
    }

    public static Message system(ChatRoom room, String body) {
        return new Message(room, null, MessageType.SYSTEM, body);
    }

    public static Message file(ChatRoom room, User sender, StoredFile file) {
        Message message = new Message(room, sender, MessageType.FILE, file.getOriginalName());
        message.file = file;
        return message;
    }

    public static Message quote(ChatRoom room, User sender, Quote quote) {
        Message message = new Message(room, sender, MessageType.QUOTE, null);
        message.quote = quote;
        return message;
    }

    public static Message contract(ChatRoom room, Contract contract) {
        Message message = new Message(room, null, MessageType.CONTRACT, null);
        message.contract = contract;
        return message;
    }

    public static Message delivery(ChatRoom room, User sender, Delivery delivery) {
        Message message = new Message(room, sender, MessageType.DELIVERY, delivery.getNote());
        message.delivery = delivery;
        return message;
    }

    public ChatRoom getRoom() {
        return room;
    }

    public User getSender() {
        return sender;
    }

    public MessageType getType() {
        return type;
    }

    public String getBody() {
        return body;
    }

    public StoredFile getFile() {
        return file;
    }

    public Quote getQuote() {
        return quote;
    }

    public Contract getContract() {
        return contract;
    }

    public Delivery getDelivery() {
        return delivery;
    }

    public boolean isMasked() {
        return masked;
    }
}
