package kr.ac.mjc.codemarket.admin.dto;

import java.util.List;

/** 회원 목록 한 페이지. 이전, 다음 주소는 없으면 null이다. */
public record MemberPage(List<MemberRow> rows, long total, List<PageLink> pages, String previousUrl, String nextUrl) {
}
