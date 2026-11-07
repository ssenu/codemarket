# Codemarket 마켓·구매 단계 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 홈(S01), 마켓 목록(M01), 상품 상세(M02), 결제(M04), 상품 등록·수정(P02), 내 상품 목록(P04), 내 정보(U01)와 모의 결제, 라이선스 발급과 보기, 구매 확정과 환불, 상품 파일 다운로드, `MarkdownRenderer`를 만들어 기성품 구매 흐름(S01 → M01 → M02 → M04 → U01)과 판매자 상품 등록 흐름이 실제 DB로 끝까지 동작하게 한다.

**Architecture:** 기반 단계의 엔티티와 상태 메서드 위에 서비스, API, 페이지를 붙인다. 쓰기는 `/api/**` JSON(`api.js`), 읽기는 Thymeleaf 페이지다. 결제는 `PaymentGateway` 인터페이스 뒤의 `MockPaymentGateway`로 하고, 판매 수는 조건부 UPDATE로 올려 동시 구매가 충돌하지 않게 한다. 마크다운은 commonmark로 렌더링하고 원본 HTML과 위험한 주소를 지운다.

**Tech Stack:** Java 21, Gradle 9.7.1, Spring Boot 4.1.1(Web MVC, Thymeleaf, Data JPA, Security, Validation), Hibernate 7, Jackson 3, JUnit 6, MySQL 8.0, commonmark 0.32.0

**Spec:** `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` (2, 3, 5, 7.1, 7.2, 7.6, 7.12, 8, 9, 10, 11, 12장). 이전 단계 계획: `docs/superpowers/plans/2026-11-07-codemarket-foundation.md`

**검증:** 이 계획의 코드는 2026-11-07에 `feat/foundation`을 복사한 임시 폴더에서, Task마다 이 문서의 브리프를 뽑아 파일 블록을 그대로 적용하는 방식으로 확인했다(MySQL 8.0 컨테이너). 모든 Task에서 Step 2는 적힌 대로 실패했고 Step 4는 통과했으며, 전체 테스트는 기반 단계의 257개에서 Task마다 늘어 376개가 되었다. 마지막에 `dev` 프로필로 앱을 띄워 curl로 홈·마켓·상품 상세·내 정보·판매자 화면이 열리는지, 로그인 세션과 CSRF 토큰으로 주문 → 결제 → 키 보기 → 다운로드, 판매자의 상품 등록 → 심사 요청 → 숨기기, 다른 구매자의 결제 → 환불이 끝까지 동작하는지 확인했다. 브라우저로는 P02 새 상품 등록, M02 → 로그인 → M04 결제 → U01 키 보기, M01 필터와 정렬을 따라갔고 390px 폭에서 가로 스크롤이 없음을 봤다. GitHub Actions는 아직 돌려 보지 않았다.

**브랜치:** `feat/foundation` 위에 `feat/market`을 만들어 작업한다. Task 1을 시작하기 전에 `git checkout -b feat/market`.

## 이 단계에서 정한 것

| 주제 | 결정 | 이유 |
|---|---|---|
| 이미 산 상품 | 등급과 관계없이 같은 상품의 `PAID`·`CONFIRMED` 주문이 있으면 새 주문은 409 | 스펙 7.2 1단계. 등급 업그레이드는 범위 밖이다 |
| 결제 전 주문 재사용 | 같은 등급의 결제 전 주문이 있고 가격이 그대로면 그 주문, 가격이 바뀌었거나 판매를 멈췄으면 새 주문. 결제할 때 등급의 판매 여부와 가격을 다시 확인 | 화면에 보인 금액과 결제 금액이 다르지 않게 한다. 옛 결제 전 주문은 두어도 해가 없다 |
| 판매 수 | 엔티티의 `increaseSales()` 대신 `update ... set salesCount = salesCount + 1, version = version + 1 where status = PUBLISHED` | `@Version` 때문에 동시 구매자가 409를 받는 문제(실험해 보면 데드락까지 남)를 없애고, 숨김·탈퇴와 겹친 결제는 0행으로 막는다 |
| 결제 실패 보상 | 승인 뒤 DB 반영이 롤백되면(커밋 실패 포함) `PaymentGateway.refund`로 승인을 취소 | 실제 PG를 붙였을 때 돈만 빠져나가지 않게 한다 |
| 등급 삭제 | 요청에서 빠진 등급은 지우지 않고 비활성화. 다시 넣으면 다시 활성화 | 판매된 등급과 결제 전 주문이 등급을 참조한다 |
| 판매자 확인 | 상품 API는 세션 권한이 아니라 DB(`seller_profile`)로 판매자를 확인 | 판매자 등록은 그 세션만 갱신한다(스펙 6.5의 한계). 페이지 `/seller/**`는 여전히 세션 권한을 쓴다 |
| 자동 구매 확정 | 이 단계에서 `@Scheduled`(매시 정각)로 만든다. 환불은 작업이 돌기 전에도 결제 후 7일이 지나면 거절 | 확정 규칙(스펙 7.2, 7.6)이 이 단계의 범위다. 마일스톤 자동 승인은 외주 단계에서 같은 방식으로 붙인다 |
| 마크다운 | `org.commonmark:commonmark:0.32.0`(2026-11 최신), HTML 이스케이프, 주소는 http·https·mailto만, 링크에 `rel="nofollow noopener noreferrer"` | 스펙 2장이 고른 라이브러리. 기본 정화기는 `data:`를 허용해 뺐다 |
| 템플릿 위치 | `templates/market/`, `templates/order/`, `templates/user/` | `templates/seller/`와 `seller/` 패키지는 팀원 2의 것이다 |
| 화면 범위 | U01은 구매 내역과 설정 탭만. 내 외주·내 이슈 탭, M02의 문의하기와 판매자 이슈 응답률은 해당 단계에서 붙인다. M02의 이슈 탭과 제작자 링크는 3단계(M03, O01)에서 열린다 | 이 단계에 없는 데이터를 보여 주지 않는다 |
| `hidden` 속성 | `style.css`에 `[hidden] { display: none !important; }` 추가 | `.btn`, `.alert`, `.stack`의 `display`가 `hidden`을 이겨서, 숨긴 버튼이 보이고 `api.js` 오류 상자가 사라지지 않았다 |

## 앞 단계에서 넘어온 항목

| 출처 | 항목 | 처리 |
|---|---|---|
| T7 리뷰 | 판매된 등급은 비활성화만 | Task 2 (`removedTiersAreDeactivatedAndCanComeBack`) |
| T7 리뷰 | 결제 전 주문을 다시 쓸 때 가격과 판매 여부 재확인 | Task 5 (`reusedPendingOrderRechecksTierAndPrice`, `priceChangeStartsANewOrder`) |
| T7 리뷰 | 환불은 라이선스 폐기와 판매 수 감소 | Task 6 (`refundRevokesLicenseCountsDownAndReturnsMoney`) |
| T7 리뷰 | `@Version` 때문에 동시 구매가 409 | Task 5 (조건부 UPDATE, `buyersPayingAtTheSameTimeAllSucceed`) |
| T7 리뷰 | `Product.updateDetails`에 상태 확인 없음 | Task 2 (`markEdited`를 먼저 불러 심사 중이면 409, `editRulesFollowStatus`) |
| T7 리뷰 | HQL에서 `Order` | Hibernate 7에서 `from Order o`가 동작함을 확인했다. Task 3, 6의 `@Query`가 쓴다 |
| T9 리뷰 | 탈퇴 판매자는 제작자 목록·추천에서 제외 | Task 3 홈의 "외주 가능한 인기 제작자"가 `status = ACTIVE`, `outsourcingAvailable`로 거른다 (`onlyActiveSellersTakingOutsourcingAreShown`). 제작자 목록과 AI 추천은 해당 단계 |
| T9 리뷰 | 탈퇴와 겹친 결제, 탈퇴로 숨긴 상품의 결제 전 주문 | Task 5 (조건부 UPDATE가 version을 올려 탈퇴 쪽이 낙관적 잠금으로 실패하고, 숨긴 상품은 0행, `productHiddenAfterOrderingIsNotCharged`) |
| T6 리뷰 | 파일 첨부는 소유자와 공개 여부 확인 | Task 2 (스크린샷은 본인의 공개 이미지, 상품 파일은 본인의 비공개 파일) |
| T6 리뷰 | `GET /api/files/{id}/download`, attachment, 안전한 파일 이름 | 상품 파일은 Task 6의 다운로드 API. 공용 응답 `FileResponses.attachment`를 만들어 두고, 채팅·납품 파일 API는 외주 단계에서 같은 응답을 쓴다 |
| T6 리뷰 | P02의 파일 크기 사전 확인, 510MB 초과 실제 업로드 | Task 4 (`seller-product.js`가 5MB, 500MB를 먼저 확인). 실제 Tomcat 업로드는 기반 단계 최종 리뷰에서 확인했다 |
| 최종 리뷰 | 요청 DTO는 감싼 타입과 `@NotNull`, `@AssertTrue` | Global Constraints. Task 2, 5의 DTO |
| 최종 리뷰 | `api.js` 401에 돌아올 주소가 없음 | Task 1 (`/login?next=`) |
| 최종 리뷰 | `compose`와 `bootRun`의 샘플 파일 저장 위치가 다름 | Task 6: 파일이 없으면 구매를 확정하지 않고 404 (`missingFileIsNotFoundAndDoesNotConfirm`). 해결 방법(`down -v`)은 `docs/team/README.md`에 이미 있다 |
| 최종 리뷰 | 판매자 등록은 그 세션만 갱신 | Task 2 (`sellerRoleIsCheckedInDatabaseNotInSession`) |
| 결정 | 모든 페이지 버튼은 `api.busy` | Global Constraints. Task 4, 7, 8, 9의 스크립트 |

## Global Constraints

- Java 21, Spring Boot `4.1.1`, Gradle `9.7.1`, MySQL `8.0`. 버전을 올리지 않는다. 새 라이브러리는 이 계획의 `org.commonmark:commonmark:0.32.0` 하나다.
- 루트 패키지 `kr.ac.mjc.codemarket`. 기능 폴더 안은 `controller/service/repository/model/dto`.
- API 응답은 항상 `{ "success", "message", "data" }`. 실패도 같은 형식이고 HTTP 상태 코드를 구분한다.
- 엔티티에 공개 setter를 두지 않는다. 상태는 도메인 메서드로만 바꾸고, 잘못된 순서면 `BusinessException.conflict`를 던진다.
- 금액은 `long` 원 단위. 요율 계산은 `BigDecimal`이고 원 미만은 버린다. 부가세 표시는 `amount / 11`(버림)이다.
- 현재 시각은 `Clock` 빈에서 얻는다. 시간대는 `Asia/Seoul`이다.
- 비밀값을 Git에 올리지 않는다. 비밀번호와 토큰은 로그와 API 응답에 넣지 않는다. 예외는 개발용 `LogMailGateway`의 메일 본문 출력뿐이다. 라이선스 키는 구매자 본인에게만 응답하고 로그에 남기지 않는다.
- enum 컬럼은 `columnDefinition = "varchar(30)"`으로 둔다. Hibernate 기본값인 MySQL `ENUM`은 값을 추가할 때 `ddl-auto: update`로 바뀌지 않기 때문이다.
- `spring.jpa.open-in-view`는 `false`다. 템플릿과 API에는 엔티티가 아니라 DTO를 넘기고, 지연 로딩은 `@Transactional(readOnly = true)` 서비스 안에서 끝낸다.
- 테스트는 `docker compose up -d db`로 띄운 MySQL(3307)을 쓴다. H2를 쓰지 않는다. 결제는 테스트에서 `FakePaymentGateway`(Task 5)를 쓴다.
- Git Bash에서 Gradle을 실행할 때는 먼저 `export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1"`을 실행한다. IntelliJ에서는 JDK 21을 고른다.
- 작업 시작 전에 Docker Desktop을 켠다. 커밋 메시지는 `type: 설명` 형식으로 쓴다.
- 요청 DTO의 숫자와 참·거짓은 감싼 타입(`Long`, `Integer`, `Boolean`)과 `@NotNull`, `@AssertTrue`로 받는다. Jackson 3은 원시 타입 값이 빠지면 이유 없는 400을 낸다.
- 화면에서 API를 부르는 버튼은 모두 `api.busy(button, async () => { ... })`로 감싸고, 성공 뒤 동작은 같은 함수 안에 쓴다. 요청 전에 묻는 `confirm()`은 `api.busy` 밖에서 한다.
- `th:utext`는 `MarkdownRenderer.render()`의 결과에만 쓴다. 나머지 사용자 입력은 `th:text`, 스크립트에서는 `textContent`로 넣고 `innerHTML`에 넣지 않는다.
- 남의 비공개 자원(남의 주문, 남의 상품 수정, 공개되지 않은 상품)은 404로 숨긴다. 로그인은 했지만 조건이 안 되는 경우(구매자의 상품 등록, 미구매자의 공개 상품 다운로드, 본인 상품 구매)는 403이다.
- 템플릿에서 `th:each`와 `th:replace`를 한 요소에 같이 쓰지 않는다. `th:replace`가 먼저 실행된다. `<th:block th:each="...">` 안에 둔다.
- `SecurityConfig`는 바꾸지 않는다. `/products/**`, `/market`, `/`는 이미 공개이고, 나머지는 로그인이 필요하며 `/seller/**`는 판매자만 들어온다.
- 이 계획은 2026-11-07의 `feat/foundation`(b2d5e6f. 코드는 e631d70과 같고 그 뒤로는 문서만 바뀌었다)을 기준으로 썼다. 기존 파일을 바꾸는 블록은 그 파일 전체이므로 그대로 덮어쓴다.

## 단계를 마친 뒤 점검

모든 Task가 끝나면 앱을 띄워 기성품 구매 흐름을 브라우저로 따라간다(스펙 12장의 브라우저 점검은 마무리 단계에서 다시 한다).

```bash
docker compose up -d db
cd codemarket && ./gradlew bootRun --args='--spring.profiles.active=dev'
```

- 비회원: `/` → 카테고리나 검색 → `/market` 필터·정렬·페이지 → 상품 상세 → "로그인하고 구매하기" → 로그인 뒤 같은 상품으로 돌아온다.
- `minjun@example.com`: 디스코드 운영 봇 구매 → 결제 화면에서 동의 없이 결제(오류 표시) → 동의 후 결제 → `/me?paid` → 키 보기(확인 창) → 다운로드.
- `jihun@example.com`: `/seller/products` → 새 상품 등록(스크린샷, 등급, OS, 기술 스택, 파일) → 심사 요청(dev는 자동 승인) → 숨기기 → 수정 저장.
- 390px 폭과 다크 모드에서 가로 스크롤과 깨진 색이 없는지 본다.
- `/js/review.js` 404는 팀원 1의 파일이 아직 없어서이므로 정상이다.


---

### Task 1: 로그인 후 돌아오기와 hidden 속성 보정

공개 페이지(M02)에서 로그인이 필요한 버튼을 누르면 지금은 로그인 뒤 홈으로 간다. 로그인 폼이 `next`(이 사이트의 경로)를 받아 그곳으로 돌려보내고, `api.js`의 401 처리도 현재 경로를 `next`로 넘긴다. 다른 사이트로 보내지 않도록 `/`로 시작하고 `//`, `\`, 제어 문자가 없는 경로만 받는다. 로그인 실패 뒤에도 `next`를 잃지 않는다. 로그인 전에 열려던 보호 페이지로 돌아가는 기존 동작(저장된 요청)은 그대로다.

함께 `style.css`에 `[hidden] { display: none !important; }`를 넣는다. `.btn`, `.alert`, `.stack`이 `display`를 정해서 `hidden` 속성이 듣지 않았다. 이 때문에 `api.js`의 오류 상자가 5초 뒤에도 사라지지 않았고, 이후 화면들이 쓰는 `element.hidden`도 동작하지 않는다. `style.css`는 이 한 줄(설명 주석 포함 두 줄)만 바뀐다.

**Files:**
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/security/ReturnPath.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/security/LoginSuccessHandler.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/security/LoginFailureHandler.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/controller/AuthPageController.java`
- Modify: `codemarket/src/main/resources/templates/auth/login.html`
- Modify: `codemarket/src/main/resources/static/js/api.js`
- Modify: `codemarket/src/main/resources/static/css/style.css`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/common/security/LoginReturnTest.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/CommonAssetsTest.java`

**Interfaces:**
- Consumes: `LoginAttemptService.recordSuccess(long)`, `recordFailure(String)`, `SavedRequestAwareAuthenticationSuccessHandler`, 기존 `auth/login.html`, `api.js`, `style.css`
- Produces: `ReturnPath.sanitize(String next) → String`(안전하지 않으면 `null`), `ReturnPath.queryPart(String next) → String`(`"&next=..."` 또는 `""`)
- Produces: `GET /login?next=/경로` → 로그인 폼에 `<input type="hidden" name="next">`, 로그인하면 그 경로로 리다이렉트. 이미 로그인했으면 바로 그 경로로
- Produces: `api.js`의 401 → `location.href = "/login?next=" + encodeURIComponent(location.pathname + location.search + location.hash)`
- Produces: `style.css`의 `[hidden]` 규칙. 이후 스크립트는 `element.hidden = true`로 숨긴다

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/common/security/LoginReturnTest.java`**

```java
package kr.ac.mjc.codemarket.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

/** 공개 페이지에서 로그인이 필요한 버튼을 누른 뒤, 로그인하고 그 페이지로 돌아온다. */
class LoginReturnTest extends IntegrationTestBase {

    private static final String EMAIL = "minjun@example.com";

    @BeforeEach
    void createUser() {
        testUsers.create(EMAIL, "김민준");
    }

    private ResultActions login(String password, String next) throws Exception {
        return mvc.perform(post("/login").param("email", EMAIL).param("password", password).param("next", next).with(csrf()));
    }

    @Test
    void loginGoesBackToNext() throws Exception {
        login(TestUsers.PASSWORD, "/products/5?tab=reviews#reviews")
                .andExpect(redirectedUrl("/products/5?tab=reviews#reviews"))
                .andExpect(authenticated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://evil.example.com/", "//evil.example.com/", "/\\evil.example.com/", "javascript:alert(1)", "products/5"})
    void nextOutsideThisSiteIsIgnored(String next) throws Exception {
        login(TestUsers.PASSWORD, next).andExpect(redirectedUrl("/")).andExpect(authenticated());
    }

    @Test
    void failedLoginKeepsNext() throws Exception {
        login("wrong-password1", "/products/5").andExpect(redirectedUrl("/login?error&next=%2Fproducts%2F5"));
        login("wrong-password1", "https://evil.example.com/").andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void loginPageCarriesSafeNextInForm() throws Exception {
        mvc.perform(get("/login").param("next", "/products/5"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"next\" value=\"/products/5\"")));
        mvc.perform(get("/login").param("next", "https://evil.example.com/"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("name=\"next\""))));
    }

    @Test
    void loggedInUserIsSentToNext() throws Exception {
        User user = testUsers.create("other@example.com", "회원");
        mvc.perform(get("/login").param("next", "/market").with(user(testUsers.principal(user)))).andExpect(redirectedUrl("/market"));
        mvc.perform(get("/login").param("next", "//evil.example.com").with(user(testUsers.principal(user)))).andExpect(redirectedUrl("/"));
    }

    @Test
    void protectedPageStillComesBackAfterLogin() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(get("/me").session(session)).andExpect(redirectedUrl("/login"));
        String target = mvc.perform(post("/login").session(session).param("email", EMAIL).param("password", TestUsers.PASSWORD).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andReturn().getResponse().getRedirectedUrl();
        assertThat(target).startsWith("http://localhost/me");
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/CommonAssetsTest.java`**

```java
package kr.ac.mjc.codemarket.common.web;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;

/** 모든 화면이 쓰는 api.js와 style.css의 약속. */
class CommonAssetsTest extends IntegrationTestBase {

    @Test
    void apiScriptSendsCurrentPathToLogin() throws Exception {
        mvc.perform(get("/js/api.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("\"/login?next=\" + encodeURIComponent(location.pathname + location.search + location.hash)")));
    }

    /** .btn, .alert처럼 display를 정한 요소에도 hidden 속성이 듣게 한다. api.js의 오류 상자도 이 규칙으로 사라진다. */
    @Test
    void hiddenAttributeWinsOverComponentDisplay() throws Exception {
        mvc.perform(get("/css/style.css"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("[hidden] { display: none !important; }")));
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*LoginReturnTest' --tests '*CommonAssetsTest'`

Expected: FAIL. 12개 중 6개가 실패한다. `loginGoesBackToNext`(리다이렉트가 `/`), `failedLoginKeepsNext`(`/login?error`만 있음), `loggedInUserIsSentToNext`, `loginPageCarriesSafeNextInForm`, `CommonAssetsTest`의 두 테스트다. 안전하지 않은 `next`를 무시하는 5개와 `protectedPageStillComesBackAfterLogin`은 지금 동작 그대로라 통과한다.

- [ ] **Step 3: 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/security/ReturnPath.java`**

```java
package kr.ac.mjc.codemarket.common.security;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** 로그인 뒤 돌아갈 주소(next). 다른 사이트로 보내지 않도록 이 사이트의 경로만 받는다. */
public final class ReturnPath {

    private static final int MAX_LENGTH = 500;

    private ReturnPath() {
    }

    /** "/"로 시작하는 이 사이트의 경로면 그대로, 아니면 null을 돌려준다. "//host"와 "/\host"는 다른 사이트로 해석되므로 막는다. */
    public static String sanitize(String next) {
        if (next == null || next.isEmpty() || next.length() > MAX_LENGTH) {
            return null;
        }
        if (!next.startsWith("/") || next.startsWith("//") || next.contains("\\")) {
            return null;
        }
        for (int i = 0; i < next.length(); i++) {
            if (Character.isISOControl(next.charAt(i))) {
                return null;
            }
        }
        return next;
    }

    /** 로그인 실패 뒤에도 돌아갈 주소를 잃지 않도록 쿼리 문자열 조각을 만든다. 없으면 빈 문자열이다. */
    public static String queryPart(String next) {
        String safe = sanitize(next);
        return safe == null ? "" : "&next=" + URLEncoder.encode(safe, StandardCharsets.UTF_8);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/security/LoginSuccessHandler.java`**

```java
package kr.ac.mjc.codemarket.common.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.stereotype.Component;

/**
 * 로그인 폼이 next(이 사이트의 경로)를 보내면 그곳으로, 아니면 로그인 전에 열려던 페이지나 홈으로 보낸다.
 * next는 공개 페이지에서 로그인이 필요한 버튼을 눌렀을 때 api.js가 붙인다.
 */
@Component
public class LoginSuccessHandler extends SavedRequestAwareAuthenticationSuccessHandler {

    private final LoginAttemptService loginAttempts;
    private final RequestCache requestCache = new HttpSessionRequestCache();

    public LoginSuccessHandler(LoginAttemptService loginAttempts) {
        this.loginAttempts = loginAttempts;
        setDefaultTargetUrl("/");
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws ServletException, IOException {
        if (authentication.getPrincipal() instanceof UserPrincipal principal) {
            loginAttempts.recordSuccess(principal.getId());
        }
        String next = ReturnPath.sanitize(request.getParameter("next"));
        if (next != null) {
            requestCache.removeRequest(request, response);
            clearAuthenticationAttributes(request);
            getRedirectStrategy().sendRedirect(request, response, next);
            return;
        }
        super.onAuthenticationSuccess(request, response, authentication);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/security/LoginFailureHandler.java`**

```java
package kr.ac.mjc.codemarket.common.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

@Component
public class LoginFailureHandler implements AuthenticationFailureHandler {

    private final LoginAttemptService loginAttempts;

    public LoginFailureHandler(LoginAttemptService loginAttempts) {
        this.loginAttempts = loginAttempts;
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
            throws IOException {
        String next = ReturnPath.queryPart(request.getParameter("next"));
        if (exception instanceof LockedException) {
            response.sendRedirect("/login?locked" + next);
            return;
        }
        loginAttempts.recordFailure(request.getParameter("email"));
        response.sendRedirect("/login?error" + next);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/controller/AuthPageController.java`**

```java
package kr.ac.mjc.codemarket.user.controller;

import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.security.ReturnPath;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class AuthPageController {

    private final AppProperties properties;

    public AuthPageController(AppProperties properties) {
        this.properties = properties;
    }

    @GetMapping("/login")
    public String login(@RequestParam(required = false) String next, @AuthenticationPrincipal UserPrincipal principal, Model model) {
        String safeNext = ReturnPath.sanitize(next);
        if (principal != null) {
            return "redirect:" + (safeNext != null ? safeNext : "/");
        }
        model.addAttribute("next", safeNext);
        return "auth/login";
    }

    @GetMapping("/join")
    public String join(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        if (principal != null) {
            return "redirect:/";
        }
        model.addAttribute("emailVerificationRequired", properties.auth().emailVerificationRequired());
        return "auth/join";
    }

    @GetMapping("/password/forgot")
    public String passwordForgot() {
        return "auth/password-forgot";
    }

    @GetMapping("/password/reset")
    public String passwordReset(@RequestParam(required = false) String token, Model model) {
        model.addAttribute("token", token);
        return "auth/password-reset";
    }
}
```

**`codemarket/src/main/resources/templates/auth/login.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head('로그인', '/css/auth.css')}"></head>
<body>
<main class="auth-wrap">
  <div class="auth-card">
    <div style="text-align:center" class="mb-24">
      <a th:href="@{/}" class="logo" style="justify-content:center"><span class="logo-mark">&lt;/&gt;</span><span th:text="${appName}">Codemarket</span></a>
      <p class="muted small mt-8">소프트웨어를 사고, 팔고, 맡기는 가장 안전한 방법</p>
    </div>
    <div class="card card-pad">
      <div class="tabs" style="margin-bottom:20px">
        <a class="tab active" th:href="@{/login}" style="flex:1;text-align:center">로그인</a>
        <a class="tab" th:href="@{/join}" style="flex:1;text-align:center">회원가입</a>
      </div>
      <div th:if="${param.error != null}" class="alert alert-danger mb-16" role="alert">이메일 또는 비밀번호가 올바르지 않습니다.</div>
      <div th:if="${param.locked != null}" class="alert alert-danger mb-16" role="alert">로그인에 5번 실패했습니다. 10분 뒤에 다시 시도해 주세요.</div>
      <div th:if="${param.expired != null}" class="alert alert-warning mb-16" role="alert">로그인이 만료되었습니다. 다시 로그인해 주세요.</div>
      <div th:if="${param.joined != null}" class="alert alert-success mb-16" role="status">가입을 완료했습니다. 로그인해 주세요.</div>
      <div th:if="${param.reset != null}" class="alert alert-success mb-16" role="status">비밀번호를 바꿨습니다. 새 비밀번호로 로그인해 주세요.</div>
      <form th:action="@{/login}" method="post">
        <input th:if="${next != null}" type="hidden" name="next" th:value="${next}">
        <div class="field">
          <label class="label" for="email">이메일</label>
          <input class="input" id="email" name="email" type="email" autocomplete="username" required>
        </div>
        <div class="field">
          <label class="label" for="password">비밀번호</label>
          <input class="input" id="password" name="password" type="password" autocomplete="current-password" required>
        </div>
        <div class="row-between mb-16">
          <span></span>
          <a th:href="@{/password/forgot}" class="small muted">비밀번호 찾기</a>
        </div>
        <button class="btn btn-primary btn-lg btn-block">로그인</button>
      </form>
    </div>
  </div>
</main>
</body>
</html>
```

**`codemarket/src/main/resources/static/js/api.js`**

```javascript
/* 모든 /api 호출은 이 파일을 거친다. CSRF 토큰, 로그인 만료, 오류 표시를 한곳에서 처리한다.
   사용 예: const data = await api.post("/api/orders", { licenseTierId: 1 });
   실패하면 화면에 메시지를 표시하고 Error를 던진다.
   버튼 처리: api.busy(button, async () => { await api.post(...); 다음 동작 });
   */
window.api = (function () {
  function meta(name) {
    return document.querySelector(`meta[name="${name}"]`)?.content;
  }

  function showError(message) {
    let box = document.getElementById("api-error");
    if (!box) {
      box = document.createElement("div");
      box.id = "api-error";
      box.className = "alert alert-danger";
      box.setAttribute("role", "alert");
      box.style.cssText = "position:fixed;left:50%;bottom:24px;transform:translateX(-50%);z-index:2000;max-width:90vw;";
      document.body.appendChild(box);
    }
    box.textContent = message;
    box.hidden = false;
    clearTimeout(box.dataset.timer);
    box.dataset.timer = setTimeout(() => { box.hidden = true; }, 5000);
  }

  /* 화면에 이미 표시한 실패. busy는 이 오류만 삼키고, 코드 버그는 콘솔에 남긴다. */
  class ApiError extends Error {}

  function fail(message) {
    showError(message);
    return new ApiError(message);
  }

  async function send(method, url, options = {}) {
    const headers = { Accept: "application/json", ...options.headers };
    const token = meta("_csrf");
    if (token && method !== "GET") headers[meta("_csrf_header")] = token;

    let response;
    try {
      response = await fetch(url, { method, headers, body: options.body });
    } catch (e) {
      throw fail("서버에 연결할 수 없습니다. 네트워크를 확인해 주세요.");
    }

    if (response.status === 401) {
      // 로그인한 뒤 지금 보던 화면으로 돌아오도록 경로를 넘긴다.
      location.href = "/login?next=" + encodeURIComponent(location.pathname + location.search + location.hash);
      throw new ApiError("로그인이 필요합니다.");
    }
    const isJson = (response.headers.get("content-type") || "").includes("application/json");
    const json = isJson ? await response.json().catch(() => null) : null;
    if (!json) throw fail(`서버 응답을 처리할 수 없습니다. (${response.status})`);
    if (json.success !== true) throw fail(json.message || `요청을 처리하지 못했습니다. (${response.status})`);
    return json.data;
  }

  function withJson(method, url, body) {
    return send(method, url, {
      headers: { "Content-Type": "application/json" },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  }

  /* 요청 중에는 버튼을 막아 중복 전송을 막는다. 실패 메시지는 send가 이미 표시했다. */
  async function busy(button, task) {
    if (button) button.disabled = true;
    try {
      return await task();
    } catch (e) {
      if (!(e instanceof ApiError)) throw e;
    } finally {
      if (button) button.disabled = false;
    }
  }

  return {
    get: (url) => send("GET", url),
    post: (url, body) => withJson("POST", url, body),
    patch: (url, body) => withJson("PATCH", url, body),
    delete: (url, body) => withJson("DELETE", url, body),
    upload: (url, formData) => send("POST", url, { body: formData }),
    showError,
    busy,
  };
})();
```

**`codemarket/src/main/resources/static/css/style.css`**

```css
/* =========================================================
   Codemarket — Design System (static mockups)
   방향: 신뢰감 있는 프로페셔널 (화이트 + 네이비)
   ========================================================= */
@import url("https://cdn.jsdelivr.net/gh/orioncactus/pretendard@v1.3.9/dist/web/static/pretendard.min.css");

:root {
  --primary: #1e3a8a;
  --primary-600: #1d4ed8;
  --primary-50: #eff4ff;
  --ai: #4f46e5;
  --ai-50: #eef2ff;
  --success: #059669;
  --success-50: #ecfdf5;
  --warning: #d97706;
  --warning-50: #fffbeb;
  --danger: #dc2626;
  --danger-50: #fef2f2;

  --bg: #ffffff;
  --bg-subtle: #f8fafc;
  --bg-muted: #f1f5f9;
  --border: #e2e8f0;
  --border-strong: #cbd5e1;
  --text: #0f172a;
  --text-2: #475569;
  --text-3: #94a3b8;

  --radius-sm: 6px;
  --radius: 10px;
  --radius-lg: 16px;
  --shadow-sm: 0 1px 2px rgba(15, 23, 42, .05);
  --shadow: 0 4px 16px rgba(15, 23, 42, .08);
  --container: 1200px;
  --font: "Pretendard", -apple-system, BlinkMacSystemFont, "Apple SD Gothic Neo", "Malgun Gothic", sans-serif;
  --mono: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
}

[data-theme="dark"] {
  --primary: #93b4ff;
  --primary-600: #a5c0ff;
  --primary-50: #172554;
  --ai: #a5b4fc;
  --ai-50: #1e1b4b;
  --success: #34d399;
  --success-50: #052e1f;
  --warning: #fbbf24;
  --warning-50: #2a1d05;
  --danger: #f87171;
  --danger-50: #2a0b0b;
  --bg: #0b1120;
  --bg-subtle: #0f172a;
  --bg-muted: #1e293b;
  --border: #1e293b;
  --border-strong: #334155;
  --text: #e2e8f0;
  --text-2: #94a3b8;
  --text-3: #64748b;
  --shadow: 0 4px 16px rgba(0, 0, 0, .4);
}

* { box-sizing: border-box; margin: 0; padding: 0; }
html { -webkit-text-size-adjust: 100%; }
body {
  font-family: var(--font);
  color: var(--text);
  background: var(--bg);
  font-size: 15px;
  line-height: 1.6;
  letter-spacing: -0.01em;
}
a { color: inherit; text-decoration: none; }
img { max-width: 100%; display: block; }
button, input, select, textarea { font: inherit; color: inherit; }
ul { list-style: none; }
code, .mono { font-family: var(--mono); font-size: .9em; }
:focus-visible { outline: 2px solid var(--primary-600); outline-offset: 2px; }
/* .btn, .alert, .stack처럼 display를 정한 요소도 hidden 속성이면 숨긴다. 없으면 api.js의 오류 상자가 사라지지 않는다. */
[hidden] { display: none !important; }

/* ---------- Layout ---------- */
.container { max-width: var(--container); margin: 0 auto; padding: 0 24px; }
.page { padding: 32px 0 64px; }
.section { margin-bottom: 48px; }
.section-head { display: flex; align-items: end; justify-content: space-between; margin-bottom: 16px; gap: 12px; }
.section-head h2 { font-size: 20px; font-weight: 700; }
.section-head a { font-size: 14px; color: var(--text-2); }
.grid { display: grid; gap: 16px; }
.grid-2 { grid-template-columns: repeat(2, 1fr); }
.grid-3 { grid-template-columns: repeat(3, 1fr); }
.grid-4 { grid-template-columns: repeat(4, 1fr); }
.layout-sidebar { display: grid; grid-template-columns: 240px 1fr; gap: 32px; align-items: start; }
.layout-aside { display: grid; grid-template-columns: 1fr 340px; gap: 32px; align-items: start; }
.stack { display: flex; flex-direction: column; gap: 12px; }
.row { display: flex; align-items: center; gap: 8px; }
.row-between { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.wrap { flex-wrap: wrap; }
.sticky { position: sticky; top: 88px; }
.layout-sidebar > *, .layout-aside > *, .grid > * { min-width: 0; }
.kv dd, .prose, .comment-body { overflow-wrap: anywhere; }
.muted { color: var(--text-2); }
.subtle { color: var(--text-3); }
.small { font-size: 13px; }
.xs { font-size: 12px; }
.bold { font-weight: 700; }
.price { font-weight: 700; font-variant-numeric: tabular-nums; }
.divider { height: 1px; background: var(--border); margin: 16px 0; }
.mt-8 { margin-top: 8px; } .mt-16 { margin-top: 16px; } .mt-24 { margin-top: 24px; }
.mb-8 { margin-bottom: 8px; } .mb-16 { margin-bottom: 16px; } .mb-24 { margin-bottom: 24px; }
.page-title { font-size: 26px; font-weight: 700; letter-spacing: -0.02em; margin-bottom: 6px; }
.page-desc { color: var(--text-2); margin-bottom: 24px; }

/* ---------- Header / GNB ---------- */
.gnb {
  position: sticky; top: 0; z-index: 50;
  background: color-mix(in srgb, var(--bg) 92%, transparent);
  backdrop-filter: blur(8px);
  border-bottom: 1px solid var(--border);
}
.gnb-inner { display: flex; align-items: center; gap: 28px; height: 64px; }
.logo { font-weight: 800; font-size: 19px; color: var(--primary); letter-spacing: -0.03em; display: flex; align-items: center; gap: 8px; }
.logo-mark { width: 26px; height: 26px; border-radius: 7px; background: var(--primary); color: #fff; display: grid; place-items: center; font-size: 13px; font-family: var(--mono); }
[data-theme="dark"] .logo-mark { color: #0b1120; }
.gnb-menu { display: flex; gap: 4px; }
.gnb-menu a { padding: 8px 12px; border-radius: var(--radius-sm); color: var(--text-2); font-weight: 500; font-size: 15px; }
.gnb-menu a:hover { background: var(--bg-muted); color: var(--text); }
.gnb-menu a.active { color: var(--primary); font-weight: 700; }
.gnb-menu a.ai { color: var(--ai); }
.gnb-search { flex: 1; max-width: 340px; margin-left: auto; position: relative; }
.gnb-search input { width: 100%; height: 38px; border: 1px solid var(--border); background: var(--bg-subtle); border-radius: 999px; padding: 0 14px 0 36px; font-size: 14px; }
.gnb-search::before { content: "⌕"; position: absolute; left: 13px; top: 50%; transform: translateY(-52%); color: var(--text-3); font-size: 17px; }
.gnb-actions { display: flex; align-items: center; gap: 6px; }
.icon-btn { width: 38px; height: 38px; border-radius: 999px; border: 0; background: transparent; display: grid; place-items: center; cursor: pointer; position: relative; color: var(--text-2); font-size: 17px; }
.icon-btn:hover { background: var(--bg-muted); }
.icon-btn .dot { position: absolute; top: 8px; right: 9px; width: 7px; height: 7px; background: var(--danger); border-radius: 999px; border: 2px solid var(--bg); }
.dropdown { position: relative; }
.dropdown-menu {
  display: none; position: absolute; right: 0; top: calc(100% + 8px); min-width: 210px;
  background: var(--bg); border: 1px solid var(--border); border-radius: var(--radius); box-shadow: var(--shadow); padding: 6px; z-index: 60;
}
.dropdown.open .dropdown-menu { display: block; }
.dropdown-menu a { display: block; padding: 8px 12px; border-radius: var(--radius-sm); font-size: 14px; }
.dropdown-menu a:hover { background: var(--bg-muted); }
.dropdown-menu hr { border: 0; border-top: 1px solid var(--border); margin: 6px 0; }
.menu-toggle { display: none; }

/* ---------- Footer ---------- */
.footer { border-top: 1px solid var(--border); background: var(--bg-subtle); padding: 40px 0; font-size: 13px; color: var(--text-2); }
.footer-grid { display: grid; grid-template-columns: 2fr 1fr 1fr 1fr; gap: 24px; margin-bottom: 24px; }
.footer h4 { color: var(--text); font-size: 14px; margin-bottom: 10px; }
.footer li { margin-bottom: 6px; }
.footer .biz { line-height: 1.8; color: var(--text-3); }

/* ---------- Buttons ---------- */
.btn {
  display: inline-flex; align-items: center; justify-content: center; gap: 6px;
  height: 40px; padding: 0 16px; border-radius: var(--radius-sm); border: 1px solid transparent;
  font-weight: 600; font-size: 14px; cursor: pointer; white-space: nowrap; transition: background .15s, border-color .15s;
}
.btn-primary { background: var(--primary); color: #fff; }
.btn-primary:hover { background: var(--primary-600); }
[data-theme="dark"] .btn-primary { color: #0b1120; }
.btn-ai { background: var(--ai); color: #fff; }
[data-theme="dark"] .btn-ai { color: #0b1120; }
.btn-outline { background: var(--bg); border-color: var(--border-strong); color: var(--text); }
.btn-outline:hover { background: var(--bg-muted); }
.btn-ghost { background: transparent; color: var(--text-2); }
.btn-ghost:hover { background: var(--bg-muted); color: var(--text); }
.btn-danger { background: var(--danger-50); color: var(--danger); border-color: color-mix(in srgb, var(--danger) 25%, transparent); }
.btn-success { background: var(--success); color: #fff; }
.btn-sm { height: 32px; padding: 0 12px; font-size: 13px; }
.btn-lg { height: 48px; padding: 0 22px; font-size: 16px; }
.btn-block { width: 100%; }

/* ---------- Badges / Tags ---------- */
.badge { display: inline-flex; align-items: center; gap: 4px; height: 22px; padding: 0 8px; border-radius: 999px; font-size: 12px; font-weight: 600; white-space: nowrap; }
.badge-exe { background: var(--ai-50); color: var(--ai); }
.badge-src { background: var(--success-50); color: var(--success); }
.badge-primary { background: var(--primary-50); color: var(--primary); }
.badge-success { background: var(--success-50); color: var(--success); }
.badge-warning { background: var(--warning-50); color: var(--warning); }
.badge-danger { background: var(--danger-50); color: var(--danger); }
.badge-gray { background: var(--bg-muted); color: var(--text-2); }
.badge-ai { background: var(--ai-50); color: var(--ai); }
.badge-outline { border: 1px solid var(--border-strong); color: var(--text-2); }
.tag { display: inline-flex; align-items: center; height: 26px; padding: 0 10px; border-radius: var(--radius-sm); background: var(--bg-muted); color: var(--text-2); font-size: 13px; }
.chip { display: inline-flex; align-items: center; height: 34px; padding: 0 14px; border-radius: 999px; border: 1px solid var(--border); background: var(--bg); font-size: 14px; color: var(--text-2); cursor: pointer; }
.chip.active, .chip:hover { border-color: var(--primary); color: var(--primary); background: var(--primary-50); }
.verified { color: var(--primary-600); font-size: 13px; }

/* ---------- Cards ---------- */
.card { background: var(--bg); border: 1px solid var(--border); border-radius: var(--radius); }
.card-pad { padding: 20px; }
.card-head { padding: 16px 20px; border-bottom: 1px solid var(--border); display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.card-head h3 { font-size: 16px; font-weight: 700; }
.card-body { padding: 20px; }
.card-hover { transition: box-shadow .15s, transform .15s; }
.card-hover:hover { box-shadow: var(--shadow); transform: translateY(-2px); }

/* Product card */
.product-card { display: flex; flex-direction: column; overflow: hidden; }
.product-thumb { aspect-ratio: 16 / 10; background: var(--bg-muted); position: relative; display: grid; place-items: center; color: var(--text-3); font-size: 28px; }
.product-thumb .badge { position: absolute; top: 10px; left: 10px; }
.product-info { padding: 14px 16px 16px; display: flex; flex-direction: column; gap: 6px; flex: 1; }
.product-title { font-weight: 700; font-size: 15px; line-height: 1.4; }
.product-meta { font-size: 13px; color: var(--text-2); display: flex; align-items: center; gap: 6px; }
.product-foot { display: flex; align-items: center; justify-content: space-between; margin-top: auto; padding-top: 6px; }
.rating { color: #f59e0b; font-size: 13px; font-weight: 600; }
.rating span { color: var(--text-2); font-weight: 400; }

/* Thumb gradients (placeholder art) */
.th-1 { background: linear-gradient(135deg, #dbeafe, #eef2ff); }
.th-2 { background: linear-gradient(135deg, #d1fae5, #ecfeff); }
.th-3 { background: linear-gradient(135deg, #fef3c7, #fff7ed); }
.th-4 { background: linear-gradient(135deg, #ede9fe, #fce7f3); }
.th-5 { background: linear-gradient(135deg, #e0f2fe, #f0fdf4); }
.th-6 { background: linear-gradient(135deg, #f1f5f9, #e2e8f0); }
[data-theme="dark"] [class*="th-"] { filter: brightness(.35) saturate(1.3); }

/* Creator card */
.creator-card { padding: 20px; display: flex; flex-direction: column; gap: 10px; }
.avatar { width: 44px; height: 44px; border-radius: 999px; background: var(--primary-50); color: var(--primary); display: grid; place-items: center; font-weight: 700; flex-shrink: 0; }
.avatar-sm { width: 32px; height: 32px; font-size: 13px; }
.avatar-lg { width: 88px; height: 88px; font-size: 30px; }
.stat-row { display: flex; gap: 16px; font-size: 13px; color: var(--text-2); }
.stat-row b { color: var(--text); }

/* Stat tiles */
.stat { padding: 20px; }
.stat-label { font-size: 13px; color: var(--text-2); margin-bottom: 6px; }
.stat-value { font-size: 24px; font-weight: 700; font-variant-numeric: tabular-nums; letter-spacing: -0.02em; }
.stat-delta { font-size: 12px; margin-top: 4px; }
.up { color: var(--success); } .down { color: var(--danger); }

/* ---------- Forms ---------- */
.field { display: flex; flex-direction: column; gap: 6px; margin-bottom: 16px; }
.label { font-size: 14px; font-weight: 600; }
.label .req { color: var(--danger); margin-left: 2px; }
.hint { font-size: 12px; color: var(--text-3); }
.input, .select, .textarea {
  width: 100%; height: 42px; border: 1px solid var(--border-strong); border-radius: var(--radius-sm);
  padding: 0 12px; background: var(--bg); font-size: 14px;
}
.textarea { height: auto; min-height: 120px; padding: 10px 12px; resize: vertical; line-height: 1.6; }
.input:focus, .select:focus, .textarea:focus { outline: none; border-color: var(--primary-600); box-shadow: 0 0 0 3px var(--primary-50); }
.checkbox { display: flex; align-items: flex-start; gap: 8px; font-size: 14px; cursor: pointer; }
.checkbox input { margin-top: 4px; accent-color: var(--primary); }
.radio-cards { display: grid; gap: 10px; }
.radio-card { border: 1px solid var(--border-strong); border-radius: var(--radius); padding: 14px 16px; display: flex; gap: 12px; align-items: flex-start; cursor: pointer; }
.radio-card input { margin-top: 4px; accent-color: var(--primary); }
.radio-card:has(input:checked) { border-color: var(--primary); background: var(--primary-50); }
.input-group { display: flex; gap: 8px; }
.dropzone { border: 2px dashed var(--border-strong); border-radius: var(--radius); padding: 28px; text-align: center; color: var(--text-2); background: var(--bg-subtle); }

/* ---------- Tabs ---------- */
.tabs { display: flex; gap: 4px; border-bottom: 1px solid var(--border); margin-bottom: 24px; overflow-x: auto; }
.tab { padding: 12px 14px; border: 0; background: none; color: var(--text-2); font-weight: 600; font-size: 15px; cursor: pointer; border-bottom: 2px solid transparent; margin-bottom: -1px; white-space: nowrap; }
.tab:hover { color: var(--text); }
.tab.active { color: var(--primary); border-bottom-color: var(--primary); }
.tab .count { font-size: 12px; background: var(--bg-muted); color: var(--text-2); border-radius: 999px; padding: 1px 7px; margin-left: 4px; }
.tab-panel { display: none; }
.tab-panel.active { display: block; }
.seg { display: inline-flex; background: var(--bg-muted); padding: 3px; border-radius: var(--radius-sm); }
.seg button { border: 0; background: none; padding: 6px 12px; border-radius: 4px; font-size: 13px; font-weight: 600; color: var(--text-2); cursor: pointer; }
.seg button.active { background: var(--bg); color: var(--text); box-shadow: var(--shadow-sm); }

/* ---------- Tables ---------- */
.table-wrap { overflow-x: auto; }
.table { width: 100%; border-collapse: collapse; font-size: 14px; }
.table th { text-align: left; font-weight: 600; color: var(--text-2); font-size: 13px; padding: 10px 16px; background: var(--bg-subtle); border-bottom: 1px solid var(--border); white-space: nowrap; }
.table td { padding: 14px 16px; border-bottom: 1px solid var(--border); vertical-align: middle; }
.table tr:last-child td { border-bottom: 0; }
.table .num { text-align: right; font-variant-numeric: tabular-nums; }

/* ---------- Lists ---------- */
.list-item { display: flex; gap: 12px; padding: 16px 20px; border-bottom: 1px solid var(--border); align-items: flex-start; }
.list-item:last-child { border-bottom: 0; }
.list-item:hover { background: var(--bg-subtle); }

/* Issue */
.issue-state { width: 18px; height: 18px; border-radius: 999px; flex-shrink: 0; margin-top: 3px; border: 2px solid currentColor; display: grid; place-items: center; font-size: 10px; }
.state-open { color: var(--success); }
.state-progress { color: var(--warning); }
.state-resolved { color: var(--ai); }
.state-rejected { color: var(--text-3); }
.comment { display: flex; gap: 12px; }
.comment-box { flex: 1; border: 1px solid var(--border); border-radius: var(--radius); overflow: hidden; }
.comment-head { padding: 8px 14px; background: var(--bg-subtle); border-bottom: 1px solid var(--border); font-size: 13px; display: flex; gap: 8px; align-items: center; }
.comment-head.seller { background: var(--primary-50); }
.comment-body { padding: 14px; font-size: 14px; }
.timeline-event { margin-left: 22px; padding: 10px 0 10px 22px; border-left: 2px solid var(--border); font-size: 13px; color: var(--text-2); }

/* ---------- Timeline / Milestones ---------- */
.steps { display: flex; flex-direction: column; }
.step { display: grid; grid-template-columns: 36px 1fr; gap: 14px; position: relative; padding-bottom: 24px; }
.step::before { content: ""; position: absolute; left: 17px; top: 36px; bottom: 0; width: 2px; background: var(--border); }
.step:last-child::before { display: none; }
.step-dot { width: 36px; height: 36px; border-radius: 999px; display: grid; place-items: center; font-weight: 700; font-size: 14px; background: var(--bg-muted); color: var(--text-3); border: 2px solid var(--border); }
.step.done .step-dot { background: var(--success); border-color: var(--success); color: #fff; }
.step.current .step-dot { background: var(--primary); border-color: var(--primary); color: #fff; box-shadow: 0 0 0 4px var(--primary-50); }
.progress { height: 8px; background: var(--bg-muted); border-radius: 999px; overflow: hidden; }
.progress > span { display: block; height: 100%; background: var(--primary); border-radius: 999px; }
.progress.ai > span { background: var(--ai); }

/* ---------- Alerts ---------- */
.alert { padding: 14px 16px; border-radius: var(--radius); font-size: 14px; display: flex; gap: 10px; align-items: flex-start; border: 1px solid transparent; }
.alert-info { background: var(--primary-50); color: var(--primary); }
.alert-warning { background: var(--warning-50); color: var(--warning); border-color: color-mix(in srgb, var(--warning) 25%, transparent); }
.alert-danger { background: var(--danger-50); color: var(--danger); }
.alert-success { background: var(--success-50); color: var(--success); }
.alert-ai { background: var(--ai-50); color: var(--ai); }
.alert b { font-weight: 700; }

/* ---------- Chat ---------- */
.chat-layout { display: grid; grid-template-columns: 320px 1fr 300px; height: calc(100vh - 64px); border-top: 0; }
.chat-list { border-right: 1px solid var(--border); overflow-y: auto; }
.chat-room { display: flex; flex-direction: column; min-width: 0; }
.chat-side { border-left: 1px solid var(--border); overflow-y: auto; padding: 20px; background: var(--bg-subtle); }
.chat-thread { flex: 1; overflow-y: auto; padding: 24px; display: flex; flex-direction: column; gap: 14px; background: var(--bg-subtle); }
.chat-input { border-top: 1px solid var(--border); padding: 12px 16px; display: flex; gap: 8px; align-items: center; background: var(--bg); }
.msg { max-width: 68%; display: flex; flex-direction: column; gap: 4px; }
.msg.me { align-self: flex-end; align-items: flex-end; }
.bubble { padding: 10px 14px; border-radius: 14px; background: var(--bg); border: 1px solid var(--border); font-size: 14px; }
.msg.me .bubble { background: var(--primary); color: #fff; border-color: var(--primary); }
[data-theme="dark"] .msg.me .bubble { color: #0b1120; }
.msg-time { font-size: 11px; color: var(--text-3); }
.masked { background: var(--warning-50); color: var(--warning); padding: 0 4px; border-radius: 4px; font-family: var(--mono); }
.system-card { width: 380px; max-width: 100%; border: 1px solid var(--border); border-radius: var(--radius); background: var(--bg); overflow: hidden; }
.system-card-head { padding: 10px 14px; font-size: 13px; font-weight: 700; display: flex; align-items: center; gap: 6px; }
.system-card-head.quote { background: var(--primary-50); color: var(--primary); }
.system-card-head.delivery { background: var(--success-50); color: var(--success); }
.system-card-body { padding: 14px; font-size: 14px; }
.system-note { align-self: center; font-size: 12px; color: var(--text-3); background: var(--bg-muted); padding: 4px 12px; border-radius: 999px; }
.conv { display: flex; gap: 12px; padding: 14px 16px; border-bottom: 1px solid var(--border); cursor: pointer; }
.conv.active { background: var(--primary-50); }
.conv:hover { background: var(--bg-subtle); }
.unread { background: var(--primary); color: #fff; font-size: 11px; font-weight: 700; border-radius: 999px; padding: 0 7px; height: 18px; display: inline-grid; place-items: center; }

/* ---------- Hero / Banner ---------- */
.hero { padding: 64px 0 48px; background: linear-gradient(180deg, var(--primary-50), var(--bg)); border-bottom: 1px solid var(--border); }
.hero h1 { font-size: 40px; line-height: 1.25; font-weight: 800; letter-spacing: -0.035em; margin-bottom: 14px; }
.hero p { font-size: 17px; color: var(--text-2); margin-bottom: 28px; }
.hero-search { display: flex; gap: 8px; max-width: 640px; background: var(--bg); border: 1px solid var(--border-strong); border-radius: 14px; padding: 6px; box-shadow: var(--shadow); }
.hero-search input { flex: 1; border: 0; background: none; padding: 0 14px; font-size: 16px; outline: none; }
.ai-banner { border-radius: var(--radius-lg); padding: 28px 32px; background: linear-gradient(120deg, var(--ai-50), var(--primary-50)); border: 1px solid color-mix(in srgb, var(--ai) 20%, transparent); display: flex; align-items: center; justify-content: space-between; gap: 24px; }
.ai-mark { color: var(--ai); }
.cat-grid { display: grid; grid-template-columns: repeat(8, 1fr); gap: 12px; }
.cat { display: flex; flex-direction: column; align-items: center; gap: 8px; padding: 16px 8px; border-radius: var(--radius); border: 1px solid var(--border); font-size: 13px; font-weight: 600; text-align: center; }
.cat:hover { border-color: var(--primary); color: var(--primary); }
.cat-icon { font-size: 24px; }

/* ---------- Gallery ---------- */
.gallery-main { aspect-ratio: 16 / 9; border-radius: var(--radius); display: grid; place-items: center; font-size: 48px; color: var(--text-3); border: 1px solid var(--border); }
.gallery-thumbs { display: grid; grid-template-columns: repeat(5, 1fr); gap: 8px; margin-top: 8px; }
.gallery-thumbs div { aspect-ratio: 16 / 10; border-radius: var(--radius-sm); border: 1px solid var(--border); cursor: pointer; }
.gallery-thumbs div.active { border: 2px solid var(--primary); }

/* ---------- Prose (markdown) ---------- */
.prose h3 { font-size: 17px; margin: 24px 0 8px; }
.prose p { margin-bottom: 12px; color: var(--text); }
.prose ul { list-style: disc; padding-left: 20px; margin-bottom: 12px; }
.prose li { margin-bottom: 4px; }
.prose code { background: var(--bg-muted); padding: 2px 6px; border-radius: 4px; }
.prose pre { background: var(--bg-muted); padding: 14px; border-radius: var(--radius-sm); overflow-x: auto; font-family: var(--mono); font-size: 13px; margin-bottom: 12px; }

/* ---------- Modal ---------- */
.modal-backdrop { display: none; position: fixed; inset: 0; background: rgba(15, 23, 42, .5); z-index: 100; align-items: center; justify-content: center; padding: 24px; }
.modal-backdrop.open { display: flex; }
.modal { background: var(--bg); border-radius: var(--radius-lg); width: 100%; max-width: 520px; box-shadow: var(--shadow); max-height: 90vh; overflow-y: auto; }
.modal-head { padding: 20px 24px; border-bottom: 1px solid var(--border); display: flex; justify-content: space-between; align-items: center; }
.modal-head h3 { font-size: 18px; }
.modal-body { padding: 24px; }
.modal-foot { padding: 16px 24px; border-top: 1px solid var(--border); display: flex; justify-content: flex-end; gap: 8px; }

/* ---------- Side nav (dashboards) ---------- */
.side-nav { display: flex; flex-direction: column; gap: 2px; }
.side-nav .side-title { font-size: 12px; font-weight: 700; color: var(--text-3); padding: 14px 12px 6px; text-transform: uppercase; letter-spacing: .04em; }
.side-nav a { padding: 9px 12px; border-radius: var(--radius-sm); font-size: 14px; color: var(--text-2); display: flex; justify-content: space-between; align-items: center; }
.side-nav a:hover { background: var(--bg-muted); color: var(--text); }
.side-nav a.active { background: var(--primary-50); color: var(--primary); font-weight: 700; }

/* ---------- Pagination ---------- */
.pagination { display: flex; justify-content: center; gap: 4px; margin-top: 32px; }
.pagination a { min-width: 36px; height: 36px; display: grid; place-items: center; border-radius: var(--radius-sm); font-size: 14px; color: var(--text-2); }
.pagination a.active { background: var(--primary); color: #fff; font-weight: 700; }
.pagination a:hover:not(.active) { background: var(--bg-muted); }

/* ---------- Empty / misc ---------- */
.kv { display: grid; grid-template-columns: 110px 1fr; gap: 8px 12px; font-size: 14px; }
.kv dt { color: var(--text-2); }
.key-box { font-family: var(--mono); background: var(--bg-muted); padding: 8px 12px; border-radius: var(--radius-sm); font-size: 13px; display: flex; justify-content: space-between; align-items: center; gap: 8px; }
.bar-chart { display: flex; align-items: flex-end; gap: 10px; height: 160px; padding-top: 10px; }
.bar-chart .bar { flex: 1; background: var(--primary-50); border-radius: 4px 4px 0 0; position: relative; }
.bar-chart .bar.hl { background: var(--primary); }
.bar-labels { display: flex; gap: 10px; font-size: 11px; color: var(--text-3); margin-top: 6px; }
.bar-labels span { flex: 1; text-align: center; }

/* ---------- Responsive ---------- */
@media (max-width: 1100px) {
  .chat-layout { grid-template-columns: 280px 1fr; }
  .chat-side { display: none; }
  .cat-grid { grid-template-columns: repeat(4, 1fr); }
}
@media (max-width: 960px) {
  .grid-4 { grid-template-columns: repeat(2, 1fr); }
  .grid-3 { grid-template-columns: repeat(2, 1fr); }
  .layout-sidebar, .layout-aside { grid-template-columns: minmax(0, 1fr); }
  .sticky { position: static; }
  .gnb-search { display: none; }
  .footer-grid { grid-template-columns: 1fr 1fr; }
}
@media (max-width: 720px) {
  .container { padding: 0 16px; }
  .gnb-menu { display: none; position: absolute; top: 64px; left: 0; right: 0; background: var(--bg); border-bottom: 1px solid var(--border); flex-direction: column; padding: 8px 16px 16px; }
  .gnb.menu-open .gnb-menu { display: flex; }
  .menu-toggle { display: grid; }
  .gnb-inner { gap: 6px; }
  .logo { font-size: 17px; margin-right: auto; }
  .gnb-actions { gap: 0; }
  .gnb-actions .icon-btn { width: 34px; }
  .gnb-actions [data-theme-toggle] { display: none; }
  .row-between { flex-wrap: wrap; }
  .grid-2, .grid-3, .grid-4 { grid-template-columns: 1fr; }
  .hero h1 { font-size: 28px; }
  .hero { padding: 40px 0 32px; }
  .ai-banner { flex-direction: column; align-items: flex-start; padding: 22px; }
  .chat-layout { grid-template-columns: 1fr; }
  .chat-list { display: none; }
  .msg { max-width: 88%; }
  .cat-grid { grid-template-columns: repeat(4, 1fr); gap: 8px; }
  .page-title { font-size: 22px; }
  .footer-grid { grid-template-columns: 1fr; }
}
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*LoginReturnTest' --tests '*CommonAssetsTest'`

Expected: `BUILD SUCCESSFUL`, 12개 통과

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 269개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 로그인 후 원래 화면으로 돌아오기, hidden 속성 보정"
```


---

### Task 2: 판매자 상품 등록·수정 API

P02가 부를 API를 만든다. 판매자 확인은 세션 권한이 아니라 DB로 하고, 남의 상품은 404로 숨긴다. 수정과 새 버전은 `Product.markEdited`를 먼저 불러 심사 중이면 409로 막고(그래서 `updateDetails`에 상태 확인이 없어도 안전하다), 반려 상품은 임시 저장으로, 공개·숨김 상품은 재심사로 돌린다. 등급은 요청에서 빠지면 지우지 않고 비활성화한다. `product.min_price`는 요청한 등급의 최저가로 갱신한다.

첨부 확인: `stored_file`에는 용도 컬럼이 없으므로 스크린샷은 "본인 소유, 공개, `image/*`", 상품 파일은 "본인 소유, 비공개"로 확인한다. 심사 요청은 스크린샷 1장, 판매 중 등급 1개, 버전 1개가 있어야 한다.

`ProductOptions`는 등록 화면의 선택지(OS 목록, 등급 줄)와 화면 이름(유형, 상태, 등급, 키 이름, 카테고리 그림)을 한곳에 둔다. 이 Task는 OS 목록만 쓰고, 나머지는 Task 3, 4, 7, 8, 9의 화면이 쓴다.

**Files:**
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/model/LicenseTier.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/repository/ProductVersionRepository.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/dto/ProductOptions.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/dto/ProductRequests.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/service/SellerProductService.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/service/ProductService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/controller/ProductApiController.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/market/ProductApiTest.java`
- Test (Modify): `codemarket/src/test/java/kr/ac/mjc/codemarket/market/model/LicenseTierTest.java`

**Interfaces:**
- Consumes: `Product`(`updateDetails`, `markEdited(boolean, LocalDateTime)`, `submit(boolean, LocalDateTime)`, `hide()`, `publish()`, `updateMinPrice(long)`, `isOwnedBy(long)`), `LicenseTier(Product, LicenseTierType, long, Integer)`, `changePrice(long)`, `deactivate()`, `StoredFile`, `SellerProfileRepository.existsByUserId(Long)`, `AppProperties.product().autoApprove()`, `Clock`
- Produces: `LicenseTier.activate()`; `ProductVersionRepository.existsByProductIdAndVersion(Long, String)`, `countByProductId(Long)`
- Produces: `ProductOptions`(`market/dto`): `OPERATING_SYSTEMS`(Windows, macOS, Linux, Web, Android, iOS), `record TierOption(LicenseTierType tier, Integer deviceLimit, String label, String description)`, `tiersFor(ProductType) → List<TierOption>`, `tierLabel(LicenseTierType, Integer) → String`, `tierDescription(LicenseTierType, Integer) → String`, `typeLabel(ProductType)`, `keyLabel(ProductType)`, `statusLabel(ProductStatus)`, `categoryIcon(ProductCategory)`
- Produces: `ProductRequests.ProductRequest(ProductType type, ProductCategory category, String title, String summary, String description, String demoUrl, List<Long> screenshotFileIds, List<String> operatingSystems, List<String> techStack, List<TierRequest> tiers)`, `TierRequest(LicenseTierType tier, Long price, Integer deviceLimit)`, `VersionRequest(String version, String changelog, Long fileId)`, `ProductCreated(long id)`, `VersionCreated(long id, String version)`
- Produces: `SellerProductService.create(long sellerId, ProductRequest) → long`, `update(long productId, long sellerId, ProductRequest)`, `addVersion(long productId, long sellerId, VersionRequest) → VersionCreated`, `submit(long productId, long sellerId)`, `hide(...)`, `publish(...)`
- Produces: `POST /api/products` → `{ id }`, `PATCH /api/products/{id}`, `POST /api/products/{id}/versions` → `{ id, version }`, `POST /api/products/{id}/submit`, `/hide`, `/publish`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/market/ProductApiTest.java`**

```java
package kr.ac.mjc.codemarket.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.service.ProductService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.SellerType;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

class ProductApiTest extends IntegrationTestBase {

    @Autowired
    private StoredFileRepository files;
    @Autowired
    private ProductRepository products;
    @Autowired
    private LicenseTierRepository tiers;
    @Autowired
    private SellerProfileRepository sellers;
    @Autowired
    private ProductService productService;
    @Autowired
    private TransactionTemplate tx;

    private User seller;
    private StoredFile shot1;
    private StoredFile shot2;
    private StoredFile productFile;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "판매자");
        shot1 = image(seller);
        shot2 = image(seller);
        productFile = privateFile(seller);
    }

    private StoredFile image(User owner) {
        return files.save(new StoredFile(owner, "shot.png", UUID.randomUUID().toString(), 10, "image/png", true));
    }

    private StoredFile privateFile(User owner) {
        return files.save(new StoredFile(owner, "app.zip", UUID.randomUUID().toString(), 10, "application/octet-stream", false));
    }

    private static Map<String, Object> tier(String type, long price, Integer deviceLimit) {
        Map<String, Object> tier = new HashMap<>();
        tier.put("tier", type);
        tier.put("price", price);
        tier.put("deviceLimit", deviceLimit);
        return tier;
    }

    private Map<String, Object> sourceRequest() {
        Map<String, Object> body = new HashMap<>();
        body.put("type", "SOURCE");
        body.put("category", "WEB_TEMPLATE");
        body.put("title", "  Flask 관리자 템플릿  ");
        body.put("summary", "로그인과 권한이 갖춰진 템플릿");
        body.put("description", "## 주요 기능\n- 로그인");
        body.put("demoUrl", "https://example.com/demo");
        body.put("screenshotFileIds", List.of(shot2.getId(), shot1.getId()));
        body.put("operatingSystems", List.of("Linux", "Web"));
        body.put("techStack", List.of("Python", " Flask ", "Python", " "));
        body.put("tiers", List.of(tier("PERSONAL", 39_000, null), tier("COMMERCIAL", 99_000, null)));
        return body;
    }

    private ResultActions send(MockHttpServletRequestBuilder request, UserPrincipal as, Object body) throws Exception {
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        return mvc.perform(request.with(user(as)).with(csrf()));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, User as, Object body) throws Exception {
        return send(request, testUsers.principal(as), body);
    }

    private long create(Map<String, Object> body) throws Exception {
        String response = send(post("/api/products"), seller, body).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(response, "$.data.id")).longValue();
    }

    private void addVersion(long productId, String version) throws Exception {
        send(post("/api/products/" + productId + "/versions"), seller,
                Map.of("version", version, "changelog", "첫 버전", "fileId", productFile.getId())).andExpect(status().isOk());
    }

    private long publishedProduct() throws Exception {
        long id = create(sourceRequest());
        addVersion(id, "1.0.0");
        send(post("/api/products/" + id + "/submit"), seller, null).andExpect(status().isOk());
        productService.approve(id);
        return id;
    }

    private ProductStatus statusOf(long id) {
        return products.findById(id).orElseThrow().getStatus();
    }

    @Test
    void anonymousIsRejected() throws Exception {
        mvc.perform(post("/api/products").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json(sourceRequest())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void buyerCannotCreateProduct() throws Exception {
        User buyer = testUsers.create("buyer@example.com", "구매자");
        send(post("/api/products"), buyer, sourceRequest())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("판매자로 등록한 뒤 상품을 올릴 수 있습니다."));
    }

    @Test
    void sellerCreatesDraftWithTiersAndMinimumPrice() throws Exception {
        long id = create(sourceRequest());

        tx.executeWithoutResult(s -> {
            Product product = products.findById(id).orElseThrow();
            assertThat(product.getStatus()).isEqualTo(ProductStatus.DRAFT);
            assertThat(product.getType()).isEqualTo(ProductType.SOURCE);
            assertThat(product.getTitle()).isEqualTo("Flask 관리자 템플릿");
            assertThat(product.getMinPrice()).isEqualTo(39_000);
            assertThat(product.getDemoUrl()).isEqualTo("https://example.com/demo");
            assertThat(product.getScreenshotFileIds()).containsExactly(shot2.getId(), shot1.getId());
            assertThat(product.getOperatingSystems()).containsExactly("Linux", "Web");
            assertThat(product.getTechStack()).containsExactly("Python", "Flask");
            assertThat(product.isOwnedBy(seller.getId())).isTrue();
        });
        assertThat(tiers.findByProductId(id)).extracting(LicenseTier::getTier, LicenseTier::isActive)
                .containsExactlyInAnyOrder(
                        tuple(LicenseTierType.PERSONAL, true),
                        tuple(LicenseTierType.COMMERCIAL, true));
    }

    @Test
    void sellerRoleIsCheckedInDatabaseNotInSession() throws Exception {
        User late = testUsers.create("late@example.com", "늦은판매자");
        UserPrincipal sessionBeforeRegistration = testUsers.principal(late);
        sellers.save(new SellerProfile(late, SellerType.INDIVIDUAL, "소개", "자세한 소개"));

        Map<String, Object> body = sourceRequest();
        body.put("screenshotFileIds", List.of(image(late).getId()));
        send(post("/api/products"), sessionBeforeRegistration, body).andExpect(status().isOk());
    }

    @Test
    void tierRulesFollowProductType() throws Exception {
        Map<String, Object> executable = sourceRequest();
        executable.put("type", "EXECUTABLE");
        executable.put("tiers", List.of(tier("PERSONAL", 29_000, null)));
        send(post("/api/products"), seller, executable).andExpect(status().isBadRequest());

        executable.put("tiers", List.of(tier("KEY", 29_000, 1), tier("KEY", 59_000, 3), tier("KEY", 99_000, null)));
        send(post("/api/products"), seller, executable).andExpect(status().isOk());

        Map<String, Object> body = sourceRequest();
        body.put("tiers", List.of(tier("KEY", 29_000, 1)));
        send(post("/api/products"), seller, body).andExpect(status().isBadRequest());

        body.put("tiers", List.of(tier("PERSONAL", 29_000, 3)));
        send(post("/api/products"), seller, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("개인용·상업용·확장 라이선스에는 기기 수를 정하지 않습니다."));

        body.put("tiers", List.of(tier("PERSONAL", 29_000, null), tier("PERSONAL", 39_000, null)));
        send(post("/api/products"), seller, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("같은 라이선스가 두 번 들어 있습니다."));

        body.put("tiers", List.of(tier("PERSONAL", 999, null)));
        send(post("/api/products"), seller, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("가격은 1,000원 이상이어야 합니다."));

        body.put("tiers", List.of());
        send(post("/api/products"), seller, body).andExpect(status().isBadRequest());

        Map<String, Object> noPrice = new HashMap<>();
        noPrice.put("tier", "PERSONAL");
        body.put("tiers", List.of(noPrice));
        send(post("/api/products"), seller, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("가격을 입력해 주세요."));

        executable.put("tiers", List.of(tier("KEY", 29_000, 0)));
        send(post("/api/products"), seller, executable).andExpect(status().isBadRequest());
    }

    @Test
    void invalidDetailsAreRejected() throws Exception {
        Map<String, Object> body = sourceRequest();
        body.remove("type");
        send(post("/api/products"), seller, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("상품 유형을 선택해 주세요."));

        body = sourceRequest();
        body.put("title", "가".repeat(61));
        send(post("/api/products"), seller, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("제목은 60자까지 쓸 수 있습니다."));

        body = sourceRequest();
        body.put("demoUrl", "javascript:alert(1)");
        send(post("/api/products"), seller, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("데모 주소는 http:// 또는 https://로 시작해야 합니다."));

        body = sourceRequest();
        body.put("operatingSystems", List.of("Amiga"));
        send(post("/api/products"), seller, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("지원하지 않는 OS입니다: Amiga"));

        body = sourceRequest();
        List<Long> eleven = new ArrayList<>(Collections.nCopies(11, shot1.getId()));
        body.put("screenshotFileIds", eleven);
        send(post("/api/products"), seller, body).andExpect(status().isBadRequest());

        assertThat(products.count()).isZero();
    }

    @Test
    void screenshotsMustBeOwnPublicImages() throws Exception {
        User other = testUsers.createSeller("other@example.com", "다른판매자");
        Map<String, Object> body = sourceRequest();
        body.put("screenshotFileIds", List.of(image(other).getId()));
        send(post("/api/products"), seller, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("스크린샷을 다시 올려 주세요."));

        body.put("screenshotFileIds", List.of(productFile.getId()));
        send(post("/api/products"), seller, body).andExpect(status().isBadRequest());

        body.put("screenshotFileIds", List.of(shot1.getId(), shot1.getId()));
        send(post("/api/products"), seller, body).andExpect(status().isBadRequest());

        body.put("screenshotFileIds", List.of(999_999L));
        send(post("/api/products"), seller, body).andExpect(status().isBadRequest());
    }

    @Test
    void othersProductLooksMissing() throws Exception {
        long id = create(sourceRequest());
        User other = testUsers.createSeller("other@example.com", "다른판매자");

        send(patch("/api/products/" + id), other, sourceRequest()).andExpect(status().isNotFound());
        send(post("/api/products/" + id + "/submit"), other, null).andExpect(status().isNotFound());
        send(post("/api/products/" + id + "/hide"), other, null).andExpect(status().isNotFound());
        send(post("/api/products/" + id + "/publish"), other, null).andExpect(status().isNotFound());
        send(post("/api/products/" + id + "/versions"), other,
                Map.of("version", "1.0.0", "changelog", "c", "fileId", privateFile(other).getId())).andExpect(status().isNotFound());
        send(patch("/api/products/999999"), seller, sourceRequest()).andExpect(status().isNotFound());
    }

    @Test
    void submitNeedsScreenshotTierAndFile() throws Exception {
        Map<String, Object> body = sourceRequest();
        body.put("screenshotFileIds", List.of());
        long id = create(body);

        send(post("/api/products/" + id + "/submit"), seller, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("스크린샷을 1장 이상 올려 주세요."));

        send(patch("/api/products/" + id), seller, sourceRequest()).andExpect(status().isOk());
        send(post("/api/products/" + id + "/submit"), seller, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("상품 파일을 올려 주세요."));

        addVersion(id, "1.0.0");
        send(post("/api/products/" + id + "/submit"), seller, null).andExpect(status().isOk());
        assertThat(statusOf(id)).isEqualTo(ProductStatus.IN_REVIEW);

        send(post("/api/products/" + id + "/submit"), seller, null).andExpect(status().isConflict());
    }

    @Test
    void editRulesFollowStatus() throws Exception {
        long id = create(sourceRequest());
        addVersion(id, "1.0.0");
        send(post("/api/products/" + id + "/submit"), seller, null).andExpect(status().isOk());

        Map<String, Object> edited = sourceRequest();
        edited.put("title", "바뀐 제목");
        send(patch("/api/products/" + id), seller, edited)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("심사 중인 상품은 수정할 수 없습니다."));
        assertThat(products.findById(id).orElseThrow().getTitle()).isEqualTo("Flask 관리자 템플릿");

        productService.reject(id, "설명이 부족합니다.");
        send(patch("/api/products/" + id), seller, edited).andExpect(status().isOk());
        assertThat(statusOf(id)).isEqualTo(ProductStatus.DRAFT);
        assertThat(products.findById(id).orElseThrow().getTitle()).isEqualTo("바뀐 제목");

        long published = publishedProduct();
        send(patch("/api/products/" + published), seller, edited).andExpect(status().isOk());
        assertThat(statusOf(published)).isEqualTo(ProductStatus.IN_REVIEW);

        edited.put("type", "EXECUTABLE");
        send(patch("/api/products/" + id), seller, edited)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("상품 유형은 바꿀 수 없습니다."));
    }

    @Test
    void removedTiersAreDeactivatedAndCanComeBack() throws Exception {
        long id = create(sourceRequest());

        Map<String, Object> body = sourceRequest();
        body.put("tiers", List.of(tier("COMMERCIAL", 89_000, null)));
        send(patch("/api/products/" + id), seller, body).andExpect(status().isOk());

        List<LicenseTier> afterRemoval = tiers.findByProductId(id);
        assertThat(afterRemoval).hasSize(2);
        assertThat(afterRemoval).filteredOn(t -> t.getTier() == LicenseTierType.PERSONAL).singleElement()
                .satisfies(t -> assertThat(t.isActive()).isFalse());
        assertThat(afterRemoval).filteredOn(t -> t.getTier() == LicenseTierType.COMMERCIAL).singleElement()
                .satisfies(t -> assertThat(t.getPrice()).isEqualTo(89_000));
        assertThat(products.findById(id).orElseThrow().getMinPrice()).isEqualTo(89_000);

        body.put("tiers", List.of(tier("PERSONAL", 30_000, null), tier("COMMERCIAL", 89_000, null)));
        send(patch("/api/products/" + id), seller, body).andExpect(status().isOk());

        List<LicenseTier> afterReturn = tiers.findByProductId(id);
        assertThat(afterReturn).hasSize(2).allMatch(LicenseTier::isActive);
        assertThat(afterReturn).filteredOn(t -> t.getTier() == LicenseTierType.PERSONAL).singleElement()
                .satisfies(t -> assertThat(t.getPrice()).isEqualTo(30_000));
        assertThat(products.findById(id).orElseThrow().getMinPrice()).isEqualTo(30_000);
    }

    @Test
    void versionNeedsOwnPrivateFileAndUniqueName() throws Exception {
        long id = create(sourceRequest());
        User other = testUsers.createSeller("other@example.com", "다른판매자");

        send(post("/api/products/" + id + "/versions"), seller, Map.of("version", "1.0.0", "changelog", "c", "fileId", shot1.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("상품 파일을 다시 올려 주세요."));
        send(post("/api/products/" + id + "/versions"), seller,
                Map.of("version", "1.0.0", "changelog", "c", "fileId", privateFile(other).getId())).andExpect(status().isBadRequest());
        send(post("/api/products/" + id + "/versions"), seller, Map.of("version", "v 1", "changelog", "c", "fileId", productFile.getId()))
                .andExpect(status().isBadRequest());

        send(post("/api/products/" + id + "/versions"), seller, Map.of("version", "1.0.0", "changelog", "첫 버전", "fileId", productFile.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value("1.0.0"));
        send(post("/api/products/" + id + "/versions"), seller, Map.of("version", "1.0.0", "changelog", "다시", "fileId", productFile.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이미 올린 버전입니다: 1.0.0"));
    }

    @Test
    void newVersionSendsPublishedProductBackToReview() throws Exception {
        long id = publishedProduct();
        addVersion(id, "1.1.0");
        assertThat(statusOf(id)).isEqualTo(ProductStatus.IN_REVIEW);
    }

    @Test
    void sellerHidesAndPublishesAgain() throws Exception {
        long id = publishedProduct();
        send(post("/api/products/" + id + "/hide"), seller, null).andExpect(status().isOk());
        assertThat(statusOf(id)).isEqualTo(ProductStatus.HIDDEN);
        send(post("/api/products/" + id + "/publish"), seller, null).andExpect(status().isOk());
        assertThat(statusOf(id)).isEqualTo(ProductStatus.PUBLISHED);

        long draft = create(sourceRequest());
        send(post("/api/products/" + draft + "/hide"), seller, null).andExpect(status().isConflict());
        send(post("/api/products/" + draft + "/publish"), seller, null).andExpect(status().isConflict());
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/market/model/LicenseTierTest.java`**

```java
package kr.ac.mjc.codemarket.market.model;

import static kr.ac.mjc.codemarket.support.Entities.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import org.junit.jupiter.api.Test;

class LicenseTierTest {

    private final Product executable = new Product(user(1), ProductType.EXECUTABLE, ProductCategory.UTILITY, "t", "s", "d");
    private final Product source = new Product(user(1), ProductType.SOURCE, ProductCategory.WEB_TEMPLATE, "t", "s", "d");

    @Test
    void executableUsesKeyTierOnly() {
        assertThat(new LicenseTier(executable, LicenseTierType.KEY, 29_000, 1).getDeviceLimit()).isEqualTo(1);
        assertThatThrownBy(() -> new LicenseTier(executable, LicenseTierType.PERSONAL, 29_000, null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void sourceUsesLicenseTiersOnly() {
        assertThat(new LicenseTier(source, LicenseTierType.COMMERCIAL, 89_000, null).getTier()).isEqualTo(LicenseTierType.COMMERCIAL);
        assertThatThrownBy(() -> new LicenseTier(source, LicenseTierType.KEY, 89_000, 1)).isInstanceOf(BusinessException.class);
    }

    @Test
    void priceIsAtLeastOneThousandWon() {
        assertThatThrownBy(() -> new LicenseTier(source, LicenseTierType.PERSONAL, 999, null)).isInstanceOf(BusinessException.class);
        LicenseTier tier = new LicenseTier(source, LicenseTierType.PERSONAL, 1_000, null);
        assertThatThrownBy(() -> tier.changePrice(0)).isInstanceOf(BusinessException.class);
        tier.changePrice(2_000);
        assertThat(tier.getPrice()).isEqualTo(2_000);
    }

    @Test
    void soldTierIsDeactivatedNotDeleted() {
        LicenseTier tier = new LicenseTier(source, LicenseTierType.PERSONAL, 1_000, null);
        assertThat(tier.isActive()).isTrue();
        tier.deactivate();
        assertThat(tier.isActive()).isFalse();
    }

    @Test
    void deactivatedTierCanBeSoldAgain() {
        LicenseTier tier = new LicenseTier(source, LicenseTierType.PERSONAL, 1_000, null);
        tier.deactivate();
        tier.activate();
        assertThat(tier.isActive()).isTrue();
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*ProductApiTest' --tests '*LicenseTierTest'`

Expected: FAIL. 컴파일 오류 `LicenseTierTest.java: error: cannot find symbol`(`LicenseTier.activate()`가 아직 없다).

- [ ] **Step 3: 구현한다**

`ProductService`는 클래스 설명 주석 한 줄만 바뀐다(판매자 쪽 일은 `SellerProductService`가 맡는다).

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/model/LicenseTier.java`**

```java
package kr.ac.mjc.codemarket.market.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.model.BaseEntity;

@Entity
@Table(name = "license_tier")
public class LicenseTier extends BaseEntity {

    private static final long MIN_PRICE = 1_000;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private LicenseTierType tier;

    @Column(nullable = false)
    private long price;

    /** KEY 등급의 기기 수. null이면 무제한이다. */
    private Integer deviceLimit;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    protected LicenseTier() {
    }

    public LicenseTier(Product product, LicenseTierType tier, long price, Integer deviceLimit) {
        boolean keyProduct = product.getType() == ProductType.EXECUTABLE;
        if (keyProduct != (tier == LicenseTierType.KEY)) {
            throw BusinessException.badRequest("실행파일은 라이선스 키, 소스코드는 개인용·상업용·확장 등급만 쓸 수 있습니다.");
        }
        validatePrice(price);
        this.product = product;
        this.tier = tier;
        this.price = price;
        this.deviceLimit = deviceLimit;
    }

    public void changePrice(long price) {
        validatePrice(price);
        this.price = price;
    }

    public void deactivate() {
        this.active = false;
    }

    /** 판매를 멈췄던 등급을 다시 판다. */
    public void activate() {
        this.active = true;
    }

    private static void validatePrice(long price) {
        if (price < MIN_PRICE) {
            throw BusinessException.badRequest("가격은 1,000원 이상이어야 합니다.");
        }
    }

    public Product getProduct() {
        return product;
    }

    public LicenseTierType getTier() {
        return tier;
    }

    public long getPrice() {
        return price;
    }

    public Integer getDeviceLimit() {
        return deviceLimit;
    }

    public boolean isActive() {
        return active;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/repository/ProductVersionRepository.java`**

```java
package kr.ac.mjc.codemarket.market.repository;

import java.util.List;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductVersionRepository extends JpaRepository<ProductVersion, Long> {

    List<ProductVersion> findByProductIdOrderByIdDesc(Long productId);

    boolean existsByProductIdAndVersion(Long productId, String version);

    long countByProductId(Long productId);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/dto/ProductOptions.java`**

```java
package kr.ac.mjc.codemarket.market.dto;

import java.util.List;
import java.util.Objects;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;

/** 등록 화면의 선택지와 화면에 보여 줄 이름. 판매자 화면과 마켓 화면이 같은 값을 쓴다. */
public final class ProductOptions {

    /** 지원 OS는 이 목록에서만 고른다. 마켓의 OS 필터도 이 목록을 쓴다. */
    public static final List<String> OPERATING_SYSTEMS = List.of("Windows", "macOS", "Linux", "Web", "Android", "iOS");

    public record TierOption(LicenseTierType tier, Integer deviceLimit, String label, String description) {
    }

    private static final List<TierOption> KEY_TIERS = List.of(
            new TierOption(LicenseTierType.KEY, 1, "라이선스 키 · 1대", "기기 1대에서 사용할 수 있습니다."),
            new TierOption(LicenseTierType.KEY, 3, "라이선스 키 · 3대", "기기 3대에서 사용할 수 있습니다. 팀 사용에 알맞습니다."),
            new TierOption(LicenseTierType.KEY, null, "라이선스 키 · 무제한", "기기 수 제한 없이 사용할 수 있습니다."));

    private static final List<TierOption> SOURCE_TIERS = List.of(
            new TierOption(LicenseTierType.PERSONAL, null, "개인용", "개인·비상업 목적으로 사용합니다. 재배포할 수 없습니다."),
            new TierOption(LicenseTierType.COMMERCIAL, null, "상업용", "상업 프로젝트 1개에 쓸 수 있습니다. 결과물은 팔 수 있지만 소스는 재배포할 수 없습니다."),
            new TierOption(LicenseTierType.EXTENDED, null, "확장", "여러 프로젝트와 SaaS 운영에 쓰고 재배포할 수 있습니다. 원본만 따로 팔 수는 없습니다."));

    private ProductOptions() {
    }

    public static List<TierOption> tiersFor(ProductType type) {
        return type == ProductType.EXECUTABLE ? KEY_TIERS : SOURCE_TIERS;
    }

    public static String tierLabel(LicenseTierType tier, Integer deviceLimit) {
        if (tier == LicenseTierType.KEY) {
            return deviceLimit == null ? "라이선스 키 · 무제한" : "라이선스 키 · " + deviceLimit + "대";
        }
        return option(tier, null).label();
    }

    public static String tierDescription(LicenseTierType tier, Integer deviceLimit) {
        TierOption option = option(tier, deviceLimit);
        if (option != null) {
            return option.description();
        }
        return "기기 " + deviceLimit + "대에서 사용할 수 있습니다.";
    }

    private static TierOption option(LicenseTierType tier, Integer deviceLimit) {
        for (TierOption option : tier == LicenseTierType.KEY ? KEY_TIERS : SOURCE_TIERS) {
            if (option.tier() == tier && Objects.equals(option.deviceLimit(), deviceLimit)) {
                return option;
            }
        }
        return null;
    }

    public static String typeLabel(ProductType type) {
        return type == ProductType.EXECUTABLE ? "실행파일" : "소스코드";
    }

    /** 실행파일은 라이선스 키, 소스코드는 라이선스 번호라고 부른다. */
    public static String keyLabel(ProductType type) {
        return type == ProductType.EXECUTABLE ? "라이선스 키" : "라이선스 번호";
    }

    public static String statusLabel(ProductStatus status) {
        return switch (status) {
            case DRAFT -> "임시 저장";
            case IN_REVIEW -> "심사 중";
            case PUBLISHED -> "공개";
            case HIDDEN -> "숨김";
            case REJECTED -> "반려";
        };
    }

    /** 스크린샷이 없을 때 카드에 보여 줄 그림. 홈의 카테고리 아이콘과 같다. */
    public static String categoryIcon(ProductCategory category) {
        return switch (category) {
            case AUTOMATION -> "⚙️";
            case WEB_TEMPLATE -> "🌐";
            case GAME -> "🎮";
            case UTILITY -> "🧰";
            case PLUGIN -> "🧩";
            case MOBILE -> "📱";
            case AI_DATA -> "🤖";
            case ETC -> "📦";
        };
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/dto/ProductRequests.java`**

```java
package kr.ac.mjc.codemarket.market.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;

/** 숫자와 참·거짓도 감싼 타입으로 받는다. 원시 타입은 값이 빠졌을 때 Jackson 3이 이유 없는 400을 내기 때문이다. */
public final class ProductRequests {

    private ProductRequests() {
    }

    /** 등록과 수정에 같이 쓴다. type은 등록 때 필요하고, 수정 때는 비우거나 기존 값과 같아야 한다. */
    public record ProductRequest(
            ProductType type,
            @NotNull(message = "카테고리를 선택해 주세요.") ProductCategory category,
            @NotBlank(message = "제목을 입력해 주세요.") @Size(max = 60, message = "제목은 60자까지 쓸 수 있습니다.") String title,
            @NotBlank(message = "요약을 입력해 주세요.") @Size(max = 120, message = "요약은 120자까지 쓸 수 있습니다.") String summary,
            @NotBlank(message = "상세 설명을 입력해 주세요.") @Size(max = 20000, message = "상세 설명은 20,000자까지 쓸 수 있습니다.") String description,
            @Size(max = 500, message = "데모 주소가 너무 깁니다.")
            @Pattern(regexp = "https?://\\S+", message = "데모 주소는 http:// 또는 https://로 시작해야 합니다.") String demoUrl,
            @NotNull(message = "스크린샷 목록이 없습니다.") @Size(max = 10, message = "스크린샷은 10장까지 올릴 수 있습니다.") List<@NotNull Long> screenshotFileIds,
            @NotNull(message = "지원 OS 목록이 없습니다.") @Size(max = 6, message = "지원 OS가 너무 많습니다.") List<@NotNull String> operatingSystems,
            @NotNull(message = "기술 스택 목록이 없습니다.") @Size(max = 10, message = "기술 스택은 10개까지 넣을 수 있습니다.")
            List<@NotNull @Size(max = 50, message = "기술 스택 이름은 50자까지 쓸 수 있습니다.") String> techStack,
            @NotNull(message = "라이선스를 하나 이상 정해 주세요.") @Size(min = 1, max = 6, message = "라이선스를 하나 이상 정해 주세요.")
            List<@NotNull @Valid TierRequest> tiers) {

        public ProductRequest {
            title = title == null ? null : title.strip();
            summary = summary == null ? null : summary.strip();
            demoUrl = demoUrl == null || demoUrl.isBlank() ? null : demoUrl.strip();
            operatingSystems = cleanList(operatingSystems);
            techStack = cleanList(techStack);
        }

        /** 앞뒤 공백을 지우고, 빈 값과 중복을 뺀다. */
        private static List<String> cleanList(List<String> values) {
            if (values == null) {
                return null;
            }
            return values.stream().filter(Objects::nonNull).map(String::strip).filter(v -> !v.isEmpty()).distinct().toList();
        }
    }

    /** deviceLimit은 라이선스 키에만 쓰고, 비우면 무제한이다. */
    public record TierRequest(
            @NotNull(message = "라이선스 종류를 선택해 주세요.") LicenseTierType tier,
            @NotNull(message = "가격을 입력해 주세요.")
            @Min(value = 1_000, message = "가격은 1,000원 이상이어야 합니다.")
            @Max(value = 100_000_000, message = "가격은 1억 원 이하로 입력해 주세요.") Long price,
            @Positive(message = "기기 수는 1대 이상이어야 합니다.") @Max(value = 1_000, message = "기기 수는 1,000대 이하로 입력해 주세요.") Integer deviceLimit) {
    }

    public record VersionRequest(
            @NotBlank(message = "버전을 입력해 주세요.") @Size(max = 30, message = "버전은 30자까지 쓸 수 있습니다.")
            @Pattern(regexp = "[0-9A-Za-z][0-9A-Za-z.+-]*", message = "버전은 영문, 숫자, 점(.), +, -로 입력해 주세요.") String version,
            @NotBlank(message = "변경 내용을 입력해 주세요.") @Size(max = 5000, message = "변경 내용은 5,000자까지 쓸 수 있습니다.") String changelog,
            @NotNull(message = "상품 파일을 올려 주세요.") Long fileId) {

        public VersionRequest {
            version = version == null ? null : version.strip();
        }
    }

    public record ProductCreated(long id) {
    }

    public record VersionCreated(long id, String version) {
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/service/SellerProductService.java`**

```java
package kr.ac.mjc.codemarket.market.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.market.dto.ProductOptions;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.ProductRequest;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.TierRequest;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.VersionCreated;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.VersionRequest;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 판매자의 상품 등록, 수정, 새 버전, 심사 요청, 숨기기, 다시 공개.
 * 남의 상품은 존재 여부를 숨기도록 404로 응답한다.
 */
@Service
public class SellerProductService {

    private final ProductRepository products;
    private final LicenseTierRepository tiers;
    private final ProductVersionRepository versions;
    private final StoredFileRepository files;
    private final UserRepository users;
    private final SellerProfileRepository sellers;
    private final AppProperties properties;
    private final Clock clock;

    public SellerProductService(ProductRepository products, LicenseTierRepository tiers, ProductVersionRepository versions,
            StoredFileRepository files, UserRepository users, SellerProfileRepository sellers, AppProperties properties, Clock clock) {
        this.products = products;
        this.tiers = tiers;
        this.versions = versions;
        this.files = files;
        this.users = users;
        this.sellers = sellers;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public long create(long sellerId, ProductRequest request) {
        // 세션의 권한이 아니라 DB로 확인한다. 다른 브라우저에서 판매자로 등록한 직후에도 등록할 수 있다.
        if (!sellers.existsByUserId(sellerId)) {
            throw BusinessException.forbidden("판매자로 등록한 뒤 상품을 올릴 수 있습니다.");
        }
        if (request.type() == null) {
            throw BusinessException.badRequest("상품 유형을 선택해 주세요.");
        }
        Product product = new Product(users.getReferenceById(sellerId), request.type(), request.category(),
                request.title(), request.summary(), request.description());
        applyDetails(product, request, sellerId);
        products.save(product);
        syncTiers(product, request.tiers());
        return product.getId();
    }

    /** 심사 중이면 409. 반려 상품은 임시 저장으로, 공개·숨김 상품은 재심사로 돌아간다. */
    @Transactional
    public void update(long productId, long sellerId, ProductRequest request) {
        Product product = ownProduct(productId, sellerId);
        if (request.type() != null && request.type() != product.getType()) {
            throw BusinessException.badRequest("상품 유형은 바꿀 수 없습니다.");
        }
        product.markEdited(autoApprove(), LocalDateTime.now(clock));
        applyDetails(product, request, sellerId);
        syncTiers(product, request.tiers());
    }

    @Transactional
    public VersionCreated addVersion(long productId, long sellerId, VersionRequest request) {
        Product product = ownProduct(productId, sellerId);
        StoredFile file = files.findById(request.fileId())
                .filter(f -> f.getOwner().getId() == sellerId)
                .filter(f -> !f.isPublicFile())
                .orElseThrow(() -> BusinessException.badRequest("상품 파일을 다시 올려 주세요."));
        if (versions.existsByProductIdAndVersion(productId, request.version())) {
            throw BusinessException.conflict("이미 올린 버전입니다: " + request.version());
        }
        product.markEdited(autoApprove(), LocalDateTime.now(clock));
        ProductVersion version = versions.save(new ProductVersion(product, request.version(), request.changelog(), file));
        return new VersionCreated(version.getId(), version.getVersion());
    }

    @Transactional
    public void submit(long productId, long sellerId) {
        Product product = ownProduct(productId, sellerId);
        if (product.getStatus() == ProductStatus.DRAFT) {
            if (product.getScreenshotFileIds().isEmpty()) {
                throw BusinessException.badRequest("스크린샷을 1장 이상 올려 주세요.");
            }
            if (tiers.findByProductId(productId).stream().noneMatch(LicenseTier::isActive)) {
                throw BusinessException.badRequest("판매할 라이선스를 하나 이상 정해 주세요.");
            }
            if (versions.countByProductId(productId) == 0) {
                throw BusinessException.badRequest("상품 파일을 올려 주세요.");
            }
        }
        product.submit(autoApprove(), LocalDateTime.now(clock));
    }

    @Transactional
    public void hide(long productId, long sellerId) {
        ownProduct(productId, sellerId).hide();
    }

    @Transactional
    public void publish(long productId, long sellerId) {
        ownProduct(productId, sellerId).publish();
    }

    private Product ownProduct(long productId, long sellerId) {
        return products.findById(productId)
                .filter(product -> product.isOwnedBy(sellerId))
                .orElseThrow(() -> BusinessException.notFound("상품을 찾을 수 없습니다."));
    }

    private void applyDetails(Product product, ProductRequest request, long sellerId) {
        for (String os : request.operatingSystems()) {
            if (!ProductOptions.OPERATING_SYSTEMS.contains(os)) {
                throw BusinessException.badRequest("지원하지 않는 OS입니다: " + os);
            }
        }
        product.updateDetails(request.category(), request.title(), request.summary(), request.description(), request.demoUrl(),
                ownScreenshots(request.screenshotFileIds(), sellerId), request.operatingSystems(), request.techStack());
    }

    /** 스크린샷은 본인이 올린 공개 이미지여야 한다. stored_file에는 용도 컬럼이 없어 소유자, 공개 여부, 형식으로 확인한다. */
    private List<Long> ownScreenshots(List<Long> ids, long sellerId) {
        if (new HashSet<>(ids).size() != ids.size()) {
            throw BusinessException.badRequest("같은 스크린샷이 두 번 들어 있습니다.");
        }
        Map<Long, StoredFile> found = files.findAllById(ids).stream().collect(Collectors.toMap(StoredFile::getId, Function.identity()));
        for (Long id : ids) {
            StoredFile file = found.get(id);
            if (file == null || file.getOwner().getId() != sellerId || !file.isPublicFile() || !file.getContentType().startsWith("image/")) {
                throw BusinessException.badRequest("스크린샷을 다시 올려 주세요.");
            }
        }
        return ids;
    }

    /** 요청에 없는 등급은 지우지 않고 비활성화한다. 주문이 등급을 참조하므로 판매된 등급도 안전하다. */
    private void syncTiers(Product product, List<TierRequest> requested) {
        Set<String> seen = new HashSet<>();
        for (TierRequest tier : requested) {
            if (tier.tier() != LicenseTierType.KEY && tier.deviceLimit() != null) {
                throw BusinessException.badRequest("개인용·상업용·확장 라이선스에는 기기 수를 정하지 않습니다.");
            }
            if (!seen.add(tier.tier() + ":" + tier.deviceLimit())) {
                throw BusinessException.badRequest("같은 라이선스가 두 번 들어 있습니다.");
            }
        }
        List<LicenseTier> existing = tiers.findByProductId(product.getId());
        for (LicenseTier tier : existing) {
            Optional<TierRequest> match = requested.stream()
                    .filter(r -> r.tier() == tier.getTier() && Objects.equals(r.deviceLimit(), tier.getDeviceLimit()))
                    .findFirst();
            if (match.isPresent()) {
                tier.changePrice(match.get().price());
                tier.activate();
            } else {
                tier.deactivate();
            }
        }
        for (TierRequest request : requested) {
            boolean exists = existing.stream()
                    .anyMatch(t -> t.getTier() == request.tier() && Objects.equals(t.getDeviceLimit(), request.deviceLimit()));
            if (!exists) {
                tiers.save(new LicenseTier(product, request.tier(), request.price(), request.deviceLimit()));
            }
        }
        product.updateMinPrice(requested.stream().mapToLong(TierRequest::price).min().orElseThrow());
    }

    private boolean autoApprove() {
        return properties.product().autoApprove();
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/service/ProductService.java`**

```java
package kr.ac.mjc.codemarket.market.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 관리자 심사와 평점 갱신. 팀원이 호출한다. 판매자의 등록, 수정, 심사 요청, 숨기기는 SellerProductService가 맡는다. */
@Service
public class ProductService {

    private final ProductRepository products;
    private final NotificationService notifications;
    private final Clock clock;

    public ProductService(ProductRepository products, NotificationService notifications, Clock clock) {
        this.products = products;
        this.notifications = notifications;
        this.clock = clock;
    }

    /** 관리자 승인. 팀원 3이 호출한다. */
    @Transactional
    public void approve(long productId) {
        Product product = get(productId);
        product.approve(LocalDateTime.now(clock));
        notifications.notify(product.getSeller().getId(), NotificationType.PRODUCT_APPROVED,
                "'%s' 상품이 승인되어 공개되었습니다.".formatted(product.getTitle()), "/products/" + productId);
    }

    /** 관리자 반려. 팀원 3이 호출한다. */
    @Transactional
    public void reject(long productId, String reason) {
        Product product = get(productId);
        product.reject(reason);
        notifications.notify(product.getSeller().getId(), NotificationType.PRODUCT_REJECTED,
                "'%s' 상품이 반려되었습니다. 사유를 확인해 주세요.".formatted(product.getTitle()), "/seller/products/" + productId + "/edit");
    }

    /** 리뷰가 바뀌면 호출한다. 평균은 소수 첫째 자리로 반올림한다. 팀원 1이 호출한다. */
    @Transactional
    public void updateRating(long productId, BigDecimal average, int count) {
        if (average == null) {
            throw BusinessException.badRequest("평점 값이 올바르지 않습니다.");
        }
        get(productId).updateRating(average.setScale(1, RoundingMode.HALF_UP), count);
    }

    private Product get(long productId) {
        return products.findById(productId).orElseThrow(() -> BusinessException.notFound("상품을 찾을 수 없습니다."));
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/controller/ProductApiController.java`**

```java
package kr.ac.mjc.codemarket.market.controller;

import jakarta.validation.Valid;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.ProductCreated;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.ProductRequest;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.VersionCreated;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.VersionRequest;
import kr.ac.mjc.codemarket.market.service.SellerProductService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 판매자 본인의 상품 API. 판매자 여부와 소유자 확인은 SellerProductService가 한다. */
@RestController
@RequestMapping("/api/products")
public class ProductApiController {

    private final SellerProductService sellerProducts;

    public ProductApiController(SellerProductService sellerProducts) {
        this.sellerProducts = sellerProducts;
    }

    @PostMapping
    public ApiResponse<ProductCreated> create(@Valid @RequestBody ProductRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(new ProductCreated(sellerProducts.create(principal.getId(), request)));
    }

    @PatchMapping("/{id}")
    public ApiResponse<Void> update(@PathVariable long id, @Valid @RequestBody ProductRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        sellerProducts.update(id, principal.getId(), request);
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/versions")
    public ApiResponse<VersionCreated> addVersion(@PathVariable long id, @Valid @RequestBody VersionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(sellerProducts.addVersion(id, principal.getId(), request));
    }

    @PostMapping("/{id}/submit")
    public ApiResponse<Void> submit(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        sellerProducts.submit(id, principal.getId());
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/hide")
    public ApiResponse<Void> hide(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        sellerProducts.hide(id, principal.getId());
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/publish")
    public ApiResponse<Void> publish(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        sellerProducts.publish(id, principal.getId());
        return ApiResponse.ok();
    }
}
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*ProductApiTest' --tests '*LicenseTierTest'`

Expected: `BUILD SUCCESSFUL`, 19개 통과

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 284개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 판매자 상품 등록·수정 API 추가"
```


---

### Task 3: 마켓 목록(M01)과 홈(S01)

M01은 제목·요약 검색(`LIKE`, 사용자가 넣은 `%`와 `_`는 글자 그대로), 카테고리·유형·가격·OS·기술 스택 필터, 인기·최신·평점·낮은 가격 정렬, 페이지당 20개다(스펙 7.1). 같은 필터 안의 값은 하나라도 맞으면 되고 필터끼리는 모두 맞아야 한다. 주소의 값은 `MarketQuery`가 너그럽게 읽어 모르는 값은 버리므로 잘못된 주소도 오류 없이 열린다. 필터 칩, 선택 조건 태그(✕로 하나씩 빼기), 페이지 링크의 주소는 서버가 만든다. 시안의 평점 필터와 "무료" 칩은 스펙의 필터 목록에 없어(가격은 1,000원 이상) 뺐다.

S01의 "이번 주 인기 소프트웨어"는 최근 7일 결제 수, 같으면 전체 판매 수 순이다. "외주 가능한 인기 제작자"는 외주를 받는 활동 중인 판매자만, 공개 상품 판매 수 순으로 3명이다(탈퇴 판매자 제외, T9 리뷰). 카드의 평균 응답 시간·외주 건수·본인인증은 스펙 11장에 따라 뺐고, 상품 수와 판매 수를 보인다.

상품 카드는 `market/fragments :: productCard(card)` 하나를 홈, 마켓, 상품 상세가 같이 쓴다. 카드에 필요한 최신 버전과 판매 중 등급 수는 상품마다가 아니라 한 번에 읽는다. 테스트용 상품을 만드는 `TestProducts`를 테스트 지원에 추가한다(이후 Task가 모두 쓴다).

**Files:**
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/repository/ProductRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/repository/ProductVersionRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/repository/LicenseTierRepository.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/repository/ProductSearch.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/dto/MarketQuery.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/dto/ProductCard.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/dto/MarketPage.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/service/MarketQueryService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/controller/MarketController.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/repository/SellerProfileRepository.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/dto/SellerCard.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/service/SellerQueryService.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/web/HomeController.java`
- Create: `codemarket/src/main/resources/templates/market/fragments.html`
- Create: `codemarket/src/main/resources/templates/market/list.html`
- Modify: `codemarket/src/main/resources/templates/home/index.html`
- Create: `codemarket/src/main/resources/static/css/market.css`
- Create: `codemarket/src/main/resources/static/js/market.js`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/support/TestProducts.java`
- Test (Modify): `codemarket/src/test/java/kr/ac/mjc/codemarket/support/TestSupportConfig.java`
- Test (Modify): `codemarket/src/test/java/kr/ac/mjc/codemarket/support/IntegrationTestBase.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/market/dto/MarketQueryTest.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/market/MarketPageTest.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/HomePageTest.java`

**Interfaces:**
- Consumes: Task 2의 `ProductOptions.typeLabel`, `categoryIcon`, `OPERATING_SYSTEMS`; `ProductCategory.getLabel()`; `SellerProfile`, `User.getNickname()`
- Produces: `MarketQuery.from(String q, List<String> category, List<String> type, String minPrice, String maxPrice, List<String> os, List<String> tech, String sort, String page)`, `MarketQuery.empty()`, `url()`, `urlForPage(int)`, `urlWithout(String name, String value)`, `MarketQuery.SortOption`(`POPULAR`, `LATEST`, `RATING`, `PRICE`, 파라미터 `popular|latest|rating|price`), `PAGE_SIZE = 20`
- Produces: `ProductCard(long id, String title, String typeLabel, boolean executable, String meta, String thumbUrl, String thumbClass, String icon, BigDecimal ratingAvg, int ratingCount, long minPrice, boolean priceFrom)`
- Produces: `MarketPage`(`FacetOption(value, label, icon, count, checked)`, `ActiveFilter(label, removeUrl)`, `PageLink(number, url, active)`), `MarketPage.categoryOptions(Map<ProductCategory, Long>, List<ProductCategory>)`
- Produces: `MarketQueryService.search(MarketQuery) → MarketPage`, `categories() → List<MarketPage.FacetOption>`, `popularThisWeek(int) → List<ProductCard>`, `cards(List<Product>) → List<ProductCard>`; `ProductSearch.matching(MarketQuery) → Specification<Product>`
- Produces: `ProductRepository`가 `JpaSpecificationExecutor<Product>`를 상속, `countByCategory(ProductStatus)`, `countByTech(ProductStatus, Pageable)`, `findPopularSince(Collection<OrderStatus>, LocalDateTime, Pageable)`; `ProductVersionRepository.findLatestByProductIds(Collection<Long>)`; `LicenseTierRepository.countActiveByProductIds(Collection<Long>)`; `SellerProfileRepository.findByUserIdIn(Collection<Long>)`, `findPopularOutsourcingSellers(Pageable)`
- Produces: `SellerCard(long userId, String nickname, String initial, String headline, List<String> techStack, long productCount, long salesCount, BigDecimal ratingAvg)`, `SellerCard.initialOf(String)`(이모지도 깨지지 않는 첫 글자), `SellerQueryService.popular(int)`
- Produces: `GET /market`, `GET /`(모델 `categories`, `popularProducts`, `popularSellers`), `static/css/market.css`, `static/js/market.js`
- Produces (테스트): `TestProducts.published(User seller, String title, long price)`(업무 자동화 소스코드, 개인용 등급, 실제 파일이 있는 버전 1.0.0), `published(User, ProductType, ProductCategory, String, long, Consumer<Product> customize)`, `tier(Product, LicenseTierType, long, Integer)`, `firstTier(Product)`, `version(Product, String)`(파일 내용은 `"<제목> <버전>"`), `image(User)`; `IntegrationTestBase.testProducts`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

`TestProducts`와 테스트 지원 설정도 이 단계에서 만든다. `IntegrationTestBase`와 `TestSupportConfig`는 기존 파일 전체다.

**`codemarket/src/test/java/kr/ac/mjc/codemarket/support/TestProducts.java`**

```java
package kr.ac.mjc.codemarket.support;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import kr.ac.mjc.codemarket.common.file.FileStorage;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.user.model.User;

/** 테스트용 상품을 DB에 바로 만든다. 만든 상품은 공개 상태이고, 등급 하나와 실제 파일이 있는 버전 1.0.0을 가진다. */
public class TestProducts {

    private final ProductRepository products;
    private final LicenseTierRepository tiers;
    private final ProductVersionRepository versions;
    private final StoredFileRepository files;
    private final FileStorage storage;
    private final Clock clock;

    public TestProducts(ProductRepository products, LicenseTierRepository tiers, ProductVersionRepository versions,
            StoredFileRepository files, FileStorage storage, Clock clock) {
        this.products = products;
        this.tiers = tiers;
        this.versions = versions;
        this.files = files;
        this.storage = storage;
        this.clock = clock;
    }

    /** 업무 자동화 카테고리의 소스코드 상품. 개인용 등급 하나를 판다. */
    public Product published(User seller, String title, long price) {
        return published(seller, ProductType.SOURCE, ProductCategory.AUTOMATION, title, price, product -> {
        });
    }

    /** customize는 저장 전에 실행된다. updateDetails, updateRating, increaseSales 같은 값을 바꿀 때 쓴다. */
    public Product published(User seller, ProductType type, ProductCategory category, String title, long price, Consumer<Product> customize) {
        Product product = new Product(seller, type, category, title, title + " 요약", "**" + title + "** 소개");
        product.updateDetails(category, title, title + " 요약", "**" + title + "** 소개", null, List.of(), List.of("Windows"), List.of("Python"));
        product.updateMinPrice(price);
        product.submit(true, LocalDateTime.now(clock));
        customize.accept(product);
        products.save(product);
        boolean executable = type == ProductType.EXECUTABLE;
        tiers.save(new LicenseTier(product, executable ? LicenseTierType.KEY : LicenseTierType.PERSONAL, price, executable ? 1 : null));
        version(product, "1.0.0");
        return product;
    }

    public LicenseTier tier(Product product, LicenseTierType type, long price, Integer deviceLimit) {
        return tiers.save(new LicenseTier(product, type, price, deviceLimit));
    }

    public LicenseTier firstTier(Product product) {
        return tiers.findByProductId(product.getId()).getFirst();
    }

    /** 내용이 "<제목> <버전>"인 실제 파일을 저장소에 쓰고 버전을 만든다. */
    public ProductVersion version(Product product, String version) {
        byte[] content = (product.getTitle() + " " + version).getBytes(StandardCharsets.UTF_8);
        String key = storage.save(new ByteArrayInputStream(content));
        StoredFile file = files.save(new StoredFile(product.getSeller(), product.getTitle() + "-" + version + ".zip", key,
                content.length, "application/octet-stream", false));
        return versions.save(new ProductVersion(product, version, version + " 변경 내용", file));
    }

    public StoredFile image(User owner) {
        return files.save(new StoredFile(owner, "shot.png", UUID.randomUUID().toString(), 10, "image/png", true));
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/support/TestSupportConfig.java`**

```java
package kr.ac.mjc.codemarket.support;

import java.time.Clock;
import kr.ac.mjc.codemarket.common.file.FileStorage;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

@TestConfiguration
public class TestSupportConfig {

    @Bean
    @Primary
    public MutableClock testClock() {
        return new MutableClock();
    }

    @Bean
    @Primary
    public FakeMailGateway fakeMailGateway() {
        return new FakeMailGateway();
    }

    /** @Async 메서드를 같은 스레드에서 실행해 테스트에서 바로 결과를 확인한다. */
    @Bean(name = "taskExecutor")
    public SyncTaskExecutor taskExecutor() {
        return new SyncTaskExecutor();
    }

    @Bean
    public DatabaseCleaner databaseCleaner(JdbcTemplate jdbc) {
        return new DatabaseCleaner(jdbc);
    }

    @Bean
    public TestUsers testUsers(UserRepository users, SellerProfileRepository sellers, PasswordEncoder encoder, Clock clock) {
        return new TestUsers(users, sellers, encoder, clock);
    }

    @Bean
    public TestProducts testProducts(ProductRepository products, LicenseTierRepository tiers, ProductVersionRepository versions,
            StoredFileRepository files, FileStorage storage, Clock clock) {
        return new TestProducts(products, tiers, versions, files, storage, clock);
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/support/IntegrationTestBase.java`**

```java
package kr.ac.mjc.codemarket.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

/** 실제 MySQL과 Security 필터를 쓰는 통합 테스트의 기본 클래스. 테스트마다 DB를 비운다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestSupportConfig.class)
public abstract class IntegrationTestBase {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected MutableClock clock;

    @Autowired
    protected TestUsers testUsers;

    @Autowired
    protected TestProducts testProducts;

    @Autowired
    protected FakeMailGateway mail;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @BeforeEach
    void resetState() {
        databaseCleaner.clean();
        clock.reset();
        mail.clear();
    }

    protected String json(Object value) {
        return jsonMapper.writeValueAsString(value);
    }

    /** 실제 로그인 폼으로 로그인하고 세션을 돌려준다. 세션을 끊는 동작을 시험할 때 쓴다. */
    protected MockHttpSession loginSession(String email, String password) throws Exception {
        return (MockHttpSession) mvc.perform(post("/login").param("email", email).param("password", password).with(csrf()))
                .andReturn().getRequest().getSession(false);
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/market/dto/MarketQueryTest.java`**

```java
package kr.ac.mjc.codemarket.market.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import org.junit.jupiter.api.Test;

class MarketQueryTest {

    @Test
    void unknownValuesAreDroppedInsteadOfFailing() {
        MarketQuery query = MarketQuery.from(" 엑셀 ", List.of("AUTOMATION", "NOPE", "AUTOMATION"), List.of("SOURCE", "BOTH"),
                "1000", "-5", List.of("Windows", "Amiga"), List.of(" Python ", ""), "price", "0");

        assertThat(query.q()).isEqualTo("엑셀");
        assertThat(query.categories()).containsExactly(ProductCategory.AUTOMATION);
        assertThat(query.types()).containsExactly(ProductType.SOURCE);
        assertThat(query.minPrice()).isEqualTo(1000);
        assertThat(query.maxPrice()).isNull();
        assertThat(query.operatingSystems()).containsExactly("Windows");
        assertThat(query.techStack()).containsExactly("Python");
        assertThat(query.sort()).isEqualTo(MarketQuery.SortOption.PRICE);
        assertThat(query.page()).isEqualTo(1);
    }

    @Test
    void missingValuesMeanNoFilter() {
        MarketQuery query = MarketQuery.empty();
        assertThat(query.q()).isNull();
        assertThat(query.categories()).isEmpty();
        assertThat(query.sort()).isEqualTo(MarketQuery.SortOption.POPULAR);
        assertThat(query.url()).isEqualTo("/market");
        assertThat(MarketQuery.from(null, null, null, "abc", null, null, null, "unknown", "x").url()).isEqualTo("/market");
    }

    @Test
    void urlKeepsEveryConditionAndChangesOnlyThePage() {
        MarketQuery query = MarketQuery.from("엑셀", List.of("AUTOMATION"), List.of("SOURCE"), "1000", null, List.of("Windows"),
                List.of("Python"), "price", "3");

        String base = "/market?q=%EC%97%91%EC%85%80&category=AUTOMATION&type=SOURCE&minPrice=1000&os=Windows&tech=Python&sort=price";
        assertThat(query.url()).isEqualTo(base + "&page=3");
        assertThat(query.urlForPage(1)).isEqualTo(base);
        assertThat(query.urlForPage(4)).isEqualTo(base + "&page=4");
    }

    @Test
    void removingOneConditionGoesBackToFirstPage() {
        MarketQuery query = MarketQuery.from(null, List.of("AUTOMATION", "GAME"), null, null, null, null, null, null, "2");
        assertThat(query.urlWithout("category", "AUTOMATION")).isEqualTo("/market?category=GAME");
    }

    @Test
    void specialCharactersAreEncoded() {
        MarketQuery query = MarketQuery.from("C++ & Java", null, null, null, null, null, List.of("C#"), null, null);
        assertThat(query.url()).isEqualTo("/market?q=C%2B%2B+%26+Java&tech=C%23");
    }

    @Test
    void longSearchIsCutAndPageIsCapped() {
        MarketQuery query = MarketQuery.from("가".repeat(150), null, null, null, null, null, null, null, "999999");
        assertThat(query.q()).hasSize(100);
        assertThat(query.page()).isEqualTo(1000);
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/market/MarketPageTest.java`**

```java
package kr.ac.mjc.codemarket.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import kr.ac.mjc.codemarket.market.dto.MarketPage;
import kr.ac.mjc.codemarket.market.dto.ProductCard;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class MarketPageTest extends IntegrationTestBase {

    @Autowired
    private ProductRepository products;

    private User seller;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
    }

    private MarketPage market(MockHttpServletRequestBuilder request) throws Exception {
        return (MarketPage) mvc.perform(request).andExpect(status().isOk()).andReturn().getModelAndView().getModel().get("market");
    }

    private static List<String> titles(MarketPage page) {
        return page.products().stream().map(ProductCard::title).toList();
    }

    @Test
    void anonymousSeesOnlyPublishedProducts() throws Exception {
        testProducts.published(seller, "공개 상품", 10_000);
        Product draft = new Product(seller, ProductType.SOURCE, ProductCategory.AUTOMATION, "임시 저장 상품", "요약", "설명");
        products.save(draft);
        Product hidden = testProducts.published(seller, "숨긴 상품", 10_000);
        hidden.hide();
        products.save(hidden);

        MarketPage page = market(get("/market"));
        assertThat(titles(page)).containsExactly("공개 상품");
        assertThat(page.total()).isEqualTo(1);
    }

    @Test
    void searchLooksAtTitleAndSummaryAndTreatsWildcardsAsText() throws Exception {
        testProducts.published(seller, "ExcelBot Pro", 29_000);
        testProducts.published(seller, ProductType.SOURCE, ProductCategory.AUTOMATION, "보고서 도구", 10_000,
                p -> p.updateDetails(ProductCategory.AUTOMATION, "보고서 도구", "엑셀 보고서 자동 생성", "설명", null, List.of(), List.of(), List.of()));
        testProducts.published(seller, "100% 무료 같은 유료", 1_000);

        assertThat(titles(market(get("/market").param("q", "excelbot")))).containsExactly("ExcelBot Pro");
        assertThat(titles(market(get("/market").param("q", "엑셀")))).containsExactly("보고서 도구");
        assertThat(titles(market(get("/market").param("q", "%")))).containsExactly("100% 무료 같은 유료");
        assertThat(titles(market(get("/market").param("q", "_")))).isEmpty();
    }

    @Test
    void filtersCombineAcrossGroupsAndMatchAnyWithinGroup() throws Exception {
        testProducts.published(seller, ProductType.EXECUTABLE, ProductCategory.AUTOMATION, "윈도우 자동화", 29_000,
                p -> p.updateDetails(ProductCategory.AUTOMATION, "윈도우 자동화", "요약", "설명", null, List.of(), List.of("Windows"), List.of("C#")));
        testProducts.published(seller, ProductType.SOURCE, ProductCategory.WEB_TEMPLATE, "웹 템플릿", 89_000,
                p -> p.updateDetails(ProductCategory.WEB_TEMPLATE, "웹 템플릿", "요약", "설명", null, List.of(), List.of("Web", "Linux"), List.of("Next.js")));
        testProducts.published(seller, ProductType.SOURCE, ProductCategory.GAME, "리눅스 게임", 15_000,
                p -> p.updateDetails(ProductCategory.GAME, "리눅스 게임", "요약", "설명", null, List.of(), List.of("Linux"), List.of("C#")));

        assertThat(titles(market(get("/market").param("category", "AUTOMATION", "GAME")))).containsExactlyInAnyOrder("윈도우 자동화", "리눅스 게임");
        assertThat(titles(market(get("/market").param("type", "SOURCE")))).containsExactlyInAnyOrder("웹 템플릿", "리눅스 게임");
        assertThat(titles(market(get("/market").param("minPrice", "20000").param("maxPrice", "90000"))))
                .containsExactlyInAnyOrder("윈도우 자동화", "웹 템플릿");
        assertThat(titles(market(get("/market").param("os", "Linux")))).containsExactlyInAnyOrder("웹 템플릿", "리눅스 게임");
        assertThat(titles(market(get("/market").param("os", "Linux").param("tech", "C#")))).containsExactly("리눅스 게임");
        assertThat(titles(market(get("/market").param("type", "SOURCE").param("category", "AUTOMATION")))).isEmpty();
    }

    @Test
    void sortOptionsOrderResults() throws Exception {
        testProducts.published(seller, ProductType.SOURCE, ProductCategory.AUTOMATION, "많이 팔림", 50_000, p -> {
            for (int i = 0; i < 5; i++) {
                p.increaseSales();
            }
            p.updateRating(new BigDecimal("4.0"), 10);
        });
        testProducts.published(seller, ProductType.SOURCE, ProductCategory.AUTOMATION, "평점 높음", 30_000,
                p -> p.updateRating(new BigDecimal("4.9"), 3));
        clock.advance(Duration.ofDays(1));
        testProducts.published(seller, "최신", 10_000);

        assertThat(titles(market(get("/market")))).containsExactly("많이 팔림", "최신", "평점 높음");
        assertThat(titles(market(get("/market").param("sort", "rating")))).containsExactly("평점 높음", "많이 팔림", "최신");
        assertThat(titles(market(get("/market").param("sort", "price")))).containsExactly("최신", "평점 높음", "많이 팔림");
        assertThat(titles(market(get("/market").param("sort", "latest"))).getFirst()).isEqualTo("최신");
    }

    @Test
    void twentyProductsPerPage() throws Exception {
        for (int i = 1; i <= 21; i++) {
            testProducts.published(seller, "상품 " + i, 1_000 + i);
        }
        MarketPage first = market(get("/market").param("sort", "price"));
        assertThat(first.products()).hasSize(20);
        assertThat(first.total()).isEqualTo(21);
        assertThat(first.pages()).extracting(MarketPage.PageLink::number).containsExactly(1, 2);
        assertThat(first.nextUrl()).isEqualTo("/market?sort=price&page=2");
        assertThat(first.previousUrl()).isNull();

        MarketPage second = market(get("/market").param("sort", "price").param("page", "2"));
        assertThat(titles(second)).containsExactly("상품 21");
        assertThat(second.previousUrl()).isEqualTo("/market?sort=price");

        assertThat(market(get("/market").param("page", "99")).products()).isEmpty();
    }

    @Test
    void cardShowsLowestPriceSellerAndLatestVersion() throws Exception {
        Product product = testProducts.published(seller, "Next.js 쇼핑몰", 89_000);
        testProducts.tier(product, LicenseTierType.COMMERCIAL, 190_000, null);
        testProducts.version(product, "1.1.0");

        ProductCard card = market(get("/market")).products().getFirst();
        assertThat(card.priceFrom()).isTrue();
        assertThat(card.meta()).isEqualTo("박지훈 · v1.1.0");
        assertThat(card.thumbUrl()).isNull();

        mvc.perform(get("/market"))
                .andExpect(content().string(allOf(
                        containsString("₩89,000~"),
                        containsString("리뷰 없음"),
                        containsString("href=\"/products/" + product.getId() + "\""))));
    }

    @Test
    void firstScreenshotBecomesThumbnail() throws Exception {
        long imageId = testProducts.image(seller).getId();
        testProducts.published(seller, ProductType.SOURCE, ProductCategory.AUTOMATION, "스크린샷 있음", 10_000,
                p -> p.updateDetails(ProductCategory.AUTOMATION, "스크린샷 있음", "요약", "설명", null, List.of(imageId), List.of(), List.of()));
        assertThat(market(get("/market")).products().getFirst().thumbUrl()).isEqualTo("/files/" + imageId);
    }

    @Test
    void pageShowsFiltersCountsAndRemovableTags() throws Exception {
        testProducts.published(seller, "자동화 도구", 10_000);
        mvc.perform(get("/market").param("category", "AUTOMATION").param("q", "도구"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"market-filters\""),
                        containsString("name=\"category\" value=\"AUTOMATION\" checked"),
                        containsString("업무 자동화 ✕"),
                        containsString("href=\"/market?q=%EB%8F%84%EA%B5%AC\""),
                        containsString("검색: 도구 ✕"),
                        containsString("/js/market.js"))));
    }

    @Test
    void emptyResultExplainsWhatToDo() throws Exception {
        mvc.perform(get("/market").param("q", "없는 상품"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("조건에 맞는 상품이 없습니다.")));
    }

    @Test
    void brokenParametersShowThePageInsteadOfAnError() throws Exception {
        testProducts.published(seller, "상품", 10_000);
        MarketPage page = market(get("/market").param("category", "NOPE").param("minPrice", "abc").param("page", "-3").param("sort", "x"));
        assertThat(titles(page)).containsExactly("상품");
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/HomePageTest.java`**

```java
package kr.ac.mjc.codemarket.common.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.market.dto.ProductCard;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

class HomePageTest extends IntegrationTestBase {

    @Autowired
    private OrderRepository orders;
    @Autowired
    private UserRepository users;
    @Autowired
    private SellerProfileRepository sellers;
    @Autowired
    private TransactionTemplate tx;

    private Map<String, Object> model() throws Exception {
        return mvc.perform(get("/")).andExpect(status().isOk()).andReturn().getModelAndView().getModel();
    }

    @SuppressWarnings("unchecked")
    private List<String> popularTitles() throws Exception {
        return ((List<ProductCard>) model().get("popularProducts")).stream().map(ProductCard::title).toList();
    }

    @SuppressWarnings("unchecked")
    private List<String> sellerNames() throws Exception {
        return ((List<SellerCard>) model().get("popularSellers")).stream().map(SellerCard::nickname).toList();
    }

    private void paidOrder(User buyer, Product product) {
        tx.executeWithoutResult(status -> {
            Order order = new Order(users.getReferenceById(buyer.getId()), testProducts.firstTier(product));
            order.pay(new BigDecimal("0.15"), LocalDateTime.now(clock));
            orders.save(order);
        });
    }

    @Test
    void thisWeeksSalesComeBeforeOldSales() throws Exception {
        User seller = testUsers.createSeller("seller@example.com", "박지훈");
        User buyer = testUsers.create("buyer@example.com", "김민준");
        testProducts.published(seller, ProductType.SOURCE, ProductCategory.AUTOMATION, "예전에 많이 팔림", 10_000, p -> {
            for (int i = 0; i < 50; i++) {
                p.increaseSales();
            }
        });
        Product recent = testProducts.published(seller, "이번 주에 팔림", 10_000);
        Product old = testProducts.published(seller, "지난달에 팔림", 10_000);
        paidOrder(buyer, old);
        clock.advance(Duration.ofDays(30));
        paidOrder(buyer, recent);
        for (int i = 0; i < 3; i++) {
            testProducts.published(seller, "기타 " + i, 10_000);
        }

        List<String> titles = popularTitles();
        assertThat(titles).hasSize(4);
        assertThat(titles.subList(0, 2)).containsExactly("이번 주에 팔림", "예전에 많이 팔림");
    }

    @Test
    void onlyActiveSellersTakingOutsourcingAreShown() throws Exception {
        User busy = testUsers.createSeller("busy@example.com", "많이판판매자");
        testProducts.published(busy, ProductType.SOURCE, ProductCategory.AUTOMATION, "인기 상품", 10_000, p -> {
            p.increaseSales();
            p.updateRating(new BigDecimal("4.8"), 10);
        });
        testUsers.createSeller("new@example.com", "새판매자");
        User paused = testUsers.createSeller("paused@example.com", "쉬는판매자");
        sellers.findByUserId(paused.getId()).ifPresent(profile -> {
            profile.stopOutsourcing();
            sellers.save(profile);
        });
        User gone = testUsers.createSeller("gone@example.com", "떠난판매자");
        gone.withdraw(LocalDateTime.now(clock));
        users.save(gone);

        assertThat(sellerNames()).containsExactly("많이판판매자", "새판매자");
        @SuppressWarnings("unchecked")
        SellerCard first = ((List<SellerCard>) model().get("popularSellers")).getFirst();
        assertThat(first.ratingAvg()).isEqualByComparingTo("4.8");
        assertThat(first.productCount()).isEqualTo(1);
        assertThat(first.initial()).isEqualTo("많");
    }

    @Test
    void homeLinksToMarketCategoriesAndCreators() throws Exception {
        User seller = testUsers.createSeller("seller@example.com", "박지훈");
        Product product = testProducts.published(seller, "ExcelBot Pro", 29_000);

        mvc.perform(get("/"))
                .andExpect(content().string(allOf(
                        containsString("action=\"/market\""),
                        containsString("href=\"/market?category=AUTOMATION\""),
                        containsString("업무 자동화"),
                        containsString("href=\"/products/" + product.getId() + "\""),
                        containsString("href=\"/creators/" + seller.getId() + "\""),
                        containsString("href=\"/creators\""))));
    }

    @Test
    void emptySiteShowsFriendlyMessages() throws Exception {
        mvc.perform(get("/"))
                .andExpect(content().string(allOf(
                        containsString("아직 공개된 상품이 없습니다."),
                        containsString("외주를 받는 제작자가 아직 없습니다."))));
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*MarketQueryTest' --tests '*MarketPageTest' --tests '*HomePageTest' --tests '*AuthPagesTest'`

Expected: FAIL. 컴파일 오류 `cannot find symbol`. `MarketPage`, `ProductCard`, `MarketQuery`, `SellerCard`가 아직 없다.

- [ ] **Step 3: 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/repository/ProductRepository.java`**

```java
package kr.ac.mjc.codemarket.market.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    interface CategoryCount {
        ProductCategory getCategory();

        long getCount();
    }

    interface TechCount {
        String getTech();

        long getCount();
    }

    List<Product> findBySellerIdAndStatusIn(Long sellerId, Collection<ProductStatus> statuses);

    @Query("select p.category as category, count(p) as count from Product p where p.status = :status group by p.category")
    List<CategoryCount> countByCategory(@Param("status") ProductStatus status);

    @Query("select t as tech, count(p) as count from Product p join p.techStack t where p.status = :status group by t order by count(p) desc, t asc")
    List<TechCount> countByTech(@Param("status") ProductStatus status, Pageable pageable);

    /** 최근 판매가 많은 공개 상품. 이번 주 판매가 같으면 전체 판매 수로 정렬한다. */
    @Query("""
            select p from Product p
            where p.status = kr.ac.mjc.codemarket.market.model.ProductStatus.PUBLISHED
            order by (select count(o) from Order o where o.product = p and o.status in :paid and o.paidAt >= :since) desc,
                     p.salesCount desc, p.id desc
            """)
    List<Product> findPopularSince(@Param("paid") Collection<OrderStatus> paid, @Param("since") LocalDateTime since, Pageable pageable);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/repository/ProductVersionRepository.java`**

```java
package kr.ac.mjc.codemarket.market.repository;

import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductVersionRepository extends JpaRepository<ProductVersion, Long> {

    List<ProductVersion> findByProductIdOrderByIdDesc(Long productId);

    boolean existsByProductIdAndVersion(Long productId, String version);

    long countByProductId(Long productId);

    /** 상품마다 가장 최근에 올린 버전 하나씩. 목록 화면에서 한 번에 읽는다. */
    @Query("""
            select v from ProductVersion v
            where v.id in (select max(v2.id) from ProductVersion v2 where v2.product.id in :productIds group by v2.product.id)
            """)
    List<ProductVersion> findLatestByProductIds(@Param("productIds") Collection<Long> productIds);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/repository/LicenseTierRepository.java`**

```java
package kr.ac.mjc.codemarket.market.repository;

import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LicenseTierRepository extends JpaRepository<LicenseTier, Long> {

    interface ProductTierCount {
        Long getProductId();

        long getCount();
    }

    List<LicenseTier> findByProductId(Long productId);

    @Query("""
            select t.product.id as productId, count(t) as count from LicenseTier t
            where t.product.id in :productIds and t.active = true group by t.product.id
            """)
    List<ProductTierCount> countActiveByProductIds(@Param("productIds") Collection<Long> productIds);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/repository/ProductSearch.java`**

```java
package kr.ac.mjc.codemarket.market.repository;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.ArrayList;
import java.util.List;
import kr.ac.mjc.codemarket.market.dto.MarketQuery;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import org.springframework.data.jpa.domain.Specification;

/** 마켓 목록 검색 조건. 공개 상품만 찾는다. 같은 필터 안의 값은 하나라도 맞으면 되고, 필터끼리는 모두 맞아야 한다. */
public final class ProductSearch {

    private ProductSearch() {
    }

    public static Specification<Product> matching(MarketQuery query) {
        return (root, criteria, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("status"), ProductStatus.PUBLISHED));
            if (query.q() != null) {
                // MySQL 기본 정렬은 대소문자를 구분하지 않는다. 사용자가 입력한 %와 _는 글자 그대로 찾는다.
                String pattern = "%" + escapeLike(query.q()) + "%";
                predicates.add(cb.or(cb.like(root.get("title"), pattern, '\\'), cb.like(root.get("summary"), pattern, '\\')));
            }
            if (!query.categories().isEmpty()) {
                predicates.add(root.get("category").in(query.categories()));
            }
            if (!query.types().isEmpty()) {
                predicates.add(root.get("type").in(query.types()));
            }
            if (query.minPrice() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("minPrice"), query.minPrice()));
            }
            if (query.maxPrice() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("minPrice"), query.maxPrice()));
            }
            if (!query.operatingSystems().isEmpty()) {
                predicates.add(hasAny(root, criteria, cb, "operatingSystems", query.operatingSystems()));
            }
            if (!query.techStack().isEmpty()) {
                predicates.add(hasAny(root, criteria, cb, "techStack", query.techStack()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static Predicate hasAny(Root<Product> root, CriteriaQuery<?> criteria, CriteriaBuilder cb, String collection, List<String> values) {
        Subquery<Long> sub = criteria.subquery(Long.class);
        Root<Product> product = sub.from(Product.class);
        Join<Product, String> value = product.join(collection);
        sub.select(product.get("id")).where(cb.equal(product.get("id"), root.get("id")), value.in(values));
        return cb.exists(sub);
    }

    private static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/dto/MarketQuery.java`**

```java
package kr.ac.mjc.codemarket.market.dto;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import org.springframework.data.domain.Sort;

/** 마켓 목록의 검색 조건. 주소의 값을 너그럽게 읽어 모르는 값은 버리고, 같은 조건의 주소를 다시 만든다. */
public record MarketQuery(String q, List<ProductCategory> categories, List<ProductType> types, Long minPrice, Long maxPrice,
        List<String> operatingSystems, List<String> techStack, SortOption sort, int page) {

    public static final int PAGE_SIZE = 20;
    private static final int MAX_QUERY_LENGTH = 100;
    private static final int MAX_PAGE = 1000;

    public enum SortOption {
        POPULAR("popular", "인기순", Sort.by(Sort.Order.desc("salesCount"), Sort.Order.desc("id"))),
        LATEST("latest", "최신순", Sort.by(Sort.Order.desc("publishedAt"), Sort.Order.desc("id"))),
        RATING("rating", "평점순", Sort.by(Sort.Order.desc("ratingAvg"), Sort.Order.desc("ratingCount"), Sort.Order.desc("id"))),
        PRICE("price", "낮은 가격", Sort.by(Sort.Order.asc("minPrice"), Sort.Order.desc("id")));

        private final String param;
        private final String label;
        private final Sort sort;

        SortOption(String param, String label, Sort sort) {
            this.param = param;
            this.label = label;
            this.sort = sort;
        }

        public String getParam() {
            return param;
        }

        public String getLabel() {
            return label;
        }

        public Sort getSort() {
            return sort;
        }

        static SortOption from(String param) {
            for (SortOption option : values()) {
                if (option.param.equals(param)) {
                    return option;
                }
            }
            return POPULAR;
        }
    }

    public static MarketQuery from(String q, List<String> category, List<String> type, String minPrice, String maxPrice,
            List<String> os, List<String> tech, String sort, String page) {
        String text = q == null ? "" : q.strip();
        if (text.length() > MAX_QUERY_LENGTH) {
            text = text.substring(0, MAX_QUERY_LENGTH);
        }
        List<ProductCategory> categories = new ArrayList<>();
        for (String value : nonNull(category)) {
            for (ProductCategory candidate : ProductCategory.values()) {
                if (candidate.name().equals(value) && !categories.contains(candidate)) {
                    categories.add(candidate);
                }
            }
        }
        List<ProductType> types = new ArrayList<>();
        for (String value : nonNull(type)) {
            for (ProductType candidate : ProductType.values()) {
                if (candidate.name().equals(value) && !types.contains(candidate)) {
                    types.add(candidate);
                }
            }
        }
        List<String> systems = nonNull(os).stream().filter(ProductOptions.OPERATING_SYSTEMS::contains).distinct().toList();
        List<String> stacks = nonNull(tech).stream().map(String::strip).filter(v -> !v.isEmpty() && v.length() <= 50)
                .distinct().limit(10).toList();
        Long pageNumber = number(page);
        int safePage = pageNumber == null || pageNumber < 1 ? 1 : (int) Math.min(pageNumber, MAX_PAGE);
        return new MarketQuery(text.isEmpty() ? null : text, List.copyOf(categories), List.copyOf(types), number(minPrice),
                number(maxPrice), systems, stacks, SortOption.from(sort), safePage);
    }

    public static MarketQuery empty() {
        return from(null, null, null, null, null, null, null, null, null);
    }

    private static List<String> nonNull(List<String> values) {
        return values == null ? List.of() : values.stream().filter(v -> v != null).toList();
    }

    private static Long number(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            long parsed = Long.parseLong(value.strip());
            return parsed < 0 ? null : parsed;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public String url() {
        return url(page, null, null);
    }

    public String urlForPage(int targetPage) {
        return url(targetPage, null, null);
    }

    /** 조건 하나를 뺀 주소. 페이지는 처음으로 돌아간다. */
    public String urlWithout(String name, String value) {
        return url(1, name, value);
    }

    private String url(int targetPage, String dropName, String dropValue) {
        StringJoiner query = new StringJoiner("&");
        add(query, "q", q, dropName, dropValue);
        categories.forEach(c -> add(query, "category", c.name(), dropName, dropValue));
        types.forEach(t -> add(query, "type", t.name(), dropName, dropValue));
        add(query, "minPrice", minPrice == null ? null : minPrice.toString(), dropName, dropValue);
        add(query, "maxPrice", maxPrice == null ? null : maxPrice.toString(), dropName, dropValue);
        operatingSystems.forEach(os -> add(query, "os", os, dropName, dropValue));
        techStack.forEach(tech -> add(query, "tech", tech, dropName, dropValue));
        if (sort != SortOption.POPULAR) {
            add(query, "sort", sort.getParam(), null, null);
        }
        if (targetPage > 1) {
            add(query, "page", String.valueOf(targetPage), null, null);
        }
        return query.length() == 0 ? "/market" : "/market?" + query;
    }

    private static void add(StringJoiner query, String name, String value, String dropName, String dropValue) {
        if (value == null || (name.equals(dropName) && value.equals(dropValue))) {
            return;
        }
        query.add(name + "=" + URLEncoder.encode(value, StandardCharsets.UTF_8));
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/dto/ProductCard.java`**

```java
package kr.ac.mjc.codemarket.market.dto;

import java.math.BigDecimal;

/**
 * 상품 카드 한 장. 홈, 마켓, 상품 상세의 "함께 보면 좋은 상품"이 같이 쓴다.
 * thumbUrl이 없으면 thumbClass 배경에 카테고리 그림(icon)을 보여 준다. priceFrom이면 가격 뒤에 "~"를 붙인다.
 */
public record ProductCard(long id, String title, String typeLabel, boolean executable, String meta, String thumbUrl,
        String thumbClass, String icon, BigDecimal ratingAvg, int ratingCount, long minPrice, boolean priceFrom) {
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/dto/MarketPage.java`**

```java
package kr.ac.mjc.codemarket.market.dto;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;

/** 마켓 목록 화면에 필요한 값. 필터 선택지, 결과, 선택한 조건 태그, 페이지 링크를 담는다. */
public record MarketPage(MarketQuery query, List<ProductCard> products, long total, List<FacetOption> categories,
        List<FacetOption> types, List<FacetOption> operatingSystems, List<FacetOption> techStack, List<FacetOption> sorts,
        List<ActiveFilter> activeFilters, List<PageLink> pages, String previousUrl, String nextUrl) {

    /** 필터 선택지. icon은 홈의 카테고리 칸에서만 쓴다. */
    public record FacetOption(String value, String label, String icon, long count, boolean checked) {
    }

    public record ActiveFilter(String label, String removeUrl) {
    }

    public record PageLink(int number, String url, boolean active) {
    }

    public static MarketPage of(MarketQuery query, List<ProductCard> products, long total, int totalPages,
            Map<ProductCategory, Long> categoryCounts, List<String> popularTech) {
        List<FacetOption> categories = categoryOptions(categoryCounts, query.categories());
        List<FacetOption> types = new ArrayList<>();
        for (ProductType type : ProductType.values()) {
            types.add(new FacetOption(type.name(), ProductOptions.typeLabel(type), null, 0, query.types().contains(type)));
        }
        List<FacetOption> systems = ProductOptions.OPERATING_SYSTEMS.stream()
                .map(os -> new FacetOption(os, os, null, 0, query.operatingSystems().contains(os))).toList();
        Set<String> techValues = new LinkedHashSet<>(query.techStack());
        techValues.addAll(popularTech);
        List<FacetOption> tech = techValues.stream()
                .map(t -> new FacetOption(t, t, null, 0, query.techStack().contains(t))).toList();
        List<FacetOption> sorts = new ArrayList<>();
        for (MarketQuery.SortOption sort : MarketQuery.SortOption.values()) {
            sorts.add(new FacetOption(sort.getParam(), sort.getLabel(), null, 0, query.sort() == sort));
        }

        List<ActiveFilter> active = new ArrayList<>();
        if (query.q() != null) {
            active.add(new ActiveFilter("검색: " + query.q(), query.urlWithout("q", query.q())));
        }
        query.categories().forEach(c -> active.add(new ActiveFilter(c.getLabel(), query.urlWithout("category", c.name()))));
        query.types().forEach(t -> active.add(new ActiveFilter(ProductOptions.typeLabel(t), query.urlWithout("type", t.name()))));
        if (query.minPrice() != null) {
            active.add(new ActiveFilter("%,d원 이상".formatted(query.minPrice()), query.urlWithout("minPrice", query.minPrice().toString())));
        }
        if (query.maxPrice() != null) {
            active.add(new ActiveFilter("%,d원 이하".formatted(query.maxPrice()), query.urlWithout("maxPrice", query.maxPrice().toString())));
        }
        query.operatingSystems().forEach(os -> active.add(new ActiveFilter(os, query.urlWithout("os", os))));
        query.techStack().forEach(t -> active.add(new ActiveFilter(t, query.urlWithout("tech", t))));

        List<PageLink> pages = new ArrayList<>();
        int first = Math.max(1, Math.min(query.page() - 2, totalPages - 4));
        int last = Math.min(totalPages, first + 4);
        for (int number = first; number <= last; number++) {
            pages.add(new PageLink(number, query.urlForPage(number), number == query.page()));
        }
        String previous = query.page() > 1 && totalPages > 0 ? query.urlForPage(Math.min(query.page() - 1, totalPages)) : null;
        String next = query.page() < totalPages ? query.urlForPage(query.page() + 1) : null;
        return new MarketPage(query, products, total, categories, types, systems, tech, sorts, active, pages, previous, next);
    }

    /** 카테고리 8개와 공개 상품 수. 홈의 카테고리 칸도 이 값을 쓴다. */
    public static List<FacetOption> categoryOptions(Map<ProductCategory, Long> counts, List<ProductCategory> checked) {
        List<FacetOption> options = new ArrayList<>();
        for (ProductCategory category : ProductCategory.values()) {
            options.add(new FacetOption(category.name(), category.getLabel(), ProductOptions.categoryIcon(category),
                    counts.getOrDefault(category, 0L), checked.contains(category)));
        }
        return options;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/service/MarketQueryService.java`**

```java
package kr.ac.mjc.codemarket.market.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import kr.ac.mjc.codemarket.market.dto.MarketPage;
import kr.ac.mjc.codemarket.market.dto.MarketQuery;
import kr.ac.mjc.codemarket.market.dto.ProductCard;
import kr.ac.mjc.codemarket.market.dto.ProductOptions;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductSearch;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 공개 상품 목록. 홈과 마켓 화면이 쓴다. */
@Service
public class MarketQueryService {

    private static final int POPULAR_TECH = 10;

    private final ProductRepository products;
    private final ProductVersionRepository versions;
    private final LicenseTierRepository tiers;
    private final Clock clock;

    public MarketQueryService(ProductRepository products, ProductVersionRepository versions, LicenseTierRepository tiers, Clock clock) {
        this.products = products;
        this.versions = versions;
        this.tiers = tiers;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public MarketPage search(MarketQuery query) {
        Page<Product> page = products.findAll(ProductSearch.matching(query),
                PageRequest.of(query.page() - 1, MarketQuery.PAGE_SIZE, query.sort().getSort()));
        List<String> popularTech = products.countByTech(ProductStatus.PUBLISHED, PageRequest.of(0, POPULAR_TECH)).stream()
                .map(ProductRepository.TechCount::getTech).toList();
        return MarketPage.of(query, cards(page.getContent()), page.getTotalElements(), page.getTotalPages(), categoryCounts(), popularTech);
    }

    /** 홈의 카테고리 칸. */
    @Transactional(readOnly = true)
    public List<MarketPage.FacetOption> categories() {
        return MarketPage.categoryOptions(categoryCounts(), List.of());
    }

    /** 최근 7일 판매가 많은 공개 상품. */
    @Transactional(readOnly = true)
    public List<ProductCard> popularThisWeek(int limit) {
        LocalDateTime since = LocalDateTime.now(clock).minusDays(7);
        return cards(products.findPopularSince(List.of(OrderStatus.PAID, OrderStatus.CONFIRMED), since, PageRequest.of(0, limit)));
    }

    /** 카드에 필요한 최신 버전과 판매 중인 등급 수를 상품마다 한 번씩이 아니라 한 번에 읽는다. */
    @Transactional(readOnly = true)
    public List<ProductCard> cards(List<Product> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        List<Long> ids = list.stream().map(Product::getId).toList();
        Map<Long, String> latest = versions.findLatestByProductIds(ids).stream()
                .collect(Collectors.toMap(v -> v.getProduct().getId(), ProductVersion::getVersion));
        Map<Long, Long> tierCounts = tiers.countActiveByProductIds(ids).stream()
                .collect(Collectors.toMap(LicenseTierRepository.ProductTierCount::getProductId, LicenseTierRepository.ProductTierCount::getCount));
        return list.stream().map(product -> card(product, latest.get(product.getId()), tierCounts.getOrDefault(product.getId(), 0L))).toList();
    }

    private ProductCard card(Product product, String latestVersion, long activeTiers) {
        String meta = product.getSeller().getNickname() + (latestVersion == null ? "" : " · v" + latestVersion);
        String thumbUrl = product.getScreenshotFileIds().isEmpty() ? null : "/files/" + product.getScreenshotFileIds().getFirst();
        return new ProductCard(product.getId(), product.getTitle(), ProductOptions.typeLabel(product.getType()),
                product.getType() == ProductType.EXECUTABLE, meta, thumbUrl, "th-" + (product.getId() % 6 + 1),
                ProductOptions.categoryIcon(product.getCategory()), product.getRatingAvg(), product.getRatingCount(),
                product.getMinPrice(), activeTiers > 1);
    }

    private Map<ProductCategory, Long> categoryCounts() {
        Map<ProductCategory, Long> counts = new EnumMap<>(ProductCategory.class);
        products.countByCategory(ProductStatus.PUBLISHED).forEach(c -> counts.put(c.getCategory(), c.getCount()));
        return counts;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/controller/MarketController.java`**

```java
package kr.ac.mjc.codemarket.market.controller;

import java.util.List;
import kr.ac.mjc.codemarket.market.dto.MarketQuery;
import kr.ac.mjc.codemarket.market.service.MarketQueryService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class MarketController {

    private final MarketQueryService market;

    public MarketController(MarketQueryService market) {
        this.market = market;
    }

    /** 값은 문자열로 받아 MarketQuery가 걸러 낸다. 잘못된 주소도 오류 대신 빈 조건으로 보여 준다. */
    @GetMapping("/market")
    public String list(@RequestParam(required = false) String q,
            @RequestParam(required = false) List<String> category,
            @RequestParam(required = false) List<String> type,
            @RequestParam(required = false) String minPrice,
            @RequestParam(required = false) String maxPrice,
            @RequestParam(required = false) List<String> os,
            @RequestParam(required = false) List<String> tech,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String page,
            Model model) {
        MarketQuery query = MarketQuery.from(q, category, type, minPrice, maxPrice, os, tech, sort, page);
        model.addAttribute("market", market.search(query));
        return "market/list";
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/repository/SellerProfileRepository.java`**

```java
package kr.ac.mjc.codemarket.user.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SellerProfileRepository extends JpaRepository<SellerProfile, Long> {

    /** 판매자별 공개 상품 통계. ratingSum은 상품 평점 × 리뷰 수의 합이다. */
    interface SellerStats {
        Long getUserId();

        Number getProductCount();

        Number getSalesCount();

        Number getRatingSum();

        Number getRatingCount();
    }

    boolean existsByUserId(Long userId);

    Optional<SellerProfile> findByUserId(Long userId);

    List<SellerProfile> findByUserIdIn(Collection<Long> userIds);

    /** 외주를 받는 활동 중인 판매자를 공개 상품 판매 수 순으로. 탈퇴한 판매자는 외주를 받지 않고 상태도 WITHDRAWN이라 빠진다. */
    @Query("""
            select u.id as userId, count(p.id) as productCount, coalesce(sum(p.salesCount), 0) as salesCount,
                   coalesce(sum(p.ratingAvg * p.ratingCount), 0) as ratingSum, coalesce(sum(p.ratingCount), 0) as ratingCount
            from SellerProfile sp join sp.user u
            left join Product p on p.seller = u and p.status = kr.ac.mjc.codemarket.market.model.ProductStatus.PUBLISHED
            where sp.outsourcingAvailable = true and u.status = kr.ac.mjc.codemarket.user.model.UserStatus.ACTIVE
            group by u.id
            order by coalesce(sum(p.salesCount), 0) desc, u.id asc
            """)
    List<SellerStats> findPopularOutsourcingSellers(Pageable pageable);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/dto/SellerCard.java`**

```java
package kr.ac.mjc.codemarket.user.dto;

import java.math.BigDecimal;
import java.util.List;

/** 홈의 "외주 가능한 인기 제작자" 카드. ratingAvg는 리뷰가 없으면 null이다. */
public record SellerCard(long userId, String nickname, String initial, String headline, List<String> techStack,
        long productCount, long salesCount, BigDecimal ratingAvg) {

    /** 이모지처럼 두 글자로 저장되는 문자도 깨지지 않게 첫 글자를 자른다. */
    public static String initialOf(String nickname) {
        if (nickname == null || nickname.isEmpty()) {
            return "?";
        }
        return new String(Character.toChars(nickname.codePointAt(0)));
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/service/SellerQueryService.java`**

```java
package kr.ac.mjc.codemarket.user.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository.SellerStats;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SellerQueryService {

    private final SellerProfileRepository sellers;

    public SellerQueryService(SellerProfileRepository sellers) {
        this.sellers = sellers;
    }

    /** 외주를 받는 인기 판매자. 홈 화면에 쓴다. */
    @Transactional(readOnly = true)
    public List<SellerCard> popular(int limit) {
        List<SellerStats> stats = sellers.findPopularOutsourcingSellers(PageRequest.of(0, limit));
        if (stats.isEmpty()) {
            return List.of();
        }
        Map<Long, SellerProfile> profiles = sellers.findByUserIdIn(stats.stream().map(SellerStats::getUserId).toList()).stream()
                .collect(Collectors.toMap(p -> p.getUser().getId(), Function.identity()));
        return stats.stream().map(s -> card(profiles.get(s.getUserId()), s)).toList();
    }

    private SellerCard card(SellerProfile profile, SellerStats stats) {
        long ratingCount = stats.getRatingCount().longValue();
        BigDecimal ratingAvg = ratingCount == 0 ? null
                : new BigDecimal(stats.getRatingSum().toString()).divide(BigDecimal.valueOf(ratingCount), 1, RoundingMode.HALF_UP);
        String nickname = profile.getUser().getNickname();
        return new SellerCard(profile.getUser().getId(), nickname, SellerCard.initialOf(nickname), profile.getHeadline(),
                List.copyOf(profile.getTechStack()), stats.getProductCount().longValue(), stats.getSalesCount().longValue(), ratingAvg);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/web/HomeController.java`**

```java
package kr.ac.mjc.codemarket.common.web;

import kr.ac.mjc.codemarket.market.service.MarketQueryService;
import kr.ac.mjc.codemarket.user.service.SellerQueryService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    private final MarketQueryService market;
    private final SellerQueryService sellers;

    public HomeController(MarketQueryService market, SellerQueryService sellers) {
        this.market = market;
        this.sellers = sellers;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("categories", market.categories());
        model.addAttribute("popularProducts", market.popularThisWeek(4));
        model.addAttribute("popularSellers", sellers.popular(3));
        return "home/index";
    }
}
```

**`codemarket/src/main/resources/templates/market/fragments.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<body>

<!-- 상품 카드. card는 ProductCard. 홈, 마켓, 상품 상세가 같이 쓴다. -->
<a th:fragment="productCard(card)" th:href="@{/products/{id}(id=${card.id})}" class="card card-hover product-card">
  <div class="product-thumb" th:classappend="${card.thumbUrl == null} ? ${card.thumbClass}">
    <img th:if="${card.thumbUrl != null}" th:src="@{${card.thumbUrl}}" alt="" loading="lazy"
         style="position:absolute;inset:0;width:100%;height:100%;object-fit:cover">
    <span class="badge" th:classappend="${card.executable} ? 'badge-exe' : 'badge-src'" th:text="${card.typeLabel}" style="z-index:1">실행파일</span>
    <th:block th:if="${card.thumbUrl == null}" th:text="${card.icon}">📊</th:block>
  </div>
  <div class="product-info">
    <div class="product-title" th:text="${card.title}">ExcelBot Pro</div>
    <div class="product-meta" th:text="${card.meta}">박지훈 · v2.3.1</div>
    <div class="product-foot">
      <span class="rating" th:if="${card.ratingCount > 0}">★ <th:block th:text="${#numbers.formatDecimal(card.ratingAvg, 1, 1)}">4.8</th:block>
        <span th:text="'(' + ${card.ratingCount} + ')'">(312)</span></span>
      <span class="rating" th:if="${card.ratingCount == 0}"><span>리뷰 없음</span></span>
      <span class="price" th:text="'₩' + ${#numbers.formatInteger(card.minPrice, 1, 'COMMA')} + (${card.priceFrom} ? '~' : '')">₩29,000</span>
    </div>
  </div>
</a>

</body>
</html>
```

**`codemarket/src/main/resources/templates/market/list.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head('마켓', '/css/market.css')}"></head>
<body>
<header th:replace="~{layout/fragments :: gnb('market')}"></header>

<main class="container page">
  <h1 class="page-title">마켓</h1>
  <p class="page-desc">검증된 개발자의 실행 프로그램과 소스코드를 만나보세요.</p>

  <div class="layout-sidebar">
    <aside class="sticky market-filters" aria-label="필터">
      <form id="market-filters" th:action="@{/market}" method="get">
        <input th:if="${market.query.q != null}" type="hidden" name="q" th:value="${market.query.q}">
        <input type="hidden" name="sort" th:value="${market.query.sort.param}">
        <div class="row-between mb-16"><b>필터</b><a th:href="@{/market}" class="small muted">초기화</a></div>

        <div class="filter-group">
          <h4>카테고리</h4>
          <label class="checkbox" th:each="c : ${market.categories}">
            <input type="checkbox" name="category" th:value="${c.value}" th:checked="${c.checked}">
            <span th:text="${c.label}">업무 자동화</span>
            <span class="subtle" th:text="${#numbers.formatInteger(c.count, 1, 'COMMA')}">1,204</span>
          </label>
        </div>

        <div class="filter-group">
          <h4>상품 유형</h4>
          <label class="checkbox" th:each="t : ${market.types}">
            <input type="checkbox" name="type" th:value="${t.value}" th:checked="${t.checked}">
            <span class="badge" th:classappend="${t.value == 'EXECUTABLE'} ? 'badge-exe' : 'badge-src'" th:text="${t.label}">실행파일</span>
          </label>
        </div>

        <div class="filter-group">
          <h4>가격</h4>
          <div class="price-range">
            <input class="input" type="number" min="0" step="1000" name="minPrice" th:value="${market.query.minPrice}" placeholder="최소" aria-label="최소 가격">
            <span class="subtle">~</span>
            <input class="input" type="number" min="0" step="1000" name="maxPrice" th:value="${market.query.maxPrice}" placeholder="최대" aria-label="최대 가격">
          </div>
          <div class="row wrap mt-8">
            <button type="button" class="chip small-chip" data-max-price="30000">3만원 이하</button>
            <button type="button" class="chip small-chip" data-max-price="100000">10만원 이하</button>
            <button type="submit" class="chip small-chip">적용</button>
          </div>
        </div>

        <div class="filter-group">
          <h4>지원 OS</h4>
          <div class="row wrap">
            <label class="chip check-chip" th:each="o : ${market.operatingSystems}" th:classappend="${o.checked} ? 'active'">
              <input type="checkbox" name="os" th:value="${o.value}" th:checked="${o.checked}"><span th:text="${o.label}">Windows</span>
            </label>
          </div>
        </div>

        <div class="filter-group" style="border-bottom:0">
          <h4>기술 스택</h4>
          <div class="row wrap">
            <label class="chip check-chip" th:each="t : ${market.techStack}" th:classappend="${t.checked} ? 'active'">
              <input type="checkbox" name="tech" th:value="${t.value}" th:checked="${t.checked}"><span th:text="${t.label}">Python</span>
            </label>
            <span th:if="${#lists.isEmpty(market.techStack)}" class="small subtle">아직 등록된 기술 스택이 없습니다.</span>
          </div>
        </div>
      </form>
    </aside>

    <section>
      <div class="row-between wrap mb-16">
        <div class="row wrap small">
          <button type="button" class="btn btn-outline btn-sm market-filter-toggle" data-filter-toggle>필터</button>
          <span class="muted">검색 결과 <b style="color:var(--text)" th:text="${#numbers.formatInteger(market.total, 1, 'COMMA')}">1,204</b>개</span>
          <a class="tag" th:each="f : ${market.activeFilters}" th:href="@{${f.removeUrl}}" th:text="${f.label} + ' ✕'">업무 자동화 ✕</a>
        </div>
        <div class="seg" role="group" aria-label="정렬">
          <button type="button" th:each="s : ${market.sorts}" th:data-sort="${s.value}" th:classappend="${s.checked} ? 'active'" th:text="${s.label}">인기순</button>
        </div>
      </div>

      <div class="grid grid-3" th:if="${!#lists.isEmpty(market.products)}">
        <th:block th:each="card : ${market.products}"><a th:replace="~{market/fragments :: productCard(${card})}"></a></th:block>
      </div>
      <div class="card card-pad" th:if="${#lists.isEmpty(market.products)}" style="text-align:center">
        <p class="bold mb-8">조건에 맞는 상품이 없습니다.</p>
        <p class="small muted">필터를 줄이거나 다른 검색어로 찾아 보세요.</p>
      </div>

      <div class="alert alert-ai mt-24">
        <span>✦</span>
        <div>원하는 프로그램이 없나요? <b>AI 견적</b>으로 직접 만들 때의 예상 비용을 알아보세요. <a th:href="@{/ai/estimate}" class="bold" style="text-decoration:underline">견적 받기 →</a></div>
      </div>

      <nav class="pagination" aria-label="페이지" th:if="${!#lists.isEmpty(market.pages)}">
        <a th:if="${market.previousUrl != null}" th:href="@{${market.previousUrl}}" aria-label="이전 페이지">‹</a>
        <a th:each="p : ${market.pages}" th:href="@{${p.url}}" th:classappend="${p.active} ? 'active'" th:text="${p.number}">1</a>
        <a th:if="${market.nextUrl != null}" th:href="@{${market.nextUrl}}" aria-label="다음 페이지">›</a>
      </nav>
    </section>
  </div>
</main>

<footer th:replace="~{layout/fragments :: footer}"></footer>
<script th:src="@{/js/market.js}"></script>
</body>
</html>
```

**`codemarket/src/main/resources/templates/home/index.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head('홈', null)}"></head>
<body>
<header th:replace="~{layout/fragments :: gnb('home')}"></header>
<main>
  <section class="hero">
    <div class="container">
      <span class="badge badge-primary mb-16">🔒 구매 확정 전까지 대금 보관</span>
      <h1>필요한 소프트웨어,<br>사거나 맡기거나.</h1>
      <p>검증된 개발자의 프로그램을 바로 구매하고, 없으면 안전하게 외주를 맡기세요.</p>
      <form class="hero-search" th:action="@{/market}" method="get" role="search">
        <input type="search" name="q" placeholder="예: 엑셀 자동화, 쇼핑몰 템플릿, 예약 관리" aria-label="소프트웨어 검색">
        <button class="btn btn-primary btn-lg">검색</button>
      </form>
      <div class="row wrap mt-16 small muted">
        인기 검색어:
        <a th:href="@{/market(q='엑셀')}" class="tag">엑셀</a>
        <a th:href="@{/market(q='쇼핑몰')}" class="tag">쇼핑몰</a>
        <a th:href="@{/market(q='봇')}" class="tag">봇</a>
        <a th:href="@{/market(q='POS')}" class="tag">POS</a>
      </div>
    </div>
  </section>

  <div class="container page">
    <section class="section">
      <div class="cat-grid">
        <a th:each="c : ${categories}" th:href="@{/market(category=${c.value})}" class="cat">
          <span class="cat-icon" th:text="${c.icon}">⚙️</span><span th:text="${c.label}">업무 자동화</span>
        </a>
      </div>
    </section>

    <section class="section">
      <div class="section-head">
        <h2>이번 주 인기 소프트웨어</h2>
        <a th:href="@{/market}">전체 보기 →</a>
      </div>
      <div class="grid grid-4" th:if="${!#lists.isEmpty(popularProducts)}">
        <th:block th:each="card : ${popularProducts}"><a th:replace="~{market/fragments :: productCard(${card})}"></a></th:block>
      </div>
      <div class="card card-pad muted" th:if="${#lists.isEmpty(popularProducts)}">아직 공개된 상품이 없습니다.</div>
    </section>

    <section class="section">
      <div class="ai-banner">
        <div>
          <span class="badge badge-ai mb-8">✦ AI 견적</span>
          <h2 style="font-size:22px;margin-bottom:6px">개발을 몰라도, 얼마 드는지 바로 알 수 있어요</h2>
          <p class="muted">만들고 싶은 프로그램을 설명하면 예상 금액·기간과 비슷한 상품, 맞는 제작자를 추천해 드려요.</p>
        </div>
        <a th:href="@{/ai/estimate}" class="btn btn-ai btn-lg">무료로 견적 받기 →</a>
      </div>
    </section>

    <section class="section">
      <div class="section-head">
        <h2>외주 가능한 인기 제작자</h2>
        <a th:href="@{/creators}">제작자 찾기 →</a>
      </div>
      <div class="grid grid-3" th:if="${!#lists.isEmpty(popularSellers)}">
        <a th:each="s : ${popularSellers}" th:href="@{/creators/{id}(id=${s.userId})}" class="card card-hover creator-card">
          <div class="row">
            <span class="avatar" th:text="${s.initial}">박</span>
            <div><div class="bold" th:text="${s.nickname}">박지훈</div><div class="small muted" th:text="${s.headline}">업무 자동화 · 데스크톱 앱</div></div>
          </div>
          <div class="row wrap"><span class="tag" th:each="tech : ${s.techStack}" th:text="${tech}">Python</span></div>
          <div class="stat-row">
            <span th:if="${s.ratingAvg != null}">★ <b th:text="${s.ratingAvg}">4.9</b></span>
            <span>상품 <b th:text="${s.productCount}">6</b>개</span>
            <span>판매 <b th:text="${#numbers.formatInteger(s.salesCount, 1, 'COMMA')}">2,140</b>건</span>
          </div>
          <div class="row-between"><span class="badge badge-success">● 외주 가능</span></div>
        </a>
      </div>
      <div class="card card-pad muted" th:if="${#lists.isEmpty(popularSellers)}">외주를 받는 제작자가 아직 없습니다.</div>
    </section>

    <section class="section">
      <div class="section-head"><h2>안전한 외주, 이렇게 진행돼요</h2><a th:href="@{/outsourcing}">외주 요청하기 →</a></div>
      <div class="grid grid-4">
        <div class="card card-pad"><div class="badge badge-primary mb-8">STEP 1</div><div class="bold mb-8">요청 &amp; 채팅</div><p class="small muted">원하는 제작자에게 직접 요청하거나 공개 요청으로 제안을 받아요.</p></div>
        <div class="card card-pad"><div class="badge badge-primary mb-8">STEP 2</div><div class="bold mb-8">견적 카드 수락</div><p class="small muted">금액과 단계별 일정이 담긴 견적을 수락하면 계약서가 만들어져요.</p></div>
        <div class="card card-pad"><div class="badge badge-primary mb-8">STEP 3</div><div class="bold mb-8">대금 예치</div><p class="small muted">대금은 플랫폼에 보관되고, 제작자는 안심하고 작업해요.</p></div>
        <div class="card card-pad"><div class="badge badge-primary mb-8">STEP 4</div><div class="bold mb-8">단계별 승인</div><p class="small muted">단계마다 결과물을 확인하고 승인한 만큼만 제작자에게 지급돼요.</p></div>
      </div>
    </section>
  </div>
</main>
<footer th:replace="~{layout/fragments :: footer}"></footer>
</body>
</html>
```

**`codemarket/src/main/resources/static/css/market.css`**

```css
/* 마켓 목록(M01)의 필터. 시안 market.html의 <style>을 옮겼다. */
.filter-group { padding: 16px 0; border-bottom: 1px solid var(--border); }
.filter-group:first-child { padding-top: 0; }
.filter-group h4 { font-size: 14px; margin-bottom: 10px; }
.filter-group .checkbox { margin-bottom: 6px; color: var(--text-2); }
.filter-group .checkbox .subtle { margin-left: auto; font-size: 12px; }
.price-range { display: grid; grid-template-columns: 1fr auto 1fr; gap: 6px; align-items: center; }
.price-range .input { height: 36px; }
.small-chip { height: 28px; font-size: 12px; }
.check-chip { height: 30px; }
/* 칩 모양의 체크박스. 상자는 숨기고 칩 색으로 선택 여부를 보여 준다. */
.check-chip input { position: absolute; opacity: 0; width: 1px; height: 1px; pointer-events: none; }
.check-chip:focus-within { outline: 2px solid var(--primary); outline-offset: 2px; }
.market-filter-toggle { display: none; }

@media (max-width: 960px) {
  .market-filter-toggle { display: inline-flex; }
  .market-filters { display: none; position: static; }
  .market-filters.open { display: block; }
}
```

**`codemarket/src/main/resources/static/js/market.js`**

```javascript
/* 마켓 목록(M01). 필터를 바꾸면 바로 다시 검색한다. 조회만 하므로 api.js를 쓰지 않고 GET 폼을 보낸다. */
document.addEventListener("DOMContentLoaded", () => {
  const form = document.getElementById("market-filters");
  if (!form) return;

  // 빈 가격 칸은 주소에 남기지 않는다.
  const send = () => {
    form.querySelectorAll('input[type="number"]').forEach((input) => { input.disabled = input.value === ""; });
    form.submit();
  };

  form.querySelectorAll('input[type="checkbox"]').forEach((box) => box.addEventListener("change", send));
  form.addEventListener("submit", (e) => { e.preventDefault(); send(); });

  document.querySelectorAll("[data-max-price]").forEach((chip) => chip.addEventListener("click", () => {
    form.elements.minPrice.value = "";
    form.elements.maxPrice.value = chip.dataset.maxPrice;
    send();
  }));

  document.querySelectorAll("[data-sort]").forEach((button) => button.addEventListener("click", () => {
    form.elements.sort.value = button.dataset.sort;
    send();
  }));

  document.querySelector("[data-filter-toggle]")?.addEventListener("click", () => {
    form.closest(".market-filters").classList.toggle("open");
  });
});
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*MarketQueryTest' --tests '*MarketPageTest' --tests '*HomePageTest' --tests '*AuthPagesTest'`

Expected: `BUILD SUCCESSFUL`, 28개 통과(기존 `AuthPagesTest` 8개 포함)

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 304개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 마켓 목록과 홈 화면 추가"
```


---

### Task 4: 내 상품 목록(P04)과 상품 등록·수정 화면(P02)

P04는 판매자 본인의 상품을 상태 탭(전체, 임시 저장, 심사 중, 공개, 숨김, 반려)으로 보여 주고, 상태별 버튼(수정, 새 버전, 심사 요청, 숨기기, 다시 공개)을 단다. 반려 사유를 보이고, 심사 중이면 수정할 수 없다고 알린다.

P02는 시안(`design/seller-product-edit.html`)을 옮긴다. 악성코드 검사 안내와 "해결된 이슈" 칸(이슈 단계)은 뺐다. 새 상품 화면은 유형을 고를 수 있어 두 유형의 등급 줄을 다 그리고 스크립트가 하나만 보인다. 실행파일은 라이선스 키 1대·3대·무제한, 소스코드는 개인용·상업용·확장이다. 새 상품의 "임시 저장"과 "심사 요청"은 상품 저장 → 첫 버전 파일 업로드 → (심사 요청이면) 제출을 차례로 하고, 중간에 실패해도 다시 누르면 이미 만든 상품을 수정한다(`history.replaceState`로 주소도 수정 화면으로 바꾼다). 수정 화면에서는 새 버전을 따로 "이 버전 올리기"로 올린다. 공개 상품을 수정하고 버전을 한 번에 올리면 첫 요청 뒤 심사 중이 되어 두 번째가 409가 되기 때문이다.

스크린샷 5MB, 상품 파일 500MB는 스크립트가 올리기 전에 확인한다(T6 리뷰). 큰 파일을 올린 뒤 버전 등록이 실패해도 같은 파일은 다시 올리지 않는다. 미리보기 카드와 등록 체크리스트는 입력에 맞춰 바뀐다.

**Files:**
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/dto/SellerProductPage.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/dto/ProductForm.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/service/SellerProductQueryService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/controller/SellerProductController.java`
- Create: `codemarket/src/main/resources/templates/market/seller-products.html`
- Create: `codemarket/src/main/resources/templates/market/product-form.html`
- Create: `codemarket/src/main/resources/static/css/product-form.css`
- Create: `codemarket/src/main/resources/static/js/seller-product.js`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/market/SellerProductPagesTest.java`

**Interfaces:**
- Consumes: Task 2의 상품 API와 `ProductOptions`(`tiersFor`, `TierOption`, `tierLabel`, `tierDescription`, `typeLabel`, `statusLabel`, `OPERATING_SYSTEMS`), `ProductRepository.findBySellerIdAndStatusIn`, `ProductVersionRepository.findByProductIdOrderByIdDesc`, `LicenseTierRepository.findByProductId`, `AppProperties.fee().market()`, `layout/fragments :: sellerNav('products')`, `POST /api/files`(`SCREENSHOT`, `PRODUCT`)
- Produces: `SellerProductPage(String status, List<StatusTab> tabs, List<Row> rows)`, `ProductForm`(+ `Screenshot`, `Choice`, `TierGroup`, `TierRow`, `VersionRow`)
- Produces: `SellerProductQueryService.list(long sellerId, String status) → SellerProductPage`, `newForm() → ProductForm`, `editForm(long productId, long sellerId) → ProductForm`(남의 상품은 404)
- Produces: `GET /seller/products[?status=DRAFT]`, `GET /seller/products/new`, `GET /seller/products/{id}/edit`, `static/js/seller-product.js`, `static/css/product-form.css`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/market/SellerProductPagesTest.java`**

```java
package kr.ac.mjc.codemarket.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;
import kr.ac.mjc.codemarket.market.dto.SellerProductPage;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

class SellerProductPagesTest extends IntegrationTestBase {

    @Autowired
    private ProductRepository products;
    @Autowired
    private LicenseTierRepository tiers;

    private User seller;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
    }

    private ResultActions open(String path, User as) throws Exception {
        return mvc.perform(get(path).with(user(testUsers.principal(as))));
    }

    private Product draft(User owner, String title) {
        Product product = new Product(owner, ProductType.SOURCE, ProductCategory.AUTOMATION, title, "요약", "설명");
        product.updateMinPrice(10_000);
        return products.save(product);
    }

    private SellerProductPage list(String path) throws Exception {
        return (SellerProductPage) open(path, seller).andExpect(status().isOk()).andReturn().getModelAndView().getModel().get("page");
    }

    @Test
    void buyerCannotOpenSellerPages() throws Exception {
        User buyer = testUsers.create("buyer@example.com", "구매자");
        open("/seller/products", buyer).andExpect(status().isForbidden());
        open("/seller/products/new", buyer).andExpect(status().isForbidden());
    }

    @Test
    void listShowsOnlyMyProductsWithActionsPerStatus() throws Exception {
        Product draft = draft(seller, "임시 상품");
        Product published = testProducts.published(seller, "공개 상품", 29_000);
        Product rejected = draft(seller, "반려 상품");
        rejected.submit(false, LocalDateTime.now(clock));
        rejected.reject("설명이 부족합니다.");
        products.save(rejected);
        testProducts.published(testUsers.createSeller("other@example.com", "다른판매자"), "남의 상품", 10_000);

        SellerProductPage page = list("/seller/products");
        assertThat(page.rows()).extracting(SellerProductPage.Row::title).containsExactly("반려 상품", "공개 상품", "임시 상품");
        assertThat(page.tabs().getFirst().count()).isEqualTo(3);

        open("/seller/products", seller)
                .andExpect(content().string(allOf(
                        containsString("반려 사유: 설명이 부족합니다."),
                        containsString("data-product-id=\"" + draft.getId() + "\""),
                        containsString("data-product-action=\"submit\""),
                        containsString("data-product-action=\"hide\""),
                        containsString("href=\"/seller/products/" + published.getId() + "/edit#version\""),
                        containsString("/js/seller-product.js"),
                        not(containsString("남의 상품")))));
    }

    @Test
    void statusTabFiltersRows() throws Exception {
        draft(seller, "임시 상품");
        testProducts.published(seller, "공개 상품", 29_000);

        SellerProductPage page = list("/seller/products?status=DRAFT");
        assertThat(page.rows()).extracting(SellerProductPage.Row::title).containsExactly("임시 상품");
        assertThat(page.tabs()).filteredOn(SellerProductPage.StatusTab::active).extracting(SellerProductPage.StatusTab::value).containsExactly("DRAFT");
        assertThat(list("/seller/products?status=WRONG").rows()).hasSize(2);
    }

    @Test
    void emptyListInvitesFirstProduct() throws Exception {
        open("/seller/products", seller)
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(containsString("아직 등록한 상품이 없습니다."), containsString("href=\"/seller/products/new\""))));
    }

    @Test
    void newFormOffersBothTypesAndTheirTiers() throws Exception {
        open("/seller/products/new", seller)
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"product-form\""),
                        containsString("name=\"type\" value=\"EXECUTABLE\" checked"),
                        containsString("data-tier-group=\"EXECUTABLE\""),
                        containsString("data-tier-group=\"SOURCE\" hidden"),
                        containsString("라이선스 키 · 3대"),
                        containsString("data-device-limit=\"3\""),
                        containsString("상업용"),
                        containsString("value=\"Android\""),
                        containsString("판매 수수료 <span>15</span>%"),
                        containsString("data-action=\"submit\""),
                        not(containsString("data-action=\"upload-version\"")))));
    }

    @Test
    void editFormShowsSavedValues() throws Exception {
        long imageId = testProducts.image(seller).getId();
        Product product = testProducts.published(seller, ProductType.EXECUTABLE, ProductCategory.UTILITY, "ExcelBot Pro", 29_000,
                p -> p.updateDetails(ProductCategory.UTILITY, "ExcelBot Pro", "엑셀 자동화", "## 기능", "https://example.com/demo",
                        List.of(imageId), List.of("Windows"), List.of("C#", ".NET")));
        LicenseTier three = testProducts.tier(product, LicenseTierType.KEY, 59_000, 3);
        three.deactivate();
        tiers.save(three);

        open("/seller/products/" + product.getId() + "/edit", seller)
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("value=\"ExcelBot Pro\""),
                        containsString("value=\"https://example.com/demo\""),
                        containsString("data-file-id=\"" + imageId + "\""),
                        containsString("type=\"hidden\" name=\"type\" value=\"EXECUTABLE\""),
                        containsString("value=\"59000\""),
                        containsString("data-tech=\".NET\""),
                        containsString("v1.0.0"),
                        containsString("data-action=\"upload-version\""),
                        containsString("저장하고 다시 심사 받기"),
                        not(containsString("data-tier-group=\"SOURCE\"")))));
    }

    @Test
    void othersProductEditIsNotFound() throws Exception {
        Product product = testProducts.published(testUsers.createSeller("other@example.com", "다른판매자"), "남의 상품", 10_000);
        open("/seller/products/" + product.getId() + "/edit", seller).andExpect(status().isNotFound());
        open("/seller/products/999999/edit", seller).andExpect(status().isNotFound());
    }

    @Test
    void productInReviewIsReadOnly() throws Exception {
        Product product = draft(seller, "심사 상품");
        product.submit(false, LocalDateTime.now(clock));
        products.save(product);

        open("/seller/products/" + product.getId() + "/edit", seller)
                .andExpect(content().string(allOf(
                        containsString("심사 중입니다."),
                        containsString("<fieldset class=\"plain-fieldset\" disabled=\"disabled\">"),
                        not(containsString("data-action=\"save\"")))));
    }

    @Test
    void rejectedFormShowsReason() throws Exception {
        Product product = draft(seller, "반려 상품");
        product.submit(false, LocalDateTime.now(clock));
        product.reject("스크린샷이 흐립니다.");
        products.save(product);

        open("/seller/products/" + product.getId() + "/edit", seller)
                .andExpect(content().string(allOf(containsString("스크린샷이 흐립니다."), containsString("data-action=\"submit\""))));
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*SellerProductPagesTest'`

Expected: FAIL. 컴파일 오류 `cannot find symbol`. `SellerProductPage`가 아직 없다.

- [ ] **Step 3: 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/dto/SellerProductPage.java`**

```java
package kr.ac.mjc.codemarket.market.dto;

import java.util.List;

/** 내 상품 목록(P04). status는 선택한 상태 필터이고, 비어 있으면 전체다. */
public record SellerProductPage(String status, List<StatusTab> tabs, List<Row> rows) {

    public record StatusTab(String value, String label, long count, boolean active) {
    }

    /** 상품 한 줄. 버튼 표시 여부를 서버에서 정한다. */
    public record Row(long id, String title, String typeLabel, boolean executable, long minPrice, int salesCount, String status,
            String statusLabel, String rejectReason, boolean editable, boolean submittable, boolean hideable, boolean publishable) {
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/dto/ProductForm.java`**

```java
package kr.ac.mjc.codemarket.market.dto;

import java.util.List;

/**
 * 상품 등록·수정 화면(P02). id가 null이면 새 상품이다.
 * 새 상품은 유형을 고를 수 있어 두 유형의 라이선스 줄을 모두 그리고, 수정할 때는 자기 유형만 그린다.
 */
public record ProductForm(Long id, String status, String statusLabel, String rejectReason, boolean editable, String type,
        String category, String title, String summary, String description, String demoUrl, List<Screenshot> screenshots,
        List<Choice> categories, List<Choice> operatingSystems, List<String> techStack, List<TierGroup> tierGroups,
        List<VersionRow> versions, String feePercent) {

    public record Screenshot(long id, String url) {
    }

    public record Choice(String value, String label, boolean selected) {
    }

    public record TierGroup(String type, String typeLabel, boolean visible, List<TierRow> rows) {
    }

    /** deviceLimit이 null이면 무제한(라이선스 키) 또는 기기 수가 없는 등급이다. */
    public record TierRow(String tier, Integer deviceLimit, String label, String description, boolean checked, Long price) {
    }

    public record VersionRow(String version, String date, String changelog, String fileName) {
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/service/SellerProductQueryService.java`**

```java
package kr.ac.mjc.codemarket.market.service;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.market.dto.ProductForm;
import kr.ac.mjc.codemarket.market.dto.ProductForm.Choice;
import kr.ac.mjc.codemarket.market.dto.ProductForm.Screenshot;
import kr.ac.mjc.codemarket.market.dto.ProductForm.TierGroup;
import kr.ac.mjc.codemarket.market.dto.ProductForm.TierRow;
import kr.ac.mjc.codemarket.market.dto.ProductForm.VersionRow;
import kr.ac.mjc.codemarket.market.dto.ProductOptions;
import kr.ac.mjc.codemarket.market.dto.SellerProductPage;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 판매자 화면(P04, P02)에 보여 줄 값. 판매자 본인의 상품만 읽는다. */
@Service
public class SellerProductQueryService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final ProductRepository products;
    private final LicenseTierRepository tiers;
    private final ProductVersionRepository versions;
    private final AppProperties properties;

    public SellerProductQueryService(ProductRepository products, LicenseTierRepository tiers, ProductVersionRepository versions,
            AppProperties properties) {
        this.products = products;
        this.tiers = tiers;
        this.versions = versions;
        this.properties = properties;
    }

    @Transactional(readOnly = true)
    public SellerProductPage list(long sellerId, String status) {
        ProductStatus filter = parseStatus(status);
        List<Product> mine = new ArrayList<>(products.findBySellerIdAndStatusIn(sellerId, EnumSet.allOf(ProductStatus.class)));
        mine.sort(Comparator.comparing(Product::getId).reversed());

        List<SellerProductPage.StatusTab> tabs = new ArrayList<>();
        tabs.add(new SellerProductPage.StatusTab("", "전체", mine.size(), filter == null));
        for (ProductStatus value : ProductStatus.values()) {
            long count = mine.stream().filter(p -> p.getStatus() == value).count();
            tabs.add(new SellerProductPage.StatusTab(value.name(), ProductOptions.statusLabel(value), count, value == filter));
        }
        List<SellerProductPage.Row> rows = mine.stream()
                .filter(p -> filter == null || p.getStatus() == filter)
                .map(this::row)
                .toList();
        return new SellerProductPage(filter == null ? "" : filter.name(), tabs, rows);
    }

    private SellerProductPage.Row row(Product p) {
        ProductStatus status = p.getStatus();
        return new SellerProductPage.Row(p.getId(), p.getTitle(), ProductOptions.typeLabel(p.getType()), p.getType() == ProductType.EXECUTABLE,
                p.getMinPrice(), p.getSalesCount(), status.name(), ProductOptions.statusLabel(status), p.getRejectReason(),
                status != ProductStatus.IN_REVIEW, status == ProductStatus.DRAFT, status == ProductStatus.PUBLISHED, status == ProductStatus.HIDDEN);
    }

    /** 새 상품 화면. 실행파일이 기본이다. */
    public ProductForm newForm() {
        List<TierGroup> groups = new ArrayList<>();
        for (ProductType type : ProductType.values()) {
            groups.add(tierGroup(type, List.of(), type == ProductType.EXECUTABLE));
        }
        return new ProductForm(null, null, null, null, true, ProductType.EXECUTABLE.name(), ProductCategory.AUTOMATION.name(),
                "", "", "", "", List.of(), categories(ProductCategory.AUTOMATION), operatingSystems(List.of()), List.of(), groups,
                List.of(), feePercent());
    }

    @Transactional(readOnly = true)
    public ProductForm editForm(long productId, long sellerId) {
        Product product = products.findById(productId)
                .filter(p -> p.isOwnedBy(sellerId))
                .orElseThrow(() -> BusinessException.notFound("상품을 찾을 수 없습니다."));
        List<Screenshot> shots = product.getScreenshotFileIds().stream().map(id -> new Screenshot(id, "/files/" + id)).toList();
        List<VersionRow> versionRows = versions.findByProductIdOrderByIdDesc(productId).stream()
                .map(v -> new VersionRow(v.getVersion(), v.getCreatedAt().format(DATE), v.getChangelog(), v.getFile().getOriginalName()))
                .toList();
        ProductStatus status = product.getStatus();
        return new ProductForm(product.getId(), status.name(), ProductOptions.statusLabel(status), product.getRejectReason(),
                status != ProductStatus.IN_REVIEW, product.getType().name(), product.getCategory().name(), product.getTitle(),
                product.getSummary(), product.getDescription(), product.getDemoUrl() == null ? "" : product.getDemoUrl(), shots,
                categories(product.getCategory()), operatingSystems(product.getOperatingSystems()), List.copyOf(product.getTechStack()),
                List.of(tierGroup(product.getType(), tiers.findByProductId(productId), true)), versionRows, feePercent());
    }

    /** 고를 수 있는 등급과 이미 있는 등급을 합친다. 화면에 없는 기기 수로 만든 등급도 빠뜨리지 않는다. */
    private TierGroup tierGroup(ProductType type, List<LicenseTier> existing, boolean visible) {
        List<TierRow> rows = new ArrayList<>();
        for (ProductOptions.TierOption option : ProductOptions.tiersFor(type)) {
            LicenseTier match = existing.stream()
                    .filter(t -> t.getTier() == option.tier() && Objects.equals(t.getDeviceLimit(), option.deviceLimit()))
                    .findFirst().orElse(null);
            rows.add(new TierRow(option.tier().name(), option.deviceLimit(), option.label(), option.description(),
                    match != null && match.isActive(), match == null ? null : match.getPrice()));
        }
        for (LicenseTier tier : existing) {
            boolean listed = ProductOptions.tiersFor(type).stream()
                    .anyMatch(o -> o.tier() == tier.getTier() && Objects.equals(o.deviceLimit(), tier.getDeviceLimit()));
            if (!listed) {
                rows.add(new TierRow(tier.getTier().name(), tier.getDeviceLimit(), ProductOptions.tierLabel(tier.getTier(), tier.getDeviceLimit()),
                        ProductOptions.tierDescription(tier.getTier(), tier.getDeviceLimit()), tier.isActive(), tier.getPrice()));
            }
        }
        return new TierGroup(type.name(), ProductOptions.typeLabel(type), visible, rows);
    }

    private static List<Choice> categories(ProductCategory selected) {
        List<Choice> choices = new ArrayList<>();
        for (ProductCategory category : ProductCategory.values()) {
            choices.add(new Choice(category.name(), category.getLabel(), category == selected));
        }
        return choices;
    }

    private static List<Choice> operatingSystems(List<String> selected) {
        return ProductOptions.OPERATING_SYSTEMS.stream().map(os -> new Choice(os, os, selected.contains(os))).toList();
    }

    private String feePercent() {
        return properties.fee().market().multiply(BigDecimal.valueOf(100)).stripTrailingZeros().toPlainString();
    }

    private static ProductStatus parseStatus(String status) {
        for (ProductStatus value : ProductStatus.values()) {
            if (value.name().equals(status)) {
                return value;
            }
        }
        return null;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/controller/SellerProductController.java`**

```java
package kr.ac.mjc.codemarket.market.controller;

import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.market.service.SellerProductQueryService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** 내 상품 목록(P04)과 상품 등록·수정(P02). /seller/**는 SecurityConfig가 판매자만 들여보낸다. */
@Controller
public class SellerProductController {

    private final SellerProductQueryService queries;

    public SellerProductController(SellerProductQueryService queries) {
        this.queries = queries;
    }

    @GetMapping("/seller/products")
    public String list(@RequestParam(required = false) String status, @AuthenticationPrincipal UserPrincipal principal, Model model) {
        model.addAttribute("page", queries.list(principal.getId(), status));
        return "market/seller-products";
    }

    @GetMapping("/seller/products/new")
    public String create(Model model) {
        model.addAttribute("form", queries.newForm());
        return "market/product-form";
    }

    @GetMapping("/seller/products/{id}/edit")
    public String edit(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal, Model model) {
        model.addAttribute("form", queries.editForm(id, principal.getId()));
        return "market/product-form";
    }
}
```

**`codemarket/src/main/resources/templates/market/seller-products.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head('내 상품', null)}"></head>
<body>
<header th:replace="~{layout/fragments :: gnb('home')}"></header>

<main class="container page">
  <div class="layout-sidebar">
    <aside th:replace="~{layout/fragments :: sellerNav('products')}"></aside>

    <section>
      <div class="row-between wrap mb-16">
        <div>
          <h1 class="page-title">내 상품</h1>
          <p class="page-desc">공개나 숨김 상품을 수정하거나 새 버전을 올리면 다시 심사를 받습니다. 기존 구매자는 계속 내려받을 수 있습니다.</p>
        </div>
        <a th:href="@{/seller/products/new}" class="btn btn-primary">새 상품 등록</a>
      </div>

      <div class="tabs" role="tablist">
        <a class="tab" th:each="tab : ${page.tabs}" th:href="${tab.value == ''} ? @{/seller/products} : @{/seller/products(status=${tab.value})}"
           th:classappend="${tab.active} ? 'active'">
          <th:block th:text="${tab.label}">전체</th:block><span class="count" th:text="${tab.count}">5</span>
        </a>
      </div>

      <div class="card" th:if="${!#lists.isEmpty(page.rows)}">
        <div class="table-wrap">
          <table class="table">
            <thead>
              <tr><th>상품</th><th>유형</th><th class="num">최저가</th><th class="num">판매</th><th>상태</th><th>처리</th></tr>
            </thead>
            <tbody>
              <tr th:each="row : ${page.rows}" th:attr="data-product-id=${row.id}">
                <td>
                  <a th:href="@{/products/{id}(id=${row.id})}" class="bold" th:text="${row.title}">ExcelBot Pro</a>
                  <div class="xs" style="color:var(--danger)" th:if="${row.rejectReason != null}" th:text="'반려 사유: ' + ${row.rejectReason}">반려 사유</div>
                </td>
                <td><span class="badge" th:classappend="${row.executable} ? 'badge-exe' : 'badge-src'" th:text="${row.typeLabel}">실행파일</span></td>
                <td class="num" th:text="'₩' + ${#numbers.formatInteger(row.minPrice, 1, 'COMMA')}">₩29,000</td>
                <td class="num" th:text="${#numbers.formatInteger(row.salesCount, 1, 'COMMA')}">312</td>
                <td>
                  <span class="badge" th:text="${row.statusLabel}"
                        th:classappend="${row.status == 'PUBLISHED'} ? 'badge-success' : (${row.status == 'REJECTED'} ? 'badge-danger' : (${row.status == 'IN_REVIEW'} ? 'badge-warning' : 'badge-gray'))">공개</span>
                </td>
                <td>
                  <div class="row wrap" style="gap:6px">
                    <a th:if="${row.editable}" th:href="@{/seller/products/{id}/edit(id=${row.id})}" class="btn btn-outline btn-sm">수정</a>
                    <a th:if="${row.editable and row.status != 'DRAFT' and row.status != 'REJECTED'}"
                       th:href="@{/seller/products/{id}/edit(id=${row.id})} + '#version'" class="btn btn-ghost btn-sm">새 버전</a>
                    <button th:if="${row.submittable}" type="button" class="btn btn-primary btn-sm" data-product-action="submit">심사 요청</button>
                    <button th:if="${row.hideable}" type="button" class="btn btn-ghost btn-sm" data-product-action="hide">숨기기</button>
                    <button th:if="${row.publishable}" type="button" class="btn btn-ghost btn-sm" data-product-action="publish">다시 공개</button>
                    <span th:if="${!row.editable}" class="xs subtle">심사 중에는 수정할 수 없습니다</span>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>

      <div class="card card-pad" th:if="${#lists.isEmpty(page.rows)}" style="text-align:center">
        <p class="bold mb-8" th:text="${page.status == ''} ? '아직 등록한 상품이 없습니다.' : '이 상태의 상품이 없습니다.'">아직 등록한 상품이 없습니다.</p>
        <a th:href="@{/seller/products/new}" class="btn btn-primary btn-sm mt-8">첫 상품 등록하기</a>
      </div>
    </section>
  </div>
</main>

<footer th:replace="~{layout/fragments :: footer}"></footer>
<script th:src="@{/js/seller-product.js}"></script>
</body>
</html>
```

**`codemarket/src/main/resources/templates/market/product-form.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head(${form.id == null ? '상품 등록' : '상품 수정'}, '/css/product-form.css')}"></head>
<body>
<header th:replace="~{layout/fragments :: gnb('home')}"></header>

<main class="container page">
  <div class="layout-sidebar">
    <aside th:replace="~{layout/fragments :: sellerNav('products')}"></aside>

    <section>
      <div class="row small muted mb-8"><a th:href="@{/seller/products}">상품 관리</a> › <span th:text="${form.id == null} ? '상품 등록' : '상품 수정'">상품 수정</span></div>
      <h1 class="page-title" th:text="${form.id == null} ? '상품 등록' : ${form.title}">상품 등록</h1>
      <p class="page-desc">임시 저장한 뒤 심사를 요청하면 운영자가 확인하고 공개합니다. 반려되면 사유를 알려 드려요.</p>

      <div class="layout-aside">
        <form id="product-form" onsubmit="return false;" th:attr="data-product-id=${form.id},data-status=${form.status}">
          <div th:if="${form.status == 'IN_REVIEW'}" class="alert alert-warning mb-24">⏳ <div><b>심사 중입니다.</b> 심사가 끝날 때까지 수정하거나 새 버전을 올릴 수 없습니다.</div></div>
          <div th:if="${form.status == 'REJECTED'}" class="alert alert-danger mb-24">✕ <div><b>반려되었습니다.</b> <span th:text="${form.rejectReason}">사유</span><br>고쳐서 저장하면 임시 저장으로 돌아가고, 다시 심사를 요청할 수 있습니다.</div></div>
          <div th:if="${form.status == 'PUBLISHED' or form.status == 'HIDDEN'}" class="alert alert-info mb-24">ℹ <div>저장하거나 새 버전을 올리면 다시 심사를 받는 동안 마켓 목록에서 빠집니다. 이미 산 사람은 계속 내려받을 수 있습니다.</div></div>

          <fieldset class="plain-fieldset" th:disabled="${!form.editable}">
          <div class="card form-section">
            <div class="card-head"><h3>1. 기본 정보</h3></div>
            <div class="card-body">
              <div class="field">
                <span class="label">상품 유형<span class="req">*</span></span>
                <div class="radio-cards grid-2" style="display:grid" th:if="${form.id == null}">
                  <label class="radio-card"><input type="radio" name="type" value="EXECUTABLE" th:checked="${form.type == 'EXECUTABLE'}">
                    <div><div class="bold"><span class="badge badge-exe">실행파일</span> 설치형 프로그램</div><div class="xs muted mt-8">exe·dmg·apk 등. 구매자에게 라이선스 키가 발급됩니다.</div></div></label>
                  <label class="radio-card"><input type="radio" name="type" value="SOURCE" th:checked="${form.type == 'SOURCE'}">
                    <div><div class="bold"><span class="badge badge-src">소스코드</span> 코드 · 템플릿</div><div class="xs muted mt-8">소스 전체를 제공. 라이선스 등급별 가격을 설정합니다.</div></div></label>
                </div>
                <div th:if="${form.id != null}">
                  <input type="hidden" name="type" th:value="${form.type}">
                  <span class="badge" th:classappend="${form.type == 'EXECUTABLE'} ? 'badge-exe' : 'badge-src'"
                        th:text="${form.type == 'EXECUTABLE'} ? '실행파일' : '소스코드'">실행파일</span>
                  <span class="hint">상품 유형은 등록한 뒤 바꿀 수 없습니다.</span>
                </div>
              </div>
              <div class="field">
                <label class="label" for="category">카테고리<span class="req">*</span></label>
                <select id="category" class="select">
                  <option th:each="c : ${form.categories}" th:value="${c.value}" th:selected="${c.selected}" th:text="${c.label}">업무 자동화</option>
                </select>
              </div>
              <div class="field">
                <div class="row-between"><label class="label" for="title">제목<span class="req">*</span></label><span class="hint" data-count-for="title">0 / 60</span></div>
                <input id="title" class="input" maxlength="60" th:value="${form.title}">
              </div>
              <div class="field">
                <div class="row-between"><label class="label" for="summary">요약<span class="req">*</span></label><span class="hint" data-count-for="summary">0 / 120</span></div>
                <input id="summary" class="input" maxlength="120" th:value="${form.summary}">
              </div>
              <div class="field">
                <div class="row-between"><label class="label" for="description">상세 설명<span class="req">*</span></label><span class="hint">마크다운 지원</span></div>
                <textarea id="description" class="textarea mono" style="min-height:200px" maxlength="20000" th:text="${form.description}"></textarea>
              </div>
            </div>
          </div>

          <div class="card form-section">
            <div class="card-head"><h3>2. 스크린샷 · 데모</h3><span class="hint">1~10장, 장당 5MB 이하 (PNG, JPEG, WebP)</span></div>
            <div class="card-body">
              <div class="grid grid-4 mb-16" id="shots">
                <div class="shot" th:each="s : ${form.screenshots}" th:attr="data-file-id=${s.id}">
                  <img th:src="@{${s.url}}" alt="스크린샷"><button type="button" class="x" aria-label="스크린샷 빼기">✕</button>
                </div>
                <label class="dropzone shot-add" id="shot-add">+ 추가<input type="file" id="shot-input" accept="image/png,image/jpeg,image/webp" multiple hidden></label>
              </div>
              <div class="field"><label class="label" for="demoUrl">데모 영상 / 라이브 데모 URL</label>
                <input id="demoUrl" class="input" placeholder="https://" th:value="${form.demoUrl}"></div>
            </div>
          </div>

          <div class="card form-section">
            <div class="card-head"><h3>3. 라이선스 · 가격</h3><span class="hint">가격은 1,000원 이상</span></div>
            <div class="card-body stack">
              <div th:each="group : ${form.tierGroups}" class="stack" th:attr="data-tier-group=${group.type}" th:hidden="${!group.visible}">
                <div class="tier" th:each="row : ${group.rows}" th:attr="data-tier=${row.tier},data-device-limit=${row.deviceLimit}">
                  <div class="row-between wrap mb-8">
                    <label class="checkbox bold"><input type="checkbox" class="tier-check" th:checked="${row.checked}"> <span th:text="${row.label}">개인용</span></label>
                    <div class="input-group" style="width:200px"><input class="input tier-price" type="number" min="1000" step="1000" th:value="${row.price}" placeholder="가격" aria-label="가격"><span class="row small">원</span></div>
                  </div>
                  <div class="xs muted" th:text="${row.description}">설명</div>
                </div>
              </div>
              <div class="xs muted">판매 수수료 <span th:text="${form.feePercent}">15</span>%가 정산 때 빠집니다. 표시 가격은 부가세 포함입니다. 판매한 라이선스는 지워지지 않고 판매만 멈춥니다.</div>
            </div>
          </div>

          <div class="card form-section">
            <div class="card-head"><h3>4. 지원 환경</h3></div>
            <div class="card-body">
              <div class="field">
                <span class="label">OS / 실행 환경</span>
                <div class="row wrap">
                  <label class="chip check-chip" th:each="o : ${form.operatingSystems}" th:classappend="${o.selected} ? 'active'">
                    <input type="checkbox" name="os" th:value="${o.value}" th:checked="${o.selected}"><span th:text="${o.label}">Windows</span>
                  </label>
                </div>
              </div>
              <div class="field">
                <label class="label" for="tech-input">기술 스택</label>
                <div class="row wrap mb-8" id="tech-tags">
                  <span class="tag" th:each="t : ${form.techStack}" th:attr="data-tech=${t}"><span th:text="${t}">Python</span><button type="button" class="tag-x" aria-label="빼기">✕</button></span>
                </div>
                <input id="tech-input" class="input" maxlength="50" placeholder="입력 후 Enter로 추가 (10개까지)">
              </div>
            </div>
          </div>
          </fieldset>

          <div class="card form-section" id="version">
            <div class="card-head"><h3>5. 파일 · 버전</h3><span class="hint">최대 500MB</span></div>
            <div class="card-body">
              <div th:if="${!#lists.isEmpty(form.versions)}" class="mb-16">
                <div class="label mb-8">올린 버전</div>
                <div class="key-box mb-8" th:each="v : ${form.versions}">
                  <span><b th:text="'v' + ${v.version}">v1.0.0</b> · <span th:text="${v.fileName}">app.zip</span></span><span class="xs subtle" th:text="${v.date}">2026-11-16</span>
                </div>
              </div>
              <fieldset class="plain-fieldset" th:disabled="${!form.editable}">
                <div class="field"><label class="label" for="version-file" th:text="${#lists.isEmpty(form.versions)} ? '상품 파일' : '새 버전 파일'">상품 파일</label>
                  <input type="file" id="version-file" class="input"></div>
                <div class="grid grid-2">
                  <div class="field"><label class="label" for="version-name">버전</label><input id="version-name" class="input mono" maxlength="30" placeholder="1.0.0"></div>
                </div>
                <div class="field"><label class="label" for="changelog">변경 내용</label><textarea id="changelog" class="textarea" maxlength="5000" placeholder="- 첫 공개 버전"></textarea></div>
                <button th:if="${form.id != null}" type="button" class="btn btn-outline" data-action="upload-version">이 버전 올리기</button>
                <p th:if="${form.id == null}" class="xs muted">임시 저장이나 심사 요청을 누르면 상품과 함께 올라갑니다.</p>
              </fieldset>
            </div>
          </div>

          <div class="row-between wrap">
            <a th:href="@{/seller/products}" class="btn btn-ghost">취소</a>
            <div class="row" th:if="${form.editable}">
              <th:block th:if="${form.id == null or form.status == 'DRAFT' or form.status == 'REJECTED'}">
                <button type="button" class="btn btn-outline" data-action="save" th:text="${form.status == 'REJECTED'} ? '저장' : '임시 저장'">임시 저장</button>
                <button type="button" class="btn btn-primary" data-action="submit">심사 요청</button>
              </th:block>
              <button th:if="${form.status == 'PUBLISHED' or form.status == 'HIDDEN'}" type="button" class="btn btn-primary" data-action="save">저장하고 다시 심사 받기</button>
            </div>
          </div>
        </form>

        <aside class="sticky">
          <div class="label mb-8">미리보기</div>
          <div class="card product-card">
            <div class="product-thumb th-1" id="preview-thumb">
              <img id="preview-image" alt="" hidden style="position:absolute;inset:0;width:100%;height:100%;object-fit:cover">
              <span class="badge badge-exe" id="preview-type" style="z-index:1">실행파일</span>
            </div>
            <div class="product-info">
              <div class="product-title" id="preview-title">제목을 입력해 주세요</div>
              <div class="product-meta" th:text="${currentUser.nickname}">판매자</div>
              <div class="product-foot"><span class="rating"><span>리뷰 없음</span></span><span class="price" id="preview-price">₩0</span></div>
            </div>
          </div>
          <div class="card card-pad mt-16 small">
            <div class="bold mb-8">등록 체크리스트</div>
            <ul class="stack checklist" style="gap:6px">
              <li data-check="basic">기본 정보</li>
              <li data-check="shots">스크린샷 <span>0</span>장</li>
              <li data-check="tiers">라이선스 <span>0</span>개</li>
              <li data-check="file" th:attr="data-has-version=${!#lists.isEmpty(form.versions)}">상품 파일</li>
            </ul>
          </div>
        </aside>
      </div>
    </section>
  </div>
</main>

<footer th:replace="~{layout/fragments :: footer}"></footer>
<script th:src="@{/js/seller-product.js}"></script>
</body>
</html>
```

**`codemarket/src/main/resources/static/css/product-form.css`**

```css
/* 상품 등록·수정(P02). 시안 seller-product-edit.html의 <style>을 옮겼다. */
.form-section { margin-bottom: 24px; }
.plain-fieldset { border: 0; padding: 0; margin: 0; min-width: 0; }
.shot { aspect-ratio: 16 / 10; border-radius: var(--radius-sm); border: 1px solid var(--border); position: relative; overflow: hidden;
  display: grid; place-items: center; color: var(--text-3); }
.shot img { width: 100%; height: 100%; object-fit: cover; }
.shot .x { position: absolute; top: 4px; right: 4px; width: 22px; height: 22px; border-radius: 999px; background: var(--bg);
  border: 1px solid var(--border); font-size: 11px; display: grid; place-items: center; cursor: pointer; }
.shot-add { aspect-ratio: 16 / 10; padding: 12px; display: grid; place-items: center; cursor: pointer; }
.tier { border: 1px solid var(--border); border-radius: var(--radius); padding: 16px; }
.tag-x { border: 0; background: none; margin-left: 6px; cursor: pointer; color: var(--text-3); font-size: 11px; }
.check-chip { height: 30px; }
.check-chip input { position: absolute; opacity: 0; width: 1px; height: 1px; pointer-events: none; }
.check-chip:focus-within { outline: 2px solid var(--primary); outline-offset: 2px; }
.checklist li::before { content: "○ "; color: var(--text-3); }
.checklist li.done { color: var(--success); }
.checklist li.done::before { content: "✓ "; color: inherit; }
```

**`codemarket/src/main/resources/static/js/seller-product.js`**

```javascript
/* 내 상품 목록(P04)과 상품 등록·수정(P02). API를 부르는 버튼은 모두 api.busy로 감싸 중복 전송을 막는다. */
document.addEventListener("DOMContentLoaded", () => {
  document.querySelectorAll("[data-product-action]").forEach((button) => {
    button.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
      const id = button.closest("[data-product-id]").dataset.productId;
      await api.post(`/api/products/${id}/${button.dataset.productAction}`);
      location.reload();
    }));
  });

  const form = document.getElementById("product-form");
  if (form) productForm(form);
});

function productForm(form) {
  const MAX_SHOTS = 10;
  const MAX_SHOT_BYTES = 5 * 1024 * 1024;
  const MAX_FILE_BYTES = 500 * 1024 * 1024;
  const $ = (id) => document.getElementById(id);

  let productId = form.dataset.productId || null;
  // 새 상품 화면에서는 저장 버튼이 첫 버전까지 올린다. 처음 저장한 뒤에도 같은 화면이면 그대로 둔다.
  const newPage = !productId;
  let versionUploaded = false;
  let uploaded = null; // { file, id }: 버전 등록이 실패해도 같은 파일을 다시 올리지 않는다.

  const currentType = () =>
    (form.querySelector('input[name="type"]:checked') || form.querySelector('input[name="type"]')).value;
  const checkedTiers = () => [...form.querySelectorAll(`[data-tier-group="${currentType()}"] .tier`)]
    .filter((row) => row.querySelector(".tier-check").checked);
  const screenshotIds = () => [...$("shots").querySelectorAll(".shot")].map((shot) => Number(shot.dataset.fileId));
  const techTags = () => [...$("tech-tags").querySelectorAll("[data-tech]")].map((tag) => tag.dataset.tech);

  function body() {
    return {
      type: currentType(),
      category: $("category").value,
      title: $("title").value,
      summary: $("summary").value,
      description: $("description").value,
      demoUrl: $("demoUrl").value,
      screenshotFileIds: screenshotIds(),
      operatingSystems: [...form.querySelectorAll('input[name="os"]:checked')].map((box) => box.value),
      techStack: techTags(),
      tiers: checkedTiers().map((row) => {
        const price = row.querySelector(".tier-price").value;
        return {
          tier: row.dataset.tier,
          price: price === "" ? null : Number(price),
          deviceLimit: row.dataset.deviceLimit ? Number(row.dataset.deviceLimit) : null,
        };
      }),
    };
  }

  function mark(name, done, count) {
    const item = document.querySelector(`[data-check="${name}"]`);
    item.classList.toggle("done", Boolean(done));
    if (count !== undefined) item.querySelector("span").textContent = count;
  }

  // 미리보기 카드, 글자 수, 체크리스트를 입력에 맞춰 바꾼다.
  function refresh() {
    const type = currentType();
    form.querySelectorAll("[data-tier-group]").forEach((group) => { group.hidden = group.dataset.tierGroup !== type; });
    form.querySelectorAll('input[name="os"]').forEach((box) => box.closest(".check-chip").classList.toggle("active", box.checked));

    $("preview-title").textContent = $("title").value.trim() || "제목을 입력해 주세요";
    const badge = $("preview-type");
    badge.textContent = type === "EXECUTABLE" ? "실행파일" : "소스코드";
    badge.className = "badge " + (type === "EXECUTABLE" ? "badge-exe" : "badge-src");
    const prices = checkedTiers().map((row) => Number(row.querySelector(".tier-price").value)).filter((price) => price > 0);
    $("preview-price").textContent = prices.length
      ? "₩" + Math.min(...prices).toLocaleString("ko-KR") + (prices.length > 1 ? "~" : "")
      : "₩0";
    const firstShot = $("shots").querySelector(".shot img");
    $("preview-image").hidden = !firstShot;
    if (firstShot) $("preview-image").src = firstShot.src;
    document.querySelectorAll("[data-count-for]").forEach((hint) => {
      const input = $(hint.dataset.countFor);
      hint.textContent = `${input.value.length} / ${input.maxLength}`;
    });

    mark("basic", $("title").value.trim() && $("summary").value.trim() && $("description").value.trim());
    mark("shots", screenshotIds().length > 0, screenshotIds().length);
    mark("tiers", checkedTiers().length > 0, checkedTiers().length);
    const fileItem = document.querySelector('[data-check="file"]');
    mark("file", fileItem.dataset.hasVersion === "true" || versionUploaded || $("version-file").files.length > 0);
  }

  form.addEventListener("input", refresh);
  form.addEventListener("change", refresh);

  function addShot(id, url) {
    const shot = document.createElement("div");
    shot.className = "shot";
    shot.dataset.fileId = id;
    const img = document.createElement("img");
    img.src = url;
    img.alt = "스크린샷";
    const remove = document.createElement("button");
    remove.type = "button";
    remove.className = "x";
    remove.setAttribute("aria-label", "스크린샷 빼기");
    remove.textContent = "✕";
    shot.append(img, remove);
    $("shot-add").before(shot);
  }

  $("shot-input").addEventListener("change", async (e) => {
    const input = e.currentTarget;
    const files = [...input.files];
    input.value = "";
    for (const file of files) {
      if (screenshotIds().length >= MAX_SHOTS) {
        api.showError("스크린샷은 10장까지 올릴 수 있습니다.");
        break;
      }
      if (file.size > MAX_SHOT_BYTES) {
        api.showError(`${file.name}: 스크린샷은 5MB까지 올릴 수 있습니다.`);
        continue;
      }
      const data = new FormData();
      data.append("file", file);
      data.append("purpose", "SCREENSHOT");
      const result = await api.busy(null, () => api.upload("/api/files", data));
      if (result) addShot(result.id, result.url);
    }
    refresh();
  });

  $("shots").addEventListener("click", (e) => {
    const remove = e.target.closest(".x");
    if (!remove) return;
    remove.closest(".shot").remove();
    refresh();
  });

  function addTag(value) {
    const tag = document.createElement("span");
    tag.className = "tag";
    tag.dataset.tech = value;
    const text = document.createElement("span");
    text.textContent = value;
    const remove = document.createElement("button");
    remove.type = "button";
    remove.className = "tag-x";
    remove.setAttribute("aria-label", "빼기");
    remove.textContent = "✕";
    tag.append(text, remove);
    $("tech-tags").append(tag);
  }

  $("tech-input").addEventListener("keydown", (e) => {
    if (e.key !== "Enter" || e.isComposing) return;
    e.preventDefault();
    const value = e.currentTarget.value.trim();
    if (!value) return;
    if (techTags().length >= 10) {
      api.showError("기술 스택은 10개까지 넣을 수 있습니다.");
      return;
    }
    if (!techTags().some((tag) => tag.toLowerCase() === value.toLowerCase())) addTag(value);
    e.currentTarget.value = "";
  });

  $("tech-tags").addEventListener("click", (e) => {
    const remove = e.target.closest(".tag-x");
    if (remove) remove.closest(".tag").remove();
  });

  // 파일을 골랐으면 크기와 버전 정보를 먼저 확인한다. 큰 파일을 올린 뒤에 실패하지 않게 하기 위해서다.
  function versionReady() {
    const file = $("version-file").files[0];
    if (!file || versionUploaded) return true;
    if (file.size > MAX_FILE_BYTES) {
      api.showError("상품 파일은 500MB까지 올릴 수 있습니다.");
      return false;
    }
    if (!$("version-name").value.trim()) {
      api.showError("버전을 입력해 주세요.");
      return false;
    }
    if (!$("changelog").value.trim()) {
      api.showError("변경 내용을 입력해 주세요.");
      return false;
    }
    return true;
  }

  async function uploadVersion() {
    const file = $("version-file").files[0];
    if (!file || versionUploaded) return;
    if (!uploaded || uploaded.file !== file) {
      const data = new FormData();
      data.append("file", file);
      data.append("purpose", "PRODUCT");
      const result = await api.upload("/api/files", data);
      uploaded = { file, id: result.id };
    }
    await api.post(`/api/products/${productId}/versions`, {
      version: $("version-name").value.trim(),
      changelog: $("changelog").value,
      fileId: uploaded.id,
    });
    versionUploaded = true;
  }

  async function save() {
    if (productId) {
      await api.patch(`/api/products/${productId}`, body());
      return;
    }
    const created = await api.post("/api/products", body());
    productId = created.id;
    form.dataset.productId = productId;
    history.replaceState(null, "", `/seller/products/${productId}/edit`);
  }

  form.querySelectorAll('[data-action="save"], [data-action="submit"]').forEach((button) => {
    button.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
      if (newPage && !versionReady()) return;
      await save();
      if (newPage) await uploadVersion();
      if (button.dataset.action === "submit") await api.post(`/api/products/${productId}/submit`);
      location.href = "/seller/products";
    }));
  });

  form.querySelector('[data-action="upload-version"]')?.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
    if (!$("version-file").files[0]) {
      api.showError("올릴 파일을 골라 주세요.");
      return;
    }
    if (!versionReady()) return;
    await uploadVersion();
    location.reload();
  }));

  refresh();
}
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*SellerProductPagesTest'`

Expected: `BUILD SUCCESSFUL`, 9개 통과

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 313개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 내 상품 목록과 상품 등록·수정 화면 추가"
```


---

### Task 5: 주문과 모의 결제

스펙 7.2의 1, 2단계와 9장의 `PaymentGateway`다. `POST /api/orders`는 결제 전 주문을 만들거나 다시 쓰고, `POST /api/orders/{id}/pay`는 환불 제한 고지 동의를 받고 결제한다. 결제는 한 트랜잭션에서 주문 행을 잠그고(같은 주문 두 번 결제 방지), 등급의 판매 여부와 가격을 다시 확인하고, 판매 수를 조건부 UPDATE로 올린 뒤(공개 상품이 아니면 0행이라 결제하지 않음), 게이트웨이 승인, 주문 `PAID`(수수료율 저장), 결제 기록, 라이선스 발급, 판매자 알림 순으로 한다. 승인 뒤 롤백되면 트랜잭션 동기화가 승인을 취소한다.

판매 수를 엔티티 `increaseSales()`로 올리면 `@Version` 때문에 동시 구매자가 실패한다(이 계획을 검증할 때 그렇게 바꿔 보니 6명 동시 결제 테스트가 데드락 오류로 실패했다). 조건부 UPDATE는 `version`도 올리므로, 같은 때 상품을 숨기거나 탈퇴로 숨기려던 요청은 낙관적 잠금으로 실패하고 다시 시도하면 `PAID` 주문을 보고 거절된다.

테스트는 `FakePaymentGateway`(승인·취소 기록, 고정 거래 번호)를 쓴다. `MockPaymentGateway`는 단위 테스트로 확인한다.

**Files:**
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/payment/PaymentGateway.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/payment/PaymentRequest.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/payment/PaymentResult.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/payment/MockPaymentGateway.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/repository/ProductRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/repository/OrderRepository.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/dto/OrderRequests.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/service/OrderService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/controller/OrderApiController.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/support/FakePaymentGateway.java`
- Test (Modify): `codemarket/src/test/java/kr/ac/mjc/codemarket/support/TestSupportConfig.java`
- Test (Modify): `codemarket/src/test/java/kr/ac/mjc/codemarket/support/IntegrationTestBase.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/common/payment/MockPaymentGatewayTest.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/order/OrderApiTest.java`

**Interfaces:**
- Consumes: `Order(User, LicenseTier)`(본인 상품 403, 판매 중지 등급 409, 비공개 상품 409), `Order.pay(BigDecimal, LocalDateTime)`, `isBoughtBy(long)`, `Payment.forOrder(Order, String method, String gateway, String txId, LocalDateTime)`, `License(Order, String)`, `LicenseKeyGenerator.generate()`, `NotificationService.notify(long, NotificationType, String, String)`, `AppProperties.fee().market()`, Task 3의 `TestProducts`
- Produces: `PaymentGateway.confirm(PaymentRequest) → PaymentResult`, `refund(String transactionId, long amount)`; `PaymentRequest(String orderKey, long amount)`(`"order-{id}"`, 외주는 `"contract-{id}"`); `PaymentResult(String gateway, String method, String transactionId)`; `MockPaymentGateway`(`app.payment.gateway=mock`, 거래 번호 `mock-` + UUID)
- Produces: `OrderService.create(long buyerId, long licenseTierId) → long`, `pay(long orderId, long buyerId, boolean refundPolicyAgreed)`
- Produces: `OrderRepository.findWithLockById(Long)`(행 잠금), `findFirstByBuyerIdAndLicenseTierIdAndStatusOrderByIdDesc(Long, Long, OrderStatus)`; `ProductRepository.increaseSalesIfPublished(long) → int`
- Produces: `OrderRequests.CreateOrderRequest(Long licenseTierId)`, `PayRequest(Boolean refundPolicyAgreed)`, `OrderCreated(long id)`; `POST /api/orders` `{ licenseTierId }` → `{ id }`, `POST /api/orders/{id}/pay` `{ refundPolicyAgreed: true }`
- Produces (테스트): `FakePaymentGateway`(`confirms()`, `refunds()`, `useTransactionId(String)`, `clear()`, `record Refund(String transactionId, long amount)`), `IntegrationTestBase.paymentGateway`(테스트마다 비움)

- [ ] **Step 1: 실패하는 테스트를 작성한다**

`FakePaymentGateway`는 `PaymentGateway`를 구현하므로 Step 3 전에는 컴파일되지 않는다. `TestSupportConfig`와 `IntegrationTestBase`는 Task 3 뒤의 파일에 결제 가짜를 더한 전체 내용이다.

**`codemarket/src/test/java/kr/ac/mjc/codemarket/support/FakePaymentGateway.java`**

```java
package kr.ac.mjc.codemarket.support;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import kr.ac.mjc.codemarket.common.payment.PaymentGateway;
import kr.ac.mjc.codemarket.common.payment.PaymentRequest;
import kr.ac.mjc.codemarket.common.payment.PaymentResult;

/** 테스트용 결제. 승인과 취소 요청을 기록한다. 여러 스레드에서 불러도 안전하다. */
public class FakePaymentGateway implements PaymentGateway {

    public record Refund(String transactionId, long amount) {
    }

    private final List<PaymentRequest> confirms = new CopyOnWriteArrayList<>();
    private final List<Refund> refunds = new CopyOnWriteArrayList<>();
    private final AtomicInteger sequence = new AtomicInteger();
    private volatile String fixedTransactionId;

    @Override
    public PaymentResult confirm(PaymentRequest request) {
        confirms.add(request);
        String transactionId = fixedTransactionId != null ? fixedTransactionId : "fake-" + sequence.incrementAndGet();
        return new PaymentResult("fake", "MOCK", transactionId);
    }

    @Override
    public void refund(String transactionId, long amount) {
        refunds.add(new Refund(transactionId, amount));
    }

    /** 다음 승인부터 같은 거래 번호를 돌려준다. 결제 기록 저장이 실패하는 상황을 만들 때 쓴다. */
    public void useTransactionId(String transactionId) {
        this.fixedTransactionId = transactionId;
    }

    public List<PaymentRequest> confirms() {
        return List.copyOf(confirms);
    }

    public List<Refund> refunds() {
        return List.copyOf(refunds);
    }

    public void clear() {
        confirms.clear();
        refunds.clear();
        fixedTransactionId = null;
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/support/TestSupportConfig.java`**

```java
package kr.ac.mjc.codemarket.support;

import java.time.Clock;
import kr.ac.mjc.codemarket.common.file.FileStorage;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

@TestConfiguration
public class TestSupportConfig {

    @Bean
    @Primary
    public MutableClock testClock() {
        return new MutableClock();
    }

    @Bean
    @Primary
    public FakeMailGateway fakeMailGateway() {
        return new FakeMailGateway();
    }

    @Bean
    @Primary
    public FakePaymentGateway fakePaymentGateway() {
        return new FakePaymentGateway();
    }

    /** @Async 메서드를 같은 스레드에서 실행해 테스트에서 바로 결과를 확인한다. */
    @Bean(name = "taskExecutor")
    public SyncTaskExecutor taskExecutor() {
        return new SyncTaskExecutor();
    }

    @Bean
    public DatabaseCleaner databaseCleaner(JdbcTemplate jdbc) {
        return new DatabaseCleaner(jdbc);
    }

    @Bean
    public TestUsers testUsers(UserRepository users, SellerProfileRepository sellers, PasswordEncoder encoder, Clock clock) {
        return new TestUsers(users, sellers, encoder, clock);
    }

    @Bean
    public TestProducts testProducts(ProductRepository products, LicenseTierRepository tiers, ProductVersionRepository versions,
            StoredFileRepository files, FileStorage storage, Clock clock) {
        return new TestProducts(products, tiers, versions, files, storage, clock);
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/support/IntegrationTestBase.java`**

```java
package kr.ac.mjc.codemarket.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

/** 실제 MySQL과 Security 필터를 쓰는 통합 테스트의 기본 클래스. 테스트마다 DB를 비운다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestSupportConfig.class)
public abstract class IntegrationTestBase {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected MutableClock clock;

    @Autowired
    protected TestUsers testUsers;

    @Autowired
    protected TestProducts testProducts;

    @Autowired
    protected FakeMailGateway mail;

    @Autowired
    protected FakePaymentGateway paymentGateway;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @BeforeEach
    void resetState() {
        databaseCleaner.clean();
        clock.reset();
        mail.clear();
        paymentGateway.clear();
    }

    protected String json(Object value) {
        return jsonMapper.writeValueAsString(value);
    }

    /** 실제 로그인 폼으로 로그인하고 세션을 돌려준다. 세션을 끊는 동작을 시험할 때 쓴다. */
    protected MockHttpSession loginSession(String email, String password) throws Exception {
        return (MockHttpSession) mvc.perform(post("/login").param("email", email).param("password", password).with(csrf()))
                .andReturn().getRequest().getSession(false);
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/common/payment/MockPaymentGatewayTest.java`**

```java
package kr.ac.mjc.codemarket.common.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class MockPaymentGatewayTest {

    private final MockPaymentGateway gateway = new MockPaymentGateway();

    @Test
    void alwaysApprovesWithMockTransactionId() {
        PaymentResult first = gateway.confirm(new PaymentRequest("order-1", 29_000));
        PaymentResult second = gateway.confirm(new PaymentRequest("order-2", 29_000));

        assertThat(first.gateway()).isEqualTo("mock");
        assertThat(first.method()).isEqualTo("MOCK");
        assertThat(first.transactionId()).startsWith("mock-");
        assertThat(second.transactionId()).isNotEqualTo(first.transactionId());
    }

    @Test
    void rejectsNonPositiveAmount() {
        assertThatThrownBy(() -> gateway.confirm(new PaymentRequest("order-1", 0))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void refundDoesNothingButLog() {
        gateway.refund("mock-1", 29_000);
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/order/OrderApiTest.java`**

```java
package kr.ac.mjc.codemarket.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.order.model.License;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.model.Payment;
import kr.ac.mjc.codemarket.order.repository.LicenseRepository;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.order.repository.PaymentRepository;
import kr.ac.mjc.codemarket.order.service.OrderService;
import kr.ac.mjc.codemarket.support.FakePaymentGateway;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class OrderApiTest extends IntegrationTestBase {

    @Autowired
    private OrderRepository orders;
    @Autowired
    private LicenseRepository licenses;
    @Autowired
    private PaymentRepository payments;
    @Autowired
    private ProductRepository products;
    @Autowired
    private LicenseTierRepository tiers;
    @Autowired
    private NotificationService notifications;
    @Autowired
    private OrderService orderService;

    private User seller;
    private User buyer;
    private Product product;
    private LicenseTier tier;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        buyer = testUsers.create("buyer@example.com", "김민준");
        product = testProducts.published(seller, ProductType.EXECUTABLE, ProductCategory.AUTOMATION, "ExcelBot Pro", 29_990, p -> {
        });
        tier = testProducts.firstTier(product);
    }

    private ResultActions createOrder(User as, Long tierId) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("licenseTierId", tierId);
        return mvc.perform(post("/api/orders").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private long orderId(User as, long tierId) throws Exception {
        String response = createOrder(as, tierId).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(response, "$.data.id")).longValue();
    }

    private ResultActions pay(User as, long orderId, Boolean agreed) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("refundPolicyAgreed", agreed);
        return mvc.perform(post("/api/orders/" + orderId + "/pay").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private Order order(long id) {
        return orders.findById(id).orElseThrow();
    }

    private int salesCount() {
        return products.findById(product.getId()).orElseThrow().getSalesCount();
    }

    @Test
    void anonymousCannotOrder() throws Exception {
        mvc.perform(post("/api/orders").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{\"licenseTierId\":1}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void pendingOrderIsReusedForSameTier() throws Exception {
        long first = orderId(buyer, tier.getId());
        long second = orderId(buyer, tier.getId());

        assertThat(second).isEqualTo(first);
        assertThat(order(first).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(order(first).getAmount()).isEqualTo(29_990);
        assertThat(orders.count()).isEqualTo(1);
    }

    @Test
    void priceChangeStartsANewOrder() throws Exception {
        long first = orderId(buyer, tier.getId());
        tier.changePrice(35_000);
        tiers.save(tier);

        long second = orderId(buyer, tier.getId());
        assertThat(second).isNotEqualTo(first);
        assertThat(order(second).getAmount()).isEqualTo(35_000);
    }

    @Test
    void orderRules() throws Exception {
        createOrder(seller, tier.getId())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("본인 상품은 구매할 수 없습니다."));
        createOrder(buyer, 999_999L).andExpect(status().isNotFound());
        createOrder(buyer, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("라이선스를 선택해 주세요."));

        tier.deactivate();
        tiers.save(tier);
        createOrder(buyer, tier.getId()).andExpect(status().isConflict());

        Product hidden = testProducts.published(seller, "숨긴 상품", 10_000);
        hidden.hide();
        products.save(hidden);
        createOrder(buyer, testProducts.firstTier(hidden).getId()).andExpect(status().isNotFound());
    }

    @Test
    void paymentNeedsRefundPolicyAgreement() throws Exception {
        long id = orderId(buyer, tier.getId());
        pay(buyer, id, false)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("환불 안내에 동의해 주세요."));
        pay(buyer, id, null).andExpect(status().isBadRequest());

        assertThat(order(id).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(paymentGateway.confirms()).isEmpty();
    }

    @Test
    void paymentMarksPaidIssuesLicenseAndCountsSale() throws Exception {
        long id = orderId(buyer, tier.getId());
        pay(buyer, id, true).andExpect(status().isOk());

        Order paid = order(id);
        LocalDateTime now = LocalDateTime.now(clock);
        assertThat(paid.getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(paid.getFeeRate()).isEqualByComparingTo(new BigDecimal("0.15"));
        assertThat(paid.getFeeAmount()).isEqualTo(4_498);
        assertThat(paid.getRefundPolicyAgreedAt()).isEqualTo(now);
        assertThat(paid.getPaidAt()).isEqualTo(now);

        License license = licenses.findByOrderId(id).orElseThrow();
        assertThat(license.getLicenseKey()).matches("[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}");
        assertThat(license.getDeviceLimit()).isEqualTo(1);

        Payment payment = payments.findByOrderId(id).orElseThrow();
        assertThat(payment.getAmount()).isEqualTo(29_990);
        assertThat(payment.getGateway()).isEqualTo("fake");
        assertThat(payment.getGatewayTxId()).startsWith("fake-");

        assertThat(paymentGateway.confirms()).singleElement()
                .satisfies(request -> {
                    assertThat(request.orderKey()).isEqualTo("order-" + id);
                    assertThat(request.amount()).isEqualTo(29_990);
                });
        assertThat(salesCount()).isEqualTo(1);
        assertThat(notifications.unreadCount(seller.getId())).isEqualTo(1);
    }

    @Test
    void paidOrderCannotBePaidOrOrderedAgain() throws Exception {
        long id = orderId(buyer, tier.getId());
        pay(buyer, id, true).andExpect(status().isOk());

        pay(buyer, id, true).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("이미 결제한 주문입니다."));
        createOrder(buyer, tier.getId())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이미 구매한 상품입니다. 내 정보에서 내려받을 수 있습니다."));
        assertThat(paymentGateway.confirms()).hasSize(1);
        assertThat(salesCount()).isEqualTo(1);
    }

    @Test
    void othersOrderLooksMissing() throws Exception {
        long id = orderId(buyer, tier.getId());
        User stranger = testUsers.create("stranger@example.com", "다른회원");
        pay(stranger, id, true).andExpect(status().isNotFound());
        pay(buyer, 999_999L, true).andExpect(status().isNotFound());
    }

    @Test
    void reusedPendingOrderRechecksTierAndPrice() throws Exception {
        long id = orderId(buyer, tier.getId());
        tier.changePrice(31_000);
        tiers.save(tier);
        pay(buyer, id, true)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("가격이 바뀌었습니다. 상품 페이지에서 다시 구매해 주세요."));

        tier.changePrice(29_990);
        tier.deactivate();
        tiers.save(tier);
        pay(buyer, id, true)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("판매를 멈춘 라이선스입니다. 상품 페이지에서 다시 골라 주세요."));
        assertThat(paymentGateway.confirms()).isEmpty();
    }

    @Test
    void productHiddenAfterOrderingIsNotCharged() throws Exception {
        long hiddenBySeller = orderId(buyer, tier.getId());
        Product reloaded = products.findById(product.getId()).orElseThrow();
        reloaded.hide();
        products.save(reloaded);
        pay(buyer, hiddenBySeller, true)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("지금은 판매하지 않는 상품입니다."));

        Product other = testProducts.published(seller, "탈퇴로 숨겨질 상품", 10_000);
        long hiddenByWithdrawal = orderId(buyer, testProducts.firstTier(other).getId());
        Product withdrawn = products.findById(other.getId()).orElseThrow();
        withdrawn.hideForWithdrawal();
        products.save(withdrawn);
        pay(buyer, hiddenByWithdrawal, true).andExpect(status().isConflict());

        assertThat(paymentGateway.confirms()).isEmpty();
        assertThat(order(hiddenBySeller).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
    }

    /** 판매 수는 조건부 UPDATE로 올리므로 같은 상품을 동시에 사도 아무도 409를 받지 않는다. */
    @Test
    void buyersPayingAtTheSameTimeAllSucceed() throws Exception {
        int count = 6;
        List<Long> buyerIds = new ArrayList<>();
        List<Long> orderIds = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            User each = testUsers.create("buyer" + i + "@example.com", "구매자" + i);
            buyerIds.add(each.getId());
            orderIds.add(orderService.create(each.getId(), tier.getId()));
        }

        ExecutorService pool = Executors.newFixedThreadPool(count);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> results = new ArrayList<>();
        try {
            for (int i = 0; i < count; i++) {
                long buyerId = buyerIds.get(i);
                long orderId = orderIds.get(i);
                Callable<Void> task = () -> {
                    start.await();
                    orderService.pay(orderId, buyerId, true);
                    return null;
                };
                results.add(pool.submit(task));
            }
            start.countDown();
            for (Future<?> result : results) {
                result.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(salesCount()).isEqualTo(count);
        assertThat(orders.findAll()).allMatch(o -> o.getStatus() == OrderStatus.PAID);
    }

    @Test
    void approvalIsCancelledWhenSavingThePaymentFails() throws Exception {
        paymentGateway.useTransactionId("duplicate-tx");
        long first = orderId(buyer, tier.getId());
        pay(buyer, first, true).andExpect(status().isOk());

        User other = testUsers.create("other@example.com", "다른구매자");
        long second = orderId(other, tier.getId());
        pay(other, second, true).andExpect(status().isConflict());

        assertThat(order(second).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(licenses.findByOrderId(second)).isEmpty();
        assertThat(paymentGateway.refunds()).containsExactly(new FakePaymentGateway.Refund("duplicate-tx", 29_990));
        assertThat(salesCount()).isEqualTo(1);
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*OrderApiTest' --tests '*MockPaymentGatewayTest'`

Expected: FAIL. 컴파일 오류. `kr.ac.mjc.codemarket.common.payment` 패키지(`PaymentGateway`, `PaymentRequest`, `PaymentResult`, `MockPaymentGateway`)와 `OrderService`가 아직 없다.

- [ ] **Step 3: 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/payment/PaymentGateway.java`**

```java
package kr.ac.mjc.codemarket.common.payment;

/**
 * 결제 대행사(PG) 연동. 지금은 돈이 움직이지 않는 모의 결제이고, 토스페이먼츠를 붙일 때 구현을 하나 더 만든다.
 * 승인이 거절되면 구현이 BusinessException을 던진다.
 */
public interface PaymentGateway {

    PaymentResult confirm(PaymentRequest request);

    /** 승인한 결제를 취소한다. 환불과, 승인 뒤 DB 반영이 실패했을 때 쓴다. */
    void refund(String transactionId, long amount);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/payment/PaymentRequest.java`**

```java
package kr.ac.mjc.codemarket.common.payment;

/** orderKey는 가맹점 주문 번호다. 주문은 "order-{id}", 외주 계약은 "contract-{id}"로 만든다. */
public record PaymentRequest(String orderKey, long amount) {
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/payment/PaymentResult.java`**

```java
package kr.ac.mjc.codemarket.common.payment;

/** payment 테이블의 gateway, method, gateway_tx_id에 그대로 저장한다. */
public record PaymentResult(String gateway, String method, String transactionId) {
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/payment/MockPaymentGateway.java`**

```java
package kr.ac.mjc.codemarket.common.payment;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** 모의 결제. 항상 승인하고 "mock-"으로 시작하는 거래 번호를 돌려준다. 실제 공개 전에 PG 연동으로 바꿔야 한다(스펙 15장). */
@Component
@ConditionalOnProperty(name = "app.payment.gateway", havingValue = "mock", matchIfMissing = true)
public class MockPaymentGateway implements PaymentGateway {

    private static final Logger log = LoggerFactory.getLogger(MockPaymentGateway.class);

    @Override
    public PaymentResult confirm(PaymentRequest request) {
        if (request.amount() <= 0) {
            throw new IllegalArgumentException("Payment amount must be positive");
        }
        return new PaymentResult("mock", "MOCK", "mock-" + UUID.randomUUID());
    }

    @Override
    public void refund(String transactionId, long amount) {
        log.info("Mock payment cancelled: tx={}, amount={}", transactionId, amount);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/repository/ProductRepository.java`**

```java
package kr.ac.mjc.codemarket.market.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    interface CategoryCount {
        ProductCategory getCategory();

        long getCount();
    }

    interface TechCount {
        String getTech();

        long getCount();
    }

    List<Product> findBySellerIdAndStatusIn(Long sellerId, Collection<ProductStatus> statuses);

    @Query("select p.category as category, count(p) as count from Product p where p.status = :status group by p.category")
    List<CategoryCount> countByCategory(@Param("status") ProductStatus status);

    @Query("select t as tech, count(p) as count from Product p join p.techStack t where p.status = :status group by t order by count(p) desc, t asc")
    List<TechCount> countByTech(@Param("status") ProductStatus status, Pageable pageable);

    /** 최근 판매가 많은 공개 상품. 이번 주 판매가 같으면 전체 판매 수로 정렬한다. */
    @Query("""
            select p from Product p
            where p.status = kr.ac.mjc.codemarket.market.model.ProductStatus.PUBLISHED
            order by (select count(o) from Order o where o.product = p and o.status in :paid and o.paidAt >= :since) desc,
                     p.salesCount desc, p.id desc
            """)
    List<Product> findPopularSince(@Param("paid") Collection<OrderStatus> paid, @Param("since") LocalDateTime since, Pageable pageable);

    /**
     * 공개 상품이면 판매 수를 1 올리고 바뀐 행 수를 돌려준다. 엔티티의 @Version 검사 대신 조건부 UPDATE를 써서
     * 같은 상품을 동시에 산 사람끼리 409로 충돌하지 않는다. version도 올려, 그사이 상품을 숨기거나 고친 요청
     * (탈퇴 처리 포함)은 낙관적 잠금으로 실패하게 한다.
     */
    @Modifying
    @Query("""
            update Product p set p.salesCount = p.salesCount + 1, p.version = p.version + 1
            where p.id = :id and p.status = kr.ac.mjc.codemarket.market.model.ProductStatus.PUBLISHED
            """)
    int increaseSalesIfPublished(@Param("id") long id);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/repository/OrderRepository.java`**

```java
package kr.ac.mjc.codemarket.order.repository;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.Optional;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface OrderRepository extends JpaRepository<Order, Long> {

    boolean existsByBuyerIdAndProductIdAndStatusIn(Long buyerId, Long productId, Collection<OrderStatus> statuses);

    boolean existsByProduct_Seller_IdAndStatus(Long sellerId, OrderStatus status);

    /** 행 잠금으로 같은 주문의 결제·환불·확정이 동시에 진행되지 않게 한다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Order> findWithLockById(Long id);

    Optional<Order> findFirstByBuyerIdAndLicenseTierIdAndStatusOrderByIdDesc(Long buyerId, Long licenseTierId, OrderStatus status);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/dto/OrderRequests.java`**

```java
package kr.ac.mjc.codemarket.order.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

/** 감싼 타입과 @NotNull을 쓴다. 원시 타입은 값이 빠졌을 때 Jackson 3이 이유 없는 400을 내기 때문이다. */
public final class OrderRequests {

    private OrderRequests() {
    }

    public record CreateOrderRequest(@NotNull(message = "라이선스를 선택해 주세요.") Long licenseTierId) {
    }

    /** 디지털 콘텐츠 청약철회 제한 고지에 동의해야 결제한다(전자상거래법 제17조). */
    public record PayRequest(
            @NotNull(message = "환불 안내에 동의해 주세요.") @AssertTrue(message = "환불 안내에 동의해 주세요.") Boolean refundPolicyAgreed) {
    }

    public record OrderCreated(long id) {
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/service/OrderService.java`**

```java
package kr.ac.mjc.codemarket.order.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.payment.PaymentGateway;
import kr.ac.mjc.codemarket.common.payment.PaymentRequest;
import kr.ac.mjc.codemarket.common.payment.PaymentResult;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.order.model.License;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.model.Payment;
import kr.ac.mjc.codemarket.order.repository.LicenseRepository;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.order.repository.PaymentRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** 주문 생성과 모의 결제(스펙 7.2의 1, 2단계). */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);
    private static final List<OrderStatus> PURCHASED = List.of(OrderStatus.PAID, OrderStatus.CONFIRMED);

    private final OrderRepository orders;
    private final LicenseTierRepository tiers;
    private final ProductRepository products;
    private final PaymentRepository payments;
    private final LicenseRepository licenses;
    private final LicenseKeyGenerator licenseKeys;
    private final PaymentGateway gateway;
    private final NotificationService notifications;
    private final UserRepository users;
    private final AppProperties properties;
    private final Clock clock;

    public OrderService(OrderRepository orders, LicenseTierRepository tiers, ProductRepository products, PaymentRepository payments,
            LicenseRepository licenses, LicenseKeyGenerator licenseKeys, PaymentGateway gateway, NotificationService notifications,
            UserRepository users, AppProperties properties, Clock clock) {
        this.orders = orders;
        this.tiers = tiers;
        this.products = products;
        this.payments = payments;
        this.licenses = licenses;
        this.licenseKeys = licenseKeys;
        this.gateway = gateway;
        this.notifications = notifications;
        this.users = users;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * 결제 전 주문을 만든다. 같은 등급의 결제 전 주문이 있고 가격이 그대로면 그 주문을 다시 쓴다.
     * 가격이 바뀌었으면 새 주문을 만든다. 결제하지 않은 옛 주문은 그대로 두어도 해가 없다.
     */
    @Transactional
    public long create(long buyerId, long licenseTierId) {
        LicenseTier tier = tiers.findById(licenseTierId).orElseThrow(() -> BusinessException.notFound("라이선스를 찾을 수 없습니다."));
        Product product = tier.getProduct();
        if (product.getStatus() != ProductStatus.PUBLISHED && !product.isOwnedBy(buyerId)) {
            throw BusinessException.notFound("상품을 찾을 수 없습니다.");
        }
        if (orders.existsByBuyerIdAndProductIdAndStatusIn(buyerId, product.getId(), PURCHASED)) {
            throw BusinessException.conflict("이미 구매한 상품입니다. 내 정보에서 내려받을 수 있습니다.");
        }
        Optional<Order> pending = orders.findFirstByBuyerIdAndLicenseTierIdAndStatusOrderByIdDesc(buyerId, licenseTierId, OrderStatus.PENDING_PAYMENT);
        if (pending.isPresent() && tier.isActive() && pending.get().getAmount() == tier.getPrice()) {
            return pending.get().getId();
        }
        // 본인 상품(403), 판매를 멈춘 등급(409), 공개되지 않은 상품(409)은 Order가 거절한다.
        return orders.save(new Order(users.getReferenceById(buyerId), tier)).getId();
    }

    /**
     * 환불 제한 고지에 동의한 시각을 남기고 결제한다. 수수료율 저장, 라이선스 발급, 판매 수 증가를 한 트랜잭션에서 한다.
     * 주문 행을 잠가 같은 주문을 두 번 결제하지 않는다.
     */
    @Transactional
    public void pay(long orderId, long buyerId, boolean refundPolicyAgreed) {
        if (!refundPolicyAgreed) {
            throw BusinessException.badRequest("환불 안내에 동의해 주세요.");
        }
        Order order = orders.findWithLockById(orderId)
                .filter(o -> o.isBoughtBy(buyerId))
                .orElseThrow(() -> BusinessException.notFound("주문을 찾을 수 없습니다."));
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw BusinessException.conflict("이미 결제한 주문입니다.");
        }
        // 결제 전 주문을 다시 쓸 때도 등급과 가격을 다시 확인한다.
        LicenseTier tier = order.getLicenseTier();
        if (!tier.isActive()) {
            throw BusinessException.conflict("판매를 멈춘 라이선스입니다. 상품 페이지에서 다시 골라 주세요.");
        }
        if (tier.getPrice() != order.getAmount()) {
            throw BusinessException.conflict("가격이 바뀌었습니다. 상품 페이지에서 다시 구매해 주세요.");
        }
        Product product = order.getProduct();
        // 공개 상품일 때만 판매 수가 오른다. 탈퇴로 숨겨졌거나 재심사 중이면 0행이고 결제하지 않는다.
        if (products.increaseSalesIfPublished(product.getId()) == 0) {
            throw BusinessException.conflict("지금은 판매하지 않는 상품입니다.");
        }

        LocalDateTime now = LocalDateTime.now(clock);
        PaymentResult result = gateway.confirm(new PaymentRequest("order-" + order.getId(), order.getAmount()));
        cancelIfRolledBack(result.transactionId(), order.getAmount());
        order.pay(properties.fee().market(), now);
        payments.save(Payment.forOrder(order, result.method(), result.gateway(), result.transactionId(), now));
        licenses.save(new License(order, licenseKeys.generate()));
        notifications.notify(product.getSeller().getId(), NotificationType.ORDER_RECEIVED,
                "'%s' 주문이 들어왔습니다.".formatted(product.getTitle()), "/seller/products");
    }

    /** 승인한 뒤 DB 반영이 실패하면(커밋 실패 포함) 승인을 취소해 돈만 빠져나가는 일이 없게 한다. */
    private void cancelIfRolledBack(String transactionId, long amount) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_ROLLED_BACK) {
                    return;
                }
                try {
                    gateway.refund(transactionId, amount);
                } catch (RuntimeException e) {
                    log.error("Payment cancel after rollback failed: tx={}", transactionId, e);
                }
            }
        });
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/controller/OrderApiController.java`**

```java
package kr.ac.mjc.codemarket.order.controller;

import jakarta.validation.Valid;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.order.dto.OrderRequests.CreateOrderRequest;
import kr.ac.mjc.codemarket.order.dto.OrderRequests.OrderCreated;
import kr.ac.mjc.codemarket.order.dto.OrderRequests.PayRequest;
import kr.ac.mjc.codemarket.order.service.OrderService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class OrderApiController {

    private final OrderService orders;

    public OrderApiController(OrderService orders) {
        this.orders = orders;
    }

    @PostMapping
    public ApiResponse<OrderCreated> create(@Valid @RequestBody CreateOrderRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(new OrderCreated(orders.create(principal.getId(), request.licenseTierId())));
    }

    @PostMapping("/{id}/pay")
    public ApiResponse<Void> pay(@PathVariable long id, @Valid @RequestBody PayRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        orders.pay(id, principal.getId(), request.refundPolicyAgreed());
        return ApiResponse.ok();
    }
}
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*OrderApiTest' --tests '*MockPaymentGatewayTest'`

Expected: `BUILD SUCCESSFUL`, 15개 통과

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 328개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 주문과 모의 결제 추가"
```


---

### Task 6: 구매 확정, 환불, 자동 확정, 상품 다운로드

스펙 7.2의 3, 4단계와 7.6이다. 구매 확정은 첫 다운로드, 라이선스 키 보기, 결제 후 7일 중 가장 빠른 때다. 키 보기(`POST /api/orders/{id}/license/reveal`)는 확정하고 키를 돌려준다. 환불(`POST /api/orders/{id}/refund`)은 `PAID`이고 결제 후 7일 전일 때만 되며(자동 확정 작업이 아직 돌지 않았어도 7일이 지나면 거절), 라이선스 폐기, 결제 기록 환불, 판매 수 감소를 하고 마지막에 게이트웨이 취소를 부른다. 자동 확정은 `@Scheduled`로 매시 정각에 돌고 주문 한 건마다 따로 트랜잭션을 쓴다. 테스트에서는 `app.scheduling.enabled=false`로 끄고 작업 메서드를 직접 부른다.

다운로드(`GET /api/products/{id}/versions/{versionId}/download`)는 결제한 구매자(`PAID`, `CONFIRMED`), 판매자, 관리자만 받는다. 상품이 숨겨지거나 재심사 중이어도, 판매자가 탈퇴해도 이미 산 사람은 받는다(스펙 6.4, 7.1). 공개되지 않은 상품을 사지 않은 사람에게는 404, 공개 상품을 사지 않은 사람에게는 403이다. 권한 확인과 확정은 트랜잭션 안에서 끝내고 파일은 트랜잭션 밖에서 보낸다. 저장소에 파일이 없으면 확정하지 않고 404다(`compose`와 `bootRun`의 저장 위치가 다를 때). 응답은 `FileResponses.attachment`로, `Content-Disposition: attachment; filename="..."; filename*=UTF-8''...`(Spring의 `ContentDisposition`이 따옴표를 이스케이프하고 UTF-8 이름을 인코딩)과 `application/octet-stream`, `no-store`다. 외주 단계의 `GET /api/files/{id}/download`도 이 응답을 쓴다.

**Files:**
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/repository/ProductRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/repository/OrderRepository.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/dto/LicenseKeyResponse.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/dto/DownloadFile.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/service/PurchaseService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/service/OrderConfirmScheduler.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/config/SchedulingConfig.java`
- Modify: `codemarket/src/test/resources/application-test.yaml`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/file/FileResponses.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/service/DownloadService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/controller/PurchaseApiController.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/controller/DownloadController.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/order/PurchaseApiTest.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/order/DownloadTest.java`

**Interfaces:**
- Consumes: Task 5의 `OrderService`, `PaymentGateway.refund`, `OrderRepository.findWithLockById`; `Order.confirm(LocalDateTime)`(여러 번 불러도 안전), `Order.refund(LocalDateTime)`(`PAID`가 아니면 409), `License.revoke`, `Payment.markRefunded`, `FileStorage.open(String) → Resource`, `ProductVersion.getFile()`
- Produces: `PurchaseService.CONFIRM_AFTER = Duration.ofDays(7)`, `revealLicense(long orderId, long buyerId) → String`, `refund(long orderId, long buyerId)`, `confirmOverdue() → int`
- Produces: `OrderConfirmScheduler.confirmOverdueOrders()`(`cron = "0 0 * * * *"`, `Asia/Seoul`), `SchedulingConfig`(`@EnableScheduling`, `app.scheduling.enabled`가 `false`면 꺼짐)
- Produces: `DownloadService.prepare(long productId, long versionId, long viewerId, boolean admin) → DownloadFile(String storageKey, String filename)`, `FileResponses.attachment(Resource, String filename) → ResponseEntity<Resource>`
- Produces: `OrderRepository.findWithLockByBuyerIdAndProductIdAndStatusIn(Long, Long, Collection<OrderStatus>)`, `findIdsByStatusPaidBefore(OrderStatus, LocalDateTime) → List<Long>`; `ProductRepository.decreaseSales(long) → int`
- Produces: `POST /api/orders/{id}/license/reveal` → `{ licenseKey }`, `POST /api/orders/{id}/refund`, `GET /api/products/{productId}/versions/{versionId}/download`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/order/PurchaseApiTest.java`**

```java
package kr.ac.mjc.codemarket.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.order.model.License;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.model.Payment;
import kr.ac.mjc.codemarket.order.model.PaymentStatus;
import kr.ac.mjc.codemarket.order.repository.LicenseRepository;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.order.repository.PaymentRepository;
import kr.ac.mjc.codemarket.order.service.OrderConfirmScheduler;
import kr.ac.mjc.codemarket.order.service.OrderQueryService;
import kr.ac.mjc.codemarket.order.service.OrderService;
import kr.ac.mjc.codemarket.order.service.PurchaseService;
import kr.ac.mjc.codemarket.support.FakePaymentGateway;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

class PurchaseApiTest extends IntegrationTestBase {

    @Autowired
    private OrderService orderService;
    @Autowired
    private OrderQueryService orderQueries;
    @Autowired
    private OrderConfirmScheduler scheduler;
    @Autowired
    private PurchaseService purchases;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private LicenseRepository licenses;
    @Autowired
    private PaymentRepository payments;
    @Autowired
    private ProductRepository products;

    private User buyer;
    private Product product;
    private LicenseTier tier;

    @BeforeEach
    void setUp() {
        User seller = testUsers.createSeller("seller@example.com", "박지훈");
        buyer = testUsers.create("buyer@example.com", "김민준");
        product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        tier = testProducts.firstTier(product);
    }

    private long paidOrder(User who) {
        long id = orderService.create(who.getId(), tier.getId());
        orderService.pay(id, who.getId(), true);
        return id;
    }

    private ResultActions action(User as, long orderId, String action) throws Exception {
        return mvc.perform(post("/api/orders/" + orderId + "/" + action).with(user(testUsers.principal(as))).with(csrf()));
    }

    private Order order(long id) {
        return orders.findById(id).orElseThrow();
    }

    @Test
    void revealingTheKeyConfirmsThePurchase() throws Exception {
        long id = paidOrder(buyer);
        String key = licenses.findByOrderId(id).orElseThrow().getLicenseKey();

        action(buyer, id, "license/reveal").andExpect(status().isOk()).andExpect(jsonPath("$.data.licenseKey").value(key));
        assertThat(order(id).getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(order(id).getConfirmedAt()).isEqualTo(LocalDateTime.now(clock));

        clock.advance(Duration.ofHours(1));
        action(buyer, id, "license/reveal").andExpect(status().isOk()).andExpect(jsonPath("$.data.licenseKey").value(key));
        assertThat(order(id).getConfirmedAt()).isEqualTo(LocalDateTime.now(clock).minusHours(1));
    }

    @Test
    void keyIsOnlyForThePayingBuyer() throws Exception {
        long pending = orderService.create(buyer.getId(), tier.getId());
        action(buyer, pending, "license/reveal").andExpect(status().isConflict());

        long paid = paidOrder(testUsers.create("other@example.com", "다른구매자"));
        action(buyer, paid, "license/reveal").andExpect(status().isNotFound());
    }

    @Test
    void refundRevokesLicenseCountsDownAndReturnsMoney() throws Exception {
        long id = paidOrder(buyer);
        Payment payment = payments.findByOrderId(id).orElseThrow();

        action(buyer, id, "refund").andExpect(status().isOk());

        assertThat(order(id).getStatus()).isEqualTo(OrderStatus.REFUNDED);
        assertThat(order(id).getRefundedAt()).isEqualTo(LocalDateTime.now(clock));
        License license = licenses.findByOrderId(id).orElseThrow();
        assertThat(license.isRevoked()).isTrue();
        Payment refunded = payments.findByOrderId(id).orElseThrow();
        assertThat(refunded.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(refunded.getRefundedAt()).isEqualTo(LocalDateTime.now(clock));
        assertThat(paymentGateway.refunds()).containsExactly(new FakePaymentGateway.Refund(payment.getGatewayTxId(), 29_000));
        assertThat(products.findById(product.getId()).orElseThrow().getSalesCount()).isZero();
        assertThat(orderQueries.hasPurchased(buyer.getId(), product.getId())).isFalse();

        action(buyer, id, "license/reveal").andExpect(status().isConflict());
        assertThat(orderService.create(buyer.getId(), tier.getId())).isNotEqualTo(id);
    }

    @Test
    void confirmedOrderCannotBeRefunded() throws Exception {
        long id = paidOrder(buyer);
        action(buyer, id, "license/reveal").andExpect(status().isOk());
        action(buyer, id, "refund")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("다운로드나 라이선스 키 확인 전에만 환불할 수 있습니다."));
        assertThat(paymentGateway.refunds()).isEmpty();
    }

    @Test
    void refundIsOnceAndOnlyForTheBuyer() throws Exception {
        long id = paidOrder(buyer);
        User stranger = testUsers.create("stranger@example.com", "다른회원");
        action(stranger, id, "refund").andExpect(status().isNotFound());

        action(buyer, id, "refund").andExpect(status().isOk());
        action(buyer, id, "refund").andExpect(status().isConflict());
        assertThat(paymentGateway.refunds()).hasSize(1);
    }

    @Test
    void sevenDaysAfterPaymentRefundIsClosedEvenBeforeTheJobRuns() throws Exception {
        long early = paidOrder(buyer);
        clock.advance(Duration.ofDays(7).minusMinutes(1));
        action(buyer, early, "refund").andExpect(status().isOk());

        long late = paidOrder(buyer);
        clock.advance(Duration.ofDays(7));
        action(buyer, late, "refund")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("결제 후 7일이 지나 구매가 확정되었습니다. 환불할 수 없습니다."));
    }

    @Test
    void hourlyJobConfirmsOrdersPaidSevenDaysAgo() {
        long old = paidOrder(buyer);
        User refunder = testUsers.create("refund@example.com", "환불회원");
        long refunded = paidOrder(refunder);
        purchases.refund(refunded, refunder.getId());
        clock.advance(Duration.ofDays(1));
        long recent = paidOrder(testUsers.create("recent@example.com", "최근회원"));
        clock.advance(Duration.ofDays(6));

        scheduler.confirmOverdueOrders();

        assertThat(order(old).getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(order(old).getConfirmedAt()).isEqualTo(LocalDateTime.now(clock));
        assertThat(order(recent).getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(order(refunded).getStatus()).isEqualTo(OrderStatus.REFUNDED);
        assertThat(purchases.confirmOverdue()).isZero();
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/order/DownloadTest.java`**

```java
package kr.ac.mjc.codemarket.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.file.FileStorage;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.order.service.OrderService;
import kr.ac.mjc.codemarket.order.service.PurchaseService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

class DownloadTest extends IntegrationTestBase {

    @Autowired
    private OrderService orderService;
    @Autowired
    private PurchaseService purchases;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private ProductRepository products;
    @Autowired
    private ProductVersionRepository versions;
    @Autowired
    private StoredFileRepository files;
    @Autowired
    private UserRepository users;
    @Autowired
    private FileStorage storage;

    private User seller;
    private User buyer;
    private Product product;
    private ProductVersion version;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        buyer = testUsers.create("buyer@example.com", "김민준");
        product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        version = versions.findByProductIdOrderByIdDesc(product.getId()).getFirst();
    }

    private long paidOrder(User who) {
        long id = orderService.create(who.getId(), testProducts.firstTier(product).getId());
        orderService.pay(id, who.getId(), true);
        return id;
    }

    private ResultActions download(User as, long productId, long versionId) throws Exception {
        return mvc.perform(get("/api/products/" + productId + "/versions/" + versionId + "/download").with(user(testUsers.principal(as))));
    }

    private OrderStatus statusOf(long orderId) {
        return orders.findById(orderId).orElseThrow().getStatus();
    }

    @Test
    void firstDownloadConfirmsThePurchase() throws Exception {
        long orderId = paidOrder(buyer);

        download(buyer, product.getId(), version.getId())
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/octet-stream"))
                .andExpect(content().bytes("ExcelBot Pro 1.0.0".getBytes(StandardCharsets.UTF_8)))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"ExcelBot Pro-1.0.0.zip\"; filename*=UTF-8''ExcelBot%20Pro-1.0.0.zip"));

        assertThat(statusOf(orderId)).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(orders.findById(orderId).orElseThrow().getConfirmedAt()).isEqualTo(LocalDateTime.now(clock));
    }

    @Test
    void sellerAndAdminDownloadWithoutBuying() throws Exception {
        download(seller, product.getId(), version.getId()).andExpect(status().isOk());
        download(testUsers.createAdmin("admin@example.com", "운영자"), product.getId(), version.getId()).andExpect(status().isOk());
    }

    @Test
    void anonymousAndNonBuyersAreRejected() throws Exception {
        mvc.perform(get("/api/products/" + product.getId() + "/versions/" + version.getId() + "/download"))
                .andExpect(status().isUnauthorized());
        download(testUsers.create("stranger@example.com", "다른회원"), product.getId(), version.getId())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("구매한 회원만 내려받을 수 있습니다."));
    }

    @Test
    void pendingAndRefundedOrdersDoNotCount() throws Exception {
        orderService.create(buyer.getId(), testProducts.firstTier(product).getId());
        download(buyer, product.getId(), version.getId()).andExpect(status().isForbidden());

        User refunder = testUsers.create("refund@example.com", "환불회원");
        long refunded = paidOrder(refunder);
        purchases.refund(refunded, refunder.getId());
        download(refunder, product.getId(), version.getId()).andExpect(status().isForbidden());
    }

    @Test
    void buyersKeepDownloadingAfterProductIsHiddenOrSellerLeaves() throws Exception {
        long orderId = paidOrder(buyer);
        Product hidden = products.findById(product.getId()).orElseThrow();
        hidden.hideForWithdrawal();
        products.save(hidden);
        seller.withdraw(LocalDateTime.now(clock));
        users.save(seller);

        download(buyer, product.getId(), version.getId()).andExpect(status().isOk());
        assertThat(statusOf(orderId)).isEqualTo(OrderStatus.CONFIRMED);

        download(testUsers.create("stranger@example.com", "다른회원"), product.getId(), version.getId())
                .andExpect(status().isNotFound());
    }

    @Test
    void versionMustBelongToTheProduct() throws Exception {
        paidOrder(buyer);
        Product other = testProducts.published(seller, "다른 상품", 10_000);
        long otherVersion = versions.findByProductIdOrderByIdDesc(other.getId()).getFirst().getId();

        download(buyer, product.getId(), otherVersion).andExpect(status().isNotFound());
        download(buyer, product.getId(), 999_999L).andExpect(status().isNotFound());
    }

    @Test
    void missingFileIsNotFoundAndDoesNotConfirm() throws Exception {
        long orderId = paidOrder(buyer);
        storage.delete(files.findById(version.getFile().getId()).orElseThrow().getStorageKey());

        download(buyer, product.getId(), version.getId())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("파일을 찾을 수 없습니다."));
        assertThat(statusOf(orderId)).isEqualTo(OrderStatus.PAID);
    }

    @Test
    void fileNameIsEncodedSoItCannotBreakTheHeader() throws Exception {
        byte[] content = "v2".getBytes(StandardCharsets.UTF_8);
        String key = storage.save(new ByteArrayInputStream(content));
        StoredFile file = files.save(new StoredFile(seller, "엑셀봇 \"최신\"; v2.zip", key, content.length, "application/octet-stream", false));
        ProductVersion v2 = versions.save(new ProductVersion(product, "2.0.0", "새 버전", file));

        download(seller, product.getId(), v2.getId())
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", allOf(
                        startsWith("attachment; filename=\""),
                        containsString("\\\"; v2.zip\""),
                        endsWith("; filename*=UTF-8''%EC%97%91%EC%85%80%EB%B4%87%20%22%EC%B5%9C%EC%8B%A0%22%3B%20v2.zip"),
                        not(containsString("\n")))));
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*PurchaseApiTest' --tests '*DownloadTest'`

Expected: FAIL. 컴파일 오류 `cannot find symbol`. `PurchaseService`, `OrderConfirmScheduler`가 아직 없다.

- [ ] **Step 3: 구현한다**

`application-test.yaml`은 테스트 설정이지만 `SchedulingConfig`와 함께 바뀌므로 이 단계에 둔다(맨 아래 `scheduling` 두 줄이 추가된다).

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/repository/ProductRepository.java`**

```java
package kr.ac.mjc.codemarket.market.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    interface CategoryCount {
        ProductCategory getCategory();

        long getCount();
    }

    interface TechCount {
        String getTech();

        long getCount();
    }

    List<Product> findBySellerIdAndStatusIn(Long sellerId, Collection<ProductStatus> statuses);

    @Query("select p.category as category, count(p) as count from Product p where p.status = :status group by p.category")
    List<CategoryCount> countByCategory(@Param("status") ProductStatus status);

    @Query("select t as tech, count(p) as count from Product p join p.techStack t where p.status = :status group by t order by count(p) desc, t asc")
    List<TechCount> countByTech(@Param("status") ProductStatus status, Pageable pageable);

    /** 최근 판매가 많은 공개 상품. 이번 주 판매가 같으면 전체 판매 수로 정렬한다. */
    @Query("""
            select p from Product p
            where p.status = kr.ac.mjc.codemarket.market.model.ProductStatus.PUBLISHED
            order by (select count(o) from Order o where o.product = p and o.status in :paid and o.paidAt >= :since) desc,
                     p.salesCount desc, p.id desc
            """)
    List<Product> findPopularSince(@Param("paid") Collection<OrderStatus> paid, @Param("since") LocalDateTime since, Pageable pageable);

    /**
     * 공개 상품이면 판매 수를 1 올리고 바뀐 행 수를 돌려준다. 엔티티의 @Version 검사 대신 조건부 UPDATE를 써서
     * 같은 상품을 동시에 산 사람끼리 409로 충돌하지 않는다. version도 올려, 그사이 상품을 숨기거나 고친 요청
     * (탈퇴 처리 포함)은 낙관적 잠금으로 실패하게 한다.
     */
    @Modifying
    @Query("""
            update Product p set p.salesCount = p.salesCount + 1, p.version = p.version + 1
            where p.id = :id and p.status = kr.ac.mjc.codemarket.market.model.ProductStatus.PUBLISHED
            """)
    int increaseSalesIfPublished(@Param("id") long id);

    /** 환불하면 판매 수를 1 줄인다. 0 밑으로 내려가지 않는다. */
    @Modifying
    @Query("update Product p set p.salesCount = p.salesCount - 1 where p.id = :id and p.salesCount > 0")
    int decreaseSales(@Param("id") long id);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/repository/OrderRepository.java`**

```java
package kr.ac.mjc.codemarket.order.repository;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<Order, Long> {

    boolean existsByBuyerIdAndProductIdAndStatusIn(Long buyerId, Long productId, Collection<OrderStatus> statuses);

    boolean existsByProduct_Seller_IdAndStatus(Long sellerId, OrderStatus status);

    /** 행 잠금으로 같은 주문의 결제·환불·확정이 동시에 진행되지 않게 한다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Order> findWithLockById(Long id);

    Optional<Order> findFirstByBuyerIdAndLicenseTierIdAndStatusOrderByIdDesc(Long buyerId, Long licenseTierId, OrderStatus status);

    /** 다운로드로 구매를 확정할 때 환불과 겹치지 않도록 잠근다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Order> findWithLockByBuyerIdAndProductIdAndStatusIn(Long buyerId, Long productId, Collection<OrderStatus> statuses);

    @Query("select o.id from Order o where o.status = :status and o.paidAt <= :cutoff order by o.id")
    List<Long> findIdsByStatusPaidBefore(@Param("status") OrderStatus status, @Param("cutoff") LocalDateTime cutoff);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/dto/LicenseKeyResponse.java`**

```java
package kr.ac.mjc.codemarket.order.dto;

/** 구매자 본인에게만 돌려준다. 로그에 남기지 않는다. */
public record LicenseKeyResponse(String licenseKey) {
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/dto/DownloadFile.java`**

```java
package kr.ac.mjc.codemarket.order.dto;

/** 권한 확인을 마친 다운로드 대상. 파일을 보내는 동안 DB 연결을 잡지 않도록 트랜잭션 밖으로 이 값만 넘긴다. */
public record DownloadFile(String storageKey, String filename) {
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/service/PurchaseService.java`**

```java
package kr.ac.mjc.codemarket.order.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.payment.PaymentGateway;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.order.model.License;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.model.Payment;
import kr.ac.mjc.codemarket.order.repository.LicenseRepository;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.order.repository.PaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 구매 확정과 환불(스펙 7.2의 3, 4단계). 확정은 첫 다운로드, 라이선스 키 보기, 결제 후 7일 중 가장 빠른 때 일어나고,
 * 환불은 확정 전에만 된다. 다운로드에서의 확정은 DownloadService가 한다.
 */
@Service
public class PurchaseService {

    /** 결제 후 이 기간이 지나면 자동으로 구매가 확정되어 환불할 수 없다. */
    public static final Duration CONFIRM_AFTER = Duration.ofDays(7);

    private static final Logger log = LoggerFactory.getLogger(PurchaseService.class);

    private final OrderRepository orders;
    private final LicenseRepository licenses;
    private final PaymentRepository payments;
    private final ProductRepository products;
    private final PaymentGateway gateway;
    private final TransactionTemplate tx;
    private final Clock clock;

    public PurchaseService(OrderRepository orders, LicenseRepository licenses, PaymentRepository payments, ProductRepository products,
            PaymentGateway gateway, TransactionTemplate tx, Clock clock) {
        this.orders = orders;
        this.licenses = licenses;
        this.payments = payments;
        this.products = products;
        this.gateway = gateway;
        this.tx = tx;
        this.clock = clock;
    }

    /** 키를 보여 주면 구매가 확정된다. 이미 확정된 주문은 다시 봐도 된다. */
    @Transactional
    public String revealLicense(long orderId, long buyerId) {
        Order order = ownOrder(orderId, buyerId);
        order.confirm(LocalDateTime.now(clock));
        return licenses.findByOrderId(orderId)
                .filter(license -> !license.isRevoked())
                .map(License::getLicenseKey)
                .orElseThrow(() -> BusinessException.conflict("사용할 수 없는 라이선스입니다."));
    }

    @Transactional
    public void refund(long orderId, long buyerId) {
        Order order = ownOrder(orderId, buyerId);
        LocalDateTime now = LocalDateTime.now(clock);
        // 자동 확정 작업이 아직 돌지 않았어도 7일이 지났으면 환불하지 않는다.
        if (order.getStatus() == OrderStatus.PAID && !now.isBefore(order.getPaidAt().plus(CONFIRM_AFTER))) {
            throw BusinessException.conflict("결제 후 7일이 지나 구매가 확정되었습니다. 환불할 수 없습니다.");
        }
        order.refund(now);
        licenses.findByOrderId(orderId).ifPresent(license -> license.revoke(now));
        Payment payment = payments.findByOrderId(orderId)
                .orElseThrow(() -> new IllegalStateException("Paid order has no payment: " + orderId));
        payment.markRefunded(now);
        products.decreaseSales(order.getProduct().getId());
        // 돈을 돌려주는 호출은 마지막에 한다. 앞의 DB 변경이 실패하면 호출되지 않는다.
        gateway.refund(payment.getGatewayTxId(), payment.getAmount());
    }

    /** 결제 후 7일이 지난 PAID 주문을 확정하고 건수를 돌려준다. 한 건씩 따로 트랜잭션을 써서 한 건의 실패가 나머지를 막지 않는다. */
    public int confirmOverdue() {
        LocalDateTime cutoff = LocalDateTime.now(clock).minus(CONFIRM_AFTER);
        int confirmed = 0;
        for (Long id : orders.findIdsByStatusPaidBefore(OrderStatus.PAID, cutoff)) {
            try {
                Boolean done = tx.execute(status -> orders.findWithLockById(id)
                        .filter(order -> order.getStatus() == OrderStatus.PAID)
                        .map(order -> {
                            order.confirm(LocalDateTime.now(clock));
                            return true;
                        })
                        .orElse(false));
                if (Boolean.TRUE.equals(done)) {
                    confirmed++;
                }
            } catch (RuntimeException e) {
                log.warn("Order auto-confirm failed: id={}", id, e);
            }
        }
        return confirmed;
    }

    private Order ownOrder(long orderId, long buyerId) {
        return orders.findWithLockById(orderId)
                .filter(order -> order.isBoughtBy(buyerId))
                .orElseThrow(() -> BusinessException.notFound("주문을 찾을 수 없습니다."));
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/service/OrderConfirmScheduler.java`**

```java
package kr.ac.mjc.codemarket.order.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 매시 정각에 결제 후 7일이 지난 주문을 구매 확정한다(스펙 7.6). */
@Component
public class OrderConfirmScheduler {

    private static final Logger log = LoggerFactory.getLogger(OrderConfirmScheduler.class);

    private final PurchaseService purchases;

    public OrderConfirmScheduler(PurchaseService purchases) {
        this.purchases = purchases;
    }

    @Scheduled(cron = "0 0 * * * *", zone = "Asia/Seoul")
    public void confirmOverdueOrders() {
        int confirmed = purchases.confirmOverdue();
        if (confirmed > 0) {
            log.info("Auto-confirmed {} orders paid more than 7 days ago", confirmed);
        }
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/config/SchedulingConfig.java`**

```java
package kr.ac.mjc.codemarket.common.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * @Scheduled 작업을 켠다. 테스트는 시계를 직접 움직이고 작업 메서드를 불러 확인하므로,
 * application-test.yaml에서 app.scheduling.enabled=false로 꺼서 정각에 작업이 끼어들지 않게 한다.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
```

**`codemarket/src/test/resources/application-test.yaml`**

```yaml
spring:
  datasource:
    url: jdbc:mysql://${TEST_DB_HOST:localhost}:${TEST_DB_PORT:3307}/codemarket_test?sslMode=DISABLED&allowPublicKeyRetrieval=true&characterEncoding=UTF-8
    username: codemarket
    password: codemarket
  jpa:
    hibernate:
      ddl-auto: create

app:
  security:
    hash-salt: test-salt
  storage:
    root: ${java.io.tmpdir}/codemarket-test-storage
  # 정각에 자동 처리 작업이 테스트 사이에 끼어들지 않게 끈다. 테스트는 작업 메서드를 직접 부른다.
  scheduling:
    enabled: false
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/file/FileResponses.java`**

```java
package kr.ac.mjc.codemarket.common.file;

import java.nio.charset.StandardCharsets;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * 비공개 파일 응답. 권한 확인은 부르는 쪽이 끝낸 뒤에 쓴다. 상품 파일 다운로드가 쓰고,
 * 외주 단계의 채팅·납품 파일 다운로드(GET /api/files/{id}/download)도 같은 응답을 쓴다.
 */
public final class FileResponses {

    private FileResponses() {
    }

    /**
     * 브라우저가 열지 않고 내려받게 한다. 이름은 RFC 5987 방식(filename*=UTF-8'')으로 인코딩되므로
     * 한글, 따옴표, 세미콜론이 헤더를 깨지 못한다. nosniff 헤더는 Spring Security가 붙인다.
     */
    public static ResponseEntity<Resource> attachment(Resource resource, String filename) {
        ContentDisposition disposition = ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .cacheControl(CacheControl.noStore())
                .body(resource);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/service/DownloadService.java`**

```java
package kr.ac.mjc.codemarket.order.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.file.FileStorage;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.dto.DownloadFile;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 상품 파일 다운로드 권한. 결제한 구매자(PAID, CONFIRMED), 판매자, 관리자만 받는다.
 * 상품이 숨겨지거나 재심사 중이어도, 판매자가 탈퇴해도 이미 산 사람은 계속 받는다.
 */
@Service
public class DownloadService {

    private static final List<OrderStatus> PURCHASED = List.of(OrderStatus.PAID, OrderStatus.CONFIRMED);

    private final ProductVersionRepository versions;
    private final OrderRepository orders;
    private final FileStorage storage;
    private final Clock clock;

    public DownloadService(ProductVersionRepository versions, OrderRepository orders, FileStorage storage, Clock clock) {
        this.versions = versions;
        this.orders = orders;
        this.storage = storage;
        this.clock = clock;
    }

    @Transactional
    public DownloadFile prepare(long productId, long versionId, long viewerId, boolean admin) {
        ProductVersion version = versions.findById(versionId)
                .filter(v -> v.getProduct().getId() == productId)
                .orElseThrow(() -> BusinessException.notFound("파일을 찾을 수 없습니다."));
        Product product = version.getProduct();
        List<Order> owned = List.of();
        if (!product.isOwnedBy(viewerId) && !admin) {
            owned = orders.findWithLockByBuyerIdAndProductIdAndStatusIn(viewerId, productId, PURCHASED);
            if (owned.isEmpty()) {
                // 공개되지 않은 상품은 있는지조차 알리지 않는다.
                if (product.getStatus() != ProductStatus.PUBLISHED) {
                    throw BusinessException.notFound("파일을 찾을 수 없습니다.");
                }
                throw BusinessException.forbidden("구매한 회원만 내려받을 수 있습니다.");
            }
        }
        StoredFile file = version.getFile();
        if (!storage.open(file.getStorageKey()).isReadable()) {
            throw BusinessException.notFound("파일을 찾을 수 없습니다.");
        }
        // 첫 다운로드에서 구매가 확정된다. 이후로는 환불할 수 없다.
        LocalDateTime now = LocalDateTime.now(clock);
        owned.forEach(order -> order.confirm(now));
        return new DownloadFile(file.getStorageKey(), file.getOriginalName());
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/controller/PurchaseApiController.java`**

```java
package kr.ac.mjc.codemarket.order.controller;

import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.order.dto.LicenseKeyResponse;
import kr.ac.mjc.codemarket.order.service.PurchaseService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders/{id}")
public class PurchaseApiController {

    private final PurchaseService purchases;

    public PurchaseApiController(PurchaseService purchases) {
        this.purchases = purchases;
    }

    @PostMapping("/license/reveal")
    public ApiResponse<LicenseKeyResponse> reveal(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(new LicenseKeyResponse(purchases.revealLicense(id, principal.getId())));
    }

    @PostMapping("/refund")
    public ApiResponse<Void> refund(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        purchases.refund(id, principal.getId());
        return ApiResponse.ok();
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/controller/DownloadController.java`**

```java
package kr.ac.mjc.codemarket.order.controller;

import kr.ac.mjc.codemarket.common.file.FileResponses;
import kr.ac.mjc.codemarket.common.file.FileStorage;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.order.dto.DownloadFile;
import kr.ac.mjc.codemarket.order.service.DownloadService;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DownloadController {

    private final DownloadService downloads;
    private final FileStorage storage;

    public DownloadController(DownloadService downloads, FileStorage storage) {
        this.downloads = downloads;
        this.storage = storage;
    }

    /** 권한 확인과 구매 확정은 트랜잭션 안에서 끝내고, 파일은 트랜잭션 밖에서 보낸다. */
    @GetMapping("/api/products/{productId}/versions/{versionId}/download")
    public ResponseEntity<Resource> download(@PathVariable long productId, @PathVariable long versionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        DownloadFile file = downloads.prepare(productId, versionId, principal.getId(), principal.isAdmin());
        return FileResponses.attachment(storage.open(file.storageKey()), file.filename());
    }
}
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*PurchaseApiTest' --tests '*DownloadTest'`

Expected: `BUILD SUCCESSFUL`, 15개 통과

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 343개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 구매 확정, 환불, 자동 확정, 상품 다운로드 추가"
```


---

### Task 7: 상품 상세(M02)와 마크다운 렌더러

`MarkdownRenderer`는 상품 설명, 이슈 본문, 판매자 소개가 같이 쓰는 한곳이다(스펙 7.12). commonmark 0.32.0으로 원본 HTML은 이스케이프하고, 링크와 이미지 주소는 http, https, mailto만 남긴다. 기본 정화기는 `data:`를 허용하므로 직접 목록을 준다. `th:utext`는 이 결과에만 쓴다.

M02는 시안(`design/product.html`)을 옮긴다. 공개 상품은 누구나, 공개되지 않은 상품은 판매자와 관리자만 보고(경고 띠 표시) 그 밖에는 404다. 구매 상자는 `buyState`로 정한다: 로그인 전이면 "로그인하고 구매하기"(`/login?next=/products/{id}`, Task 1), 본인 상품이면 수정 링크, 이미 샀으면 내 정보 링크, 판매 중 등급이 없거나 공개 상품이 아니면 비활성 버튼, 그 밖에는 등급 라디오와 "구매하기"(주문을 만들고 `/checkout/{id}`로). 리뷰 탭은 팀원 1의 자리만 둔다: `<div id="reviews" data-product-id="...">`와 `/js/review.js` 스크립트 태그(파일이 없으면 브라우저가 404를 콘솔에 남길 뿐 화면은 깨지지 않는다). 이슈 탭은 3단계의 M03(`/products/{id}/issues`)으로 가는 링크이고, 판매자 카드의 이슈 응답률과 "문의하기"(채팅)는 각각 3단계와 외주 단계에서 붙인다. 시안의 파일 검사 표시와 신고 링크는 스펙 1, 11장에 따라 뺐다.

**Files:**
- Modify: `codemarket/build.gradle`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/markdown/MarkdownRenderer.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/repository/ProductRepository.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/dto/ProductDetail.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/service/ProductDetailService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/controller/ProductPageController.java`
- Create: `codemarket/src/main/resources/templates/market/detail.html`
- Create: `codemarket/src/main/resources/static/js/product.js`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/common/markdown/MarkdownRendererTest.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/market/ProductPageTest.java`

**Interfaces:**
- Consumes: Task 3의 `MarketQueryService.cards(List<Product>)`, `market/fragments :: productCard`, `SellerCard.initialOf`; Task 2의 `ProductOptions`; `OrderQueryService.hasPurchased(long, long)`; Task 5의 `OrderService`(테스트)
- Produces: `MarkdownRenderer.render(String markdown) → String`(빈 값이면 `""`)
- Produces: `ProductDetail`(+ `Version(version, date, changelog)`, `Tier(id, label, description, price)`, `Seller(userId, nickname, initial, headline, productCount)`), `ProductDetail.buyState(boolean owner, boolean loggedIn, boolean purchased, boolean published, boolean hasTiers) → "OWNER"|"LOGIN"|"PURCHASED"|"UNAVAILABLE"|"BUY"`
- Produces: `ProductDetailService.detail(long productId, Long viewerId, boolean admin) → ProductDetail`; `ProductRepository.countBySellerIdAndStatus(Long, ProductStatus)`, `findTop4ByStatusAndCategoryAndIdNotOrderBySalesCountDescIdDesc(ProductStatus, ProductCategory, Long)`
- Produces: `GET /products/{id}`, `static/js/product.js`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/common/markdown/MarkdownRendererTest.java`**

```java
package kr.ac.mjc.codemarket.common.markdown;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MarkdownRendererTest {

    private final MarkdownRenderer renderer = new MarkdownRenderer();

    @Test
    void rendersCommonMarkdown() {
        String html = renderer.render("## 주요 기능\n- 녹화\n- **일괄** 처리\n\n`code`");
        assertThat(html).contains("<h2>주요 기능</h2>", "<li>녹화</li>", "<strong>일괄</strong>", "<code>code</code>");
    }

    @Test
    void rawHtmlIsEscaped() {
        assertThat(renderer.render("<script>alert(1)</script>")).doesNotContain("<script>").contains("&lt;script&gt;");
        assertThat(renderer.render("안녕 <img src=x onerror=alert(1)>")).doesNotContain("<img").contains("&lt;img");
        assertThat(renderer.render("```\n<b>굵게</b>\n```")).contains("<pre><code>&lt;b&gt;굵게&lt;/b&gt;");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "[눌러 보세요](javascript:alert(1))",
            "[눌러 보세요](JaVaScRiPt:alert(1))",
            "[눌러 보세요](&#106;avascript:alert(1))",
            "[눌러 보세요](data:text/html;base64,PHNjcmlwdD4=)",
            "[눌러 보세요](vbscript:msgbox(1))"})
    void dangerousLinksLoseTheirAddress(String markdown) {
        String html = renderer.render(markdown);
        assertThat(html).contains("href=\"\"").doesNotContainIgnoringCase("script:").doesNotContain("data:");
    }

    @Test
    void dangerousImageSourcesAreRemoved() {
        assertThat(renderer.render("![그림](javascript:alert(1))")).contains("src=\"\"").doesNotContain("javascript");
    }

    @Test
    void safeLinksStayAndOpenWithoutReferrer() {
        assertThat(renderer.render("[사이트](https://example.com/a?b=1)"))
                .contains("<a rel=\"nofollow noopener noreferrer\" href=\"https://example.com/a?b=1\">사이트</a>");
        assertThat(renderer.render("[메일](mailto:help@example.com)")).contains("href=\"mailto:help@example.com\"");
        assertThat(renderer.render("![화면](https://example.com/shot.png)")).contains("src=\"https://example.com/shot.png\"");
    }

    @Test
    void emptyInputGivesEmptyHtml() {
        assertThat(renderer.render(null)).isEmpty();
        assertThat(renderer.render("  \n ")).isEmpty();
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/market/ProductPageTest.java`**

```java
package kr.ac.mjc.codemarket.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import kr.ac.mjc.codemarket.market.dto.ProductCard;
import kr.ac.mjc.codemarket.market.dto.ProductDetail;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.order.service.OrderService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class ProductPageTest extends IntegrationTestBase {

    @Autowired
    private ProductRepository products;
    @Autowired
    private LicenseTierRepository tiers;
    @Autowired
    private OrderService orderService;

    private User seller;
    private Product product;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        product = testProducts.published(seller, ProductType.EXECUTABLE, ProductCategory.AUTOMATION, "ExcelBot Pro", 29_000,
                p -> p.updateDetails(ProductCategory.AUTOMATION, "ExcelBot Pro", "엑셀 반복작업 자동화",
                        "## 주요 기능\n- 녹화\n\n<script>alert(1)</script>\n\n[위험](javascript:alert(1))", "https://example.com/demo",
                        List.of(), List.of("Windows"), List.of("C#")));
    }

    private ProductDetail detail(MockHttpServletRequestBuilder request) throws Exception {
        return (ProductDetail) mvc.perform(request).andExpect(status().isOk()).andReturn().getModelAndView().getModel().get("detail");
    }

    private String path() {
        return "/products/" + product.getId();
    }

    @Test
    void descriptionIsRenderedAsSafeMarkdown() throws Exception {
        mvc.perform(get(path()))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("<h2>주요 기능</h2>"),
                        containsString("<li>녹화</li>"),
                        containsString("&lt;script&gt;alert(1)&lt;/script&gt;"),
                        not(containsString("<script>alert(1)")),
                        not(containsString("javascript:alert")),
                        containsString("엑셀 반복작업 자동화"),
                        containsString("href=\"https://example.com/demo\""))));
    }

    @Test
    void anonymousIsAskedToLogInAndComeBack() throws Exception {
        assertThat(detail(get(path())).buyState()).isEqualTo("LOGIN");
        mvc.perform(get(path()))
                .andExpect(content().string(allOf(
                        containsString("로그인하고 구매하기"),
                        containsString("href=\"/login?next=/products/" + product.getId() + "\""),
                        not(containsString("data-buy")))));
    }

    @Test
    void buyerSeesActiveTiersCheapestFirst() throws Exception {
        testProducts.tier(product, LicenseTierType.KEY, 59_000, 3);
        LicenseTier stopped = testProducts.tier(product, LicenseTierType.KEY, 99_000, null);
        stopped.deactivate();
        tiers.save(stopped);
        User buyer = testUsers.create("buyer@example.com", "김민준");

        ProductDetail detail = detail(get(path()).with(user(testUsers.principal(buyer))));
        assertThat(detail.buyState()).isEqualTo("BUY");
        assertThat(detail.tiers()).extracting(ProductDetail.Tier::label).containsExactly("라이선스 키 · 1대", "라이선스 키 · 3대");

        mvc.perform(get(path()).with(user(testUsers.principal(buyer))))
                .andExpect(content().string(allOf(
                        containsString("data-buy"),
                        containsString("name=\"license\" value=\"" + testProducts.firstTier(product).getId() + "\" checked"),
                        containsString("₩59,000"),
                        not(containsString("₩99,000")),
                        containsString("/js/product.js"))));
    }

    @Test
    void ownerAndPastBuyerGetOtherButtons() throws Exception {
        assertThat(detail(get(path()).with(user(testUsers.principal(seller)))).buyState()).isEqualTo("OWNER");

        User buyer = testUsers.create("buyer@example.com", "김민준");
        long orderId = orderService.create(buyer.getId(), testProducts.firstTier(product).getId());
        orderService.pay(orderId, buyer.getId(), true);
        assertThat(detail(get(path()).with(user(testUsers.principal(buyer)))).buyState()).isEqualTo("PURCHASED");
    }

    @Test
    void unpublishedProductIsOnlyForSellerAndAdmin() throws Exception {
        Product hidden = products.findById(product.getId()).orElseThrow();
        hidden.hide();
        products.save(hidden);

        mvc.perform(get(path())).andExpect(status().isNotFound());
        mvc.perform(get(path()).with(user(testUsers.principal(testUsers.create("buyer@example.com", "김민준")))))
                .andExpect(status().isNotFound());

        mvc.perform(get(path()).with(user(testUsers.principal(seller))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("마켓에 보이지 않습니다")));
        ProductDetail asAdmin = detail(get(path()).with(user(testUsers.principal(testUsers.createAdmin("admin@example.com", "운영자")))));
        assertThat(asAdmin.buyState()).isEqualTo("UNAVAILABLE");
    }

    @Test
    void reviewTabIsAPlaceholderForTeammateScript() throws Exception {
        mvc.perform(get(path()))
                .andExpect(content().string(allOf(
                        containsString("<div id=\"reviews\" data-product-id=\"" + product.getId() + "\"></div>"),
                        containsString("src=\"/js/review.js\""),
                        containsString("href=\"/products/" + product.getId() + "/issues\""))));
    }

    @Test
    void versionsNewestFirstAndRelatedProductsFromSameCategory() throws Exception {
        testProducts.version(product, "1.1.0");
        Product sameCategory = testProducts.published(seller, "같은 카테고리", 10_000);
        testProducts.published(seller, ProductType.SOURCE, ProductCategory.GAME, "다른 카테고리", 10_000, p -> {
        });

        ProductDetail detail = detail(get(path()));
        assertThat(detail.versions()).extracting(ProductDetail.Version::version).containsExactly("1.1.0", "1.0.0");
        assertThat(detail.latestVersion()).isEqualTo("1.1.0");
        assertThat(detail.related()).extracting(ProductCard::title).containsExactly("같은 카테고리");
        assertThat(detail.seller().productCount()).isEqualTo(3);

        mvc.perform(get(path()))
                .andExpect(content().string(allOf(
                        containsString("1.1.0 변경 내용"),
                        containsString("href=\"/products/" + sameCategory.getId() + "\""),
                        containsString("href=\"/creators/" + seller.getId() + "\""))));
    }

    @Test
    void unknownProductIsNotFound() throws Exception {
        mvc.perform(get("/products/999999")).andExpect(status().isNotFound());
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*MarkdownRendererTest' --tests '*ProductPageTest'`

Expected: FAIL. 컴파일 오류 `cannot find symbol`. `MarkdownRenderer`, `ProductDetail`이 아직 없다.

- [ ] **Step 3: 구현한다**

`build.gradle`에는 commonmark 한 줄(과 주석)만 추가된다. Gradle이 처음 한 번 라이브러리를 내려받는다.

**`codemarket/build.gradle`**

```groovy
plugins {
	id 'java'
	id 'org.springframework.boot' version '4.1.1'
	id 'io.spring.dependency-management' version '1.1.7'
}

group = 'kr.ac.mjc'
version = '0.0.1-SNAPSHOT'

java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(21)
	}
}

repositories {
	mavenCentral()
}

dependencies {
	implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
	implementation 'org.springframework.boot:spring-boot-starter-security'
	implementation 'org.springframework.boot:spring-boot-starter-thymeleaf'
	implementation 'org.springframework.boot:spring-boot-starter-validation'
	implementation 'org.springframework.boot:spring-boot-starter-webmvc'
	// 마크다운 렌더링(스펙 2장, 7.12). Spring Boot가 버전을 관리하지 않아 직접 적는다.
	implementation 'org.commonmark:commonmark:0.32.0'
	runtimeOnly 'com.mysql:mysql-connector-j'
	testImplementation 'org.springframework.boot:spring-boot-starter-data-jpa-test'
	testImplementation 'org.springframework.boot:spring-boot-starter-security-test'
	testImplementation 'org.springframework.boot:spring-boot-starter-thymeleaf-test'
	testImplementation 'org.springframework.boot:spring-boot-starter-validation-test'
	testImplementation 'org.springframework.boot:spring-boot-starter-webmvc-test'
	testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
}

// plain jar를 만들지 않아 Dockerfile이 jar 하나만 복사하게 한다.
tasks.named('jar') {
	enabled = false
}

tasks.named('test') {
	useJUnitPlatform()
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/markdown/MarkdownRenderer.java`**

```java
package kr.ac.mjc.codemarket.common.markdown;

import java.util.List;
import org.commonmark.node.Link;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.DefaultUrlSanitizer;
import org.commonmark.renderer.html.HtmlRenderer;
import org.springframework.stereotype.Component;

/**
 * 상품 설명, 이슈 본문, 판매자 소개의 마크다운을 HTML로 바꾸는 유일한 곳(스펙 7.12).
 * 원본 HTML은 이스케이프하고, 링크와 이미지 주소는 http, https, mailto만 남긴다(javascript:, data: 제거).
 * 템플릿의 th:utext는 이 클래스의 결과에만 쓴다.
 */
@Component
public class MarkdownRenderer {

    private final Parser parser = Parser.builder().build();

    private final HtmlRenderer renderer = HtmlRenderer.builder()
            .escapeHtml(true)
            .sanitizeUrls(true)
            .urlSanitizer(new DefaultUrlSanitizer(List.of("http", "https", "mailto")))
            .attributeProviderFactory(context -> (node, tagName, attributes) -> {
                if (node instanceof Link) {
                    attributes.put("rel", "nofollow noopener noreferrer");
                }
            })
            .build();

    public String render(String markdown) {
        if (markdown == null || markdown.isBlank()) {
            return "";
        }
        return renderer.render(parser.parse(markdown));
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/repository/ProductRepository.java`**

```java
package kr.ac.mjc.codemarket.market.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    interface CategoryCount {
        ProductCategory getCategory();

        long getCount();
    }

    interface TechCount {
        String getTech();

        long getCount();
    }

    List<Product> findBySellerIdAndStatusIn(Long sellerId, Collection<ProductStatus> statuses);

    long countBySellerIdAndStatus(Long sellerId, ProductStatus status);

    /** 상품 상세의 "함께 보면 좋은 상품": 같은 카테고리의 다른 공개 상품을 판매 수 순으로. */
    List<Product> findTop4ByStatusAndCategoryAndIdNotOrderBySalesCountDescIdDesc(ProductStatus status, ProductCategory category, Long id);

    @Query("select p.category as category, count(p) as count from Product p where p.status = :status group by p.category")
    List<CategoryCount> countByCategory(@Param("status") ProductStatus status);

    @Query("select t as tech, count(p) as count from Product p join p.techStack t where p.status = :status group by t order by count(p) desc, t asc")
    List<TechCount> countByTech(@Param("status") ProductStatus status, Pageable pageable);

    /** 최근 판매가 많은 공개 상품. 이번 주 판매가 같으면 전체 판매 수로 정렬한다. */
    @Query("""
            select p from Product p
            where p.status = kr.ac.mjc.codemarket.market.model.ProductStatus.PUBLISHED
            order by (select count(o) from Order o where o.product = p and o.status in :paid and o.paidAt >= :since) desc,
                     p.salesCount desc, p.id desc
            """)
    List<Product> findPopularSince(@Param("paid") Collection<OrderStatus> paid, @Param("since") LocalDateTime since, Pageable pageable);

    /**
     * 공개 상품이면 판매 수를 1 올리고 바뀐 행 수를 돌려준다. 엔티티의 @Version 검사 대신 조건부 UPDATE를 써서
     * 같은 상품을 동시에 산 사람끼리 409로 충돌하지 않는다. version도 올려, 그사이 상품을 숨기거나 고친 요청
     * (탈퇴 처리 포함)은 낙관적 잠금으로 실패하게 한다.
     */
    @Modifying
    @Query("""
            update Product p set p.salesCount = p.salesCount + 1, p.version = p.version + 1
            where p.id = :id and p.status = kr.ac.mjc.codemarket.market.model.ProductStatus.PUBLISHED
            """)
    int increaseSalesIfPublished(@Param("id") long id);

    /** 환불하면 판매 수를 1 줄인다. 0 밑으로 내려가지 않는다. */
    @Modifying
    @Query("update Product p set p.salesCount = p.salesCount - 1 where p.id = :id and p.salesCount > 0")
    int decreaseSales(@Param("id") long id);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/dto/ProductDetail.java`**

```java
package kr.ac.mjc.codemarket.market.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 상품 상세(M02). descriptionHtml은 MarkdownRenderer의 결과라 th:utext로 그린다.
 * buyState는 구매 상자의 버튼을 정한다: OWNER(내 상품), LOGIN(로그인 필요), PURCHASED(이미 구매),
 * UNAVAILABLE(공개 상품이 아니거나 판매 중인 등급이 없음), BUY(구매 가능).
 */
public record ProductDetail(long id, String title, String summary, String typeLabel, boolean executable, String category,
        String categoryLabel, String status, String statusLabel, boolean published, String latestVersion, BigDecimal ratingAvg,
        int ratingCount, int salesCount, String updatedDate, List<String> screenshotUrls, String icon, String thumbClass,
        String descriptionHtml, List<String> operatingSystems, List<String> techStack, String demoUrl, String latestFileSize,
        List<Version> versions, List<Tier> tiers, Seller seller, String buyState, List<ProductCard> related) {

    public static String buyState(boolean owner, boolean loggedIn, boolean purchased, boolean published, boolean hasTiers) {
        if (owner) {
            return "OWNER";
        }
        if (!loggedIn) {
            return "LOGIN";
        }
        if (purchased) {
            return "PURCHASED";
        }
        return published && hasTiers ? "BUY" : "UNAVAILABLE";
    }

    public record Version(String version, String date, String changelog) {
    }

    public record Tier(long id, String label, String description, long price) {
    }

    public record Seller(long userId, String nickname, String initial, String headline, long productCount) {
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/service/ProductDetailService.java`**

```java
package kr.ac.mjc.codemarket.market.service;

import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.markdown.MarkdownRenderer;
import kr.ac.mjc.codemarket.market.dto.ProductCard;
import kr.ac.mjc.codemarket.market.dto.ProductDetail;
import kr.ac.mjc.codemarket.market.dto.ProductOptions;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.service.OrderQueryService;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductDetailService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final ProductRepository products;
    private final ProductVersionRepository versions;
    private final LicenseTierRepository tiers;
    private final SellerProfileRepository sellers;
    private final OrderQueryService orderQueries;
    private final MarketQueryService market;
    private final MarkdownRenderer markdown;

    public ProductDetailService(ProductRepository products, ProductVersionRepository versions, LicenseTierRepository tiers,
            SellerProfileRepository sellers, OrderQueryService orderQueries, MarketQueryService market, MarkdownRenderer markdown) {
        this.products = products;
        this.versions = versions;
        this.tiers = tiers;
        this.sellers = sellers;
        this.orderQueries = orderQueries;
        this.market = market;
        this.markdown = markdown;
    }

    /** 공개 상품은 누구나, 공개되지 않은 상품은 판매자와 관리자만 본다. 그 밖에는 있는지조차 알리지 않는다(404). */
    @Transactional(readOnly = true)
    public ProductDetail detail(long productId, Long viewerId, boolean admin) {
        Product product = products.findById(productId).orElseThrow(() -> BusinessException.notFound("상품을 찾을 수 없습니다."));
        boolean owner = viewerId != null && product.isOwnedBy(viewerId);
        boolean published = product.getStatus() == ProductStatus.PUBLISHED;
        if (!published && !owner && !admin) {
            throw BusinessException.notFound("상품을 찾을 수 없습니다.");
        }

        List<ProductVersion> versionList = versions.findByProductIdOrderByIdDesc(productId);
        ProductVersion latest = versionList.isEmpty() ? null : versionList.getFirst();
        List<ProductDetail.Tier> tierList = tiers.findByProductId(productId).stream()
                .filter(LicenseTier::isActive)
                .sorted(Comparator.comparingLong(LicenseTier::getPrice))
                .map(t -> new ProductDetail.Tier(t.getId(), ProductOptions.tierLabel(t.getTier(), t.getDeviceLimit()),
                        ProductOptions.tierDescription(t.getTier(), t.getDeviceLimit()), t.getPrice()))
                .toList();

        User seller = product.getSeller();
        String headline = sellers.findByUserId(seller.getId()).map(SellerProfile::getHeadline).orElse("");
        ProductDetail.Seller sellerCard = new ProductDetail.Seller(seller.getId(), seller.getNickname(), SellerCard.initialOf(seller.getNickname()),
                headline, products.countBySellerIdAndStatus(seller.getId(), ProductStatus.PUBLISHED));

        boolean purchased = viewerId != null && orderQueries.hasPurchased(viewerId, productId);
        List<String> shots = product.getScreenshotFileIds().stream().map(id -> "/files/" + id).toList();
        String updated = (latest != null ? latest.getCreatedAt() : product.getUpdatedAt()).format(DATE);

        return new ProductDetail(product.getId(), product.getTitle(), product.getSummary(), ProductOptions.typeLabel(product.getType()),
                product.getType() == ProductType.EXECUTABLE, product.getCategory().name(), product.getCategory().getLabel(),
                product.getStatus().name(), ProductOptions.statusLabel(product.getStatus()), published,
                latest == null ? null : latest.getVersion(), product.getRatingAvg(), product.getRatingCount(), product.getSalesCount(),
                updated, shots, ProductOptions.categoryIcon(product.getCategory()), "th-" + (product.getId() % 6 + 1),
                markdown.render(product.getDescription()), List.copyOf(product.getOperatingSystems()), List.copyOf(product.getTechStack()),
                product.getDemoUrl(), latest == null ? null : fileSize(latest.getFile().getSizeBytes()),
                versionList.stream().map(v -> new ProductDetail.Version(v.getVersion(), v.getCreatedAt().format(DATE), v.getChangelog())).toList(),
                tierList, sellerCard, ProductDetail.buyState(owner, viewerId != null, purchased, published, !tierList.isEmpty()),
                related(product));
    }

    private List<ProductCard> related(Product product) {
        return market.cards(products.findTop4ByStatusAndCategoryAndIdNotOrderBySalesCountDescIdDesc(
                ProductStatus.PUBLISHED, product.getCategory(), product.getId()));
    }

    static String fileSize(long bytes) {
        if (bytes < 1024) {
            return bytes + "B";
        }
        if (bytes < 1024 * 1024) {
            return "%.1fKB".formatted(bytes / 1024.0);
        }
        return "%.1fMB".formatted(bytes / (1024.0 * 1024));
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/controller/ProductPageController.java`**

```java
package kr.ac.mjc.codemarket.market.controller;

import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.market.service.ProductDetailService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class ProductPageController {

    private final ProductDetailService details;

    public ProductPageController(ProductDetailService details) {
        this.details = details;
    }

    @GetMapping("/products/{id}")
    public String detail(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal, Model model) {
        Long viewerId = principal == null ? null : principal.getId();
        model.addAttribute("detail", details.detail(id, viewerId, principal != null && principal.isAdmin()));
        return "market/detail";
    }
}
```

**`codemarket/src/main/resources/templates/market/detail.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head(${detail.title}, null)}"></head>
<body>
<header th:replace="~{layout/fragments :: gnb('market')}"></header>

<main class="container page">
  <nav class="small muted mb-16" aria-label="경로">
    <a th:href="@{/market}">마켓</a> › <a th:href="@{/market(category=${detail.category})}" th:text="${detail.categoryLabel}">업무 자동화</a> ›
    <span th:text="${detail.title}">ExcelBot Pro</span>
  </nav>

  <div th:if="${!detail.published}" class="alert alert-warning mb-16">
    ⚠ <div><b th:text="${detail.statusLabel}">심사 중</b> 상태라 마켓에 보이지 않습니다. 판매자와 관리자만 이 화면을 볼 수 있습니다.</div>
  </div>

  <div class="layout-aside">
    <div>
      <div class="row wrap mb-8">
        <span class="badge" th:classappend="${detail.executable} ? 'badge-exe' : 'badge-src'" th:text="${detail.typeLabel}">실행파일</span>
        <span class="badge badge-gray" th:text="${detail.categoryLabel}">업무 자동화</span>
        <span class="badge badge-outline mono" th:if="${detail.latestVersion != null}" th:text="'v' + ${detail.latestVersion}">v2.3.1</span>
      </div>
      <h1 class="page-title" th:text="${detail.title}">ExcelBot Pro</h1>
      <p class="muted mb-8" th:text="${detail.summary}">엑셀 반복작업 자동화</p>
      <div class="row wrap small muted mb-24">
        <span class="rating" th:if="${detail.ratingCount > 0}">★ <th:block th:text="${#numbers.formatDecimal(detail.ratingAvg, 1, 1)}">4.8</th:block>
          <span th:text="'(리뷰 ' + ${detail.ratingCount} + ')'">(리뷰 312)</span></span>
        <span th:if="${detail.ratingCount == 0}">아직 리뷰가 없습니다</span> ·
        <span th:text="'판매 ' + ${#numbers.formatInteger(detail.salesCount, 1, 'COMMA')} + '건'">판매 2,140건</span> ·
        <span th:text="'최근 업데이트 ' + ${detail.updatedDate}">최근 업데이트 2026-10-21</span>
      </div>

      <div class="gallery mb-24">
        <div class="gallery-main" th:if="${!#lists.isEmpty(detail.screenshotUrls)}" style="overflow:hidden">
          <img id="gallery-main" th:src="@{${detail.screenshotUrls[0]}}" th:alt="${detail.title} + ' 스크린샷'" style="width:100%;height:100%;object-fit:contain">
        </div>
        <div class="gallery-main" th:if="${#lists.isEmpty(detail.screenshotUrls)}" th:classappend="${detail.thumbClass}" th:text="${detail.icon}">📊</div>
        <div class="gallery-thumbs" th:if="${#lists.size(detail.screenshotUrls) > 1}">
          <div th:each="url, stat : ${detail.screenshotUrls}" th:attr="data-gallery-src=@{${url}}" th:classappend="${stat.first} ? 'active'" style="overflow:hidden">
            <img th:src="@{${url}}" alt="" style="width:100%;height:100%;object-fit:cover">
          </div>
        </div>
      </div>

      <div data-tabs>
        <div class="tabs" role="tablist">
          <button class="tab active" data-tab="intro">소개</button>
          <button class="tab" data-tab="versions">버전 <span class="count" th:text="${#lists.size(detail.versions)}">14</span></button>
          <button class="tab" data-tab="reviews">리뷰 <span class="count" th:text="${detail.ratingCount}">312</span></button>
          <a class="tab" th:href="@{/products/{id}/issues(id=${detail.id})}">이슈</a>
        </div>

        <div class="tab-panel active" data-panel="intro">
          <div class="prose" th:utext="${detail.descriptionHtml}"></div>
          <h3 class="mt-24 mb-8" style="font-size:17px">지원 환경</h3>
          <dl class="kv mb-16">
            <dt>OS</dt><dd th:text="${#lists.isEmpty(detail.operatingSystems)} ? '정보 없음' : ${#strings.listJoin(detail.operatingSystems, ' / ')}">Windows</dd>
            <dt>개발 스택</dt>
            <dd><span th:if="${#lists.isEmpty(detail.techStack)}">정보 없음</span><span class="tag" th:each="t : ${detail.techStack}" th:text="${t}" style="margin-right:4px">C#</span></dd>
            <dt th:if="${detail.latestFileSize != null}">파일 크기</dt><dd th:if="${detail.latestFileSize != null}" th:text="${detail.latestFileSize}">48MB</dd>
            <dt th:if="${detail.demoUrl != null}">데모</dt>
            <dd th:if="${detail.demoUrl != null}"><a th:href="${detail.demoUrl}" target="_blank" rel="nofollow noopener noreferrer" class="verified" th:text="${detail.demoUrl}">데모</a></dd>
          </dl>
        </div>

        <div class="tab-panel" data-panel="versions">
          <div class="card" th:if="${!#lists.isEmpty(detail.versions)}">
            <div class="list-item" th:each="v, stat : ${detail.versions}">
              <span class="badge mono" th:classappend="${stat.first} ? 'badge-primary' : 'badge-gray'" th:text="'v' + ${v.version}">v2.3.1</span>
              <div style="flex:1">
                <div class="row-between"><span></span><span class="xs subtle" th:text="${v.date}">2026-10-21</span></div>
                <p class="small muted mt-8" style="white-space:pre-line" th:text="${v.changelog}">변경 내용</p>
              </div>
            </div>
          </div>
          <p class="muted" th:if="${#lists.isEmpty(detail.versions)}">아직 올린 버전이 없습니다.</p>
        </div>

        <!-- 리뷰 탭은 팀원 1의 review.js가 채운다. 파일이나 API가 없어도 화면은 깨지지 않는다. -->
        <div class="tab-panel" data-panel="reviews">
          <div id="reviews" th:attr="data-product-id=${detail.id}"></div>
        </div>
      </div>
    </div>

    <aside class="sticky stack" style="gap:16px">
      <div class="card card-pad" id="buy-box" th:attr="data-product-id=${detail.id}">
        <th:block th:if="${!#lists.isEmpty(detail.tiers)}">
          <div class="label mb-8">라이선스 선택</div>
          <div class="radio-cards mb-16">
            <label class="radio-card" th:each="t, stat : ${detail.tiers}">
              <input type="radio" name="license" th:value="${t.id}" th:checked="${stat.first}">
              <div style="flex:1">
                <div class="row-between"><b th:text="${t.label}">라이선스 키 · 1대</b><span class="price" th:text="'₩' + ${#numbers.formatInteger(t.price, 1, 'COMMA')}">₩29,000</span></div>
                <div class="xs muted" th:text="${t.description}">설명</div>
              </div>
            </label>
          </div>
        </th:block>
        <p th:if="${#lists.isEmpty(detail.tiers)}" class="small muted mb-16">지금 판매 중인 라이선스가 없습니다.</p>

        <a th:if="${detail.buyState == 'OWNER'}" th:href="@{/seller/products/{id}/edit(id=${detail.id})}" class="btn btn-outline btn-lg btn-block">내 상품 수정하기</a>
        <a th:if="${detail.buyState == 'LOGIN'}" th:href="@{/login(next=${'/products/' + detail.id})}" class="btn btn-primary btn-lg btn-block">로그인하고 구매하기</a>
        <a th:if="${detail.buyState == 'PURCHASED'}" th:href="@{/me}" class="btn btn-outline btn-lg btn-block">구매한 상품 · 내 정보에서 받기</a>
        <button th:if="${detail.buyState == 'UNAVAILABLE'}" type="button" class="btn btn-primary btn-lg btn-block" disabled>지금은 구매할 수 없습니다</button>
        <button th:if="${detail.buyState == 'BUY'}" type="button" class="btn btn-primary btn-lg btn-block" data-buy>구매하기</button>
        <div class="alert alert-info mt-16 xs" style="padding:10px 12px"><span>🔒</span>
          <div>다운로드나 라이선스 키 확인 전, 결제 후 7일 안에는 전액 환불됩니다.</div></div>
      </div>

      <div class="card card-pad">
        <a th:href="@{/creators/{id}(id=${detail.seller.userId})}" class="row mb-16">
          <span class="avatar" th:text="${detail.seller.initial}">박</span>
          <div><div class="bold" th:text="${detail.seller.nickname}">박지훈</div><div class="small muted" th:text="${detail.seller.headline}">업무 자동화</div></div>
        </a>
        <div class="stat-row mb-16"><span>공개 상품 <b th:text="${detail.seller.productCount}">6</b>개</span></div>
        <a th:href="@{/creators/{id}(id=${detail.seller.userId})}" class="btn btn-ghost btn-block btn-sm">프로필 보기</a>
      </div>
    </aside>
  </div>

  <section class="section mt-24" th:if="${!#lists.isEmpty(detail.related)}">
    <div class="section-head"><h2>함께 보면 좋은 상품</h2><a th:href="@{/market(category=${detail.category})}">더 보기 →</a></div>
    <div class="grid grid-4">
      <th:block th:each="card : ${detail.related}"><a th:replace="~{market/fragments :: productCard(${card})}"></a></th:block>
    </div>
  </section>
</main>

<footer th:replace="~{layout/fragments :: footer}"></footer>
<script th:src="@{/js/product.js}"></script>
<script th:src="@{/js/review.js}" defer></script>
</body>
</html>
```

**`codemarket/src/main/resources/static/js/product.js`**

```javascript
/* 상품 상세(M02). 스크린샷 넘기기와 구매하기. */
document.addEventListener("DOMContentLoaded", () => {
  const main = document.getElementById("gallery-main");
  document.querySelectorAll("[data-gallery-src]").forEach((thumb) => {
    thumb.addEventListener("click", () => {
      if (main) main.src = thumb.dataset.gallerySrc;
    });
  });

  // 결제 전 주문을 만들고 결제 화면으로 간다. 같은 등급의 결제 전 주문이 있으면 서버가 다시 쓴다.
  document.querySelector("[data-buy]")?.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
    const tier = document.querySelector('input[name="license"]:checked');
    if (!tier) {
      api.showError("라이선스를 선택해 주세요.");
      return;
    }
    const order = await api.post("/api/orders", { licenseTierId: Number(tier.value) });
    location.href = `/checkout/${order.id}`;
  }));
});
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*MarkdownRendererTest' --tests '*ProductPageTest'`

Expected: `BUILD SUCCESSFUL`, 18개 통과

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 361개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 상품 상세 화면과 마크다운 렌더러 추가"
```


---

### Task 8: 결제 화면(M04)

시안(`design/checkout.html`)을 옮기되 스펙 11장에 따라 결제 수단을 "모의 결제" 하나로 바꾸고 "테스트 결제입니다. 실제로 결제되지 않습니다."를 보인다(스펙 9장). 토스페이먼츠 문구와 쿠폰·수수료 줄은 뺐다. 금액은 부가세 포함 표시로 상품 금액 = 금액 − 부가세, 부가세 = 금액 ÷ 11(버림)이다(₩29,000 → ₩26,364 + ₩2,636). 청약철회 제한 고지(전자상거래법 제17조 제2항)와 필수 동의 하나를 두고, 동의해야 결제 API를 부른다. 결제 API가 거절할 상황(공개 상품이 아님, 판매 중지 등급, 가격 변경)은 화면에서 먼저 알리고 결제 버튼을 감춘다. 주문자 본인만 보고, 이미 결제한 주문은 구매 내역으로 보낸다.

**Files:**
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/dto/CheckoutView.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/service/CheckoutQueryService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/controller/CheckoutController.java`
- Create: `codemarket/src/main/resources/templates/order/checkout.html`
- Create: `codemarket/src/main/resources/static/css/checkout.css`
- Create: `codemarket/src/main/resources/static/js/checkout.js`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/order/CheckoutPageTest.java`

**Interfaces:**
- Consumes: Task 5의 `POST /api/orders/{id}/pay`, `OrderService`(테스트); Task 2의 `ProductOptions`; `ProductVersionRepository.findByProductIdOrderByIdDesc`
- Produces: `CheckoutView(long orderId, String status, long productId, String productTitle, String typeLabel, boolean executable, String latestVersion, String sellerNickname, String thumbUrl, String thumbClass, String icon, String tierLabel, String tierDescription, long amount, long supply, long vat, String notice)`
- Produces: `CheckoutQueryService.checkout(long orderId, long buyerId) → CheckoutView`(남의 주문은 404)
- Produces: `GET /checkout/{orderId}`(결제 전 주문만, 나머지는 `/me#purchases`로), `static/js/checkout.js`(결제 뒤 `/me?paid#purchases`), `static/css/checkout.css`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/order/CheckoutPageTest.java`**

```java
package kr.ac.mjc.codemarket.order;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.order.service.OrderService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

class CheckoutPageTest extends IntegrationTestBase {

    @Autowired
    private OrderService orderService;
    @Autowired
    private ProductRepository products;
    @Autowired
    private LicenseTierRepository tiers;

    private User buyer;
    private Product product;
    private LicenseTier tier;
    private long orderId;

    @BeforeEach
    void setUp() {
        User seller = testUsers.createSeller("seller@example.com", "박지훈");
        buyer = testUsers.create("buyer@example.com", "김민준");
        product = testProducts.published(seller, ProductType.EXECUTABLE, ProductCategory.AUTOMATION, "ExcelBot Pro", 29_000, p -> {
        });
        tier = testProducts.firstTier(product);
        orderId = orderService.create(buyer.getId(), tier.getId());
    }

    private ResultActions open(User as) throws Exception {
        return mvc.perform(get("/checkout/" + orderId).with(user(testUsers.principal(as))));
    }

    @Test
    void buyerSeesOrderAmountsAndMockPaymentNotice() throws Exception {
        open(buyer)
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("ExcelBot Pro"),
                        containsString("라이선스 키 · 1대"),
                        containsString("판매자 박지훈"),
                        containsString("테스트 결제입니다. 실제로 결제되지 않습니다."),
                        containsString("모의 결제"),
                        containsString("₩26,364"),
                        containsString("₩2,636"),
                        containsString("₩29,000 결제하기"),
                        containsString("data-order-id=\"" + orderId + "\""),
                        containsString("id=\"refund-agree\""),
                        containsString("전자상거래법 제17조 제2항"),
                        containsString("href=\"/products/" + product.getId() + "\""),
                        containsString("/js/checkout.js"),
                        not(containsString("토스페이먼츠")))));
    }

    @Test
    void othersCannotSeeTheOrder() throws Exception {
        open(testUsers.create("stranger@example.com", "다른회원")).andExpect(status().isNotFound());
        mvc.perform(get("/checkout/999999").with(user(testUsers.principal(buyer)))).andExpect(status().isNotFound());
    }

    @Test
    void paidOrderGoesToPurchaseHistory() throws Exception {
        orderService.pay(orderId, buyer.getId(), true);
        open(buyer).andExpect(redirectedUrl("/me#purchases"));
    }

    @Test
    void priceChangeOrHiddenProductBlocksPayment() throws Exception {
        tier.changePrice(35_000);
        tiers.save(tier);
        open(buyer)
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(containsString("가격이 바뀌었습니다. 상품 페이지에서 다시 구매해 주세요."), not(containsString("data-pay")))));

        tier.changePrice(29_000);
        tiers.save(tier);
        Product hidden = products.findById(product.getId()).orElseThrow();
        hidden.hide();
        products.save(hidden);
        open(buyer).andExpect(content().string(allOf(containsString("지금은 판매하지 않는 상품입니다."), not(containsString("data-pay")))));
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*CheckoutPageTest'`

Expected: FAIL. 4개 중 3개가 실패한다. 화면이 아직 없어 `buyerSeesOrderAmountsAndMockPaymentNotice`와 `priceChangeOrHiddenProductBlocksPayment`는 404, `paidOrderGoesToPurchaseHistory`는 리다이렉트가 없다. `othersCannotSeeTheOrder`는 404를 기대하므로 지금도 통과한다.

- [ ] **Step 3: 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/dto/CheckoutView.java`**

```java
package kr.ac.mjc.codemarket.order.dto;

/**
 * 결제 화면(M04). 가격은 부가세 포함이고 vat = amount / 11(원 미만 버림), supply = amount - vat이다.
 * notice가 있으면 결제할 수 없는 이유이고, 결제 버튼을 보이지 않는다.
 */
public record CheckoutView(long orderId, String status, long productId, String productTitle, String typeLabel, boolean executable,
        String latestVersion, String sellerNickname, String thumbUrl, String thumbClass, String icon, String tierLabel,
        String tierDescription, long amount, long supply, long vat, String notice) {
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/service/CheckoutQueryService.java`**

```java
package kr.ac.mjc.codemarket.order.service;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.market.dto.ProductOptions;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.dto.CheckoutView;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CheckoutQueryService {

    private final OrderRepository orders;
    private final ProductVersionRepository versions;

    public CheckoutQueryService(OrderRepository orders, ProductVersionRepository versions) {
        this.orders = orders;
        this.versions = versions;
    }

    /** 주문자 본인만 본다. 남의 주문은 있는지조차 알리지 않는다(404). */
    @Transactional(readOnly = true)
    public CheckoutView checkout(long orderId, long buyerId) {
        Order order = orders.findById(orderId)
                .filter(o -> o.isBoughtBy(buyerId))
                .orElseThrow(() -> BusinessException.notFound("주문을 찾을 수 없습니다."));
        Product product = order.getProduct();
        LicenseTier tier = order.getLicenseTier();
        String latest = versions.findByProductIdOrderByIdDesc(product.getId()).stream().findFirst().map(ProductVersion::getVersion).orElse(null);
        String thumbUrl = product.getScreenshotFileIds().isEmpty() ? null : "/files/" + product.getScreenshotFileIds().getFirst();
        long amount = order.getAmount();
        long vat = amount / 11;
        return new CheckoutView(order.getId(), order.getStatus().name(), product.getId(), product.getTitle(),
                ProductOptions.typeLabel(product.getType()), product.getType() == ProductType.EXECUTABLE, latest,
                product.getSeller().getNickname(), thumbUrl, "th-" + (product.getId() % 6 + 1), ProductOptions.categoryIcon(product.getCategory()),
                ProductOptions.tierLabel(tier.getTier(), tier.getDeviceLimit()), ProductOptions.tierDescription(tier.getTier(), tier.getDeviceLimit()),
                amount, amount - vat, vat, notice(product, tier, amount));
    }

    /** 결제 API가 거절할 상황을 화면에서 먼저 알린다. */
    private static String notice(Product product, LicenseTier tier, long amount) {
        if (product.getStatus() != ProductStatus.PUBLISHED) {
            return "지금은 판매하지 않는 상품입니다.";
        }
        if (!tier.isActive()) {
            return "판매를 멈춘 라이선스입니다. 상품 페이지에서 다시 골라 주세요.";
        }
        if (tier.getPrice() != amount) {
            return "가격이 바뀌었습니다. 상품 페이지에서 다시 구매해 주세요.";
        }
        return null;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/controller/CheckoutController.java`**

```java
package kr.ac.mjc.codemarket.order.controller;

import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.order.dto.CheckoutView;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.service.CheckoutQueryService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class CheckoutController {

    private final CheckoutQueryService checkouts;

    public CheckoutController(CheckoutQueryService checkouts) {
        this.checkouts = checkouts;
    }

    /** 이미 결제한 주문이면 구매 내역으로 보낸다. */
    @GetMapping("/checkout/{orderId}")
    public String checkout(@PathVariable long orderId, @AuthenticationPrincipal UserPrincipal principal, Model model) {
        CheckoutView view = checkouts.checkout(orderId, principal.getId());
        if (!OrderStatus.PENDING_PAYMENT.name().equals(view.status())) {
            return "redirect:/me#purchases";
        }
        model.addAttribute("checkout", view);
        return "order/checkout";
    }
}
```

**`codemarket/src/main/resources/templates/order/checkout.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head('결제', '/css/checkout.css')}"></head>
<body>
<header th:replace="~{layout/fragments :: gnb('market')}"></header>

<main class="container page">
  <nav class="small muted mb-16"><a th:href="@{/products/{id}(id=${checkout.productId})}">← 상품으로 돌아가기</a></nav>
  <h1 class="page-title">주문 / 결제</h1>
  <p class="page-desc">결제 정보를 확인하고 결제를 진행해 주세요.</p>

  <div class="alert alert-info mb-16" role="note">🧪 <div><b>테스트 결제입니다. 실제로 결제되지 않습니다.</b></div></div>
  <div th:if="${checkout.notice != null}" class="alert alert-danger mb-16" role="alert">✕ <div th:text="${checkout.notice}">결제할 수 없습니다.</div></div>

  <div class="layout-aside">
    <div class="stack" style="gap:20px">
      <section class="card">
        <div class="card-head"><h3>주문 상품</h3></div>
        <div class="card-body row" style="align-items:flex-start;gap:16px">
          <div class="checkout-thumb" th:classappend="${checkout.thumbUrl == null} ? ${checkout.thumbClass}">
            <img th:if="${checkout.thumbUrl != null}" th:src="@{${checkout.thumbUrl}}" alt="">
            <th:block th:if="${checkout.thumbUrl == null}" th:text="${checkout.icon}">📊</th:block>
          </div>
          <div style="flex:1">
            <div class="row wrap mb-8">
              <span class="badge" th:classappend="${checkout.executable} ? 'badge-exe' : 'badge-src'" th:text="${checkout.typeLabel}">실행파일</span>
              <span class="badge badge-outline mono" th:if="${checkout.latestVersion != null}" th:text="'v' + ${checkout.latestVersion}">v2.3.1</span>
            </div>
            <div class="bold" th:text="${checkout.productTitle}">ExcelBot Pro</div>
            <div class="small muted" th:text="'판매자 ' + ${checkout.sellerNickname}">판매자 박지훈</div>
          </div>
          <div class="price" th:text="'₩' + ${#numbers.formatInteger(checkout.amount, 1, 'COMMA')}">₩29,000</div>
        </div>
      </section>

      <section class="card">
        <div class="card-head"><h3>라이선스</h3><a href="#" class="small muted" data-modal-open="license-modal">라이선스 조항 보기</a></div>
        <div class="card-body">
          <div class="radio-card" style="cursor:default">
            <div style="flex:1">
              <div class="row-between"><b th:text="${checkout.tierLabel}">라이선스 키 · 1대</b>
                <span class="price" th:text="'₩' + ${#numbers.formatInteger(checkout.amount, 1, 'COMMA')}">₩29,000</span></div>
              <div class="xs muted" th:text="${checkout.tierDescription}">설명</div>
            </div>
          </div>
          <p class="xs subtle mt-8">다른 라이선스를 사려면 <a th:href="@{/products/{id}(id=${checkout.productId})}" class="verified">상품 페이지</a>에서 다시 고르세요.
            결제가 끝나면 <b>내 정보 › 구매 내역</b>에서 라이선스 키와 다운로드 링크를 확인할 수 있어요.</p>
        </div>
      </section>

      <section class="card">
        <div class="card-head"><h3>결제 수단</h3></div>
        <div class="card-body">
          <label class="radio-card"><input type="radio" name="pay" checked>
            <div><div class="bold">모의 결제</div><div class="xs muted mt-8">수업 과제용 결제입니다. 돈이 움직이지 않고, 결제 기록만 남습니다.</div></div>
          </label>
        </div>
      </section>

      <section class="alert alert-warning" style="flex-direction:column;gap:10px">
        <div class="row"><span>⚠️</span><b>디지털 콘텐츠 청약철회 제한 안내</b></div>
        <ul class="small" style="list-style:disc;padding-left:20px;color:var(--text)">
          <li><b>다운로드나 라이선스 키 확인 전, 결제 후 7일 안에는</b> 전액 환불됩니다.</li>
          <li>첫 다운로드, 라이선스 키 보기, 결제 후 7일 중 가장 빠른 때 구매가 확정되며, 그 뒤에는 디지털 콘텐츠 특성상 <b>청약철회가 제한</b>됩니다(전자상거래법 제17조 제2항).</li>
          <li>환불하면 라이선스 키는 무효가 되고 다운로드 권한도 없어집니다.</li>
        </ul>
      </section>

      <section class="card card-pad">
        <label class="checkbox"><input type="checkbox" id="refund-agree"> <span><b>[필수]</b> 위 청약철회 제한 내용을 확인했으며 이에 동의합니다.</span></label>
      </section>
    </div>

    <aside class="sticky stack" style="gap:16px">
      <div class="card card-pad">
        <h3 class="mb-16" style="font-size:16px">결제 금액</h3>
        <div class="sum-row"><span class="muted">상품 금액</span><span th:text="'₩' + ${#numbers.formatInteger(checkout.supply, 1, 'COMMA')}">₩26,364</span></div>
        <div class="sum-row"><span class="muted">부가세</span><span th:text="'₩' + ${#numbers.formatInteger(checkout.vat, 1, 'COMMA')}">₩2,636</span></div>
        <div class="divider"></div>
        <div class="sum-total"><span>총 결제 금액</span><span class="price" th:text="'₩' + ${#numbers.formatInteger(checkout.amount, 1, 'COMMA')}">₩29,000</span></div>
        <button th:if="${checkout.notice == null}" type="button" class="btn btn-primary btn-lg btn-block mt-16" data-pay
                th:attr="data-order-id=${checkout.orderId}" th:text="'₩' + ${#numbers.formatInteger(checkout.amount, 1, 'COMMA')} + ' 결제하기'">₩29,000 결제하기</button>
        <a th:if="${checkout.notice != null}" th:href="@{/products/{id}(id=${checkout.productId})}" class="btn btn-outline btn-lg btn-block mt-16">상품 페이지로 돌아가기</a>
      </div>

      <div class="card card-pad">
        <div class="row mb-8"><span style="font-size:20px">🔒</span><b>대금 보관</b></div>
        <p class="small muted">결제 대금은 <b>구매 확정</b>(첫 다운로드, 키 보기, 결제 후 7일 중 가장 빠른 때) 전까지 보관 상태로 표시되고, 확정된 뒤 판매자 정산에 들어갑니다.</p>
      </div>

      <p class="xs subtle"><span th:text="${appName}">Codemarket</span>는 통신판매중개자로서 거래 당사자가 아니며, 상품 정보와 거래에 대한 책임은 판매자에게 있습니다.</p>
    </aside>
  </div>
</main>

<div class="modal-backdrop" id="license-modal">
  <div class="modal" role="dialog" aria-labelledby="lic-title">
    <div class="modal-head"><h3 id="lic-title">라이선스 조항</h3><button class="icon-btn" data-modal-close aria-label="닫기">✕</button></div>
    <div class="modal-body prose small">
      <p><b>1. 사용 범위</b> — 구매자는 선택한 라이선스 범위(기기 수 또는 등급) 안에서 소프트웨어를 설치하고 사용할 수 있습니다.</p>
      <p><b>2. 금지 사항</b> — 라이선스 키 공유·재판매, 역설계, 허락 없는 재배포를 금지합니다.</p>
      <p><b>3. 업데이트</b> — 판매자가 올리는 새 버전을 구매 내역에서 받을 수 있습니다.</p>
      <p><b>4. 책임 제한</b> — 판매자는 소프트웨어 사용으로 생긴 간접 손해를 책임지지 않습니다.</p>
      <div class="alert alert-info xs"><span>ℹ️</span><div>소스코드 상품은 <b>개인용 / 상업용 / 확장</b> 등급마다 쓸 수 있는 범위가 다릅니다.</div></div>
    </div>
    <div class="modal-foot"><button class="btn btn-primary" data-modal-close>확인</button></div>
  </div>
</div>

<footer th:replace="~{layout/fragments :: footer}"></footer>
<script th:src="@{/js/checkout.js}"></script>
</body>
</html>
```

**`codemarket/src/main/resources/static/css/checkout.css`**

```css
/* 결제(M04). 시안 checkout.html의 <style>에서 쓰는 부분만 옮겼다. */
.sum-row { display: flex; justify-content: space-between; font-size: 14px; margin-bottom: 8px; }
.sum-total { display: flex; justify-content: space-between; align-items: baseline; font-size: 15px; font-weight: 700; }
.sum-total .price { font-size: 24px; color: var(--primary); }
.checkout-thumb { width: 88px; height: 64px; border-radius: var(--radius-sm); display: grid; place-items: center; font-size: 28px;
  flex-shrink: 0; overflow: hidden; background: var(--bg-muted); }
.checkout-thumb img { width: 100%; height: 100%; object-fit: cover; }
```

**`codemarket/src/main/resources/static/js/checkout.js`**

```javascript
/* 결제(M04). 환불 제한 고지에 동의해야 결제한다. 결제가 끝나면 구매 내역으로 간다. */
document.addEventListener("DOMContentLoaded", () => {
  const button = document.querySelector("[data-pay]");
  if (!button) return;
  button.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
    if (!document.getElementById("refund-agree").checked) {
      api.showError("환불 안내를 확인하고 동의해 주세요.");
      return;
    }
    await api.post(`/api/orders/${button.dataset.orderId}/pay`, { refundPolicyAgreed: true });
    location.href = "/me?paid#purchases";
  }));
});
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*CheckoutPageTest'`

Expected: `BUILD SUCCESSFUL`, 4개 통과

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 365개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 결제 화면 추가"
```


---

### Task 9: 내 정보(U01): 구매 내역과 설정

시안(`design/mypage.html`)의 구매 내역과 설정 탭을 옮긴다. 소셜 계정 연결, 알림 설정, 기기 사용 수, 라이선스 증서는 스펙 11장에 따라 뺐고, 내 외주·내 이슈 탭은 해당 단계에서 붙인다. 탭마다 주소(`#purchases`, `#settings`)가 있다.

구매 내역은 결제 전 주문을 빼고 최신순이다. 라이선스 키는 끝 네 자리만 보이고(소스코드는 "라이선스 번호"), "키 보기"를 누르면 확정 전이면 먼저 묻고 키를 받아 보인다. 다운로드는 최신 버전을 받고, 확정 전이면 먼저 묻는다(첫 다운로드가 구매를 확정한다). 환불 버튼은 확정 전이고 결제 후 7일 전일 때만 보인다. 구매 뒤 새 버전이 올라왔으면 "새 버전" 배지를 단다. 공개되지 않은 상품은 링크를 걸지 않는다(상세는 404). "리뷰 쓰기"는 M02의 리뷰 탭(`#reviews`)으로 간다.

설정 탭은 기반 단계의 API를 부른다: 프로필(이미지 업로드 포함), 비밀번호 변경(다른 기기는 로그아웃), 판매자 등록·수정, 회원 탈퇴(확인 창에서 구매 내역에 더 이상 접근할 수 없다고 알림, 스펙 6.4).

**Files:**
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/repository/OrderRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/repository/LicenseRepository.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/dto/PurchaseView.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/service/MyPurchaseService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/dto/MyPageView.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/service/MyPageQueryService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/controller/MyPageController.java`
- Create: `codemarket/src/main/resources/templates/user/mypage.html`
- Create: `codemarket/src/main/resources/static/js/mypage.js`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/user/MyPageTest.java`

**Interfaces:**
- Consumes: Task 6의 `PurchaseService.CONFIRM_AFTER`, 키 보기·환불·다운로드 API; Task 3의 `ProductVersionRepository.findLatestByProductIds`, `SellerCard.initialOf`; Task 2의 `ProductOptions`; 기반 단계의 `PATCH /api/me/profile`, `PATCH /api/me/password`, `POST·PATCH /api/me/seller-profile`, `DELETE /api/me`, `POST /api/files`(`AVATAR`)
- Produces: `PurchaseView(...)`, `PurchaseView.mask(String licenseKey) → "****-****-****-ABCD"`, `MyPurchaseService.purchases(long buyerId) → List<PurchaseView>`
- Produces: `MyPageView(String nickname, String initial, String email, String bio, String avatarUrl, SellerForm sellerForm)`, `MyPageView.SellerForm(...)`, `MyPageQueryService.profile(long userId) → MyPageView`
- Produces: `OrderRepository.findByBuyerIdAndStatusInOrderByIdDesc(Long, Collection<OrderStatus>)`, `LicenseRepository.findByOrderIdIn(Collection<Long>)`
- Produces: `GET /me`(모델 `me`, `purchases`, `?paid`면 결제 완료 안내), `static/js/mypage.js`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/user/MyPageTest.java`**

```java
package kr.ac.mjc.codemarket.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.List;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.order.dto.PurchaseView;
import kr.ac.mjc.codemarket.order.repository.LicenseRepository;
import kr.ac.mjc.codemarket.order.service.OrderService;
import kr.ac.mjc.codemarket.order.service.PurchaseService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.SellerType;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

class MyPageTest extends IntegrationTestBase {

    @Autowired
    private OrderService orderService;
    @Autowired
    private PurchaseService purchases;
    @Autowired
    private LicenseRepository licenses;
    @Autowired
    private ProductRepository products;
    @Autowired
    private SellerProfileRepository sellers;
    @Autowired
    private TransactionTemplate tx;

    private User seller;
    private User buyer;
    private Product product;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        buyer = testUsers.create("buyer@example.com", "김민준");
        product = testProducts.published(seller, "ExcelBot Pro", 29_000);
    }

    private long paidOrder(User who, Product what) {
        long id = orderService.create(who.getId(), testProducts.firstTier(what).getId());
        orderService.pay(id, who.getId(), true);
        return id;
    }

    private ResultActions open(User as) throws Exception {
        return mvc.perform(get("/me").with(user(testUsers.principal(as))));
    }

    @SuppressWarnings("unchecked")
    private List<PurchaseView> purchaseViews(User as) throws Exception {
        return (List<PurchaseView>) open(as).andExpect(status().isOk()).andReturn().getModelAndView().getModel().get("purchases");
    }

    @Test
    void anonymousGoesToLogin() throws Exception {
        mvc.perform(get("/me")).andExpect(redirectedUrl("/login"));
    }

    @Test
    void paidPurchaseShowsMaskedKeyRefundAndDownload() throws Exception {
        long orderId = paidOrder(buyer, product);
        String key = licenses.findByOrderId(orderId).orElseThrow().getLicenseKey();
        ProductVersion version = testProducts.version(product, "0.9.0");

        open(buyer)
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("****-****-****-" + key.substring(15)),
                        not(containsString(key)),
                        containsString("라이선스 번호"),
                        containsString("구매 확정 전"),
                        containsString("data-refund"),
                        containsString("data-reveal"),
                        containsString("data-confirm-download=\"true\""),
                        containsString("href=\"/api/products/" + product.getId() + "/versions/" + version.getId() + "/download\""),
                        containsString("2026-11-23"),
                        containsString("/js/mypage.js"))));
    }

    @Test
    void confirmedPurchaseHasNoRefundButton() throws Exception {
        long orderId = paidOrder(buyer, product);
        purchases.revealLicense(orderId, buyer.getId());

        PurchaseView view = purchaseViews(buyer).getFirst();
        assertThat(view.statusLabel()).isEqualTo("구매 확정");
        assertThat(view.refundable()).isFalse();
        open(buyer).andExpect(content().string(allOf(not(containsString("data-refund")), containsString("data-confirmed=\"true\""))));
    }

    @Test
    void refundedPurchaseHasNoKeyOrDownload() throws Exception {
        long orderId = paidOrder(buyer, product);
        purchases.refund(orderId, buyer.getId());

        PurchaseView view = purchaseViews(buyer).getFirst();
        assertThat(view.statusLabel()).isEqualTo("환불됨");
        assertThat(view.maskedKey()).isNull();
        assertThat(view.downloadVersionId()).isNull();
        open(buyer).andExpect(content().string(allOf(
                containsString("환불한 주문입니다."),
                not(containsString("data-reveal")),
                not(containsString("data-download")))));
    }

    @Test
    void refundButtonDisappearsSevenDaysAfterPayment() throws Exception {
        paidOrder(buyer, product);
        clock.advance(Duration.ofDays(7));
        PurchaseView view = purchaseViews(buyer).getFirst();
        assertThat(view.status()).isEqualTo("PAID");
        assertThat(view.refundable()).isFalse();
    }

    @Test
    void newVersionAfterPurchaseIsMarkedAndOffered() throws Exception {
        paidOrder(buyer, product);
        clock.advance(Duration.ofDays(1));
        ProductVersion newer = testProducts.version(product, "1.1.0");

        PurchaseView view = purchaseViews(buyer).getFirst();
        assertThat(view.newVersion()).isTrue();
        assertThat(view.downloadVersionId()).isEqualTo(newer.getId());
        open(buyer).andExpect(content().string(containsString("새 버전 v1.1.0")));
    }

    @Test
    void onlyMyPaidOrdersAreListed() throws Exception {
        Product other = testProducts.published(seller, "다른 상품", 10_000);
        orderService.create(buyer.getId(), testProducts.firstTier(other).getId());
        paidOrder(testUsers.create("someone@example.com", "다른구매자"), product);
        assertThat(purchaseViews(buyer)).isEmpty();
        open(buyer).andExpect(content().string(containsString("아직 구매한 상품이 없습니다.")));

        paidOrder(buyer, product);
        assertThat(purchaseViews(buyer)).extracting(PurchaseView::productTitle).containsExactly("ExcelBot Pro");
    }

    @Test
    void hiddenProductIsListedWithoutLink() throws Exception {
        paidOrder(buyer, product);
        Product hidden = products.findById(product.getId()).orElseThrow();
        hidden.hide();
        products.save(hidden);

        assertThat(purchaseViews(buyer).getFirst().productVisible()).isFalse();
        open(buyer).andExpect(content().string(not(containsString("href=\"/products/" + product.getId() + "\""))));
    }

    @Test
    void settingsOfferSellerRegistrationToBuyers() throws Exception {
        open(buyer)
                .andExpect(content().string(allOf(
                        containsString("value=\"buyer@example.com\" disabled"),
                        containsString("data-mode=\"register\""),
                        containsString("data-action=\"change-password\""),
                        containsString("data-action=\"withdraw\""),
                        containsString("구매 내역과 라이선스 키에 더 이상 접근할 수 없습니다"))));
    }

    @Test
    void settingsShowSavedSellerProfile() throws Exception {
        tx.executeWithoutResult(status -> sellers.findByUserId(seller.getId()).orElseThrow()
                .update(SellerType.BUSINESS, "업무 자동화 전문", "소개", "https://example.com", false, 500_000L, 3_000_000L, List.of("Python", "C#")));

        open(seller)
                .andExpect(content().string(allOf(
                        containsString("data-mode=\"update\""),
                        containsString("value=\"업무 자동화 전문\""),
                        containsString("value=\"Python, C#\""),
                        containsString("name=\"sellerType\" value=\"BUSINESS\" checked"),
                        containsString("href=\"/seller/products\""))));
    }

    @Test
    void paidBannerAfterCheckout() throws Exception {
        mvc.perform(get("/me").param("paid", "").with(user(testUsers.principal(buyer))))
                .andExpect(content().string(containsString("결제를 마쳤습니다.")));
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*MyPageTest'`

Expected: FAIL. 컴파일 오류 `cannot find symbol`. `PurchaseView`가 아직 없다.

- [ ] **Step 3: 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/repository/OrderRepository.java`**

```java
package kr.ac.mjc.codemarket.order.repository;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<Order, Long> {

    boolean existsByBuyerIdAndProductIdAndStatusIn(Long buyerId, Long productId, Collection<OrderStatus> statuses);

    boolean existsByProduct_Seller_IdAndStatus(Long sellerId, OrderStatus status);

    /** 행 잠금으로 같은 주문의 결제·환불·확정이 동시에 진행되지 않게 한다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Order> findWithLockById(Long id);

    Optional<Order> findFirstByBuyerIdAndLicenseTierIdAndStatusOrderByIdDesc(Long buyerId, Long licenseTierId, OrderStatus status);

    /** 다운로드로 구매를 확정할 때 환불과 겹치지 않도록 잠근다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Order> findWithLockByBuyerIdAndProductIdAndStatusIn(Long buyerId, Long productId, Collection<OrderStatus> statuses);

    @Query("select o.id from Order o where o.status = :status and o.paidAt <= :cutoff order by o.id")
    List<Long> findIdsByStatusPaidBefore(@Param("status") OrderStatus status, @Param("cutoff") LocalDateTime cutoff);

    List<Order> findByBuyerIdAndStatusInOrderByIdDesc(Long buyerId, Collection<OrderStatus> statuses);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/repository/LicenseRepository.java`**

```java
package kr.ac.mjc.codemarket.order.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.order.model.License;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LicenseRepository extends JpaRepository<License, Long> {

    Optional<License> findByOrderId(Long orderId);

    List<License> findByOrderIdIn(Collection<Long> orderIds);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/dto/PurchaseView.java`**

```java
package kr.ac.mjc.codemarket.order.dto;

/**
 * 구매 내역 한 줄(U01). 라이선스 키는 끝 네 자리만 보여 주고(maskedKey), "키 보기"를 눌러야 전체를 받는다.
 * 환불한 주문은 maskedKey와 downloadVersionId가 null이다. productVisible이 false면 상품 링크를 걸지 않는다.
 */
public record PurchaseView(long orderId, long productId, String productTitle, boolean productVisible, String typeLabel,
        boolean executable, String keyLabel, String tierLabel, String sellerNickname, long amount, String status, String statusLabel,
        String paidDate, String confirmByDate, String maskedKey, boolean refundable, Long downloadVersionId, String downloadVersion,
        boolean newVersion, String thumbUrl, String thumbClass, String icon) {

    public static String mask(String licenseKey) {
        return "****-****-****-" + licenseKey.substring(licenseKey.length() - 4);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/service/MyPurchaseService.java`**

```java
package kr.ac.mjc.codemarket.order.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.ac.mjc.codemarket.market.dto.ProductOptions;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.dto.PurchaseView;
import kr.ac.mjc.codemarket.order.model.License;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.repository.LicenseRepository;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 내 정보(U01)의 구매 내역. 결제 전 주문은 보이지 않는다. */
@Service
public class MyPurchaseService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final List<OrderStatus> SHOWN = List.of(OrderStatus.PAID, OrderStatus.CONFIRMED, OrderStatus.REFUNDED);

    private final OrderRepository orders;
    private final LicenseRepository licenses;
    private final ProductVersionRepository versions;
    private final Clock clock;

    public MyPurchaseService(OrderRepository orders, LicenseRepository licenses, ProductVersionRepository versions, Clock clock) {
        this.orders = orders;
        this.licenses = licenses;
        this.versions = versions;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<PurchaseView> purchases(long buyerId) {
        List<Order> list = orders.findByBuyerIdAndStatusInOrderByIdDesc(buyerId, SHOWN);
        if (list.isEmpty()) {
            return List.of();
        }
        Map<Long, ProductVersion> latest = versions.findLatestByProductIds(list.stream().map(o -> o.getProduct().getId()).distinct().toList())
                .stream().collect(Collectors.toMap(v -> v.getProduct().getId(), Function.identity()));
        Map<Long, License> keys = licenses.findByOrderIdIn(list.stream().map(Order::getId).toList()).stream()
                .collect(Collectors.toMap(l -> l.getOrder().getId(), Function.identity()));
        LocalDateTime now = LocalDateTime.now(clock);
        return list.stream().map(order -> view(order, latest.get(order.getProduct().getId()), keys.get(order.getId()), now)).toList();
    }

    private PurchaseView view(Order order, ProductVersion latest, License license, LocalDateTime now) {
        Product product = order.getProduct();
        LicenseTier tier = order.getLicenseTier();
        boolean refunded = order.getStatus() == OrderStatus.REFUNDED;
        LocalDateTime confirmBy = order.getPaidAt().plus(PurchaseService.CONFIRM_AFTER);
        boolean refundable = order.getStatus() == OrderStatus.PAID && now.isBefore(confirmBy);
        String maskedKey = refunded || license == null || license.isRevoked() ? null : PurchaseView.mask(license.getLicenseKey());
        boolean downloadable = !refunded && latest != null;
        String thumbUrl = product.getScreenshotFileIds().isEmpty() ? null : "/files/" + product.getScreenshotFileIds().getFirst();
        return new PurchaseView(order.getId(), product.getId(), product.getTitle(), product.getStatus() == ProductStatus.PUBLISHED,
                ProductOptions.typeLabel(product.getType()), product.getType() == ProductType.EXECUTABLE, ProductOptions.keyLabel(product.getType()),
                ProductOptions.tierLabel(tier.getTier(), tier.getDeviceLimit()), product.getSeller().getNickname(), order.getAmount(),
                order.getStatus().name(), statusLabel(order.getStatus()), order.getPaidAt().format(DATE), confirmBy.format(DATE), maskedKey,
                refundable, downloadable ? latest.getId() : null, downloadable ? latest.getVersion() : null,
                latest != null && latest.getCreatedAt().isAfter(order.getPaidAt()), thumbUrl, "th-" + (product.getId() % 6 + 1),
                ProductOptions.categoryIcon(product.getCategory()));
    }

    private static String statusLabel(OrderStatus status) {
        return switch (status) {
            case PAID -> "구매 확정 전";
            case CONFIRMED -> "구매 확정";
            case REFUNDED -> "환불됨";
            case PENDING_PAYMENT -> "결제 대기";
        };
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/dto/MyPageView.java`**

```java
package kr.ac.mjc.codemarket.user.dto;

/** 내 정보(U01)의 프로필과 설정 탭. 판매자가 아니면 sellerForm이 null이고 등록 양식을 빈칸으로 보여 준다. */
public record MyPageView(String nickname, String initial, String email, String bio, String avatarUrl, SellerForm sellerForm) {

    /** techStack은 쉼표로 이은 문자열이다. 화면의 입력 칸 하나에 그대로 넣는다. */
    public record SellerForm(String sellerType, String headline, String bio, String portfolioUrl, boolean outsourcingAvailable,
            Long priceMin, Long priceMax, String techStack) {
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/service/MyPageQueryService.java`**

```java
package kr.ac.mjc.codemarket.user.service;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.user.dto.MyPageView;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MyPageQueryService {

    private final UserRepository users;
    private final SellerProfileRepository sellers;

    public MyPageQueryService(UserRepository users, SellerProfileRepository sellers) {
        this.users = users;
        this.sellers = sellers;
    }

    @Transactional(readOnly = true)
    public MyPageView profile(long userId) {
        User user = users.findById(userId)
                .filter(User::isActive)
                .orElseThrow(() -> BusinessException.notFound("회원을 찾을 수 없습니다."));
        String avatarUrl = user.getAvatarFile() == null ? null : "/files/" + user.getAvatarFile().getId();
        MyPageView.SellerForm form = sellers.findByUserId(userId)
                .map(p -> new MyPageView.SellerForm(p.getSellerType().name(), p.getHeadline(), p.getBio(), p.getPortfolioUrl(),
                        p.isOutsourcingAvailable(), p.getPriceMin(), p.getPriceMax(), String.join(", ", p.getTechStack())))
                .orElse(null);
        return new MyPageView(user.getNickname(), SellerCard.initialOf(user.getNickname()), user.getEmail(), user.getBio(), avatarUrl, form);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/controller/MyPageController.java`**

```java
package kr.ac.mjc.codemarket.user.controller;

import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.order.service.MyPurchaseService;
import kr.ac.mjc.codemarket.user.service.MyPageQueryService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** 내 정보(U01). 탭마다 주소(#purchases, #settings)가 있다. 내 외주와 내 이슈 탭은 해당 단계에서 붙인다. */
@Controller
public class MyPageController {

    private final MyPageQueryService myPage;
    private final MyPurchaseService purchases;

    public MyPageController(MyPageQueryService myPage, MyPurchaseService purchases) {
        this.myPage = myPage;
        this.purchases = purchases;
    }

    @GetMapping("/me")
    public String me(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        model.addAttribute("me", myPage.profile(principal.getId()));
        model.addAttribute("purchases", purchases.purchases(principal.getId()));
        return "user/mypage";
    }
}
```

**`codemarket/src/main/resources/templates/user/mypage.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head('내 정보', null)}"></head>
<body>
<header th:replace="~{layout/fragments :: gnb('home')}"></header>

<main class="container page">
  <div class="layout-sidebar" data-tabs>
    <aside class="sticky">
      <div class="card card-pad mb-16">
        <div class="row">
          <img th:if="${me.avatarUrl != null}" th:src="@{${me.avatarUrl}}" alt="프로필 이미지" class="avatar" style="object-fit:cover">
          <span th:if="${me.avatarUrl == null}" class="avatar" th:text="${me.initial}">김</span>
          <div><div class="bold" th:text="${me.nickname}">김민준</div><div class="xs subtle" th:text="${me.email}">minjun@example.com</div></div>
        </div>
        <div class="row wrap mt-16"><span class="badge badge-primary">구매자</span><span th:if="${me.sellerForm != null}" class="badge badge-success">판매자</span></div>
      </div>
      <nav class="side-nav" aria-label="내 정보 메뉴">
        <div class="side-title">내 활동</div>
        <a href="#purchases">구매 내역 · 라이선스 <span class="badge badge-gray" th:text="${#lists.size(purchases)}">3</span></a>
        <div class="side-title">계정</div>
        <a href="#settings">설정</a>
        <a th:if="${me.sellerForm != null}" th:href="@{/seller/products}">내 상품 관리 →</a>
      </nav>
    </aside>

    <section>
      <h1 class="page-title">내 정보</h1>
      <p class="page-desc">구매한 소프트웨어와 라이선스, 계정 설정을 한곳에서 관리하세요.</p>
      <div th:if="${param.paid != null}" class="alert alert-success mb-16" role="status">✓ <div>결제를 마쳤습니다. 아래에서 내려받거나 라이선스 키를 확인할 수 있어요.</div></div>

      <div class="tabs" role="tablist">
        <button class="tab active" data-tab="purchases">구매 내역<span class="count" th:text="${#lists.size(purchases)}">3</span></button>
        <button class="tab" data-tab="settings">설정</button>
      </div>

      <div class="tab-panel active" data-panel="purchases">
        <div class="stack" th:if="${!#lists.isEmpty(purchases)}">
          <div class="card" th:each="p : ${purchases}" th:attr="data-order-id=${p.orderId}">
            <div class="card-body">
              <div class="row-between wrap mb-16">
                <div class="row">
                  <div class="product-thumb" th:classappend="${p.thumbUrl == null} ? ${p.thumbClass}" style="width:72px;aspect-ratio:1;border-radius:8px;font-size:22px;overflow:hidden">
                    <img th:if="${p.thumbUrl != null}" th:src="@{${p.thumbUrl}}" alt="" style="width:100%;height:100%;object-fit:cover">
                    <th:block th:if="${p.thumbUrl == null}" th:text="${p.icon}">📊</th:block>
                  </div>
                  <div>
                    <div class="row wrap">
                      <span class="badge" th:classappend="${p.executable} ? 'badge-exe' : 'badge-src'" th:text="${p.typeLabel}">실행파일</span>
                      <span class="badge" data-status th:text="${p.statusLabel}"
                            th:classappend="${p.status == 'PAID'} ? 'badge-warning' : (${p.status == 'CONFIRMED'} ? 'badge-success' : 'badge-gray')">구매 확정</span>
                      <span th:if="${p.newVersion and p.downloadVersion != null}" class="badge badge-ai" th:text="'새 버전 v' + ${p.downloadVersion}">새 버전</span>
                    </div>
                    <a th:if="${p.productVisible}" th:href="@{/products/{id}(id=${p.productId})}" class="bold" th:text="${p.productTitle}">ExcelBot Pro</a>
                    <span th:if="${!p.productVisible}" class="bold" th:text="${p.productTitle}">ExcelBot Pro</span>
                    <div class="xs muted" th:text="${p.sellerNickname} + ' · ' + ${p.paidDate} + ' 결제 · ' + ${p.tierLabel} + ' · ₩' + ${#numbers.formatInteger(p.amount, 1, 'COMMA')}">박지훈 · 2026-09-14 결제 · ₩29,000</div>
                  </div>
                </div>
                <div class="row wrap">
                  <a th:if="${p.downloadVersionId != null}" class="btn btn-primary btn-sm" data-download
                     th:href="@{/api/products/{pid}/versions/{vid}/download(pid=${p.productId},vid=${p.downloadVersionId})}"
                     th:attr="data-confirm-download=${p.status == 'PAID'}" th:text="'⬇ 다운로드 v' + ${p.downloadVersion}">⬇ 다운로드</a>
                  <button th:if="${p.refundable}" type="button" class="btn btn-danger btn-sm" data-refund>환불 요청</button>
                </div>
              </div>
              <div class="grid grid-2" th:if="${p.maskedKey != null}">
                <div>
                  <div class="label mb-8" th:text="${p.keyLabel}">라이선스 키</div>
                  <div class="key-box">
                    <span data-key th:text="${p.maskedKey}">****-****-****-41TC</span>
                    <button type="button" class="btn btn-ghost btn-sm" data-reveal th:attr="data-confirmed=${p.status == 'CONFIRMED'}">키 보기</button>
                    <button type="button" class="btn btn-ghost btn-sm" data-copy hidden>복사</button>
                  </div>
                </div>
                <div class="row wrap" style="align-items:flex-end;justify-content:flex-end">
                  <a th:if="${p.productVisible}" th:href="@{/products/{id}(id=${p.productId})} + '#reviews'" class="btn btn-ghost btn-sm">★ 리뷰 쓰기</a>
                </div>
              </div>
              <div th:if="${p.status == 'PAID'}" class="alert alert-info mt-16 small" data-paid-note>ℹ
                <div th:if="${p.refundable}">아직 다운로드·라이선스 키 확인 전이라 <b>전액 환불</b>할 수 있어요. 내려받거나 키를 보거나
                  <b th:text="${p.confirmByDate}">2026-11-10</b>이 지나면 자동으로 구매가 확정됩니다.</div>
                <div th:if="${!p.refundable}">결제 후 7일이 지나 구매가 확정되었습니다.</div>
              </div>
              <p th:if="${p.status == 'REFUNDED'}" class="small muted">환불한 주문입니다. 라이선스는 더 이상 쓸 수 없습니다.</p>
            </div>
          </div>
        </div>
        <div class="card card-pad" th:if="${#lists.isEmpty(purchases)}" style="text-align:center">
          <p class="bold mb-8">아직 구매한 상품이 없습니다.</p>
          <a th:href="@{/market}" class="btn btn-primary btn-sm mt-8">마켓 둘러보기</a>
        </div>
      </div>

      <div class="tab-panel" data-panel="settings">
        <div class="stack">
          <div class="card">
            <div class="card-head"><h3>프로필</h3></div>
            <div class="card-body">
              <div class="row mb-16">
                <span id="avatar-preview">
                  <img th:if="${me.avatarUrl != null}" th:src="@{${me.avatarUrl}}" alt="프로필 이미지" class="avatar avatar-lg" style="object-fit:cover">
                  <span th:if="${me.avatarUrl == null}" class="avatar avatar-lg" th:text="${me.initial}">김</span>
                </span>
                <label class="btn btn-outline btn-sm">이미지 변경<input type="file" id="avatar-input" accept="image/png,image/jpeg,image/webp" hidden></label>
              </div>
              <div class="grid grid-2">
                <div class="field"><label class="label" for="nickname">닉네임</label><input id="nickname" class="input" maxlength="12" th:value="${me.nickname}"></div>
                <div class="field"><label class="label" for="email">이메일</label><input id="email" class="input" th:value="${me.email}" disabled></div>
              </div>
              <div class="field"><label class="label" for="bio">한 줄 소개</label><input id="bio" class="input" maxlength="120" th:value="${me.bio}"></div>
              <button type="button" class="btn btn-primary" data-action="save-profile">저장</button>
            </div>
          </div>

          <div class="card">
            <div class="card-head"><h3>비밀번호 변경</h3></div>
            <div class="card-body">
              <div class="field"><label class="label" for="current-password">현재 비밀번호</label><input id="current-password" type="password" class="input" autocomplete="current-password"></div>
              <div class="grid grid-2">
                <div class="field"><label class="label" for="new-password">새 비밀번호</label><input id="new-password" type="password" class="input" autocomplete="new-password"><span class="hint">8자 이상, 영문과 숫자 포함</span></div>
                <div class="field"><label class="label" for="new-password2">새 비밀번호 확인</label><input id="new-password2" type="password" class="input" autocomplete="new-password"></div>
              </div>
              <div class="alert alert-success mb-16" id="password-done" hidden>비밀번호를 바꿨습니다. 다른 기기에서는 로그아웃됩니다.</div>
              <button type="button" class="btn btn-outline" data-action="change-password">비밀번호 변경</button>
            </div>
          </div>

          <div class="card" id="seller">
            <div class="card-head"><h3 th:text="${me.sellerForm == null} ? '판매자 등록' : '판매자 프로필'">판매자 등록</h3>
              <span class="hint" th:if="${me.sellerForm == null}">입력하면 바로 판매자가 되어 상품을 올릴 수 있습니다.</span></div>
            <div class="card-body">
              <div class="field">
                <span class="label">판매자 유형<span class="req">*</span></span>
                <div class="row wrap">
                  <label class="checkbox"><input type="radio" name="sellerType" value="INDIVIDUAL"
                         th:checked="${me.sellerForm == null or me.sellerForm.sellerType == 'INDIVIDUAL'}"> 개인</label>
                  <label class="checkbox"><input type="radio" name="sellerType" value="BUSINESS"
                         th:checked="${me.sellerForm != null and me.sellerForm.sellerType == 'BUSINESS'}"> 사업자</label>
                </div>
              </div>
              <div class="field"><label class="label" for="seller-headline">한 줄 소개<span class="req">*</span></label>
                <input id="seller-headline" class="input" maxlength="60" placeholder="예: 업무 자동화 · 데스크톱 앱 개발 8년" th:value="${me.sellerForm?.headline}"></div>
              <div class="field"><div class="row-between"><label class="label" for="seller-bio">자세한 소개</label><span class="hint">마크다운 지원</span></div>
                <textarea id="seller-bio" class="textarea" th:text="${me.sellerForm?.bio}"></textarea></div>
              <div class="field"><label class="label" for="seller-tech">기술 스택<span class="req">*</span></label>
                <input id="seller-tech" class="input" placeholder="쉼표로 나눠 입력: Python, C#, Electron" th:value="${me.sellerForm?.techStack}"></div>
              <div class="field"><label class="label" for="seller-portfolio">포트폴리오 주소</label>
                <input id="seller-portfolio" class="input" placeholder="https://" th:value="${me.sellerForm?.portfolioUrl}"></div>
              <label class="checkbox mb-16"><input type="checkbox" id="seller-outsourcing" th:checked="${me.sellerForm == null or me.sellerForm.outsourcingAvailable}"> 외주 요청 받기</label>
              <div class="grid grid-2">
                <div class="field"><label class="label" for="seller-price-min">희망 단가 최소(원)</label><input id="seller-price-min" type="number" min="0" class="input" th:value="${me.sellerForm?.priceMin}"></div>
                <div class="field"><label class="label" for="seller-price-max">희망 단가 최대(원)</label><input id="seller-price-max" type="number" min="0" class="input" th:value="${me.sellerForm?.priceMax}"></div>
              </div>
              <button type="button" class="btn btn-primary" data-action="save-seller" th:attr="data-mode=${me.sellerForm == null ? 'register' : 'update'}"
                      th:text="${me.sellerForm == null} ? '판매자 등록' : '판매자 프로필 저장'">판매자 등록</button>
            </div>
          </div>

          <div class="card">
            <div class="card-head"><h3>회원 탈퇴</h3></div>
            <div class="card-body">
              <p class="small muted mb-16">탈퇴하면 구매 내역과 라이선스 키에 더 이상 접근할 수 없습니다. 진행 중인 계약이나 구매 확정 전인 판매 주문이 있으면 탈퇴할 수 없습니다.</p>
              <div class="field"><label class="label" for="withdraw-password">비밀번호 확인</label><input id="withdraw-password" type="password" class="input" autocomplete="current-password"></div>
              <button type="button" class="btn btn-ghost btn-sm subtle" data-action="withdraw">회원 탈퇴</button>
            </div>
          </div>
        </div>
      </div>
    </section>
  </div>
</main>

<footer th:replace="~{layout/fragments :: footer}"></footer>
<script th:src="@{/js/mypage.js}"></script>
</body>
</html>
```

**`codemarket/src/main/resources/static/js/mypage.js`**

```javascript
/* 내 정보(U01). 구매 내역의 키 보기·환불·다운로드와 설정 탭. API를 부르는 버튼은 모두 api.busy로 감싼다. */
document.addEventListener("DOMContentLoaded", () => {
  const $ = (id) => document.getElementById(id);

  // 왼쪽 메뉴의 #purchases, #settings 링크로 탭을 바꾼다.
  window.addEventListener("hashchange", () => {
    document.querySelector(`.tab[data-tab="${CSS.escape(location.hash.slice(1))}"]`)?.click();
  });

  document.querySelectorAll(".card[data-order-id]").forEach((card) => {
    const orderId = card.dataset.orderId;

    // 키를 보면 구매가 확정된다. 확정 전이면 먼저 묻는다.
    card.querySelector("[data-reveal]")?.addEventListener("click", (e) => {
      const button = e.currentTarget;
      if (button.dataset.confirmed !== "true" && !confirm("키를 보면 구매가 확정되어 환불할 수 없습니다. 계속할까요?")) return;
      api.busy(button, async () => {
        const data = await api.post(`/api/orders/${orderId}/license/reveal`);
        card.querySelector("[data-key]").textContent = data.licenseKey;
        button.hidden = true;
        const copy = card.querySelector("[data-copy]");
        copy.dataset.value = data.licenseKey;
        copy.hidden = false;
        card.querySelector("[data-refund]")?.remove();
        card.querySelector("[data-paid-note]")?.remove();
        const download = card.querySelector("[data-download]");
        if (download) download.dataset.confirmDownload = "false";
        const status = card.querySelector("[data-status]");
        status.textContent = "구매 확정";
        status.className = "badge badge-success";
      });
    });

    card.querySelector("[data-copy]")?.addEventListener("click", async (e) => {
      try {
        await navigator.clipboard.writeText(e.currentTarget.dataset.value);
        e.currentTarget.textContent = "복사됨";
      } catch (error) {
        api.showError("복사하지 못했습니다. 키를 직접 선택해 복사해 주세요.");
      }
    });

    card.querySelector("[data-download]")?.addEventListener("click", (e) => {
      if (e.currentTarget.dataset.confirmDownload === "true"
        && !confirm("내려받으면 구매가 확정되어 환불할 수 없습니다. 계속할까요?")) {
        e.preventDefault();
      }
    });

    card.querySelector("[data-refund]")?.addEventListener("click", (e) => {
      if (!confirm("환불하면 라이선스 키가 무효가 되고 다시 내려받을 수 없습니다. 환불할까요?")) return;
      api.busy(e.currentTarget, async () => {
        await api.post(`/api/orders/${orderId}/refund`);
        location.reload();
      });
    });
  });

  let avatarFileId = null;
  $("avatar-input")?.addEventListener("change", async (e) => {
    const file = e.currentTarget.files[0];
    e.currentTarget.value = "";
    if (!file) return;
    if (file.size > 5 * 1024 * 1024) {
      api.showError("프로필 이미지는 5MB까지 올릴 수 있습니다.");
      return;
    }
    const data = new FormData();
    data.append("file", file);
    data.append("purpose", "AVATAR");
    const uploaded = await api.busy(null, () => api.upload("/api/files", data));
    if (!uploaded) return;
    avatarFileId = uploaded.id;
    const img = document.createElement("img");
    img.src = uploaded.url;
    img.alt = "프로필 이미지";
    img.className = "avatar avatar-lg";
    img.style.objectFit = "cover";
    $("avatar-preview").replaceChildren(img);
  });

  document.querySelector('[data-action="save-profile"]')?.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
    await api.patch("/api/me/profile", { nickname: $("nickname").value, bio: $("bio").value, avatarFileId });
    location.reload();
  }));

  document.querySelector('[data-action="change-password"]')?.addEventListener("click", (e) => {
    if ($("new-password").value !== $("new-password2").value) {
      api.showError("새 비밀번호가 서로 다릅니다.");
      return;
    }
    api.busy(e.currentTarget, async () => {
      await api.patch("/api/me/password", { currentPassword: $("current-password").value, newPassword: $("new-password").value });
      ["current-password", "new-password", "new-password2"].forEach((id) => { $(id).value = ""; });
      $("password-done").hidden = false;
    });
  });

  const sellerButton = document.querySelector('[data-action="save-seller"]');
  sellerButton?.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
    const number = (id) => ($(id).value === "" ? null : Number($(id).value));
    const body = {
      sellerType: document.querySelector('input[name="sellerType"]:checked')?.value ?? null,
      headline: $("seller-headline").value,
      bio: $("seller-bio").value,
      portfolioUrl: $("seller-portfolio").value.trim() || null,
      outsourcingAvailable: $("seller-outsourcing").checked,
      priceMin: number("seller-price-min"),
      priceMax: number("seller-price-max"),
      techStack: $("seller-tech").value.split(",").map((tech) => tech.trim()).filter(Boolean),
    };
    if (sellerButton.dataset.mode === "register") {
      await api.post("/api/me/seller-profile", body);
    } else {
      await api.patch("/api/me/seller-profile", body);
    }
    location.reload();
  }));

  document.querySelector('[data-action="withdraw"]')?.addEventListener("click", (e) => {
    if (!confirm("탈퇴하면 구매 내역과 라이선스 키를 더 이상 볼 수 없고 되돌릴 수 없습니다. 탈퇴할까요?")) return;
    api.busy(e.currentTarget, async () => {
      await api.delete("/api/me", { password: $("withdraw-password").value });
      location.href = "/";
    });
  });
});
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*MyPageTest'`

Expected: `BUILD SUCCESSFUL`, 11개 통과

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 376개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 내 정보 화면(구매 내역, 설정) 추가"
```
