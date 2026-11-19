package kr.ac.mjc.codemarket.creator.dto;

import java.util.List;

/** 제작자 목록 화면. 이전, 다음 주소는 없으면 null이다. */
public record CreatorListView(CreatorQuery query, List<CreatorCard> creators, long total, List<String> techOptions,
        List<PageLink> pages, String previousUrl, String nextUrl) {
}
