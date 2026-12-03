# 계약서 손글씨 서명 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 계약서의 "동의" 버튼을 손글씨(또는 이름 입력) 서명으로 바꾸고, 서명을 SVG로 계약서 서명란에 보인다.

**Architecture:** 브라우저는 서명 칸(600×200)의 정수 좌표 획을 보내고, 서버의 `Signature`(`@Embeddable`)가 한도를 확인한 뒤 SVG 경로로 바꿔 `contract`의 새 열에 저장한다. 계약 화면은 저장된 경로를 `<svg><path>`로 그린다. 이름 입력 서명은 닉네임과 같아야 한다.

**Tech Stack:** Java 21, Spring Boot 4.1.1, Hibernate 7, Thymeleaf, 바닐라 JS(`api.js`), MySQL 8(테스트는 Docker의 `codemarket_test`).

**Spec:** `docs/superpowers/specs/2026-12-03-contract-signature-design.md`

## Global Constraints

- 브랜치는 `feat/contract-signature`. `main`에 푸시하지 않는다. 커밋 메시지는 `type: 설명`(feat, fix, refactor, test, docs, chore), 설명은 한국어.
- 테스트 명령: `cd codemarket && export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1" && ./gradlew test` (Git Bash). DB 컨테이너가 떠 있어야 한다(`docker compose up -d db`, 저장소 루트에서). `./gradlew --stop`은 절대 실행하지 않는다.
- 서명 칸 좌표계: 가로 600, 세로 200. 한도: 획 60개, 점 2,000개, 잉크 길이 60 이상. 브라우저는 직전 점과 2 미만 떨어진 점을 버린다. 선 굵기 5, 둥근 끝.
- 서버 오류 메시지(400): `서명을 써 주세요.` / `서명이 너무 깁니다. 다시 써 주세요.` / `서명 좌표가 올바르지 않습니다.` / `서명을 조금 더 크게 써 주세요.` / `계약서에 적힌 이름(김민준)을 그대로 입력해 주세요.`(괄호 안은 그 회원의 닉네임)
- SVG 경로 형식: 점 1개 `M{x} {y}L{x} {y}`, 점 2개 `M{x0} {y0}L{x1} {y1}`, 점 3개 이상 `M{x0} {y0}` + 가운데 점마다 `Q{xi} {yi} {중점x} {중점y}` + `L{xn} {yn}`. 중점은 정수 또는 `.5`. 획들은 이어 붙인다. 예: `[[10,100,100,100,200,100]]` → `M10 100Q100 100 150 100L200 100`.
- 사용자에게 보이는 계약의 "동의"를 "서명"으로 바꾼다(스펙 5장 표). 팀원 폴더(`review`, `policy`, `seller`, `admin`, `creator`)와 그 템플릿은 고치지 않는다.
- 엔티티에 공개 setter를 두지 않는다. `th:utext`는 `MarkdownRenderer` 결과에만 쓴다. 화면에 이모지와 기호 문자를 쓰지 않는다.

## 파일 구조

| 파일 | 할 일 |
|---|---|
| `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/SignatureType.java` | 새 파일. `DRAWN`, `TYPED` |
| `…/outsourcing/model/Signature.java` | 새 파일. `@Embeddable`, 확인과 SVG 경로 만들기 |
| `…/outsourcing/model/Contract.java` | 서명 두 칸, `agree(userId, signature, now)`, 문구 |
| `…/outsourcing/dto/AgreeRequest.java` | 새 파일. 서명 API 본문 |
| `…/outsourcing/service/ContractService.java` | `agree(contractId, userId, request)`, 문구 |
| `…/outsourcing/controller/ContractApiController.java` | `@RequestBody AgreeRequest` |
| `…/common/dev/DevDataLoader.java` | 샘플 계약 서명, 문구 |
| `…/outsourcing/dto/ContractView.java` | `Agreement(role, name, at, signaturePath, typedSignature)` |
| `…/outsourcing/service/ContractQueryService.java` | 서명을 `Agreement`로 옮기기 |
| `…/outsourcing/dto/OutsourcingLabels.java` | `DRAFT` → "서명 대기" |
| `codemarket/src/main/resources/templates/outsourcing/contract.html` | 서명 창, 서명란, 문구 |
| `…/templates/outsourcing/signature.html` | 새 파일. 서명란 한 칸 조각 |
| `…/templates/outsourcing/request-form.html` | 단계 이름 문구 |
| `…/static/js/contract-sign.js` | 새 파일. 서명 칸과 보내기 |
| `…/static/css/contract.css` | 서명 창과 서명란 |
| `codemarket/src/test/java/kr/ac/mjc/codemarket/support/Signatures.java` | 새 파일. 테스트용 서명 |
| 테스트 여럿 | 아래 각 작업 참고 |
| `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` | `contract` 열, 7.5, API 표 |

---

### Task 1: `Signature` 값 (확인과 SVG 경로)

**Files:**
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/SignatureType.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/Signature.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/model/SignatureTest.java`

**Interfaces:**
- Produces: `enum SignatureType { DRAWN, TYPED }`; `Signature.drawn(List<List<Integer>> strokes)`, `Signature.typed(String input, String name)`, `getType()`, `getData()`, 상수 `WIDTH = 600`, `HEIGHT = 200`, `MAX_STROKES = 60`, `MAX_POINTS = 2_000`, `MIN_INK = 60`. 둘 다 어기면 `BusinessException`(400).

- [ ] **Step 1: 실패하는 테스트를 쓴다**

`codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/model/SignatureTest.java`:

```java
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
```

- [ ] **Step 2: 실패를 확인한다**

Run: `cd codemarket && export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1" && ./gradlew test --tests '*.SignatureTest'`
Expected: 컴파일 실패(`Signature`, `SignatureType` 없음).

- [ ] **Step 3: 구현한다**

`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/SignatureType.java`:

```java
package kr.ac.mjc.codemarket.outsourcing.model;

/** 계약서 서명 방식. DRAWN은 서명 칸에 손으로 쓴 것, TYPED는 이름을 입력한 것이다. */
public enum SignatureType {
    DRAWN, TYPED
}
```

`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/Signature.java`:

```java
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
```

- [ ] **Step 4: 통과를 확인한다**

Run: `cd codemarket && export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1" && ./gradlew test --tests '*.SignatureTest'`
Expected: PASS (9 tests)

- [ ] **Step 5: 커밋한다**

```bash
git add codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/SignatureType.java codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/Signature.java codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/model/SignatureTest.java
git commit -m "feat: 계약서 서명 좌표를 확인하고 SVG 경로로 바꾸는 Signature를 더한다"
```

---

### Task 2: 서명으로 동의하기 (계약, API, 문구, 샘플 데이터)

**Files:**
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/Contract.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/AgreeRequest.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ContractService.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/ContractApiController.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/dev/DevDataLoader.java`
- Create: `codemarket/src/test/java/kr/ac/mjc/codemarket/support/Signatures.java`
- Create: `codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/ContractSignatureTest.java`
- Modify tests: `outsourcing/model/ContractTest.java`, `outsourcing/model/ContractRulesTest.java`, `support/TestOutsourcing.java`, `outsourcing/ContractPageTest.java`(서비스 호출 두 줄만), `outsourcing/ContractPaymentTest.java`, `outsourcing/InvalidFeeRateTest.java`, `user/CreatorPageTest.java`, `user/CreatorProfileLimitsTest.java`, `user/WithdrawalTest.java`, `common/dev/DevOutsourcingSampleTest.java` (모두 `codemarket/src/test/java/kr/ac/mjc/codemarket/` 아래)
- Modify: `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md`

**Interfaces:**
- Consumes: Task 1의 `Signature.drawn(List<List<Integer>>)`, `Signature.typed(String, String)`, `SignatureType`.
- Produces: `Contract.agree(long userId, Signature signature, LocalDateTime now)`, `Contract.getClientSignature()`, `Contract.getSellerSignature()`(서명 없으면 null); `record AgreeRequest(List<List<Integer>> strokes, String typedName)`; `ContractService.agree(long contractId, long userId, AgreeRequest request)`; 테스트 도우미 `Signatures.PATH`, `Signatures.JSON`, `Signatures.strokes()`, `Signatures.drawn()`, `Signatures.request()`.

- [ ] **Step 1: 테스트 도우미를 만든다**

`codemarket/src/test/java/kr/ac/mjc/codemarket/support/Signatures.java`:

```java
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
```

- [ ] **Step 2: 실패하는 통합 테스트를 쓴다**

`codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/ContractSignatureTest.java`:

```java
package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.Signatures;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

/** 계약서 서명(POST /api/contracts/{id}/agree)은 서명을 확인해 계약에 남긴다. */
class ContractSignatureTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private JdbcTemplate jdbc;

    private User client;
    private User seller;
    private long contractId;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "이서연");
        contractId = outsourcing.draftContract(outsourcing.requestRoom(client, seller, "미용실 예약 앱"));
    }

    private ResultActions sign(User as, String body) throws Exception {
        return mvc.perform(post("/api/contracts/" + contractId + "/agree").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private Map<String, Object> row() {
        return jdbc.queryForMap("select status, client_agreed_at, client_signature_type, client_signature, seller_agreed_at,"
                + " seller_signature_type, seller_signature from contract where id = ?", contractId);
    }

    @Test
    void aDrawnSignatureIsStoredAsAnSvgPath() throws Exception {
        sign(client, Signatures.JSON).andExpect(status().isOk());

        Map<String, Object> row = row();
        assertThat(row.get("client_signature_type")).isEqualTo("DRAWN");
        assertThat(row.get("client_signature")).isEqualTo(Signatures.PATH);
        assertThat(row.get("client_agreed_at")).isNotNull();
        assertThat(row.get("seller_signature")).isNull();
        assertThat(row.get("status")).isEqualTo("DRAFT");
    }

    @Test
    void aTypedSignatureKeepsTheNameWithoutSurroundingSpaces() throws Exception {
        sign(seller, "{\"typedName\":\"  이서연 \"}").andExpect(status().isOk());

        Map<String, Object> row = row();
        assertThat(row.get("seller_signature_type")).isEqualTo("TYPED");
        assertThat(row.get("seller_signature")).isEqualTo("이서연");
        assertThat(row.get("seller_agreed_at")).isNotNull();
    }

    @Test
    void bothSignaturesMakeTheContractWaitForPayment() throws Exception {
        sign(client, Signatures.JSON).andExpect(status().isOk());
        sign(seller, "{\"typedName\":\"이서연\"}").andExpect(status().isOk());

        assertThat(row().get("status")).isEqualTo("PENDING_PAYMENT");
    }

    @Test
    void anUnusableSignatureIsRefusedAndNothingIsSigned() throws Exception {
        sign(client, "").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("입력값을 확인해 주세요."));
        sign(client, "{}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("서명을 써 주세요."));
        sign(client, "{\"strokes\":[]}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("서명을 써 주세요."));
        sign(client, "{\"strokes\":[[0,0,30,0]]}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("서명을 조금 더 크게 써 주세요."));
        sign(client, "{\"strokes\":[[0,0,700,0]]}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("서명 좌표가 올바르지 않습니다."));
        sign(client, "{\"typedName\":\"이서연\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("계약서에 적힌 이름(김민준)을 그대로 입력해 주세요."));

        Map<String, Object> row = row();
        assertThat(row.get("client_agreed_at")).isNull();
        assertThat(row.get("client_signature")).isNull();
        assertThat(row.get("client_signature_type")).isNull();
    }

    @Test
    void someoneOutsideTheContractCannotSign() throws Exception {
        sign(testUsers.create("outsider@example.com", "윤서준"), Signatures.JSON).andExpect(status().isNotFound());
    }
}
```

- [ ] **Step 3: 도메인 테스트를 고치고 더한다**

`outsourcing/model/ContractTest.java`:
- `import static kr.ac.mjc.codemarket.support.Signatures.drawn;`를 더한다.
- 파일 안의 모든 `.agree(X, NOW)`를 `.agree(X, drawn(), NOW)`로 바꾼다(`agree(CLIENT, NOW)`, `agree(SELLER, NOW)`, `agree(99, NOW)` 모두).
- 91행의 메시지 `"이미 동의가 끝난 계약입니다."`를 `"이미 서명이 끝난 계약입니다."`로 바꾼다.
- 클래스 끝에 두 테스트를 더한다:

```java
    @Test
    void eachPartysSignatureIsKeptInTheirOwnPlace() {
        Contract contract = draft();
        Signature clientSignature = Signature.typed("회원1", "회원1");
        contract.agree(CLIENT, clientSignature, NOW);

        assertThat(contract.getClientSignature()).isSameAs(clientSignature);
        assertThat(contract.getSellerSignature()).isNull();

        Signature sellerSignature = drawn();
        contract.agree(SELLER, sellerSignature, NOW);
        assertThat(contract.getSellerSignature()).isSameAs(sellerSignature);
        assertThat(contract.getStatus()).isEqualTo(ContractStatus.PENDING_PAYMENT);
    }

    @Test
    void aSignatureIsRequired() {
        assertThatThrownBy(() -> draft().agree(CLIENT, null, NOW)).isInstanceOf(NullPointerException.class);
    }
```

`outsourcing/model/ContractRulesTest.java`:
- `import static kr.ac.mjc.codemarket.support.Signatures.drawn;`를 더한다.
- `aPartyAgreesOnlyOnceAndKeepsTheFirstTime`을 아래로 바꾼다:

```java
    @Test
    void aPartyAgreesOnlyOnceAndKeepsTheFirstTime() {
        Contract contract = draft();
        Signature first = Signature.typed("회원1", "회원1");
        contract.agree(1, first, NOW);

        assertThatThrownBy(() -> contract.agree(1, drawn(), NOW.plusHours(1)))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(e.getMessage()).isEqualTo("이미 서명했습니다.");
                });
        assertThat(contract.getClientAgreedAt()).isEqualTo(NOW);
        assertThat(contract.getClientSignature()).isSameAs(first);
        assertThat(contract.getStatus()).isEqualTo(ContractStatus.DRAFT);
    }
```

- 나머지 `contract.agree(1, NOW)`, `contract.agree(2, NOW)`, `free.agree(1, NOW)`, `free.agree(2, NOW)`를 `drawn()`을 넘기도록 바꾼다(`contract.agree(1, drawn(), NOW)` 등).

- [ ] **Step 4: 다른 호출 자리와 문구 단언을 고친다**

- `support/TestOutsourcing.java`: `contractService.agree(contractId, parties[0]);` → `contractService.agree(contractId, parties[0], Signatures.request());` (두 줄 모두), `contract.agree(room.getClient().getId(), now);` → `contract.agree(room.getClient().getId(), Signatures.drawn(), now);` (판매자 줄도). 같은 패키지라 import가 필요 없다. 79행과 93행 주석의 "양측이 동의"를 "양측이 서명"으로 바꾼다.
- `outsourcing/ContractPageTest.java` 82~83행: `contractService.agree(contractId, client.getId(), Signatures.request());`, 판매자 줄도 같게. `import kr.ac.mjc.codemarket.support.Signatures;`를 더한다. (문구 단언은 Task 3에서 고친다.)
- `user/CreatorPageTest.java`(109~110행), `user/CreatorProfileLimitsTest.java`(93~94행), `user/WithdrawalTest.java`(125~126행): `contract.agree(X, now)` / `contract.agree(X, now())` → 두 번째 인수로 `Signatures.drawn()`을 넣는다. `import kr.ac.mjc.codemarket.support.Signatures;`를 더한다.
- `outsourcing/InvalidFeeRateTest.java`: 동의 요청에 본문을 붙인다:

```java
            mvc.perform(post("/api/contracts/" + contractId + "/agree").with(user(testUsers.principal(party))).with(csrf())
                            .contentType(MediaType.APPLICATION_JSON).content(Signatures.JSON))
                    .andExpect(status().isOk());
```

`import org.springframework.http.MediaType;`, `import kr.ac.mjc.codemarket.support.Signatures;`를 더한다.

- `outsourcing/ContractPaymentTest.java`: `act`가 `agree`일 때 본문을 붙인다:

```java
    private ResultActions act(User as, long id, String action) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/contracts/" + id + "/" + action).with(user(testUsers.principal(as))).with(csrf());
        if (action.equals("agree")) {
            request.contentType(MediaType.APPLICATION_JSON).content(Signatures.JSON);
        }
        return mvc.perform(request);
    }
```

`import org.springframework.http.MediaType;`, `import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;`, `import kr.ac.mjc.codemarket.support.Signatures;`를 더한다. 문구 단언을 바꾼다:

```java
                .endsWith("김민준님이 계약서에 서명했습니다.",
                        "이서연님이 계약서에 서명했습니다. 양측이 서명해 의뢰인이 결제하면 계약이 시작됩니다.",
                        "결제가 끝나 계약이 시작되었습니다. 대금(₩1,000,000)은 단계를 승인할 때까지 보관됩니다.");
        String link = " /contracts/" + contractId;
        assertThat(notifications("CONTRACT_AGREED")).containsExactly(
                seller.getId() + " 김민준님이 '미용실 예약 앱' 계약서에 서명했습니다. 계약서를 확인하고 서명해 주세요." + link,
                client.getId() + " 양측이 '미용실 예약 앱' 계약서에 서명했습니다. 결제하면 계약이 시작됩니다." + link);
```

139행 `"양측이 계약서에 동의해야 결제할 수 있습니다."` → `"양측이 계약서에 서명해야 결제할 수 있습니다."`, 141행 `"이미 동의했습니다."` → `"이미 서명했습니다."`.

- `common/dev/DevOutsourcingSampleTest.java`의 `theSampleContractTellsTheWholeStoryInTheChat` 끝에 더한다(`import kr.ac.mjc.codemarket.outsourcing.model.SignatureType;`):

```java
        assertThat(contract.getClientSignature().getType()).isEqualTo(SignatureType.DRAWN);
        assertThat(contract.getClientSignature().getData()).startsWith("M");
        assertThat(contract.getSellerSignature().getType()).isEqualTo(SignatureType.TYPED);
        assertThat(contract.getSellerSignature().getData()).isEqualTo("이서연");
```

- 남은 호출이 없는지 확인한다: `grep -rn "\.agree(" codemarket/src` 결과의 모든 줄이 서명 인수를 넘겨야 한다.

- [ ] **Step 5: 실패를 확인한다**

Run: `cd codemarket && export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1" && ./gradlew compileTestJava`
Expected: 컴파일 실패(`AgreeRequest` 없음, `agree` 인수 수가 맞지 않음).

- [ ] **Step 6: `Contract`를 고친다**

`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/Contract.java`:
- import를 더한다: `jakarta.persistence.AttributeOverride`, `jakarta.persistence.AttributeOverrides`, `jakarta.persistence.Embedded`, `java.util.Objects`.
- `sellerAgreedAt` 필드 아래에 더한다:

```java
    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "type", column = @Column(name = "client_signature_type", columnDefinition = "varchar(10)")),
            @AttributeOverride(name = "data", column = @Column(name = "client_signature", columnDefinition = "TEXT"))})
    private Signature clientSignature;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "type", column = @Column(name = "seller_signature_type", columnDefinition = "varchar(10)")),
            @AttributeOverride(name = "data", column = @Column(name = "seller_signature", columnDefinition = "TEXT"))})
    private Signature sellerSignature;
```

- `agree`를 바꾼다:

```java
    /** 한 사람은 한 번만 서명한다. 다시 서명해 처음 서명과 시각이 바뀌지 않게 한다. 서명하는 것이 곧 계약서에 동의하는 것이다. */
    public void agree(long userId, Signature signature, LocalDateTime now) {
        Objects.requireNonNull(signature, "signature");
        if (status != ContractStatus.DRAFT) {
            throw BusinessException.conflict(status == ContractStatus.CANCELLED ? "취소된 계약입니다." : "이미 서명이 끝난 계약입니다.");
        }
        if (client.getId() == userId) {
            requireNotAgreed(clientAgreedAt);
            clientAgreedAt = now;
            clientSignature = signature;
        } else if (seller.getId() == userId) {
            requireNotAgreed(sellerAgreedAt);
            sellerAgreedAt = now;
            sellerSignature = signature;
        } else {
            throw BusinessException.forbidden("계약 당사자만 서명할 수 있습니다.");
        }
        if (clientAgreedAt != null && sellerAgreedAt != null) {
            status = ContractStatus.PENDING_PAYMENT;
        }
    }
```

- `markPaid`의 `"양측이 동의한 계약만 결제할 수 있습니다."` → `"양측이 서명한 계약만 결제할 수 있습니다."`, `requireNotAgreed`의 `"이미 동의했습니다."` → `"이미 서명했습니다."`.
- `getSellerAgreedAt()` 아래에 더한다:

```java
    /** 의뢰인의 서명. 아직 서명하지 않았거나 서명 기능 전에 버튼으로 동의한 계약이면 null이다. */
    public Signature getClientSignature() {
        return clientSignature;
    }

    /** 제작자의 서명. 아직 서명하지 않았거나 서명 기능 전에 버튼으로 동의한 계약이면 null이다. */
    public Signature getSellerSignature() {
        return sellerSignature;
    }
```

- [ ] **Step 7: 요청 본문, 서비스, 컨트롤러를 고친다**

`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/AgreeRequest.java`:

```java
package kr.ac.mjc.codemarket.outsourcing.dto;

import java.util.List;

/**
 * 계약서 서명(POST /api/contracts/{id}/agree). typedName이 있으면 이름 입력 서명이고, 없으면 strokes가 서명 칸(가로 600, 세로 200)에
 * 손으로 쓴 획이다. 획마다 정수 좌표를 [x0, y0, x1, y1, …]로 담는다. 확인은 Signature가 한다.
 */
public record AgreeRequest(List<List<Integer>> strokes, String typedName) {
}
```

`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ContractService.java`:
- import를 더한다: `kr.ac.mjc.codemarket.outsourcing.dto.AgreeRequest`, `kr.ac.mjc.codemarket.outsourcing.model.Signature`.
- 클래스 주석 28행의 "계약 동의, 결제, 취소(스펙 7.5, O04). 양측이 동의하면"을 "계약 서명, 결제, 취소(스펙 7.5, O04). 양측이 서명하면"으로, 31행의 "다른 쪽의 동의"를 "다른 쪽의 서명"으로 바꾼다.
- `agree`를 바꾼다:

```java
    /**
     * 한 사람은 한 번만 서명한다. typedName이 있으면 이름 입력 서명, 없으면 손으로 쓴 획이다. 양측이 모두 서명하면 결제 대기가 되고 의뢰인에게
     * 결제를 알린다.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void agree(long contractId, long userId, AgreeRequest request) {
        Contract contract = access.locked(contractId, userId);
        User me = ContractAccess.self(contract, userId);
        User other = ContractAccess.counterpart(contract, userId);
        if (!other.isActive()) {
            throw BusinessException.conflict("상대가 탈퇴해 계약을 진행할 수 없습니다.");
        }
        Signature signature = request.typedName() != null
                ? Signature.typed(request.typedName(), me.getNickname())
                : Signature.drawn(request.strokes());
        contract.agree(userId, signature, LocalDateTime.now(clock));
        String link = link(contract);
        if (contract.getStatus() == ContractStatus.PENDING_PAYMENT) {
            chatLog.system(contract.getRoom(), "%s님이 계약서에 서명했습니다. 양측이 서명해 의뢰인이 결제하면 계약이 시작됩니다."
                    .formatted(me.getNickname()), userId);
            String message = other.getId().equals(contract.getClient().getId())
                    ? "양측이 '%s' 계약서에 서명했습니다. 결제하면 계약이 시작됩니다.".formatted(contract.getTitle())
                    : "%s님도 '%s' 계약서에 서명했습니다. 의뢰인의 결제를 기다립니다.".formatted(me.getNickname(), contract.getTitle());
            notifications.notify(other.getId(), NotificationType.CONTRACT_AGREED, message, link);
        } else {
            chatLog.system(contract.getRoom(), "%s님이 계약서에 서명했습니다.".formatted(me.getNickname()), userId);
            notifications.notify(other.getId(), NotificationType.CONTRACT_AGREED,
                    "%s님이 '%s' 계약서에 서명했습니다. 계약서를 확인하고 서명해 주세요.".formatted(me.getNickname(), contract.getTitle()), link);
        }
    }
```

- `pay`의 `case DRAFT -> "양측이 계약서에 동의해야 결제할 수 있습니다.";` → `case DRAFT -> "양측이 계약서에 서명해야 결제할 수 있습니다.";`

`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/ContractApiController.java`:
- import를 더한다: `kr.ac.mjc.codemarket.outsourcing.dto.AgreeRequest`, `org.springframework.web.bind.annotation.RequestBody`.
- 클래스 주석을 `/** 계약 API(스펙 8.2). 서명과 취소는 당사자, 결제는 의뢰인만 한다. 당사자가 아니면 404다. */`로 바꾼다.
- `agree`를 바꾼다:

```java
    /** 서명하고 동의한다. 본문이 없으면 400이다. */
    @PostMapping("/api/contracts/{id}/agree")
    public ApiResponse<Void> agree(@PathVariable long id, @RequestBody AgreeRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        contracts.agree(id, principal.getId(), request);
        return ApiResponse.ok();
    }
```

- [ ] **Step 8: 샘플 데이터를 고친다**

`codemarket/src/main/java/kr/ac/mjc/codemarket/common/dev/DevDataLoader.java`:
- import를 더한다: `java.util.ArrayList`(없으면), `kr.ac.mjc.codemarket.outsourcing.model.Signature`.
- `sampleContract` 주석의 "양측 동의, 결제(10일 전)"를 "양측 서명(김민준은 손글씨, 이서연은 이름 입력), 결제(10일 전)"로 바꾼다.
- 동의 네 줄을 바꾼다:

```java
        contract.agree(client.getId(), Signature.drawn(sampleSignatureStrokes()), paidAt.minusHours(1));
        messages.save(Message.system(room, "김민준님이 계약서에 서명했습니다."));
        contract.agree(seller.getId(), Signature.typed(seller.getNickname(), seller.getNickname()), paidAt.minusMinutes(30));
        messages.save(Message.system(room, "이서연님이 계약서에 서명했습니다. 양측이 서명해 의뢰인이 결제하면 계약이 시작됩니다."));
```

- `sampleContract` 메서드 바로 아래에 더한다:

```java
    /** 샘플 계약의 손글씨 서명. 고리를 그리며 오른쪽으로 나아가는 획 하나와 밑줄 획 하나로, 서명 칸(600×200) 안의 정수 좌표다. */
    private static List<List<Integer>> sampleSignatureStrokes() {
        List<Integer> loops = new ArrayList<>();
        for (double t = 0; t <= 9 * Math.PI; t += 0.12) {
            double radius = 30 + 12 * Math.sin(t * 0.45);
            loops.add((int) Math.round(70 + 14 * t - radius * Math.sin(t)));
            loops.add((int) Math.round(110 - radius * Math.cos(t) * 0.9 + 6 * Math.sin(t * 0.3)));
        }
        List<Integer> underline = new ArrayList<>();
        for (int x = 80; x <= 520; x += 8) {
            underline.add(x);
            underline.add((int) Math.round(168 - 10 * Math.sin((x - 80) / 440.0 * Math.PI)));
        }
        return List.of(loops, underline);
    }
```

- [ ] **Step 9: 구현 스펙 문서를 고친다**

`docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md`:
- `contract` 테이블 행의 `client_agreed_at, seller_agreed_at,`를 `client_agreed_at, seller_agreed_at, client_signature_type, client_signature, seller_signature_type, seller_signature,`로 바꾼다.
- 7.5의 `- 양측이 O04에서 동의하면 \`PENDING_PAYMENT\`,`를 `- 양측이 O04에서 서명하면(손으로 쓰거나 이름을 입력, \`2026-12-03-contract-signature-design.md\`) \`PENDING_PAYMENT\`,`로 바꾼다.
- API 표의 `| 계약 | \`POST /api/contracts/{id}/agree\`, \`/pay\`, \`/cancel\` |`를 `| 계약 | \`POST /api/contracts/{id}/agree\`(본문은 서명), \`/pay\`, \`/cancel\` |`로 바꾼다.

- [ ] **Step 10: 통과를 확인한다**

Run: `cd codemarket && export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1" && ./gradlew test`
Expected: 전부 통과. 단, `ContractPageTest.aDraftShowsTheAgreementButtonsAndTheTerms`, `ContractPageTest.onceBothAgreeOnlyTheClientIsOfferedPayment`, `QuoteFlowTest`의 "동의 대기" 단언은 이 작업에서 화면 문구를 바꾸지 않으므로 그대로 통과해야 한다. 실패하는 테스트가 있으면 고친 뒤 다시 돌린다.

- [ ] **Step 11: 커밋한다**

```bash
git add codemarket/src docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md
git commit -m "feat: 계약서 동의를 손글씨·이름 입력 서명으로 받고 계약에 남긴다"
```

---

### Task 3: 서명 창과 서명란 (화면)

**Files:**
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/ContractView.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ContractQueryService.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/OutsourcingLabels.java`
- Modify: `codemarket/src/main/resources/templates/outsourcing/contract.html`
- Create: `codemarket/src/main/resources/templates/outsourcing/signature.html`
- Modify: `codemarket/src/main/resources/templates/outsourcing/request-form.html`
- Create: `codemarket/src/main/resources/static/js/contract-sign.js`
- Modify: `codemarket/src/main/resources/static/css/contract.css`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/ContractPageTest.java`, `codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/QuoteFlowTest.java`

**Interfaces:**
- Consumes: Task 2의 `Contract.getClientSignature()`, `getSellerSignature()`, `ContractService.agree(long, long, AgreeRequest)`, `AgreeRequest(strokes, typedName)`, 테스트 도우미 `Signatures.PATH`, `Signatures.request()`; Task 1의 `Signature.getType()`, `getData()`, `SignatureType`.
- Produces: `ContractView.Agreement(String role, String name, String at, String signaturePath, String typedSignature)`; 템플릿 조각 `outsourcing/signature :: box(a)`; 화면 훅 `#sign-modal[data-sign-name]`, `#sign-canvas`, `[data-sign-mode]`, `[data-sign-panel]`, `#sign-name`, `[data-sign-clear]`, `[data-sign-submit]`.

- [ ] **Step 1: 실패하는 화면 테스트를 쓴다**

`outsourcing/ContractPageTest.java`:
- import를 더한다: `kr.ac.mjc.codemarket.outsourcing.dto.AgreeRequest`, `org.springframework.jdbc.core.JdbcTemplate`(이미 `Signatures`는 Task 2에서 더했다). 필드 `@Autowired private JdbcTemplate jdbc;`를 더한다.
- `aDraftShowsTheAgreementButtonsAndTheTerms`의 단언을 바꾼다:

```java
        assertThat(html).contains("미용실 예약 앱", "서명 대기", "계약 서명 · 결제", "data-modal-open=\"sign-modal\"",
                        "data-contract-action=\"cancel\"", "· 서명 전", "결제 전", "1. 설계", "기한 11.30", "2. 개발", "₩600,000",
                        "href=\"/chat/" + roomId + "\"", "href=\"/creators/" + seller.getId() + "\"", "/js/contract.js", "/css/contract.css",
                        "/js/contract-sign.js", "계약서 전문 보기", "<li>계약명: 미용실 예약 앱</li>", "10% (제작자 부담)", "· 작성일 2026.11.16")
                .doesNotContain("pay-modal", "data-modal-open=\"pay-modal\"", "data-contract-action=\"agree\"");
```

- `onceBothAgreeOnlyTheClientIsOfferedPayment`의 `.doesNotContain("data-contract-action=\"agree\"")`를 `.doesNotContain("sign-modal")`로 바꾼다.
- `aStartedContractShowsWhatIsHeldAndWhatIsPaidOut`의 `"계약 동의 · 결제"`를 `"계약 서명 · 결제"`로 바꾼다.
- 세 테스트를 더한다:

```java
    @Test
    void aPartyWhoHasNotSignedGetsTheSignatureWindowWithTheirOwnName() throws Exception {
        long contractId = outsourcing.draftContract(roomId);

        String html = page(contractId, seller);

        assertThat(html).contains("id=\"sign-modal\"", "data-sign-name=\"이서연\"", "id=\"sign-canvas\"", "data-sign-mode=\"draw\"",
                "data-sign-mode=\"type\"", "계약서에 적힌 이름(이서연)을 그대로 입력하세요.", "data-sign-submit", "/js/contract-sign.js");
    }

    @Test
    void signaturesAppearInTheSignatureBoxes() throws Exception {
        long contractId = outsourcing.draftContract(roomId);
        contractService.agree(contractId, client.getId(), Signatures.request());

        assertThat(page(contractId, seller)).contains("aria-label=\"김민준 서명\"", "d=\"" + Signatures.PATH + "\"", "서명 2026.11.16",
                "서명 전", "id=\"sign-modal\"");

        contractService.agree(contractId, seller.getId(), new AgreeRequest(null, "이서연"));
        assertThat(page(contractId, client)).contains("d=\"" + Signatures.PATH + "\"", "class=\"signature-typed\">이서연<")
                .doesNotContain("id=\"sign-modal\"", "/js/contract-sign.js", "서명 없이 동의");
    }

    @Test
    void aContractAgreedBeforeSignaturesExistedSaysSo() throws Exception {
        long contractId = outsourcing.draftContract(roomId);
        contractService.agree(contractId, client.getId(), Signatures.request());
        jdbc.update("update contract set client_signature_type = null, client_signature = null where id = ?", contractId);

        assertThat(page(contractId, seller)).contains("서명 없이 동의(이전 방식)").doesNotContain("d=\"" + Signatures.PATH + "\"");
    }
```

`outsourcing/QuoteFlowTest.java` 195행: `.value("동의 대기")` → `.value("서명 대기")`.

- [ ] **Step 2: 실패를 확인한다**

Run: `cd codemarket && export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1" && ./gradlew test --tests '*.ContractPageTest' --tests '*.QuoteFlowTest'`
Expected: FAIL(서명 창, 서명란, "서명 대기"가 없음).

- [ ] **Step 3: 화면 값을 고친다**

`ContractView.java`의 `Agreement`를 바꾼다:

```java
    /**
     * role은 "의뢰인"·"제작자", at은 서명한 시각("2026.11.16 10:00")이고 아직이면 null이다. signaturePath는 손으로 쓴 서명의 SVG 경로
     * (viewBox 0 0 600 200), typedSignature는 이름 입력 서명이다. 둘 다 null인데 at이 있으면 서명 기능 전에 버튼으로 동의한 계약이다.
     */
    public record Agreement(String role, String name, String at, String signaturePath, String typedSignature) {
    }
```

`ContractQueryService.java`:
- import를 더한다: `kr.ac.mjc.codemarket.outsourcing.model.Signature`, `kr.ac.mjc.codemarket.outsourcing.model.SignatureType`.
- `page`의 `agreement(contract.getClient(), contract.getClientAgreedAt()), agreement(seller, contract.getSellerAgreedAt()),`를 바꾼다:

```java
                prePayment, agreement("의뢰인", contract.getClient(), contract.getClientAgreedAt(), contract.getClientSignature()),
                agreement("제작자", seller, contract.getSellerAgreedAt(), contract.getSellerSignature()),
```

- `agreement`를 바꾼다:

```java
    private static Agreement agreement(String role, User user, LocalDateTime at, Signature signature) {
        boolean drawn = signature != null && signature.getType() == SignatureType.DRAWN;
        boolean typed = signature != null && signature.getType() == SignatureType.TYPED;
        return new Agreement(role, user.getNickname(), at == null ? null : at.format(DATE_TIME),
                drawn ? signature.getData() : null, typed ? signature.getData() : null);
    }
```

`OutsourcingLabels.java`: `case DRAFT -> "동의 대기";` → `case DRAFT -> "서명 대기";`

- [ ] **Step 4: 서명란 조각을 만든다**

`codemarket/src/main/resources/templates/outsourcing/signature.html`:

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<body>
<!-- 계약서 서명란의 한 칸(O04). a는 ContractView.Agreement다. 손으로 쓴 서명은 SVG 경로(서명 칸 600×200), 이름 입력은 글자로 보인다. -->
<div th:fragment="box(a)" class="signature">
  <div class="xs muted"><span th:text="${a.role}">의뢰인</span> <b th:text="${a.name}">김민준</b></div>
  <svg th:if="${a.signaturePath != null}" class="signature-ink" viewBox="0 0 600 200" role="img" th:aria-label="${a.name} + ' 서명'"><path th:d="${a.signaturePath}"/></svg>
  <div th:if="${a.typedSignature != null}" class="signature-typed" th:text="${a.typedSignature}">김민준</div>
  <div th:if="${a.at != null and a.signaturePath == null and a.typedSignature == null}" class="signature-none xs muted">서명 없이 동의(이전 방식)</div>
  <div th:if="${a.at == null}" class="signature-none xs muted">서명 전</div>
  <div th:if="${a.at != null}" class="xs muted" th:text="'서명 ' + ${a.at}">서명 2026.11.16 10:00</div>
</div>
</body>
</html>
```

- [ ] **Step 5: 계약 화면을 고친다**

`codemarket/src/main/resources/templates/outsourcing/contract.html`:

(1) "계약 동의 · 결제" 칸(지금 `<section th:if="${c.prePayment}" …>`의 제목부터 버튼 줄까지)을 아래로 바꾼다. 결제·취소 버튼은 그대로다:

```html
    <h2 class="contract-subhead" id="pre-title">계약 서명 · 결제</h2>
    <p class="small muted" th:if="${c.status == 'DRAFT'}">양측이 계약서에 서명하면 의뢰인이 결제할 수 있습니다. 결제하면 계약이 시작되고 첫 단계가 진행됩니다.</p>
    <p class="small muted" th:if="${c.status == 'PENDING_PAYMENT'}">양측이 서명했습니다. 의뢰인이 결제하면 계약이 시작되고 첫 단계가 진행됩니다.</p>
    <ul class="agreements mt-16">
      <li><span class="agreement-mark" th:classappend="${c.clientAgreement.at == null} ? 'waiting'" aria-hidden="true"><th:block th:replace="~{layout/icons :: icon(${c.clientAgreement.at != null ? 'check' : 'state-open'})}"></th:block></span>
        의뢰인 <b th:text="${c.clientAgreement.name}">김민준</b>
        <span class="muted" th:text="${c.clientAgreement.at != null} ? '· 서명 ' + ${c.clientAgreement.at} : '· 서명 전'">· 서명 전</span></li>
      <li><span class="agreement-mark" th:classappend="${c.sellerAgreement.at == null} ? 'waiting'" aria-hidden="true"><th:block th:replace="~{layout/icons :: icon(${c.sellerAgreement.at != null ? 'check' : 'state-open'})}"></th:block></span>
        제작자 <b th:text="${c.sellerAgreement.name}">이서연</b>
        <span class="muted" th:text="${c.sellerAgreement.at != null} ? '· 서명 ' + ${c.sellerAgreement.at} : '· 서명 전'">· 서명 전</span></li>
    </ul>
    <div class="row wrap mt-16">
      <button th:if="${c.canAgree}" type="button" class="btn btn-primary" data-modal-open="sign-modal">서명하고 동의</button>
```

(2) 오른쪽 계약서 카드의 동의 두 줄(`<div class="xs muted">` 안에 `c.clientAgreement`와 `c.sellerAgreement`를 쓰는 두 `<div>`)을 감싼 `<div class="xs muted">…</div>` 전체를 아래로 바꾼다. 바로 위의 `<div class="divider"></div>`는 그대로 둔다:

```html
          <div class="signatures" role="group" aria-label="서명란">
            <div th:replace="~{outsourcing/signature :: box(${c.clientAgreement})}"></div>
            <div th:replace="~{outsourcing/signature :: box(${c.sellerAgreement})}"></div>
          </div>
```

(3) `pay-modal` 블록 바로 아래에 서명 창을 더한다:

```html
<div th:if="${contract.canAgree}" class="modal-backdrop" id="sign-modal"
     th:data-sign-name="${contract.client} ? ${contract.clientName} : ${contract.sellerName}">
  <div class="modal" role="dialog" aria-modal="true" aria-labelledby="sign-title">
    <div class="modal-head"><h3 id="sign-title">계약서 서명</h3><button type="button" class="icon-btn" data-modal-close aria-label="닫기"><th:block th:replace="~{layout/icons :: icon('x')}"></th:block></button></div>
    <div class="modal-body">
      <p class="small muted mb-16">서명하면 이 계약서에 동의한 것으로 기록되고, 고치거나 지울 수 없습니다.</p>
      <div class="seg mb-16" role="group" aria-label="서명 방식">
        <button type="button" class="active" data-sign-mode="draw" aria-pressed="true">직접 쓰기</button>
        <button type="button" data-sign-mode="type" aria-pressed="false">이름 입력</button>
      </div>
      <div data-sign-panel="draw">
        <div class="sign-pad">
          <canvas id="sign-canvas" class="sign-canvas" aria-label="서명 칸. 마우스나 손가락으로 이름을 쓰세요."></canvas>
          <span class="sign-guide" aria-hidden="true">여기에 서명하세요</span>
        </div>
        <div class="row-between mt-8">
          <span class="xs muted">마우스, 손가락, 펜으로 쓸 수 있습니다.</span>
          <button type="button" class="btn btn-ghost btn-sm" data-sign-clear>다시 쓰기</button>
        </div>
      </div>
      <div data-sign-panel="type" hidden>
        <div class="field"><label class="label" for="sign-name">이름</label>
          <input id="sign-name" class="input" maxlength="20" autocomplete="off" spellcheck="false">
          <p class="xs muted mt-8" th:text="'계약서에 적힌 이름(' + (${contract.client} ? ${contract.clientName} : ${contract.sellerName}) + ')을 그대로 입력하세요.'">계약서에 적힌 이름(김민준)을 그대로 입력하세요.</p></div>
      </div>
    </div>
    <div class="modal-foot"><button type="button" class="btn btn-ghost" data-modal-close>취소</button>
      <button type="button" class="btn btn-primary" data-sign-submit disabled>서명하고 동의</button></div>
  </div>
</div>
```

(4) 맨 아래 `<script th:src="@{/js/contract.js}"></script>` 다음 줄에 더한다:

```html
<script th:if="${contract.canAgree}" th:src="@{/js/contract-sign.js}"></script>
```

`codemarket/src/main/resources/templates/outsourcing/request-form.html`: `<b class="small">견적 수락 · 계약 동의</b>` → `<b class="small">견적 수락 · 계약 서명</b>`.

- [ ] **Step 6: 서명 스크립트를 만든다**

`codemarket/src/main/resources/static/js/contract-sign.js`:

```js
/*
 * 계약서 서명(O04). 서명 창에서 손으로 쓴 획이나 입력한 이름을 POST /api/contracts/{id}/agree로 보낸다. 획은 서명 칸(가로 600, 세로 200)의
 * 정수 좌표 [x0, y0, x1, y1, …]이고, 서버(Signature)가 같은 한도로 확인해 같은 방식(점 사이 중점을 잇는 2차 곡선)의 SVG로 저장한다.
 */
document.addEventListener("DOMContentLoaded", () => {
  const modal = document.getElementById("sign-modal");
  if (!modal) return;
  const W = 600;
  const H = 200;
  const MAX_STROKES = 60;
  const MAX_POINTS = 2000;
  const MIN_INK = 60;
  const STEP = 2; // 직전 점과 이만큼 떨어져야 점을 더한다.
  const contractId = document.getElementById("contract").dataset.contractId;
  const name = modal.dataset.signName;
  const canvas = document.getElementById("sign-canvas");
  const context = canvas.getContext("2d");
  const nameInput = document.getElementById("sign-name");
  const submit = modal.querySelector("[data-sign-submit]");
  let mode = "draw";
  let strokes = [];
  let current = null;

  const points = () => strokes.reduce((sum, stroke) => sum + stroke.length / 2, 0);

  // 한 획 안에서 이웃한 점 사이 거리의 합(서버와 같다).
  function ink() {
    let sum = 0;
    for (const s of strokes) {
      for (let i = 2; i < s.length; i += 2) sum += Math.hypot(s[i] - s[i - 2], s[i + 1] - s[i - 1]);
    }
    return sum;
  }

  function update() {
    submit.disabled = mode === "draw" ? ink() < MIN_INK : nameInput.value.trim() !== name;
  }

  function draw() {
    const scale = canvas.width / W;
    context.setTransform(scale, 0, 0, scale, 0, 0);
    context.clearRect(0, 0, W, H);
    context.strokeStyle = getComputedStyle(canvas).color;
    context.lineWidth = 5;
    context.lineCap = "round";
    context.lineJoin = "round";
    for (const s of strokes) {
      const n = s.length / 2;
      context.beginPath();
      context.moveTo(s[0], s[1]);
      for (let i = 1; i < n - 1; i++) {
        context.quadraticCurveTo(s[2 * i], s[2 * i + 1], (s[2 * i] + s[2 * i + 2]) / 2, (s[2 * i + 1] + s[2 * i + 3]) / 2);
      }
      context.lineTo(s[2 * n - 2], s[2 * n - 1]);
      context.stroke();
    }
    canvas.classList.toggle("has-ink", strokes.length > 0);
    update();
  }

  // 창이 열리거나 폭이 바뀌면 칸의 실제 픽셀 크기에 맞춰 다시 그린다. 닫혀 있을 때(폭 0)는 건너뛴다.
  function resize() {
    const rect = canvas.getBoundingClientRect();
    if (!rect.width) return;
    const ratio = window.devicePixelRatio || 1;
    canvas.width = Math.round(rect.width * ratio);
    canvas.height = Math.round(rect.height * ratio);
    draw();
  }

  function point(e) {
    const rect = canvas.getBoundingClientRect();
    const x = Math.round(((e.clientX - rect.left) / rect.width) * W);
    const y = Math.round(((e.clientY - rect.top) / rect.height) * H);
    return [Math.min(W, Math.max(0, x)), Math.min(H, Math.max(0, y))];
  }

  canvas.addEventListener("pointerdown", (e) => {
    if (e.button !== 0 || strokes.length >= MAX_STROKES || points() >= MAX_POINTS) return;
    e.preventDefault();
    canvas.setPointerCapture(e.pointerId);
    current = point(e);
    strokes.push(current);
    draw();
  });
  canvas.addEventListener("pointermove", (e) => {
    if (!current || points() >= MAX_POINTS) return;
    const [x, y] = point(e);
    if (Math.hypot(x - current[current.length - 2], y - current[current.length - 1]) < STEP) return;
    current.push(x, y);
    draw();
  });
  const finish = () => {
    current = null;
  };
  canvas.addEventListener("pointerup", finish);
  canvas.addEventListener("pointercancel", finish);
  new ResizeObserver(resize).observe(canvas);

  modal.querySelector("[data-sign-clear]").addEventListener("click", () => {
    strokes = [];
    draw();
  });

  // .seg의 active 표시는 app.js가 바꾼다. 여기서는 aria-pressed와 보이는 칸을 맞춘다.
  modal.querySelectorAll("[data-sign-mode]").forEach((button) => {
    button.addEventListener("click", () => {
      mode = button.dataset.signMode;
      modal.querySelectorAll("[data-sign-mode]").forEach((b) => b.setAttribute("aria-pressed", String(b === button)));
      modal.querySelectorAll("[data-sign-panel]").forEach((panel) => {
        panel.hidden = panel.dataset.signPanel !== mode;
      });
      if (mode === "type") nameInput.focus();
      update();
    });
  });
  nameInput.addEventListener("input", update);
  nameInput.addEventListener("keydown", (e) => {
    if (e.key === "Enter" && !submit.disabled) submit.click();
  });

  submit.addEventListener("click", () => {
    const body = mode === "draw" ? { strokes } : { typedName: nameInput.value.trim() };
    api.busy(submit, async () => {
      await api.post(`/api/contracts/${contractId}/agree`, body);
      location.reload();
      await new Promise(() => {});
    });
  });
});
```

- [ ] **Step 7: 스타일을 더한다**

`codemarket/src/main/resources/static/css/contract.css` 끝에 더한다:

```css
/* 서명 창(O04). 서명 칸은 600×200 좌표계라 가로세로 3:1이다. 잉크는 글자색이라 다크 모드에서도 보인다. */
.sign-pad { position: relative; }
.sign-canvas { display: block; width: 100%; aspect-ratio: 3 / 1; border: 1px dashed var(--border-strong); border-radius: var(--radius-sm);
  background: var(--bg-subtle); color: var(--text); touch-action: none; cursor: crosshair; }
.sign-pad::after { content: ""; position: absolute; left: 8%; right: 8%; bottom: 22%; border-bottom: 1px solid var(--border); pointer-events: none; }
.sign-guide { position: absolute; inset: 0; display: grid; place-items: center; color: var(--text-3); font-size: 14px; pointer-events: none; }
.sign-canvas.has-ink ~ .sign-guide { display: none; }

/* 계약서 카드의 서명란 */
.signatures { display: grid; gap: 8px; }
.signature { border: 1px solid var(--border); border-radius: var(--radius-sm); padding: 8px 12px; }
.signature-ink { display: block; width: 100%; max-width: 240px; height: auto; aspect-ratio: 3 / 1; color: var(--text); }
.signature-ink path { fill: none; stroke: currentColor; stroke-width: 5; stroke-linecap: round; stroke-linejoin: round; }
.signature-typed { font-size: 22px; font-weight: 700; font-style: italic; line-height: 1.3; padding: 10px 0 6px; overflow-wrap: anywhere; }
.signature-none { padding: 10px 0; }
```

- [ ] **Step 8: 통과를 확인한다**

Run: `cd codemarket && export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1" && ./gradlew test`
Expected: 전부 통과. `node --check codemarket/src/main/resources/static/js/contract-sign.js`도 오류가 없어야 한다(Node가 있으면).

- [ ] **Step 9: 커밋한다**

```bash
git add codemarket/src
git commit -m "feat: 계약 화면에 서명 창과 서명란을 두고 동의 문구를 서명으로 바꾼다"
```
