package kr.ac.mjc.codemarket.outsourcing.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class SignatureTest {

    private static final String TOO_LONG = "서명이 너무 깁니다. 다시 써 주세요.";
    private static final String BROKEN = "서명 좌표가 올바르지 않습니다.";
    private static final String TOO_SMALL = "서명을 조금 더 크게 써 주세요.";

    private static void rejects(List<List<Integer>> strokes, String message) {
        assertThatThrownBy(() -> Signature.drawn(strokes)).isInstanceOfSatisfying(BusinessException.class, e -> {
            assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(e.getMessage()).isEqualTo(message);
        });
    }

    /** points개의 점이 x 0~599를 오가는 한 획. */
    private static List<Integer> line(int points) {
        List<Integer> stroke = new ArrayList<>();
        for (int i = 0; i < points; i++) {
            stroke.add(i % 600);
            stroke.add(100);
        }
        return stroke;
    }

    @Test
    void aStrokeOfThreePointsCurvesThroughTheMidpoint() {
        Signature signature = Signature.drawn(List.of(List.of(10, 100, 100, 100, 200, 100)));

        assertThat(signature.getType()).isEqualTo(SignatureType.DRAWN);
        assertThat(signature.getData()).isEqualTo("M10 100Q100 100 150 100L200 100");
    }

    @Test
    void anOddMidpointEndsInHalf() {
        assertThat(Signature.drawn(List.of(List.of(0, 0, 51, 0, 100, 1))).getData()).isEqualTo("M0 0Q51 0 75.5 0.5L100 1");
    }

    @Test
    void dotsLinesAndCurvesAreJoinedStrokeAfterStroke() {
        Signature signature = Signature.drawn(List.of(
                List.of(0, 0, 100, 0),
                List.of(300, 50),
                List.of(10, 190, 20, 190, 30, 190, 40, 190)));

        assertThat(signature.getData()).isEqualTo("M0 0L100 0" + "M300 50L300 50" + "M10 190Q20 190 25 190Q30 190 35 190L40 190");
    }

    @Test
    void theEdgesOfTheBoxAndExactlyEnoughInkAreAccepted() {
        assertThat(Signature.drawn(List.of(List.of(0, 0, 60, 0))).getData()).isEqualTo("M0 0L60 0");
        assertThat(Signature.drawn(List.of(List.of(540, 200, 600, 200))).getData()).isEqualTo("M540 200L600 200");
    }

    @Test
    void anEmptySignatureIsRefused() {
        rejects(null, "서명을 써 주세요.");
        rejects(List.of(), "서명을 써 주세요.");
    }

    @Test
    void brokenCoordinatesAreRefused() {
        rejects(List.of(List.of()), BROKEN);
        rejects(List.of(List.of(0, 0, 100)), BROKEN);
        rejects(List.of(Arrays.asList(0, 0, null, 0)), BROKEN);
        rejects(Collections.singletonList(null), BROKEN);
        rejects(List.of(List.of(-1, 0, 100, 0)), BROKEN);
        rejects(List.of(List.of(0, 0, 601, 0)), BROKEN);
        rejects(List.of(List.of(0, 0, 100, 201)), BROKEN);
    }

    @Test
    void sixtyStrokesAndTwoThousandPointsAreTheLimits() {
        List<List<Integer>> strokes = new ArrayList<>();
        for (int i = 0; i < 61; i++) {
            strokes.add(List.of(0, i, 100, i));
        }
        assertThat(Signature.drawn(strokes.subList(0, 60)).getType()).isEqualTo(SignatureType.DRAWN);
        rejects(strokes, TOO_LONG);

        assertThat(Signature.drawn(List.of(line(2_000))).getType()).isEqualTo(SignatureType.DRAWN);
        rejects(List.of(line(2_001)), TOO_LONG);
    }

    @Test
    void aTinyScribbleIsRefused() {
        rejects(List.of(List.of(0, 0, 59, 0)), TOO_SMALL);
        rejects(List.of(List.of(300, 100), List.of(310, 100)), TOO_SMALL);
    }

    @Test
    void aTypedSignatureMustMatchTheNameOnTheContract() {
        Signature signature = Signature.typed("  김민준 ", "김민준");

        assertThat(signature.getType()).isEqualTo(SignatureType.TYPED);
        assertThat(signature.getData()).isEqualTo("김민준");
        for (String wrong : new String[] {null, "", "  ", "김민", "김민준님"}) {
            assertThatThrownBy(() -> Signature.typed(wrong, "김민준")).isInstanceOfSatisfying(BusinessException.class, e -> {
                assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(e.getMessage()).isEqualTo("계약서에 적힌 이름(김민준)을 그대로 입력해 주세요.");
            });
        }
    }
}
