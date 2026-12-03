package kr.ac.mjc.codemarket.outsourcing.dto;

import java.util.List;

/**
 * 계약서 서명(POST /api/contracts/{id}/agree). typedName이 있으면 이름 입력 서명이고, 없으면 strokes가 서명 칸(가로 600, 세로 200)에
 * 손으로 쓴 획이다. 획마다 정수 좌표를 [x0, y0, x1, y1, …]로 담는다. 확인은 Signature가 한다.
 */
public record AgreeRequest(List<List<Integer>> strokes, String typedName) {
}
