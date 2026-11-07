package kr.ac.mjc.codemarket.outsourcing.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * 채팅 메시지 한 개(GET /api/chat/rooms/{id}/messages의 한 줄). type은 MessageType 이름이고, 그 종류에 맞는 칸만 값이 있다:
 * FILE은 file, QUOTE는 quote, CONTRACT는 contract, DELIVERY는 delivery. 카드는 지금 상태를 보여 준다.
 * 화면 스크립트는 모든 글을 textContent로 넣는다. date는 "2026년 11월 16일 (월)", time은 "오전 10:00"이다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record MessageView(long id, String type, boolean mine, String sender, String body, boolean masked, String date, String time,
        FileView file, QuoteCard quote, ContractCard contract, DeliveryCard delivery) {

    /** url은 GET /api/files/{id}/download다. size는 "1.2MB"처럼 읽기 쉬운 크기다. */
    public record FileView(long id, String name, String size, String url) {
    }

    /** canRespond는 보는 사람이 의뢰인이고 견적이 아직 검토 중(SENT)일 때만 true다. */
    public record QuoteCard(long id, String status, String statusLabel, String statusBadge, long total, int revisionLimit,
            String deliverables, List<Item> milestones, boolean canRespond) {

        /** dueDate는 "2026-11-30"이고 정하지 않았으면 null이다. */
        public record Item(String title, String description, long amount, String dueDate) {
        }
    }

    public record ContractCard(long id, String title, String status, String statusLabel, String statusBadge, String url) {
    }

    /** link는 http(s) 주소일 때만 값이 있다. url은 그 계약 화면이다. */
    public record DeliveryCard(long id, int seq, String milestoneTitle, long amount, String note, String link, FileView file,
            String url) {
    }
}
