# 랜딩페이지 구현 계획

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `/`에 서비스 소개 랜딩을 두고, 지금의 홈을 `/home`으로 옮긴다.

**Architecture:** `LandingController`가 `/`를 맡아 로그인 안 한 사람에게 `landing/index`를 그리고, 로그인한 사람은 `/home`으로 보낸다. 랜딩은 DB를 읽지 않는 Thymeleaf 페이지에 전용 `landing.css`, `landing.js`를 붙인다. 첫 화면의 채팅 장면은 서버가 마지막 장면을 그려 두고, JS가 그 위에서 항목을 숨겼다가 차례로 보인다.

**Tech Stack:** Spring Boot 4.1.1, Spring Security 7, Thymeleaf, 바닐라 JS, MockMvc + MySQL 테스트 컨테이너(Docker의 `db`).

**스펙:** `docs/superpowers/specs/2026-11-08-landing-page-design.md`

## Global Constraints

- 브랜치 `feat/landing`에서만 작업한다. push하지 않는다.
- 커밋 메시지는 `type: 설명`(한국어). type은 feat, fix, refactor, test, docs, chore.
- 화면 글에 이모지와 기호 문자(→ ← ★ ✓ ⚠ ● ○ ✕ 등)를 쓰지 않는다. 아이콘은 `~{layout/icons :: icon('이름')}` 또는 `~{layout/icons :: iconc('이름', '클래스')}`로, `static/images/icons.svg`에 있는 이름만 쓴다(`IconUsageTest`가 검사한다). `·`(가운뎃점)는 기호가 아니다.
- 한 요소에 `th:each`와 `th:replace`를 같이 쓰지 않는다.
- 문구는 스펙 3장과 4장의 글을 그대로 쓴다.
- 테스트 전 DB 컨테이너: 저장소 루트에서 `docker compose up -d db`. Gradle은 `codemarket/`에서 `export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1"` 후 `./gradlew ...`. **`./gradlew --stop`은 절대 실행하지 않는다**(다른 작업의 데몬을 끈다).
- Windows Git Bash다. 파일 줄끝은 저장소 설정(LF)을 따른다.

---

### Task 1: 홈을 `/home`으로 옮기고 `/`를 랜딩 자리로

**Files:**
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/web/LandingController.java`
- Create: `codemarket/src/main/resources/templates/landing/index.html` (첫 화면 글만. Task 2가 채운다)
- Create: `codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/LandingPageTest.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/web/HomeController.java:25`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/security/SecurityConfig.java:38`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/security/LoginSuccessHandler.java` (26행과 주석)
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/controller/AuthPageController.java:25,34`
- Modify: `codemarket/src/main/resources/templates/layout/fragments.html:20,82,85`
- Modify: `codemarket/src/main/resources/templates/auth/login.html:8`, `auth/join.html:8`, `file/download-failed.html:15`
- Modify(테스트): `HomePageTest`, `HomeCreatorResponseRateTest`, `AuthPagesTest`, `MeApiTest`, `LoginFlowTest`, `LoginReturnTest`, `DownloadFailurePageTest`, `SecurityRulesTest`, `LayoutTest`, `IconUsageTest`
- Modify(문서): `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` (448, 497행 근처), `docs/demo-guide.md`

**Interfaces:**
- Produces: `GET /` → 로그인 안 함: 뷰 `landing/index` / 로그인함: `redirect:/home`. `GET /home` → 뷰 `home/index`(모델은 지금과 같음). 템플릿 `landing/index.html`은 `<main class="landing">` 하나와 `section.landing-hero` 안의 `.landing-copy`를 가진다(Task 2가 같은 파일을 넓힌다).

- [ ] **Step 1: 실패하는 테스트 작성**

`codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/LandingPageTest.java`:

```java
package kr.ac.mjc.codemarket.common.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.nio.charset.StandardCharsets;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** 랜딩(/)과 홈(/home)의 주소와 이동. */
class LandingPageTest extends IntegrationTestBase {

    private String html(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void anonymousVisitorSeesTheLanding() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(view().name("landing/index"));
        assertThat(html(get("/")))
                .contains("소프트웨어를 사고, 맡기는<br>가장 안전한 방법")
                .contains("만들어진 프로그램은 바로 사고, 없으면 개발자에게 맡기세요. 대금은 결과를 확인하고 승인할 때마다 넘어갑니다.")
                .contains("<a href=\"/home\" class=\"btn btn-primary btn-lg\">둘러보기</a>")
                .contains("<a href=\"#safety\" class=\"btn btn-outline btn-lg\">안전한 이유 보기</a>");
    }

    @Test
    void signedInUserGoesStraightToHome() throws Exception {
        User member = testUsers.create("member@example.com", "회원");
        mvc.perform(get("/").with(user(testUsers.principal(member))))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/home"));
    }

    @Test
    void homeMovedToItsOwnPublicAddress() throws Exception {
        mvc.perform(get("/home")).andExpect(status().isOk()).andExpect(view().name("home/index"));
        assertThat(html(get("/home"))).contains("이번 주 인기 소프트웨어");
    }

    @Test
    void logosGoHomeAndOnlyVisitorsSeeTheIntroLink() throws Exception {
        assertThat(html(get("/home")))
                .contains("<a href=\"/home\" class=\"logo\">", "<a href=\"/home\" class=\"logo mb-8\">")
                .contains("<li><a href=\"/\">서비스 소개</a></li>");
        assertThat(html(get("/login"))).contains("<a href=\"/home\" class=\"logo\"");
        assertThat(html(get("/join"))).contains("<a href=\"/home\" class=\"logo\"");

        User member = testUsers.create("member@example.com", "회원");
        assertThat(html(get("/home").with(user(testUsers.principal(member))))).doesNotContain("서비스 소개");
    }

    @Test
    void logoutStillLandsOnTheLanding() throws Exception {
        User member = testUsers.create("member@example.com", "회원");
        mvc.perform(post("/logout").with(csrf()).with(user(testUsers.principal(member))))
                .andExpect(redirectedUrl("/"));
    }
}
```

- [ ] **Step 2: 실패 확인**

Run: `cd codemarket && ./gradlew test --tests "kr.ac.mjc.codemarket.common.web.LandingPageTest"`
Expected: FAIL (뷰 이름이 `home/index`, `/home`은 404 등)

- [ ] **Step 3: 컨트롤러와 템플릿**

`LandingController.java`:

```java
package kr.ac.mjc.codemarket.common.web;

import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** 처음 온 사람에게 서비스를 소개하는 랜딩(/). 로그인한 사람은 바로 홈(/home)으로 보낸다. 랜딩은 DB를 읽지 않는다. */
@Controller
public class LandingController {

    @GetMapping("/")
    public String landing(@AuthenticationPrincipal UserPrincipal principal) {
        return principal != null ? "redirect:/home" : "landing/index";
    }
}
```

`HomeController.java` 25행: `@GetMapping("/")` → `@GetMapping("/home")`. 클래스 위에 한 줄 주석을 더한다: `/** 홈(S01). 랜딩(/)의 "둘러보기"와 로고가 여기로 온다. */`

`templates/landing/index.html` (Task 2가 이 파일을 넓힌다):

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head('소개', null)}"></head>
<body>
<header th:replace="~{layout/fragments :: gnb('landing')}"></header>
<main class="landing">
  <section class="landing-hero">
    <div class="container landing-hero-inner">
      <div class="landing-copy">
        <h1>소프트웨어를 사고, 맡기는<br>가장 안전한 방법</h1>
        <p class="landing-lede">만들어진 프로그램은 바로 사고, 없으면 개발자에게 맡기세요. 대금은 결과를 확인하고 승인할 때마다 넘어갑니다.</p>
        <div class="landing-cta">
          <a th:href="@{/home}" class="btn btn-primary btn-lg">둘러보기</a>
          <a href="#safety" class="btn btn-outline btn-lg">안전한 이유 보기</a>
        </div>
      </div>
    </div>
  </section>
</main>
<footer th:replace="~{layout/fragments :: footer}"></footer>
</body>
</html>
```

- [ ] **Step 4: 보안 설정과 로그인 뒤 이동**

`SecurityConfig.java` `PUBLIC_PAGES` 첫 줄:

```java
            "/", "/home", "/market", "/products/**", "/ai/estimate", "/creators", "/creators/*",
```

`LoginSuccessHandler.java`: `setDefaultTargetUrl("/");` → `setDefaultTargetUrl("/home");`. 클래스 주석의 "홈으로"는 "홈(/home)으로", `dropUnsafeSavedRequest` 주석의 "기본 주소(/)로"는 "기본 주소(/home)로" 바꾼다.

`AuthPageController.java`:
- 25행 `return "redirect:" + (safeNext != null ? safeNext : "/");` → `return "redirect:" + (safeNext != null ? safeNext : "/home");`
- 34행 `return "redirect:/";` → `return "redirect:/home";`

로그아웃 뒤 이동(`SecurityConfig` 128행 `logoutSuccessUrl("/")`)은 바꾸지 않는다.

- [ ] **Step 5: 로고와 링크**

`layout/fragments.html`:
- 20행 헤더 로고 `th:href="@{/}"` → `th:href="@{/home}"`
- 82행 푸터 로고 `th:href="@{/}"` → `th:href="@{/home}"`
- 85행 푸터 "서비스" 목록 맨 앞에 로그인 안 한 사람용 링크를 넣는다:

```html
      <div><h4>서비스</h4><ul><li th:if="${currentUser == null}"><a th:href="@{/}">서비스 소개</a></li><li><a th:href="@{/market}">마켓</a></li><li><a th:href="@{/outsourcing}">외주</a></li><li><a th:href="@{/ai/estimate}">AI 견적</a></li></ul></div>
```

`auth/login.html` 8행, `auth/join.html` 8행의 로고, `file/download-failed.html` 15행 "홈으로"의 `@{/}` → `@{/home}`.

- [ ] **Step 6: 기존 테스트를 새 주소에 맞춘다**

홈 화면을 보던 요청은 `/home`으로, 로그인 뒤 기본 이동은 `/home`으로 바꾼다. 확인 내용은 줄이지 않는다.

| 파일 | 바꿀 곳 |
|---|---|
| `common/web/HomePageTest.java` | `get("/")` 3곳(42, 116, 128행) → `get("/home")` |
| `common/web/HomeCreatorResponseRateTest.java` | 43행 `get("/")` → `get("/home")` |
| `user/controller/AuthPagesTest.java` | `homeShowsLoginLinksToAnonymous`의 `get("/")` → `get("/home")`. `headerFollowsRoles`의 `get("/")` 3곳 → `get("/home")`. `loggedInUserSkipsLoginAndJoin`의 `redirectedUrl("/")` 2곳 → `redirectedUrl("/home")` |
| `user/MeApiTest.java` | 84행 `get("/")` → `get("/home")` |
| `common/security/LoginFlowTest.java` | 47행 `redirectedUrl("/")` → `redirectedUrl("/home")` |
| `common/security/LoginReturnTest.java` | 기본 이동을 기대하는 `redirectedUrl("/")` 6곳(49, 56, 63, 69, 92, 110행) → `redirectedUrl("/home")`. `"/" + "a".repeat(499)`처럼 next를 따라가는 기대값은 그대로 |
| `common/file/DownloadFailurePageTest.java` | 146행 `redirectedUrl("/")` → `redirectedUrl("/home")` |
| `common/security/SecurityRulesTest.java` | 두 `@ValueSource` 목록의 `"/"` 뒤에 `"/home"`을 더한다 |
| `common/web/LayoutTest.java` | `everyPageHasExactlyOneMainLandmark`의 `publicPages`에 `"/home"`을 더한다(`"/"`는 그대로 두어 랜딩도 검사한다) |
| `common/web/IconUsageTest.java` | `publicAndSignedInPagesHaveNoEmojiLeft`의 공개 화면 목록에 `"/home"`을 더한다 |

다른 테스트에서 로그인한 상태로 `get("/")`을 열어 홈 내용을 보는 곳이 더 있는지 찾아 같은 방식으로 바꾼다:

```bash
cd codemarket && grep -rn 'get("/")' src/test/java
```

- [ ] **Step 7: 테스트 통과 확인**

Run: `cd codemarket && ./gradlew test --tests "kr.ac.mjc.codemarket.common.web.*" --tests "kr.ac.mjc.codemarket.common.security.*" --tests "kr.ac.mjc.codemarket.user.*" --tests "kr.ac.mjc.codemarket.common.file.*"`
Expected: 모두 PASS

- [ ] **Step 8: 문서**

`docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md`:
- 8.1 표의 `| S01 홈 | `/` | 공개 | 본인 |` 행을 아래 두 행으로 바꾼다.

```markdown
| S00 랜딩 (신규) | `/` | 공개. 로그인하면 `/home`으로 | 본인 |
| S01 홈 | `/home` | 공개 | 본인 |
```

- 497행 근처 공개 페이지 목록의 `` `/`, `` 뒤에 `` `/home`, ``을 더한다.
- 스펙에서 홈 주소를 `/`로 적은 곳이 더 있으면 같은 방식으로 고친다(`grep -n '`/`' 파일`).
- 8.1 표 아래에 한 줄: `랜딩 설계는 docs/superpowers/specs/2026-11-08-landing-page-design.md.`

`docs/demo-guide.md`의 "클릭 순서 > 1. 마켓과 구매" 1번을 아래로 바꾼다.

```markdown
1. 로그아웃한 창에서 http://localhost:8080 을 열면 랜딩이 보인다. 첫 화면의 채팅 장면(요청 → 견적 카드 → 계약서 → 대금 보관 → 1단계 지급)을 보이고 "안전한 이유 보기"로 아래 안전장치를 짧게 훑는다. "둘러보기"로 홈(`/home`)에 들어가 "이번 주 인기 소프트웨어"와 "외주 가능한 인기 제작자"(이슈 응답률)를 보인다. 상단 "마켓" → "디스코드 운영 봇".
```

같은 문서에서 로그인한 창으로 홈을 여는 안내가 있으면 주소를 `/home`으로 고친다.

- [ ] **Step 9: 커밋**

```bash
git add codemarket/src docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md docs/demo-guide.md
git commit -m "feat: 홈을 /home으로 옮기고 /에 랜딩 자리를 만든다"
```

---

### Task 2: 랜딩 화면 내용과 스타일

**Files:**
- Modify: `codemarket/src/main/resources/templates/landing/index.html` (전체 교체)
- Create: `codemarket/src/main/resources/static/css/landing.css`
- Modify: `codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/LandingPageTest.java` (테스트 추가)

**Interfaces:**
- Consumes: Task 1의 `LandingController`, `landing/index.html`의 `main.landing > section.landing-hero > .container.landing-hero-inner > .landing-copy`.
- Produces: Task 3이 쓰는 마크업 — `figure.landing-chat[data-landing-chat]`, 그 안의 `[data-step="1".."8"]`(2는 `.landing-typing`), `.landing-art`(채팅 열). Task 3이 `landing.css` 끝에 재생 규칙을 더하고 템플릿에 "다시 보기" 버튼과 `landing.js`를 넣는다.

- [ ] **Step 1: 실패하는 테스트 추가**

`LandingPageTest`에 import `org.springframework.util.StringUtils`를 더하고 아래 테스트를 더한다.

```java
    @Test
    void landingExplainsTheServiceAndLinksIntoIt() throws Exception {
        String page = html(get("/"));
        assertThat(page)
                .contains("/css/landing.css")
                .contains("사거나, 맡기거나, 먼저 알아보거나", "만들어진 프로그램 사기", "없는 프로그램 맡기기", "얼마 드는지 먼저 알아보기")
                .contains("href=\"/market\"", "href=\"/outsourcing\"", "href=\"/ai/estimate\"")
                .contains("id=\"safety\"", "이런 걱정, 이렇게 막습니다", "돈부터 보냈는데 연락이 끊기면?", "얼마가 적당한지 모르겠다면?",
                        "산 뒤에 버그가 나면?", "밖에서 거래하자고 하면?")
                .contains("파는 사람과 제작자에게도", "등급별로 팔기", "외주 받기", "산 사람 돕기", "정산 확인", "href=\"/me#settings\"")
                .contains("필요한 소프트웨어, 여기서 찾아보세요", "<a href=\"/join\" class=\"btn btn-outline btn-lg\">회원가입</a>");
    }

    @Test
    void theChatSceneIsDrawnInItsFinalStateAndMarkedAsAnExample() throws Exception {
        String page = html(get("/"));
        assertThat(page)
                .contains("data-landing-chat", "외주 채팅 예시: 요청부터 1단계 지급까지", ">예시<")
                .contains("매일 받는 주문 엑셀을 거래처별 파일로 나눠 주는 프로그램이 필요해요.", "가능해요. 견적 카드 보내 드릴게요.")
                .contains("900,000원 · 3주", "1. 요구사항 정리", "2. 기능 개발", "3. 테스트·납품", "수락함")
                .contains("계약서가 만들어졌어요", "900,000원 보관 중", "1단계 승인, 200,000원 지급");
        for (int step = 1; step <= 8; step++) {
            assertThat(page).contains("data-step=\"" + step + "\"");
        }
        assertThat(StringUtils.countOccurrencesOf(page, "data-step=")).isEqualTo(8);
        assertThat(StringUtils.countOccurrencesOf(page, "<main")).isEqualTo(1);
        assertThat(StringUtils.countOccurrencesOf(page, "<h1")).isEqualTo(1);
    }

    @Test
    void landingStylesAreServedToEveryone() throws Exception {
        mvc.perform(get("/css/landing.css")).andExpect(status().isOk());
    }
```

- [ ] **Step 2: 실패 확인**

Run: `cd codemarket && ./gradlew test --tests "kr.ac.mjc.codemarket.common.web.LandingPageTest"`
Expected: 새 테스트 3개 FAIL

- [ ] **Step 3: 템플릿 전체**

`templates/landing/index.html`을 아래로 바꾼다.

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head('소개', '/css/landing.css')}"></head>
<body>
<header th:replace="~{layout/fragments :: gnb('landing')}"></header>
<main class="landing">
  <section class="landing-hero">
    <div class="container landing-hero-inner">
      <div class="landing-copy">
        <h1>소프트웨어를 사고, 맡기는<br>가장 안전한 방법</h1>
        <p class="landing-lede">만들어진 프로그램은 바로 사고, 없으면 개발자에게 맡기세요. 대금은 결과를 확인하고 승인할 때마다 넘어갑니다.</p>
        <div class="landing-cta">
          <a th:href="@{/home}" class="btn btn-primary btn-lg">둘러보기</a>
          <a href="#safety" class="btn btn-outline btn-lg">안전한 이유 보기</a>
        </div>
      </div>
      <div class="landing-art">
        <figure class="landing-chat" data-landing-chat>
          <figcaption class="visually-hidden">외주 채팅 예시: 요청부터 1단계 지급까지</figcaption>
          <div class="landing-chat-top">
            <span class="landing-chat-avatar" aria-hidden="true">지</span>
            <div class="landing-chat-who"><b>지훈</b><span>엑셀 주문 정리 자동화</span></div>
            <span class="landing-chat-sample">예시</span>
          </div>
          <div class="landing-chat-body">
            <p class="landing-msg landing-msg-me" data-step="1">매일 받는 주문 엑셀을 거래처별 파일로 나눠 주는 프로그램이 필요해요.</p>
            <div class="landing-slot">
              <p class="landing-typing" data-step="2" aria-hidden="true"><span></span><span></span><span></span></p>
              <p class="landing-msg" data-step="3">가능해요. 견적 카드 보내 드릴게요.</p>
            </div>
            <div class="landing-quote" data-step="4">
              <div class="landing-quote-head"><th:block th:replace="~{layout/icons :: icon('clipboard')}"></th:block><b>견적</b><span class="landing-quote-sum">900,000원 · 3주</span></div>
              <ol>
                <li><span>1. 요구사항 정리</span><span>200,000원</span></li>
                <li><span>2. 기능 개발</span><span>500,000원</span></li>
                <li><span>3. 테스트·납품</span><span>200,000원</span></li>
              </ol>
              <p class="landing-quote-ok" data-step="5"><th:block th:replace="~{layout/icons :: icon('check')}"></th:block>수락함</p>
            </div>
            <p class="landing-note" data-step="6"><th:block th:replace="~{layout/icons :: icon('file-text')}"></th:block>계약서가 만들어졌어요</p>
            <p class="landing-note landing-note-lock" data-step="7"><th:block th:replace="~{layout/icons :: icon('lock')}"></th:block>900,000원 보관 중</p>
            <p class="landing-note landing-note-done" data-step="8"><th:block th:replace="~{layout/icons :: icon('check')}"></th:block>1단계 승인, 200,000원 지급</p>
          </div>
        </figure>
      </div>
    </div>
  </section>

  <section class="container landing-section">
    <h2 class="landing-h2">사거나, 맡기거나, 먼저 알아보거나</h2>
    <div class="landing-ways">
      <article class="card landing-way">
        <th:block th:replace="~{layout/icons :: iconc('cart', 'icon-lg')}"></th:block>
        <h3>만들어진 프로그램 사기</h3>
        <p>소스코드나 실행 파일을 바로 내려받고, 새 버전이 나오면 계속 받습니다.</p>
        <a th:href="@{/market}" class="landing-link">마켓 보기 <th:block th:replace="~{layout/icons :: iconc('arrow-right', 'icon-sm')}"></th:block></a>
      </article>
      <article class="card landing-way">
        <th:block th:replace="~{layout/icons :: iconc('send', 'icon-lg')}"></th:block>
        <h3>없는 프로그램 맡기기</h3>
        <p>요청서를 올리면 제작자들이 제안합니다. 채팅으로 조율하고 견적 카드를 수락하면 계약서가 만들어집니다.</p>
        <a th:href="@{/outsourcing}" class="landing-link">외주 게시판 보기 <th:block th:replace="~{layout/icons :: iconc('arrow-right', 'icon-sm')}"></th:block></a>
      </article>
      <article class="card landing-way">
        <th:block th:replace="~{layout/icons :: iconc('ai', 'icon-lg')}"></th:block>
        <h3>얼마 드는지 먼저 알아보기</h3>
        <p>만들고 싶은 것을 설명하면 예상 금액과 기간, 비슷한 상품, 맞는 제작자를 알려 줍니다.</p>
        <a th:href="@{/ai/estimate}" class="landing-link">AI 견적 받기 <th:block th:replace="~{layout/icons :: iconc('arrow-right', 'icon-sm')}"></th:block></a>
      </article>
    </div>
  </section>

  <section class="container landing-section" id="safety">
    <h2 class="landing-h2">이런 걱정, 이렇게 막습니다</h2>
    <div class="landing-worries">
      <div class="landing-worry">
        <th:block th:replace="~{layout/icons :: iconc('lock', 'icon-lg')}"></th:block>
        <div><h3>돈부터 보냈는데 연락이 끊기면?</h3><p>대금은 사이트가 보관합니다. 단계마다 결과를 확인하고 승인해야 그 단계 금액만 제작자에게 넘어갑니다.</p></div>
      </div>
      <div class="landing-worry">
        <th:block th:replace="~{layout/icons :: iconc('coins', 'icon-lg')}"></th:block>
        <div><h3>얼마가 적당한지 모르겠다면?</h3><p>AI 견적으로 예상 금액과 기간을 먼저 보고, 제작자의 견적 카드에서 단계별 금액을 비교하세요.</p></div>
      </div>
      <div class="landing-worry">
        <th:block th:replace="~{layout/icons :: iconc('bug', 'icon-lg')}"></th:block>
        <div><h3>산 뒤에 버그가 나면?</h3><p>상품마다 이슈 게시판이 있습니다. 버그와 질문을 남기면 판매자가 답하고, 판매자의 이슈 응답률이 공개됩니다.</p></div>
      </div>
      <div class="landing-worry">
        <th:block th:replace="~{layout/icons :: iconc('chat', 'icon-lg')}"></th:block>
        <div><h3>밖에서 거래하자고 하면?</h3><p>채팅에 적힌 전화번호, 이메일, 오픈채팅 링크는 자동으로 가려집니다. 보호받는 거래는 사이트 안에서만 이뤄집니다.</p></div>
      </div>
    </div>
  </section>

  <section class="container landing-section">
    <h2 class="landing-h2">파는 사람과 제작자에게도</h2>
    <p class="landing-sub">만든 프로그램을 팔고, 외주를 받고, 산 사람을 끝까지 돕는 데 필요한 도구가 있습니다.</p>
    <ul class="landing-tools">
      <li>
        <th:block th:replace="~{layout/icons :: iconc('tag', 'icon-lg')}"></th:block>
        <h3>등급별로 팔기</h3>
        <p>개인용·상업용·확장처럼 라이선스 등급마다 가격을 정하고, 새 버전을 올리면 산 사람이 바로 받습니다.</p>
      </li>
      <li>
        <th:block th:replace="~{layout/icons :: iconc('file-text', 'icon-lg')}"></th:block>
        <h3>외주 받기</h3>
        <p>요청 게시판에서 제안하고, 단계마다 납품해 승인된 만큼 받습니다. 의뢰자가 7일 안에 답하지 않으면 자동으로 승인됩니다.</p>
      </li>
      <li>
        <th:block th:replace="~{layout/icons :: iconc('inbox', 'icon-lg')}"></th:block>
        <h3>산 사람 돕기</h3>
        <p>버그와 질문을 이슈로 한곳에서 관리합니다.</p>
      </li>
      <li>
        <th:block th:replace="~{layout/icons :: iconc('coins', 'icon-lg')}"></th:block>
        <h3>정산 확인</h3>
        <p>판매와 외주 수입을 판매자 센터에서 확인합니다.</p>
      </li>
    </ul>
    <a th:href="@{/me#settings}" class="btn btn-outline">판매자로 시작하기</a>
  </section>

  <section class="landing-end">
    <div class="container">
      <h2 class="landing-h2">필요한 소프트웨어, 여기서 찾아보세요</h2>
      <div class="landing-cta">
        <a th:href="@{/home}" class="btn btn-primary btn-lg">둘러보기</a>
        <a th:href="@{/join}" class="btn btn-outline btn-lg">회원가입</a>
      </div>
    </div>
  </section>
</main>
<footer th:replace="~{layout/fragments :: footer}"></footer>
</body>
</html>
```

- [ ] **Step 4: 스타일**

`static/css/landing.css`:

```css
/* 랜딩(/) 전용. 색·글꼴·모서리는 style.css 변수를 쓴다. 기준 시안: 밝은 배경 + 채팅 창 뒤 빛 번짐("강하게") + 남색 창 머리. */

/* ---------- 첫 화면 ---------- */
.landing-hero { position: relative; overflow: hidden; background: #f8faff; border-bottom: 1px solid var(--border); }
[data-theme="dark"] .landing-hero { background: var(--bg); }
.landing-hero-inner { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1fr); gap: 48px; align-items: center; padding-top: 72px; padding-bottom: 80px; }
.landing-copy { position: relative; z-index: 1; }
.landing-hero h1 { font-size: clamp(30px, 4vw, 44px); line-height: 1.25; font-weight: 800; letter-spacing: -0.03em; margin-bottom: 16px; }
.landing-lede { font-size: 17px; color: var(--text-2); max-width: 30em; margin-bottom: 28px; }
.landing-cta { display: flex; flex-wrap: wrap; gap: 10px; }

/* 빛 번짐: 채팅 열 뒤에 깔고 창을 따라 움직인다. 글(.landing-copy)과 창은 z-index 1로 빛 위에 둔다. */
.landing-art { position: relative; }
.landing-art::before {
  content: ""; position: absolute; inset: -140px -160px -140px -200px; z-index: 0; pointer-events: none;
  background:
    radial-gradient(480px 380px at 63% 18%, rgba(99, 102, 241, .70), transparent 70%),
    radial-gradient(460px 360px at 29% 73%, rgba(59, 130, 246, .58), transparent 70%),
    radial-gradient(380px 320px at 89% 76%, rgba(16, 185, 129, .52), transparent 70%);
}
[data-theme="dark"] .landing-art::before {
  background:
    radial-gradient(480px 380px at 63% 18%, rgba(99, 102, 241, .55), transparent 70%),
    radial-gradient(460px 360px at 29% 73%, rgba(59, 130, 246, .44), transparent 70%),
    radial-gradient(380px 320px at 89% 76%, rgba(16, 185, 129, .38), transparent 70%);
}

/* ---------- 채팅 창 ---------- */
.landing-chat { position: relative; z-index: 1; margin: 0; background: #fff; border: 1px solid var(--border); border-radius: 16px; box-shadow: 0 18px 40px rgba(30, 58, 138, .18); overflow: hidden; font-size: 14px; }
.landing-chat-top { display: flex; align-items: center; gap: 10px; padding: 12px 16px; background: #1e3a8a; color: #fff; }
.landing-chat-avatar { width: 32px; height: 32px; flex: none; border-radius: 999px; background: #fff; color: #1e3a8a; display: grid; place-items: center; font-weight: 700; font-size: 13px; }
.landing-chat-who { display: flex; flex-direction: column; min-width: 0; line-height: 1.35; }
.landing-chat-who b { font-size: 14px; }
.landing-chat-who span { font-size: 12px; color: #c7d6ff; }
.landing-chat-sample { margin-left: auto; padding: 2px 10px; border-radius: 999px; background: rgba(255, 255, 255, .16); color: #fff; font-size: 12px; font-weight: 600; }
.landing-chat-body { display: flex; flex-direction: column; gap: 10px; padding: 16px; background: var(--bg-subtle); }
.landing-msg { max-width: 82%; padding: 9px 12px; background: #fff; border: 1px solid var(--border); border-radius: 14px 14px 14px 4px; }
.landing-msg-me { align-self: flex-end; background: #1e3a8a; border-color: #1e3a8a; color: #fff; border-radius: 14px 14px 4px 14px; }
/* 입력 중 표시는 상대 말(step 3) 자리에 겹쳐 그려 재생 중에 창 높이가 바뀌지 않게 한다. 정적 상태에서는 보이지 않는다. */
.landing-slot { position: relative; display: flex; flex-direction: column; }
.landing-typing { display: none; position: absolute; top: 0; left: 0; gap: 4px; padding: 13px 14px; background: #fff; border: 1px solid var(--border); border-radius: 14px 14px 14px 4px; }
.landing-typing span { width: 6px; height: 6px; border-radius: 999px; background: var(--text-3); }
.landing-quote { max-width: 88%; padding: 12px 14px; background: #fff; border: 1px solid var(--border); border-radius: 12px; }
.landing-quote-head { display: flex; align-items: center; gap: 6px; margin-bottom: 8px; }
.landing-quote-sum { margin-left: auto; font-weight: 700; color: #1e3a8a; }
.landing-quote ol { list-style: none; display: grid; gap: 4px; font-size: 13px; color: var(--text-2); }
.landing-quote li { display: flex; justify-content: space-between; gap: 12px; }
.landing-quote-ok { display: inline-flex; align-items: center; gap: 4px; margin-top: 10px; font-size: 13px; font-weight: 600; color: var(--success); }
.landing-note { align-self: center; display: inline-flex; align-items: center; gap: 6px; padding: 4px 12px; background: #fff; border: 1px solid var(--border); border-radius: 999px; font-size: 13px; color: var(--text-2); }
.landing-note-lock { color: #1e3a8a; background: var(--primary-50); border-color: #c7d6ff; font-weight: 600; }
.landing-note-done { color: var(--success); background: #ecfdf5; border-color: #a7f3d0; font-weight: 600; }

[data-theme="dark"] .landing-chat { background: #0f172a; border-color: #1e293b; box-shadow: 0 18px 40px rgba(0, 0, 0, .45); }
[data-theme="dark"] .landing-chat-body { background: #0f172a; }
[data-theme="dark"] .landing-msg,
[data-theme="dark"] .landing-typing,
[data-theme="dark"] .landing-quote,
[data-theme="dark"] .landing-note { background: #111c33; border-color: #1e293b; }
[data-theme="dark"] .landing-msg-me { background: #1d4ed8; border-color: #1d4ed8; }
[data-theme="dark"] .landing-quote-sum { color: #93b4ff; }
[data-theme="dark"] .landing-quote-ok { color: #34d399; }
[data-theme="dark"] .landing-note-lock { color: #93b4ff; background: #172554; border-color: #1e3a8a; }
[data-theme="dark"] .landing-note-done { color: #34d399; background: #052e22; border-color: #065f46; }

/* ---------- 아래 섹션 ---------- */
.landing-section { padding-top: 72px; }
.landing-h2 { font-size: 26px; font-weight: 800; line-height: 1.35; letter-spacing: -0.02em; margin-bottom: 24px; }
.landing-sub { max-width: 40em; margin: -12px 0 24px; color: var(--text-2); }
.landing-ways { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 16px; }
.landing-way { display: flex; flex-direction: column; gap: 10px; padding: 24px; }
.landing-way h3, .landing-worry h3 { font-size: 17px; font-weight: 700; }
.landing-way p { flex: 1; font-size: 14px; color: var(--text-2); }
.landing-way > .icon-lg, .landing-worry > .icon-lg, .landing-tools .icon-lg { color: var(--primary); }
.landing-link { display: inline-flex; align-items: center; gap: 4px; font-size: 14px; font-weight: 600; color: var(--primary); }
.landing-link:hover { text-decoration: underline; }
#safety { scroll-margin-top: 88px; }
.landing-worries { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0 40px; }
.landing-worry { display: flex; gap: 16px; padding: 24px 0; border-top: 1px solid var(--border); }
.landing-worry h3 { margin-bottom: 6px; }
.landing-worry p { color: var(--text-2); }
.landing-tools { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 24px; margin-bottom: 28px; }
.landing-tools li { display: flex; flex-direction: column; gap: 8px; }
.landing-tools h3 { font-size: 16px; font-weight: 700; }
.landing-tools p { font-size: 14px; color: var(--text-2); }
.landing-end { margin-top: 80px; padding: 64px 0; background: var(--bg-subtle); border-top: 1px solid var(--border); text-align: center; }
.landing-end .landing-cta { justify-content: center; }

/* ---------- 좁은 화면 ---------- */
@media (max-width: 960px) {
  .landing-hero-inner { grid-template-columns: minmax(0, 1fr); padding-top: 48px; padding-bottom: 56px; }
  .landing-art { width: 100%; max-width: 520px; margin: 0 auto; }
  .landing-ways { grid-template-columns: minmax(0, 1fr); }
  .landing-tools { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 720px) {
  .landing-worries, .landing-tools { grid-template-columns: minmax(0, 1fr); }
  .landing-section { padding-top: 48px; }
  .landing-h2 { font-size: 22px; }
  .landing-end { margin-top: 56px; padding: 48px 0; }
}
```

- [ ] **Step 5: 테스트 통과 확인**

Run: `cd codemarket && ./gradlew test --tests "kr.ac.mjc.codemarket.common.web.*"`
Expected: `LandingPageTest`, `IconUsageTest`(랜딩에 기호 없음, 아이콘 이름 모두 있음), `LayoutTest`(랜딩 `<main>` 1개) 모두 PASS

- [ ] **Step 6: 커밋**

```bash
git add codemarket/src/main/resources/templates/landing/index.html codemarket/src/main/resources/static/css/landing.css codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/LandingPageTest.java
git commit -m "feat: 랜딩 화면의 소개 섹션과 채팅 장면을 그린다"
```

---

### Task 3: 채팅 재생

**Files:**
- Create: `codemarket/src/main/resources/static/js/landing.js`
- Modify: `codemarket/src/main/resources/templates/landing/index.html` ("다시 보기" 버튼, 스크립트)
- Modify: `codemarket/src/main/resources/static/css/landing.css` (끝에 재생 규칙 추가)
- Modify: `codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/LandingPageTest.java`

**Interfaces:**
- Consumes: Task 2의 `figure.landing-chat[data-landing-chat]`, `[data-step]` 8개(2는 `.landing-typing`), `.landing-art`.
- Produces: 클래스 `is-playing`(창), `is-shown`(나타난 항목), `is-typing`(입력 중 표시), 버튼 `[data-landing-replay]`.

- [ ] **Step 1: 실패하는 테스트 추가**

```java
    @Test
    void theChatCanBeReplayedOnceScriptsRun() throws Exception {
        assertThat(html(get("/")))
                .contains("<script src=\"/js/landing.js\"></script>")
                .contains("data-landing-replay hidden>")
                .contains("다시 보기");
        mvc.perform(get("/js/landing.js")).andExpect(status().isOk());
    }
```

- [ ] **Step 2: 실패 확인**

Run: `cd codemarket && ./gradlew test --tests "kr.ac.mjc.codemarket.common.web.LandingPageTest"`
Expected: 새 테스트 FAIL

- [ ] **Step 3: 템플릿에 버튼과 스크립트**

`landing/index.html`의 `</figure>` 바로 뒤(`.landing-art` 안)에:

```html
        <button type="button" class="btn btn-ghost btn-sm landing-replay" data-landing-replay hidden><th:block th:replace="~{layout/icons :: icon('refresh')}"></th:block>다시 보기</button>
```

`<footer th:replace=...>` 다음 줄(`</body>` 앞)에:

```html
<script th:src="@{/js/landing.js}"></script>
```

- [ ] **Step 4: 재생 스타일**

`landing.css` 끝(좁은 화면 규칙 앞)에 더한다:

```css
/* ---------- 채팅 재생 (landing.js) ---------- */
.landing-replay { position: relative; z-index: 1; margin-top: 12px; }
.landing-chat.is-playing [data-step]:not(.is-shown) { visibility: hidden; opacity: 0; }
.landing-chat.is-playing .is-shown { animation: landing-in .25s ease-out both; }
.landing-typing.is-typing { display: inline-flex; }
.landing-typing.is-typing span { animation: landing-dot 1s ease-in-out infinite; }
.landing-typing.is-typing span:nth-child(2) { animation-delay: .15s; }
.landing-typing.is-typing span:nth-child(3) { animation-delay: .3s; }
@keyframes landing-in { from { opacity: 0; transform: translateY(8px); } to { opacity: 1; transform: none; } }
@keyframes landing-dot { 0%, 80%, 100% { opacity: .3; transform: none; } 40% { opacity: 1; transform: translateY(-3px); } }
```

- [ ] **Step 5: 스크립트**

`static/js/landing.js`:

```js
// 랜딩 첫 화면의 외주 채팅 예시를 재생한다.
// 서버가 그린 마지막 장면이 기본이다. 재생은 항목을 숨겼다가 data-step 순서대로 보이고, 끝나면 다시 마지막 장면이 된다.
// 동작 줄이기 설정이 켜져 있거나 IntersectionObserver가 없으면 재생하지 않는다.
(function () {
  const chat = document.querySelector("[data-landing-chat]");
  const replay = document.querySelector("[data-landing-replay]");
  if (!chat || !replay) return;
  if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;
  if (!("IntersectionObserver" in window)) return;

  const START = 400;   // 화면에 들어온 뒤 첫 항목까지
  const GAP = 900;     // 항목 사이
  const TYPING = 1200; // 입력 중 표시가 보이는 시간

  const steps = Array.from(chat.querySelectorAll("[data-step]"))
    .sort((a, b) => Number(a.dataset.step) - Number(b.dataset.step));
  let timers = [];

  function at(ms, fn) {
    timers.push(window.setTimeout(fn, ms));
  }

  function reset() {
    timers.forEach((id) => window.clearTimeout(id));
    timers = [];
    steps.forEach((el) => el.classList.remove("is-shown", "is-typing"));
  }

  function play() {
    reset();
    replay.hidden = true;
    chat.classList.add("is-playing");
    let t = START;
    for (const el of steps) {
      if (el.classList.contains("landing-typing")) {
        at(t, () => el.classList.add("is-shown", "is-typing"));
        t += TYPING;
        at(t, () => el.classList.remove("is-shown", "is-typing"));
        continue; // 다음 항목(상대 말)은 입력 중 표시가 사라지는 순간 나온다
      }
      at(t, () => el.classList.add("is-shown"));
      t += GAP;
    }
    at(t, () => {
      chat.classList.remove("is-playing");
      reset();
      replay.hidden = false;
    });
  }

  // 먼저 숨겨 두고, 창이 40% 이상 보이면 한 번 재생한다.
  chat.classList.add("is-playing");
  const observer = new IntersectionObserver((entries) => {
    if (entries.some((e) => e.isIntersecting)) {
      observer.disconnect();
      play();
    }
  }, { threshold: 0.4 });
  observer.observe(chat);
  replay.addEventListener("click", play);
})();
```

- [ ] **Step 6: 테스트 통과 확인**

Run: `cd codemarket && ./gradlew test --tests "kr.ac.mjc.codemarket.common.web.*"`
Expected: 모두 PASS (`IconUsageTest`가 `refresh`도 확인한다)

- [ ] **Step 7: 전체 테스트**

Run: `cd codemarket && ./gradlew test`
Expected: 전체 PASS. 개수를 보고서에 적는다(이 브랜치 시작 때 766개 + 새 테스트).

- [ ] **Step 8: 커밋**

```bash
git add codemarket/src/main/resources/static/js/landing.js codemarket/src/main/resources/static/css/landing.css codemarket/src/main/resources/templates/landing/index.html codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/LandingPageTest.java
git commit -m "feat: 랜딩 채팅 장면을 차례로 재생한다"
```

브라우저 확인(밝은·다크 모드, 1280px·390px, 동작 줄이기)은 컨트롤러가 따로 한다.
