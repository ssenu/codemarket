package kr.ac.mjc.codemarket.creator.dto;

/** 제작자 검색 조건. q와 tech는 비어 있으면 null이다. */
public record CreatorQuery(String q, String tech, boolean available, int page) {
}
