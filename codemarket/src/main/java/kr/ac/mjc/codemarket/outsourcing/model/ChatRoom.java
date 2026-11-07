package kr.ac.mjc.codemarket.outsourcing.model;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.user.model.User;

@Entity
@Table(name = "chat_room")
public class ChatRoom extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private User client;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seller_id", nullable = false)
    private User seller;

    /** 요청 없이 문의만 하는 방이면 null이다. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "request_id")
    private OutsourcingRequest request;

    private Long clientLastReadId;

    private Long sellerLastReadId;

    private LocalDateTime lastMessageAt;

    protected ChatRoom() {
    }

    public ChatRoom(User client, User seller, OutsourcingRequest request) {
        this.client = client;
        this.seller = seller;
        this.request = request;
    }

    public boolean isMember(long userId) {
        return client.getId() == userId || seller.getId() == userId;
    }

    /** 읽은 위치는 앞으로만 움직인다. */
    public void markRead(long userId, long messageId) {
        if (client.getId() == userId && (clientLastReadId == null || clientLastReadId < messageId)) {
            clientLastReadId = messageId;
        }
        if (seller.getId() == userId && (sellerLastReadId == null || sellerLastReadId < messageId)) {
            sellerLastReadId = messageId;
        }
    }

    public void touch(LocalDateTime now) {
        lastMessageAt = now;
    }

    public User getClient() {
        return client;
    }

    public User getSeller() {
        return seller;
    }

    public OutsourcingRequest getRequest() {
        return request;
    }

    public Long getClientLastReadId() {
        return clientLastReadId;
    }

    public Long getSellerLastReadId() {
        return sellerLastReadId;
    }

    public LocalDateTime getLastMessageAt() {
        return lastMessageAt;
    }
}
