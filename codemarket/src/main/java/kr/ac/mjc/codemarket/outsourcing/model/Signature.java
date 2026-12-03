package kr.ac.mjc.codemarket.outsourcing.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;

/**
 * 계약서 서명. DRAWN이면 data는 서버가 만든 SVG 경로(d, viewBox 0 0 600 200)이고, TYPED면 입력한 이름이다. 서명 칸의 좌표계는 가로 600,
 * 세로 200이다. 브라우저(contract-sign.js)도 같은 한도로 막고 같은 방식(점 사이 중점을 잇는 2차 곡선)으로 그린다.
 * 점 2,000개의 경로는 42KB를 넘지 않아 TEXT 열에 들어간다.
 */
@Embeddable
public class Signature {

    public static final int WIDTH = 600;
    public static final int HEIGHT = 200;
    public static final int MAX_STROKES = 60;
    public static final int MAX_POINTS = 2_000;
    public static final double MIN_INK = 60;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(10)")
    private SignatureType type;

    @Column(columnDefinition = "TEXT")
    private String data;

    protected Signature() {
    }

    private Signature(SignatureType type, String data) {
        this.type = type;
        this.data = data;
    }

    /** 획마다 [x0, y0, x1, y1, …]인 정수 좌표를 확인하고 SVG 경로로 바꾼다. 어기면 400이다. */
    public static Signature drawn(List<List<Integer>> strokes) {
        if (strokes == null || strokes.isEmpty()) {
            throw BusinessException.badRequest("서명을 써 주세요.");
        }
        if (strokes.size() > MAX_STROKES) {
            throw tooLong();
        }
        int points = 0;
        for (List<Integer> stroke : strokes) {
            if (stroke == null || stroke.isEmpty() || stroke.size() % 2 != 0) {
                throw broken();
            }
            points += stroke.size() / 2;
        }
        if (points > MAX_POINTS) {
            throw tooLong();
        }
        double ink = 0;
        StringBuilder path = new StringBuilder();
        for (List<Integer> stroke : strokes) {
            int[] xy = coordinates(stroke);
            ink += length(xy);
            append(path, xy);
        }
        if (ink < MIN_INK) {
            throw BusinessException.badRequest("서명을 조금 더 크게 써 주세요.");
        }
        return new Signature(SignatureType.DRAWN, path.toString());
    }

    /** 앞뒤 공백을 뺀 입력이 계약서에 적힌 이름(닉네임)과 같아야 한다. 어기면 400이다. */
    public static Signature typed(String input, String name) {
        String trimmed = input == null ? "" : input.strip();
        if (!trimmed.equals(name)) {
            throw BusinessException.badRequest("계약서에 적힌 이름(%s)을 그대로 입력해 주세요.".formatted(name));
        }
        return new Signature(SignatureType.TYPED, trimmed);
    }

    private static int[] coordinates(List<Integer> stroke) {
        int[] xy = new int[stroke.size()];
        for (int i = 0; i < xy.length; i++) {
            Integer value = stroke.get(i);
            int max = i % 2 == 0 ? WIDTH : HEIGHT;
            if (value == null || value < 0 || value > max) {
                throw broken();
            }
            xy[i] = value;
        }
        return xy;
    }

    /** 한 획 안에서 이웃한 점 사이 거리의 합. 획과 획 사이는 세지 않는다. */
    private static double length(int[] xy) {
        double sum = 0;
        for (int i = 2; i < xy.length; i += 2) {
            sum += Math.hypot(xy[i] - xy[i - 2], xy[i + 1] - xy[i - 1]);
        }
        return sum;
    }

    /** 점 1개는 제자리 선(둥근 끝이라 점으로 보인다), 2개는 직선, 3개 이상은 가운데 점마다 다음 점과의 중점까지 2차 곡선, 끝은 직선. */
    private static void append(StringBuilder path, int[] xy) {
        int n = xy.length / 2;
        path.append('M').append(xy[0]).append(' ').append(xy[1]);
        for (int i = 1; i < n - 1; i++) {
            int x = xy[2 * i];
            int y = xy[2 * i + 1];
            path.append('Q').append(x).append(' ').append(y).append(' ')
                    .append(half(x + xy[2 * i + 2])).append(' ').append(half(y + xy[2 * i + 3]));
        }
        path.append('L').append(xy[2 * n - 2]).append(' ').append(xy[2 * n - 1]);
    }

    /** sum / 2를 정수나 ".5"로 끝나는 수로 쓴다. sum은 0 이상이다. */
    private static String half(int sum) {
        return sum % 2 == 0 ? String.valueOf(sum / 2) : sum / 2 + ".5";
    }

    private static BusinessException tooLong() {
        return BusinessException.badRequest("서명이 너무 깁니다. 다시 써 주세요.");
    }

    private static BusinessException broken() {
        return BusinessException.badRequest("서명 좌표가 올바르지 않습니다.");
    }

    public SignatureType getType() {
        return type;
    }

    public String getData() {
        return data;
    }
}
