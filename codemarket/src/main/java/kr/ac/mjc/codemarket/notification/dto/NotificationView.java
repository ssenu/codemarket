package kr.ac.mjc.codemarket.notification.dto;

/** 알림 목록의 한 줄. link는 사이트 안의 주소("/contracts/3")이고, time은 "방금 전", "3시간 전", "11월 2일"처럼 보인다. */
public record NotificationView(long id, String icon, String message, String link, String time, boolean unread) {
}
