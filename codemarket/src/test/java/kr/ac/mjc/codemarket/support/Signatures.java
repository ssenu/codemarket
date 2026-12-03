package kr.ac.mjc.codemarket.support;

import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.dto.AgreeRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Signature;

/** 계약서 서명이 필요한 테스트용 서명. 서명 칸 가운데를 가로지르는 한 획이다. */
public final class Signatures {

    /** strokes()로 만든 서명의 SVG 경로. */
    public static final String PATH = "M10 100Q100 100 150 100L200 100";

    /** POST /api/contracts/{id}/agree에 보내는 본문. */
    public static final String JSON = "{\"strokes\":[[10,100,100,100,200,100]]}";

    private Signatures() {
    }

    public static List<List<Integer>> strokes() {
        return List.of(List.of(10, 100, 100, 100, 200, 100));
    }

    public static Signature drawn() {
        return Signature.drawn(strokes());
    }

    public static AgreeRequest request() {
        return new AgreeRequest(strokes(), null);
    }
}
