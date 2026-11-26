# 모바일 하단 탭 바 구현 계획 (1단계)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 720px 이하 화면에 하단 탭 바를 붙이고, 헤더를 로고·검색·알림만 남게 줄이고, 햄버거·아바타 메뉴에 있던 기능을 `/me`로 옮긴다. PC는 그대로다.

**Architecture:** 켜질 탭은 서버가 요청 경로로 정한다(`NavTab`, `GlobalModelAdvice`의 `navTab`). 탭 바는 `layout/fragments.html`의 `tabbar` 조각이고, 공통 `footer` 조각 안에 넣어 푸터를 쓰는 30개 화면에 자동으로 붙는다. 푸터가 없는 채팅 화면만 따로 넣는다. 화면 변화는 모두 `@media (max-width: 720px)` 안의 CSS다.

**Tech Stack:** Spring Boot 4.1.1(Web MVC, Security), Thymeleaf, 바닐라 JS(`app.js`), CSS. 테스트는 JUnit 5 + MockMvc(MySQL 컨테이너), 화면은 컨트롤러가 브라우저로 확인한다.

**스펙:** `docs/superpowers/specs/2026-11-26-mobile-tabbar-design.md`

## Global Constraints

- **PC(721px 이상)는 바뀌면 안 된다.** 새 CSS는 `@media (max-width: 720px)` 안에만 둔다. 새 요소는 기본 `display: none`이고 720px 이하 규칙에서만 보인다. 721~960px도 지금 그대로다.
- 팀원 폴더(`review`, `policy`, `seller`, `admin`, `creator`의 java·templates·css·js)는 고치지 않는다. 리드 파일(`layout/`, `style.css`, `app.js`, `chat/`, `user/`, `common/`)만 고친다.
- 이모지와 기호 문자를 화면에 쓰지 않는다. 아이콘은 `~{layout/icons :: icon('이름')}` / `iconc('이름', '클래스')`이고 이름은 `static/images/icons.svg`에 있어야 한다(`IconUsageTest`가 확인한다).
- 한 요소에 `th:each`와 `th:replace`, 또는 `th:if`와 `th:replace`를 같이 쓰지 않는다. 조건이 필요하면 `<th:block th:if>`로 감싼다. `th:utext`는 쓰지 않는다.
- 기존 테스트가 기대하는 마크업 문자열을 깨지 않는다. 깨야 하면(이 계획이 지정한 곳만) 확인 내용이 약해지지 않게 바꾼다.
- 브랜치 `feat/mobile-tabbar`. **push하지 않는다.** 커밋은 `type: 설명` 한국어(예: `feat: 모바일 하단 탭 바를 붙인다`).
- 테스트: 저장소 루트에서 DB 컨테이너가 떠 있다(`codemarket-db-1`, 포트 3307). Git Bash에서 `cd codemarket && export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1" && ./gradlew test --tests "..."`. **`./gradlew --stop` 금지.** Gradle 명령은 한 번에 하나만.

---

### Task 1: 켜질 탭 계산 (`NavTab`, `navTab` 모델 값)

**Files:**
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/web/NavTab.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/web/GlobalModelAdvice.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/NavTabTest.java`, `codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/NavTabModelTest.java`

**Interfaces:**
- Produces: `NavTab.of(String path, boolean signedIn)` → `String`(`"home"`, `"market"`, `"outsourcing"`, `"ai"`, `"chat"`, `"me"` 또는 `null`). 상수 `NavTab.HOME`, `MARKET`, `OUTSOURCING`, `AI`, `CHAT`, `ME`. 모든 화면의 모델 값 `navTab`(같은 문자열 또는 `null`).

- [ ] **Step 1: 단위 테스트를 쓴다**

`NavTabTest.java`:

```java
package kr.ac.mjc.codemarket.common.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** 좁은 화면 하단 탭 바에서 켜질 탭(스펙 2026-11-26-mobile-tabbar-design.md "켜지는 탭"). */
class NavTabTest {

    @Test
    void homeAndMarketPaths() {
        assertThat(NavTab.of("/", false)).isEqualTo(NavTab.HOME);
        assertThat(NavTab.of("/home", true)).isEqualTo(NavTab.HOME);
        assertThat(NavTab.of("/market", false)).isEqualTo(NavTab.MARKET);
        assertThat(NavTab.of("/products/12", true)).isEqualTo(NavTab.MARKET);
        assertThat(NavTab.of("/products/12/issues/3", true)).isEqualTo(NavTab.MARKET);
        assertThat(NavTab.of("/checkout/5", true)).isEqualTo(NavTab.MARKET);
    }

    @Test
    void outsourcingCoversContractsCreatorsAndAiWhenSignedIn() {
        assertThat(NavTab.of("/outsourcing", false)).isEqualTo(NavTab.OUTSOURCING);
        assertThat(NavTab.of("/outsourcing/new", true)).isEqualTo(NavTab.OUTSOURCING);
        assertThat(NavTab.of("/outsourcing/8", true)).isEqualTo(NavTab.OUTSOURCING);
        assertThat(NavTab.of("/contracts/3", true)).isEqualTo(NavTab.OUTSOURCING);
        assertThat(NavTab.of("/creators", false)).isEqualTo(NavTab.OUTSOURCING);
        assertThat(NavTab.of("/creators/7", false)).isEqualTo(NavTab.OUTSOURCING);
        assertThat(NavTab.of("/ai/estimate", true)).isEqualTo(NavTab.OUTSOURCING);
        assertThat(NavTab.of("/ai/estimate/4", true)).isEqualTo(NavTab.OUTSOURCING);
    }

    @Test
    void aiHasItsOwnTabBeforeSignIn() {
        assertThat(NavTab.of("/ai/estimate", false)).isEqualTo(NavTab.AI);
        assertThat(NavTab.of("/ai/estimate/4", false)).isEqualTo(NavTab.AI);
    }

    @Test
    void chatAndMe() {
        assertThat(NavTab.of("/chat", true)).isEqualTo(NavTab.CHAT);
        assertThat(NavTab.of("/chat/9", true)).isEqualTo(NavTab.CHAT);
        assertThat(NavTab.of("/me", true)).isEqualTo(NavTab.ME);
        assertThat(NavTab.of("/seller", true)).isEqualTo(NavTab.ME);
        assertThat(NavTab.of("/seller/products/3/edit", true)).isEqualTo(NavTab.ME);
        assertThat(NavTab.of("/seller/settlements", true)).isEqualTo(NavTab.ME);
        assertThat(NavTab.of("/admin", true)).isEqualTo(NavTab.ME);
    }

    /** 표에 없는 주소, 그리고 앞부분만 같은 주소(/marketing, /media, /chats)는 어느 탭도 켜지 않는다. */
    @Test
    void otherPathsLightNoTab() {
        for (String path : new String[] {"/notifications", "/policies/terms", "/error", "/login", "/join", "/files/3",
                "/marketing", "/media", "/chats", "/homepage", null}) {
            assertThat(NavTab.of(path, true)).as(String.valueOf(path)).isNull();
        }
    }
}
```

`NavTabModelTest.java`:

```java
package kr.ac.mjc.codemarket.common.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;

import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;

/** 모든 화면의 모델에 켜질 탭(navTab)이 들어간다. 로그인 여부로 /ai의 탭이 갈린다. */
class NavTabModelTest extends IntegrationTestBase {

    @Test
    void everyPageGetsTheTabForItsPath() throws Exception {
        User member = testUsers.create("member@example.com", "김민준");

        mvc.perform(get("/market")).andExpect(model().attribute("navTab", "market"));
        mvc.perform(get("/ai/estimate")).andExpect(model().attribute("navTab", "ai"));
        mvc.perform(get("/ai/estimate").with(user(testUsers.principal(member)))).andExpect(model().attribute("navTab", "outsourcing"));
        mvc.perform(get("/me").with(user(testUsers.principal(member)))).andExpect(model().attribute("navTab", "me"));
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 본다**

Run: `cd codemarket && export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1" && ./gradlew test --tests "kr.ac.mjc.codemarket.common.web.NavTab*"`
Expected: 컴파일 실패(`NavTab`이 없다).

- [ ] **Step 3: `NavTab`을 만든다**

```java
package kr.ac.mjc.codemarket.common.web;

/**
 * 좁은 화면(720px 이하)의 하단 탭 바에서 켜질 탭. 요청 경로로 정한다(스펙 2026-11-26-mobile-tabbar-design.md "켜지는 탭").
 * 표에 없는 경로(알림, 정책, 오류 화면 등)는 null이라 어느 탭도 켜지지 않는다.
 */
public final class NavTab {

    public static final String HOME = "home";
    public static final String MARKET = "market";
    public static final String OUTSOURCING = "outsourcing";
    public static final String AI = "ai";
    public static final String CHAT = "chat";
    public static final String ME = "me";

    private NavTab() {
    }

    /** path는 컨텍스트 경로를 뺀 요청 경로("/market")다. 로그인 전에는 AI 견적이 따로 탭을 가지고, 로그인하면 외주 탭에 든다. */
    public static String of(String path, boolean signedIn) {
        if (path == null) {
            return null;
        }
        if (path.equals("/") || path.equals("/home")) {
            return HOME;
        }
        if (under(path, "/market") || under(path, "/products") || under(path, "/checkout")) {
            return MARKET;
        }
        if (under(path, "/ai")) {
            return signedIn ? OUTSOURCING : AI;
        }
        if (under(path, "/outsourcing") || under(path, "/contracts") || under(path, "/creators")) {
            return OUTSOURCING;
        }
        if (under(path, "/chat")) {
            return CHAT;
        }
        if (under(path, "/me") || under(path, "/seller") || under(path, "/admin")) {
            return ME;
        }
        return null;
    }

    /** "/market"과 "/market/..."는 맞고 "/marketing"은 아니다. */
    private static boolean under(String path, String prefix) {
        return path.equals(prefix) || path.startsWith(prefix + "/");
    }
}
```

- [ ] **Step 4: `GlobalModelAdvice`에 `navTab`을 더한다**

import에 `jakarta.servlet.http.HttpServletRequest`를 더하고, `headerBadges` 메서드 아래에 넣는다.

```java
    /** 좁은 화면 하단 탭 바에서 켜질 탭(NavTab). 표에 없는 경로면 null이다. */
    @ModelAttribute("navTab")
    public String navTab(HttpServletRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        return NavTab.of(request.getRequestURI().substring(request.getContextPath().length()), principal != null);
    }
```

- [ ] **Step 5: 테스트가 통과하는지 본다**

Run: `cd codemarket && export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1" && ./gradlew test --tests "kr.ac.mjc.codemarket.common.web.NavTab*"`
Expected: PASS (6개).

- [ ] **Step 6: 커밋**

```bash
git add codemarket/src/main/java/kr/ac/mjc/codemarket/common/web/NavTab.java codemarket/src/main/java/kr/ac/mjc/codemarket/common/web/GlobalModelAdvice.java codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/NavTabTest.java codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/NavTabModelTest.java
git commit -m "feat: 하단 탭 바에서 켜질 탭을 요청 경로로 정한다"
```

---

### Task 2: 하단 탭 바 (조각, 아이콘, CSS, 채팅 목록)

**Files:**
- Modify: `codemarket/src/main/resources/static/images/icons.svg`
- Modify: `codemarket/src/main/resources/templates/layout/fragments.html` (footer 조각 끝, 새 `tabbar` 조각)
- Modify: `codemarket/src/main/resources/templates/chat/chat.html` (맨 아래 스크립트 앞)
- Modify: `codemarket/src/main/resources/static/css/style.css` (Footer 절, 720px 블록 끝, `@media print`)
- Modify: `codemarket/src/main/resources/static/css/chat.css` (720px 블록)
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/MobileNavigationTest.java` (새 파일)

**Interfaces:**
- Consumes: 모델 값 `navTab`(Task 1), `currentUser`, `headerBadges.chats`.
- Produces: 조각 `~{layout/fragments :: tabbar}`. 마크업 `<nav class="tabbar" aria-label="하단 메뉴">` 안에 `<a href="..." class="tabbar-item[ active]"[ aria-current="page"]>`. 안 읽은 대화 점 `<span class="tabbar-dot" aria-hidden="true"></span>`. CSS 클래스 `.tabbar`, `.tabbar-item`, `.tabbar-icon`, `.tabbar-dot`. 아이콘 `i-home`, `i-grid`, `i-user`, `i-login`. Task 3·4가 `MobileNavigationTest`에 테스트를 더한다.

- [ ] **Step 1: 테스트를 쓴다**

`MobileNavigationTest.java`:

```java
package kr.ac.mjc.codemarket.common.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** 좁은 화면(720px 이하)의 하단 탭 바, 헤더, /me의 휴대폰 전용 블록(스펙 2026-11-26-mobile-tabbar-design.md). 모양은 브라우저로 확인한다. */
class MobileNavigationTest extends IntegrationTestBase {

    private static final Pattern TAB = Pattern.compile("<a href=\"([^\"]+)\" class=\"tabbar-item");
    private static final Pattern ACTIVE = Pattern.compile("<a href=\"([^\"]+)\" class=\"tabbar-item active\" aria-current=\"page\"");

    @Autowired
    private TestOutsourcing outsourcing;

    private String page(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private static String tabBar(String html) {
        int start = html.indexOf("<nav class=\"tabbar\" aria-label=\"하단 메뉴\">");
        assertThat(start).as("탭 바가 있어야 한다").isNotNegative();
        return html.substring(start, html.indexOf("</nav>", start));
    }

    private static List<String> tabs(String bar) {
        return TAB.matcher(bar).results().map(m -> m.group(1)).toList();
    }

    private static List<String> active(String bar) {
        return ACTIVE.matcher(bar).results().map(m -> m.group(1)).toList();
    }

    @Test
    void guestsGetAiEstimateAndLoginTabs() throws Exception {
        String bar = tabBar(page(get("/market")));
        assertThat(tabs(bar)).containsExactly("/home", "/market", "/outsourcing", "/ai/estimate", "/login");
        assertThat(active(bar)).containsExactly("/market");
        assertThat(active(tabBar(page(get("/ai/estimate"))))).containsExactly("/ai/estimate");
        assertThat(active(tabBar(page(get("/policies/terms"))))).isEmpty();
    }

    @Test
    void membersGetChatAndMeTabs() throws Exception {
        User member = testUsers.create("member@example.com", "김민준");

        String bar = tabBar(page(get("/home").with(user(testUsers.principal(member)))));
        assertThat(tabs(bar)).containsExactly("/home", "/market", "/outsourcing", "/chat", "/me");
        assertThat(active(bar)).containsExactly("/home");
        assertThat(bar).doesNotContain("tabbar-dot");
        assertThat(active(tabBar(page(get("/ai/estimate").with(user(testUsers.principal(member))))))).containsExactly("/outsourcing");
        assertThat(active(tabBar(page(get("/me").with(user(testUsers.principal(member))))))).containsExactly("/me");
    }

    @Test
    void sellerCenterLightsTheMeTab() throws Exception {
        User seller = testUsers.createSeller("seller@example.com", "이서연");

        assertThat(active(tabBar(page(get("/seller/products").with(user(testUsers.principal(seller))))))).containsExactly("/me");
    }

    @Test
    void chatTabShowsADotForUnreadChatsAndTheRoomHasNoTabBar() throws Exception {
        User client = testUsers.create("client@example.com", "김민준");
        User seller = testUsers.createSeller("seller@example.com", "이서연");
        long roomId = outsourcing.inquiryRoom(client, seller);
        mvc.perform(post("/api/chat/rooms/" + roomId + "/messages").with(user(testUsers.principal(seller))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("body", "안녕하세요")))).andExpect(status().isOk());

        String bar = tabBar(page(get("/chat").with(user(testUsers.principal(client)))));
        assertThat(active(bar)).containsExactly("/chat");
        assertThat(bar).contains("aria-label=\"채팅, 안 읽은 대화 1개\"", "<span class=\"tabbar-dot\" aria-hidden=\"true\"></span>");
        assertThat(page(get("/chat/" + roomId).with(user(testUsers.principal(client))))).doesNotContain("class=\"tabbar\"");
    }

    /** 탭 바는 기본(PC)에서 숨고 720px 이하 규칙에서만 보인다. */
    @Test
    void theTabBarIsHiddenOnDesktopAndShownOnlyInTheNarrowRule() throws Exception {
        String css = page(get("/css/style.css"));
        int base = css.indexOf(".tabbar { display: none; }");
        assertThat(base).isNotNegative().isLessThan(css.indexOf("@media (max-width: 1100px)"));
        int shown = css.indexOf(".tabbar { display: grid;");
        assertThat(shown).isGreaterThan(css.lastIndexOf("@media (max-width: 720px)")).isLessThan(css.indexOf("@media print"));
        assertThat(css.indexOf(".tabbar { display: grid;")).isEqualTo(css.lastIndexOf(".tabbar { display: grid;"));
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 본다**

Run: `cd codemarket && export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1" && ./gradlew test --tests "kr.ac.mjc.codemarket.common.web.MobileNavigationTest"`
Expected: FAIL("탭 바가 있어야 한다", CSS 규칙 없음).

- [ ] **Step 3: 아이콘 네 개를 더한다**

`icons.svg`의 `<symbol id="i-ai" ...>` 줄 바로 아래에 넣는다(24×24, 선 1.5px 규칙은 `.icon`이 정한다).

```xml
  <!-- 좁은 화면 하단 탭 바 -->
  <symbol id="i-home" viewBox="0 0 24 24"><path d="M4 10.5 12 4l8 6.5V19a1.5 1.5 0 0 1-1.5 1.5h-4v-5h-5v5h-4A1.5 1.5 0 0 1 4 19Z"/></symbol>
  <symbol id="i-grid" viewBox="0 0 24 24"><rect x="4" y="4" width="6.5" height="6.5" rx="1.5"/><rect x="13.5" y="4" width="6.5" height="6.5" rx="1.5"/><rect x="4" y="13.5" width="6.5" height="6.5" rx="1.5"/><rect x="13.5" y="13.5" width="6.5" height="6.5" rx="1.5"/></symbol>
  <symbol id="i-user" viewBox="0 0 24 24"><circle cx="12" cy="8.5" r="3.75"/><path d="M4.75 20c1.1-3.6 3.9-5.5 7.25-5.5s6.15 1.9 7.25 5.5"/></symbol>
  <symbol id="i-login" viewBox="0 0 24 24"><path d="M14 4.5h4a1.5 1.5 0 0 1 1.5 1.5v12a1.5 1.5 0 0 1-1.5 1.5h-4M10 16l4-4-4-4M14 12H4.5"/></symbol>
```

- [ ] **Step 4: `tabbar` 조각을 만들고 푸터에 넣는다**

`layout/fragments.html`에서 푸터 조각의 끝

```html
    <p class="biz"><span th:text="${appName}">Codemarket</span>는 수업 과제로 만든 서비스이며 실제 결제가 이루어지지 않습니다.</p>
  </div>
</footer>
```

을 아래로 바꾼다(탭 바를 `<footer>` 안 맨 끝에 넣고, 그 뒤에 새 조각을 정의한다). 탭 바는 `position: fixed`라 푸터 안에 있어도 화면 아래에 붙는다(`.footer`에는 transform·filter가 없다).

```html
    <p class="biz"><span th:text="${appName}">Codemarket</span>는 수업 과제로 만든 서비스이며 실제 결제가 이루어지지 않습니다.</p>
  </div>
  <nav th:replace="~{layout/fragments :: tabbar}"></nav>
</footer>

<!-- 좁은 화면(720px 이하)의 하단 탭 바. 켜질 탭은 navTab(GlobalModelAdvice, NavTab)이다. PC에서는 보이지 않는다(style.css "하단 탭 바").
     푸터 조각이 이 조각을 넣고, 푸터가 없는 채팅 목록(chat/chat.html)은 직접 넣는다. -->
<nav th:fragment="tabbar" class="tabbar" aria-label="하단 메뉴">
  <a th:href="@{/home}" class="tabbar-item" th:classappend="${navTab == 'home'} ? 'active'" th:aria-current="${navTab == 'home'} ? 'page'"><th:block
      th:replace="~{layout/icons :: iconc('home', 'tabbar-icon')}"></th:block><span>홈</span></a>
  <a th:href="@{/market}" class="tabbar-item" th:classappend="${navTab == 'market'} ? 'active'" th:aria-current="${navTab == 'market'} ? 'page'"><th:block
      th:replace="~{layout/icons :: iconc('grid', 'tabbar-icon')}"></th:block><span>마켓</span></a>
  <a th:href="@{/outsourcing}" class="tabbar-item" th:classappend="${navTab == 'outsourcing'} ? 'active'" th:aria-current="${navTab == 'outsourcing'} ? 'page'"><th:block
      th:replace="~{layout/icons :: iconc('cat-utility', 'tabbar-icon')}"></th:block><span>외주</span></a>
  <th:block th:if="${currentUser != null}">
    <a th:href="@{/chat}" class="tabbar-item" th:classappend="${navTab == 'chat'} ? 'active'" th:aria-current="${navTab == 'chat'} ? 'page'"
       th:aria-label="${headerBadges.chats > 0} ? '채팅, 안 읽은 대화 ' + ${headerBadges.chats} + '개'"><th:block
        th:replace="~{layout/icons :: iconc('chat', 'tabbar-icon')}"></th:block><span th:if="${headerBadges.chats > 0}" class="tabbar-dot" aria-hidden="true"></span><span>채팅</span></a>
    <a th:href="@{/me}" class="tabbar-item" th:classappend="${navTab == 'me'} ? 'active'" th:aria-current="${navTab == 'me'} ? 'page'"><th:block
        th:replace="~{layout/icons :: iconc('user', 'tabbar-icon')}"></th:block><span>내 정보</span></a>
  </th:block>
  <th:block th:if="${currentUser == null}">
    <a th:href="@{/ai/estimate}" class="tabbar-item" th:classappend="${navTab == 'ai'} ? 'active'" th:aria-current="${navTab == 'ai'} ? 'page'"><th:block
        th:replace="~{layout/icons :: iconc('ai', 'tabbar-icon')}"></th:block><span>AI 견적</span></a>
    <a th:href="@{/login}" class="tabbar-item"><th:block th:replace="~{layout/icons :: iconc('login', 'tabbar-icon')}"></th:block><span>로그인</span></a>
  </th:block>
</nav>
```

- [ ] **Step 5: 채팅 목록에 탭 바를 넣는다**

`chat/chat.html`에서

```html
<script th:src="@{/js/chat.js}"></script>
```

바로 앞에 넣는다(대화방이 열려 있으면 입력창이 아래에 있으므로 넣지 않는다).

```html
<th:block th:if="${page.room == null}"><nav th:replace="~{layout/fragments :: tabbar}"></nav></th:block>
```

- [ ] **Step 6: CSS를 더한다**

`style.css`의 Footer 절에서

```css
.footer .biz { line-height: 1.8; color: var(--text-3); }
```

바로 아래에 넣는다.

```css

/* ---------- 하단 탭 바 (layout/fragments :: tabbar) ----------
   PC에서는 보이지 않는다. 720px 이하에서만 화면 아래에 붙는다(스펙 2026-11-26-mobile-tabbar-design.md). */
.tabbar { display: none; }
```

`style.css`의 `@media (max-width: 720px)` 블록 맨 끝, 즉

```css
  .seller-table td:last-child { grid-column: 1 / -1; grid-row: 3; }
  .seller-table td:last-child .btn { flex: 1; }
}
```

의 닫는 `}` 앞에 넣는다.

```css
  /* 하단 탭 바. 헤더(50)·필터 시트(70)·모달(100)보다 아래 층이다. 아이폰 홈 바 영역만큼 아래를 더 비운다. */
  .tabbar { display: grid; grid-template-columns: repeat(5, minmax(0, 1fr)); position: fixed; left: 0; right: 0; bottom: 0; z-index: 45;
    height: calc(56px + env(safe-area-inset-bottom)); padding-bottom: env(safe-area-inset-bottom); box-sizing: border-box;
    background: var(--bg); border-top: 1px solid var(--border); }
  .tabbar-item { position: relative; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 2px;
    color: var(--text-2); font-size: 11px; font-weight: 500; line-height: 1.2; }
  .tabbar-item .tabbar-icon { width: 24px; height: 24px; vertical-align: 0; }
  .tabbar-item.active { color: var(--primary); font-weight: 700; }
  .tabbar-item.active .tabbar-icon { fill: var(--primary-50); stroke-width: 1.7; }
  .tabbar-dot { position: absolute; top: 7px; left: calc(50% + 6px); width: 8px; height: 8px; border-radius: 999px; background: var(--danger); border: 2px solid var(--bg); }
  /* 내용이 탭 바에 가리지 않게 아래를 비운다. 하단 구매·결제 바가 있는 화면은 그 바가 자리를 쓴다. */
  body:has(.tabbar):not(:has(.bottom-bar)) { padding-bottom: calc(56px + env(safe-area-inset-bottom)); }
  /* 숨기는 경우: 하단 구매·결제 바가 있을 때, 글자를 입력하는 칸에 초점이 있을 때(키보드 위에 뜨지 않게). */
  body:has(.bottom-bar) .tabbar,
  body:has(input:not([type="checkbox"]):not([type="radio"]):not([type="button"]):not([type="submit"]):not([type="file"]):focus, textarea:focus, select:focus) .tabbar { display: none; }
```

`style.css`의 `@media print` 블록(나타나기 절 바로 아래)을

```css
@media print {
  .js-reveal [data-reveal], .js-reveal [data-reveal-stagger] > * { opacity: 1 !important; animation: none !important; }
}
```

에서 아래로 바꾼다.

```css
@media print {
  .js-reveal [data-reveal], .js-reveal [data-reveal-stagger] > * { opacity: 1 !important; animation: none !important; }
  .tabbar { display: none !important; }
}
```

`chat.css`의 `@media (max-width: 720px)` 블록에서

```css
  .chat-layout.no-room .chat-list { display: block; }
```

바로 위에 넣는다(목록 화면은 탭 바가 아래를 쓰므로 그만큼 줄인다. body 아래 여백과 합쳐 화면 높이가 된다).

```css
  .chat-layout.no-room { height: calc(100dvh - 64px - 56px - env(safe-area-inset-bottom)); }
```

- [ ] **Step 7: 테스트가 통과하는지 본다**

Run: `cd codemarket && export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1" && ./gradlew test --tests "kr.ac.mjc.codemarket.common.web.*" --tests "kr.ac.mjc.codemarket.notification.*" --tests "kr.ac.mjc.codemarket.outsourcing.*Chat*"`
Expected: PASS. `IconUsageTest`(새 아이콘 이름), `LayoutTest`(본문 영역 하나), `NotificationPageTest`(헤더 문구)도 통과해야 한다.

- [ ] **Step 8: 커밋**

```bash
git add codemarket/src/main/resources/static/images/icons.svg codemarket/src/main/resources/templates/layout/fragments.html codemarket/src/main/resources/templates/chat/chat.html codemarket/src/main/resources/static/css/style.css codemarket/src/main/resources/static/css/chat.css codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/MobileNavigationTest.java
git commit -m "feat: 좁은 화면에 하단 탭 바를 붙인다"
```

---

### Task 3: 헤더 정리 (햄버거 메뉴 삭제, 휴대폰에서 숨길 것)

**Files:**
- Modify: `codemarket/src/main/resources/templates/layout/fragments.html` (gnb 조각)
- Modify: `codemarket/src/main/resources/static/css/style.css` (Header 절, 720px 블록 앞부분)
- Modify: `codemarket/src/main/resources/static/js/app.js`
- Modify: `codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/LayoutTest.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/MobileNavigationTest.java` (테스트 하나 더함)

**Interfaces:**
- Consumes: Task 2의 탭 바(채팅·로그인이 탭으로 갔다).
- Produces: 헤더 채팅 링크의 클래스 `icon-btn gnb-chat`. 헤더에 `data-menu-toggle`, `.gnb-theme`가 없다.

- [ ] **Step 1: 테스트를 쓴다**

`MobileNavigationTest`에 더한다.

```java
    /** 햄버거 메뉴는 없어졌다(주 메뉴는 탭 바). 헤더의 채팅 링크는 좁은 화면에서 숨기려고 gnb-chat 클래스를 단다. */
    @Test
    void theHeaderHasNoHamburgerAndMarksTheChatLink() throws Exception {
        User member = testUsers.create("member@example.com", "김민준");

        String html = page(get("/home").with(user(testUsers.principal(member))));
        assertThat(html).doesNotContain("data-menu-toggle", "menu-icon-open", "class=\"gnb-theme\"")
                .contains("<a href=\"/chat\" class=\"icon-btn gnb-chat\"", "<nav class=\"gnb-menu\" id=\"gnb-menu\"");
        String css = page(get("/css/style.css"));
        assertThat(css).doesNotContain(".menu-toggle", "menu-open", ".gnb-theme")
                .contains(".gnb-actions [data-theme-toggle], .gnb-actions .gnb-chat, .gnb-actions .dropdown, .gnb-actions .btn { display: none; }");
    }
```

- [ ] **Step 2: 테스트가 실패하는지 본다**

Run: `cd codemarket && export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1" && ./gradlew test --tests "kr.ac.mjc.codemarket.common.web.MobileNavigationTest"`
Expected: FAIL(`data-menu-toggle`이 있다).

- [ ] **Step 3: gnb 조각을 고친다**

`layout/fragments.html`에서 아래 줄을 지운다.

```html
    <button type="button" class="icon-btn menu-toggle" aria-label="메뉴 열기" aria-controls="gnb-menu" aria-expanded="false" data-menu-toggle><th:block th:replace="~{layout/icons :: iconc('menu', 'menu-icon-open')}"></th:block><th:block th:replace="~{layout/icons :: iconc('x', 'menu-icon-close')}"></th:block></button>
```

아래 줄도 지운다(`#gnb-menu` 안의 휴대폰용 다크 모드 버튼).

```html
      <button type="button" class="gnb-theme" data-theme-toggle><span aria-hidden="true"><th:block th:replace="~{layout/icons :: icon('theme')}"></th:block></span> 다크 모드 전환</button>
```

헤더 채팅 링크

```html
        <a th:href="@{/chat}" class="icon-btn" th:aria-label=
```

의 `class="icon-btn"`을 `class="icon-btn gnb-chat"`으로 바꾼다(나머지는 그대로).

- [ ] **Step 4: CSS를 고친다**

`style.css` Header 절에서 아래 세 줄을 지운다.

```css
.menu-toggle { display: none; }
/* 좁은 화면에서는 상단의 다크 모드 버튼을 숨기고 펼친 메뉴 맨 아래에 같은 동작의 버튼을 둔다. */
.gnb-theme { display: none; }
```

`@media (max-width: 720px)` 블록의 아래 부분을

```css
  .gnb-menu { display: none; position: absolute; top: 64px; left: 0; right: 0; background: var(--bg); border-bottom: 1px solid var(--border); flex-direction: column; padding: 8px 16px 16px; }
  .gnb.menu-open .gnb-menu { display: flex; }
  .menu-toggle { display: grid; }
  .menu-toggle .menu-icon-close, .gnb.menu-open .menu-toggle .menu-icon-open { display: none; }
  .gnb.menu-open .menu-toggle .menu-icon-close { display: block; }
  /* 메뉴가 열리면 헤더 아래를 어둡게 한다. .gnb의 backdrop-filter가 fixed 자손의 기준이 되므로 body에 둔다. */
  body:has(.gnb.menu-open)::after { content: ""; position: fixed; inset: 64px 0 0; background: rgba(15, 23, 42, .4); z-index: 49; }
  body:has(.gnb.menu-open) { overflow: hidden; }
  .gnb-inner { gap: 6px; }
  .logo { font-size: 17px; margin-right: auto; }
  .gnb-actions { gap: 0; }
  .gnb-actions .icon-btn { width: 34px; }
  .gnb-actions [data-theme-toggle] { display: none; }
  .gnb-theme { display: block; margin-top: 8px; padding: 12px 12px 4px; border: 0; border-top: 1px solid var(--border); background: none;
    color: var(--text-2); font-weight: 500; font-size: 15px; text-align: left; cursor: pointer; }
```

아래로 바꾼다.

```css
  /* 주 메뉴는 하단 탭 바로 옮겨 헤더에는 로고·검색·알림만 남는다.
     채팅은 탭, 아바타 메뉴와 다크 모드는 /me, 로그인·회원가입은 탭으로 갔다. */
  .gnb-menu { display: none; }
  .gnb-inner { gap: 6px; }
  .logo { font-size: 17px; margin-right: auto; }
  .gnb-actions { gap: 0; }
  .gnb-actions .icon-btn { width: 44px; height: 44px; }
  .gnb-actions [data-theme-toggle], .gnb-actions .gnb-chat, .gnb-actions .dropdown, .gnb-actions .btn { display: none; }
```

- [ ] **Step 5: `app.js`에서 메뉴 코드를 지운다**

아래 함수를 통째로 지운다.

```js
    // 모바일 메뉴를 닫는다. 열려 있었으면 true.
    function closeMenu() {
      const gnb = document.getElementById("gnb");
      const toggle = document.querySelector("[data-menu-toggle]");
      const was = Boolean(gnb?.classList.contains("menu-open"));
      gnb?.classList.remove("menu-open");
      toggle?.setAttribute("aria-expanded", "false");
      toggle?.setAttribute("aria-label", "메뉴 열기");
      return was;
    }

```

클릭 처리기에서 아래 부분을 통째로 지운다.

```js
      const menuToggle = t.closest("[data-menu-toggle]");
      if (menuToggle) {
        const gnb = document.getElementById("gnb");
        const open = gnb?.classList.toggle("menu-open");
        gnb?.classList.remove("search-open");
        document.querySelector("[data-search-toggle]")?.setAttribute("aria-expanded", "false");
        menuToggle.setAttribute("aria-expanded", String(Boolean(open)));
        menuToggle.setAttribute("aria-label", open ? "메뉴 닫기" : "메뉴 열기");
      } else if (document.getElementById("gnb")?.classList.contains("menu-open")
          && (!t.closest("#gnb") || t.closest(".gnb-menu a, [data-dropdown]"))) {
        // 헤더 밖, 메뉴 안 링크, 아바타 메뉴 버튼을 누르면 메뉴를 닫는다.
        closeMenu();
      }
```

검색 버튼 처리에서

```js
        const open = gnb?.classList.toggle("search-open");
        closeMenu();
        searchToggle.setAttribute("aria-expanded", String(Boolean(open)));
```

의 `closeMenu();` 줄만 지운다.

keydown 처리기에서 아래 줄을 지운다.

```js
      if (e.key === "Escape" && closeMenu()) document.querySelector("[data-menu-toggle]")?.focus();
```

지운 뒤 `app.js`에 `closeMenu`, `menu-open`, `data-menu-toggle`이 남아 있지 않은지 `grep`으로 확인한다.

- [ ] **Step 6: `LayoutTest`를 고친다**

클래스 설명의 "좁은 화면의 테마 전환 버튼, "을 지운다:

```java
/** 모든 화면이 함께 쓰는 레이아웃: 파비콘, 화면마다 하나인 본문 영역(main), 공통 CSS의 여백과 탭. */
```

`theHeaderLinksTheFaviconAndPutsAThemeToggleInTheMobileMenu` 테스트를 아래로 바꾼다(햄버거가 없어진 것은 `MobileNavigationTest`가 확인한다).

```java
    @Test
    void theHeaderLinksTheFavicon() throws Exception {
        assertThat(page(get("/")))
                .contains("<link rel=\"icon\" type=\"image/svg+xml\" href=\"/images/favicon.svg\">")
                .doesNotContain("href=\"data:,\"");
    }
```

`theStyleSheetKeepsSidePaddingTabsWithoutAVerticalScrollbarAndTheMobileToggle` 테스트의 이름을 `theStyleSheetKeepsSidePaddingTabsWithoutAVerticalScrollbarAndTheDarkScheme`로 바꾸고, 그 안의 아래 줄만 지운다.

```java
                .contains(".gnb-theme { display: none; }", ".gnb-theme { display: block;")
```

- [ ] **Step 7: 테스트가 통과하는지 본다**

Run: `cd codemarket && export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1" && ./gradlew test --tests "kr.ac.mjc.codemarket.common.web.*" --tests "kr.ac.mjc.codemarket.notification.*"`
Expected: PASS.

- [ ] **Step 8: 커밋**

```bash
git add codemarket/src/main/resources/templates/layout/fragments.html codemarket/src/main/resources/static/css/style.css codemarket/src/main/resources/static/js/app.js codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/LayoutTest.java codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/MobileNavigationTest.java
git commit -m "feat: 좁은 화면 헤더를 로고·검색·알림으로 줄이고 햄버거 메뉴를 없앤다"
```

---

### Task 4: `/me`의 휴대폰 전용 블록 (바로가기, 다크 모드·로그아웃)

**Files:**
- Modify: `codemarket/src/main/resources/templates/user/mypage.html`
- Modify: `codemarket/src/main/resources/static/css/mypage.css`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/MobileNavigationTest.java` (테스트 하나 더함)

**Interfaces:**
- Consumes: `headerBadges.notifications`, `headerBadges.notificationLabel`, `me.sellerForm`, `currentUser.admin`, `app.js`의 `[data-theme-toggle]` 클릭 처리와 `aria-pressed` 동기화(그대로 쓴다).
- Produces: `<nav class="my-shortcuts" aria-label="바로가기">`, 링크마다 `data-shortcut="notifications|seller|admin"`. 설정 탭의 `.card.my-device` 안에 `button.theme-switch[data-theme-toggle]`, `form.my-logout`.

- [ ] **Step 1: 테스트를 쓴다**

`MobileNavigationTest`에 더한다.

```java
    /** /me에는 휴대폰에서만 보이는 바로가기 줄과 "화면과 로그아웃" 카드가 있다. 판매자·관리자 바로가기는 그 사람에게만. */
    @Test
    void myPageHasPhoneOnlyShortcutsAndAThemeAndLogoutCard() throws Exception {
        User member = testUsers.create("member@example.com", "김민준");
        User seller = testUsers.createSeller("seller@example.com", "이서연");
        User admin = testUsers.createAdmin("admin@example.com", "운영자");

        assertThat(page(get("/me").with(user(testUsers.principal(member)))))
                .contains("<nav class=\"my-shortcuts\" aria-label=\"바로가기\">", "<a href=\"/notifications\" class=\"btn btn-outline btn-sm\" data-shortcut=\"notifications\">")
                .doesNotContain("data-shortcut=\"seller\"", "data-shortcut=\"admin\"")
                .contains("<button type=\"button\" class=\"theme-switch\" data-theme-toggle aria-pressed=\"false\">",
                        "<form action=\"/logout\" method=\"post\" class=\"my-logout\">");
        assertThat(page(get("/me").with(user(testUsers.principal(seller)))))
                .contains("<a href=\"/seller\" class=\"btn btn-outline btn-sm\" data-shortcut=\"seller\">")
                .doesNotContain("data-shortcut=\"admin\"");
        assertThat(page(get("/me").with(user(testUsers.principal(admin)))))
                .contains("<a href=\"/admin\" class=\"btn btn-outline btn-sm\" data-shortcut=\"admin\">");

        String css = page(get("/css/mypage.css"));
        assertThat(css.indexOf(".my-shortcuts, .my-device { display: none; }")).isNotNegative().isLessThan(css.indexOf("@media"));
    }
```

- [ ] **Step 2: 테스트가 실패하는지 본다**

Run: `cd codemarket && export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1" && ./gradlew test --tests "kr.ac.mjc.codemarket.common.web.MobileNavigationTest"`
Expected: FAIL(`my-shortcuts`가 없다).

- [ ] **Step 3: 바로가기 줄을 넣는다**

`user/mypage.html`에서

```html
        <div class="row wrap mt-16"><span class="badge badge-primary">구매자</span><span th:if="${me.sellerForm != null}" class="badge badge-success">판매자</span></div>
      </div>
      <nav class="side-nav" aria-label="내 정보 메뉴">
```

를 아래로 바꾼다.

```html
        <div class="row wrap mt-16"><span class="badge badge-primary">구매자</span><span th:if="${me.sellerForm != null}" class="badge badge-success">판매자</span></div>
      </div>
      <!-- 좁은 화면(720px 이하)에서만 보인다. PC는 헤더의 알림 버튼과 아바타 메뉴에 같은 링크가 있다. -->
      <nav class="my-shortcuts" aria-label="바로가기">
        <a th:href="@{/notifications}" class="btn btn-outline btn-sm" data-shortcut="notifications"><th:block th:replace="~{layout/icons :: icon('bell')}"></th:block> 알림<span
            th:if="${headerBadges.notifications > 0}" class="badge badge-primary" th:text="${headerBadges.notificationLabel}">3</span></a>
        <a th:if="${me.sellerForm != null}" th:href="@{/seller}" class="btn btn-outline btn-sm" data-shortcut="seller">판매자 센터</a>
        <a th:if="${currentUser.admin}" th:href="@{/admin}" class="btn btn-outline btn-sm" data-shortcut="admin">관리자</a>
      </nav>
      <nav class="side-nav" aria-label="내 정보 메뉴">
```

- [ ] **Step 4: 설정 탭 맨 아래에 카드를 넣는다**

`user/mypage.html`에서

```html
              <button type="button" class="btn btn-ghost btn-sm subtle" data-action="withdraw">회원 탈퇴</button>
            </div>
          </div>
        </div>
      </div>
    </section>
```

를 아래로 바꾼다.

```html
              <button type="button" class="btn btn-ghost btn-sm subtle" data-action="withdraw">회원 탈퇴</button>
            </div>
          </div>
          <!-- 좁은 화면(720px 이하)에서만 보인다. PC는 헤더에 다크 모드 버튼과 아바타 메뉴의 로그아웃이 있다. -->
          <div class="card my-device">
            <div class="card-head"><h3>화면과 로그아웃</h3></div>
            <div class="card-body stack">
              <button type="button" class="theme-switch" data-theme-toggle aria-pressed="false"><span>다크 모드</span><span class="theme-switch-track" aria-hidden="true"></span></button>
              <form th:action="@{/logout}" method="post" class="my-logout"><button class="btn btn-outline btn-block">로그아웃</button></form>
            </div>
          </div>
        </div>
      </div>
    </section>
```

- [ ] **Step 5: CSS를 더한다**

`mypage.css`에서

```css
.my-out-title { min-width: 0; overflow-wrap: anywhere; }
```

바로 아래에 넣는다.

```css

/* 좁은 화면 전용(720px 이하): 바로가기 줄과 설정 탭의 "화면과 로그아웃" 카드. PC는 헤더에 같은 기능이 있어 숨긴다. */
.my-shortcuts, .my-device { display: none; }
.theme-switch { display: flex; align-items: center; justify-content: space-between; width: 100%; min-height: 44px; padding: 0; border: 0;
  background: none; color: var(--text); font: inherit; font-size: 15px; text-align: left; cursor: pointer; }
.theme-switch-track { display: flex; width: 44px; height: 26px; padding: 3px; box-sizing: border-box; border-radius: 999px; background: var(--border-strong); transition: background .15s; }
.theme-switch-track::after { content: ""; width: 20px; height: 20px; border-radius: 999px; background: #fff; box-shadow: var(--shadow-sm); transition: transform .15s; }
.theme-switch[aria-pressed="true"] .theme-switch-track { background: var(--primary); }
.theme-switch[aria-pressed="true"] .theme-switch-track::after { transform: translateX(18px); }
@media (prefers-reduced-motion: reduce) {
  .theme-switch-track, .theme-switch-track::after { transition: none; }
}
```

`mypage.css`의 `@media (max-width: 720px)` 블록을

```css
@media (max-width: 720px) {
  [data-action="save-profile"], [data-action="save-seller"] { width: 100%; }
}
```

에서 아래로 바꾼다.

```css
@media (max-width: 720px) {
  [data-action="save-profile"], [data-action="save-seller"] { width: 100%; }
  .my-shortcuts { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 12px; }
  .my-device { display: block; }
}
```

- [ ] **Step 6: 테스트가 통과하는지 본다**

Run: `cd codemarket && export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1" && ./gradlew test --tests "kr.ac.mjc.codemarket.common.web.*" --tests "kr.ac.mjc.codemarket.user.*"`
Expected: PASS.

- [ ] **Step 7: 커밋**

```bash
git add codemarket/src/main/resources/templates/user/mypage.html codemarket/src/main/resources/static/css/mypage.css codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/MobileNavigationTest.java
git commit -m "feat: 내 정보 화면에 휴대폰용 바로가기와 다크 모드·로그아웃을 둔다"
```

---

### Task 5: 전체 확인과 PR (컨트롤러가 한다)

- [ ] **Step 1:** 전체 테스트. `cd codemarket && export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1" && ./gradlew test`. 실패 0이어야 한다.
- [ ] **Step 2:** 브랜치를 dev 프로필로 띄워(포트 8090) 390×844에서 확인한다: 로그인 전 홈·마켓·AI 견적·정책, 구매자(`minjun@`) 홈·마켓·상품 상세(구매 바 있는 상품과 없는 상품)·결제·외주·채팅 목록과 방·알림·`/me`(바로가기, 설정 탭의 다크 모드 스위치와 로그아웃), 판매자(`seoyeon@`) 판매자 센터·`/me`, 관리자(`admin@`) `/me`·`/admin`, 오류 화면(404). 입력칸 초점, 마켓 필터 시트, 모달이 탭 바와 겹치지 않는지, 다크 모드에서 탭 바 색.
- [ ] **Step 3:** 1280px 스크린샷을 바꾸기 전 기준과 픽셀 비교한다. 상대 시간 문구 외에는 같아야 한다. 721~960px(800px)에서 헤더가 그대로인지도 본다.
- [ ] **Step 4:** `git push -u origin feat/mobile-tabbar` 후 `gh pr create`. 머지는 사용자가 한다.
