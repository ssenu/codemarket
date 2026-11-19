package kr.ac.mjc.codemarket.admin.dto;

import java.time.LocalDate;

/** 회원 목록의 한 줄. 이메일은 앞 글자만 보이게 가린 값이고, 탈퇴 회원은 빈 문자열이다. */
public record MemberRow(long id, String nickname, String maskedEmail, boolean admin, boolean active, LocalDate joinedAt) {
}
