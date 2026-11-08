# Codemarket 마무리 단계(본인 몫) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 제출(2026-12-01) 전에 본인 몫을 마무리한다. 테스트 출력의 JVM 경고와 어긋난 Gradle 래퍼를 정리하고, 공통 레이아웃의 빈틈(탭의 1px 세로 스크롤바, 721~1247px에서 사라지는 좌우 여백, 휴대전화에서 못 바꾸는 테마, 파비콘 404, 채팅 화면의 `<main>` 없음)을 고친다. 다운로드가 실패하면 날것의 JSON이 보이던 문제(2단계 M5), `**40%**에서`처럼 한글이 바로 붙은 굵게, O01의 끝없는 상품 목록, 검사하지 않던 포트폴리오 주소, 홈 제작자 카드의 이슈 응답률, 화면마다 메시지를 훑던 💬 쿼리를 손보고, 스펙·팀원 안내·시연 안내를 코드에 맞춘다.

**Architecture:** 새 기능 없이 이미 있는 곳을 고친다. 프로젝트 리드 파일(`build.gradle`, `style.css`, `templates/layout/`, `SecurityConfig`)은 이 계획에서만 바꾼다. 다운로드 실패 화면은 `common/file/DownloadFailurePage` 한곳이 "브라우저가 화면을 기대하는 요청인가(Accept에 `text/html`)"를 정하고, 두 다운로드 컨트롤러와 `SecurityConfig`가 같은 판단을 쓴다. 한국어 굵게는 `MarkdownRenderer` 안에서 파싱 전후로만 처리해 이스케이프와 주소 검사를 건드리지 않는다. 쿼리 개선(O01 집계, 홈 응답률, 💬 수)은 결과가 같은 것을 테스트로 확인한다.

**Tech Stack:** Java 21, Gradle 9.7.1, Spring Boot 4.1.1(Web MVC, Thymeleaf, Data JPA, Security, Validation), Jackson 3, commonmark 0.32.0, JUnit 6, Mockito 5(Spring Boot가 관리하는 판), MySQL 8.0. 새 라이브러리는 없다.

**Spec:** `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` (6.5, 7.12, 8.4, 10, 11, 12, 13장 마무리, 14, 15장). 이전 단계 계획: `docs/superpowers/plans/2026-11-08-codemarket-outsourcing.md`

**검증:** 이 계획의 코드는 2026-11-08에 `feat/outsourcing` 016965b를 `git archive`로 복사한 임시 폴더에서, Task마다 이 문서의 브리프를 `task-brief`로 뽑아 파일 블록을 `apply-step.py`로 그대로 적용하는 방식으로 확인했다(MySQL 8.0 컨테이너, 별도 DB). 작성 중에 기준을 68d8fe8에서 a50d7cd, 016965b(5단계 최종 수정 1·2차)로 옮겼고, 마지막 기준에서 처음부터 다시 확인했다. Task 1은 적용 전에 CDS 경고와 동적 에이전트 경고, 9.8.2 래퍼 jar(`3b8a2577…`)를 확인했고, 적용 뒤에는 경고 0개, 9.7.1 래퍼 jar(`7a9ce74c…`), 에이전트의 `mockito-core` 5.23.0을 확인했다. Task 2~6의 Step 2는 적힌 대로 실패했고 Step 4는 통과했으며, 전체 테스트는 728개에서 732, 738, 748, 760, 762개가 되었다(Task 7은 문서만 바꾸고 762개). 모든 전체 실행의 콘솔에 `VM warning`이 없었다. 마지막에 저장한 이 문서에서 모든 Task를 새 복사본에 다시 뽑아 적용하고(래퍼 명령과 문서 수정 포함) 확인한 트리와 같음을 diff로 확인했다. `dev` 프로필로 앱을 키 없이 띄워(같은 코드를 a50d7cd 위에 얹은 트리. 016965b의 변경은 이 계획이 바꾸지 않는 파일들이다) Windows Chromium(15px 스크롤바가 보이는 설정)에서 1280px, 1000px, 390px와 밝은·어두운 테마로 보았다: 13개 화면 모두 가로 스크롤이 없고, 1000px의 `.page` 좌우 여백 24px, 390px의 위 여백 24px, 탭 줄은 세로로 넘치지 않고(scrollHeight = clientHeight) 활성 탭 밑줄이 회색 선과 같은 높이, ☰ 메뉴의 "◐ 다크 모드 전환"이 테마를 바꾸고 새로 고쳐도 유지, 어두운 테마의 스크롤바도 어둡다(`color-scheme`은 이 점검에서 찾아 더했다). 김민준으로 사지 않은 상품의 다운로드 주소를 열면 403 "내려받지 못했습니다" 화면(상단 메뉴와 🔔 수 포함), 로그아웃한 창은 `/login`, 로그인하면 홈. 이슈 본문의 `**40%**에서`와 `**"확인"**을`이 굵게 보이고 코드 안 `a%**b`는 그대로, 홈 카드의 "이슈 응답 100%", U01 설정의 잘못된 포트폴리오 주소 오류 문구, 💬 점, AI 견적 예시 → 저장된 견적 `/ai/estimate/1` → 이서연에게 미리 채운 지정 요청(연락처 `***`) → 이서연의 알림까지 따라갔다. 💬 쿼리는 MySQL EXPLAIN으로 새 쿼리가 `chat_room`의 `client_id` 인덱스와 `message`의 `(room_id, id)` 인덱스(FirstMatch)를 쓰고 지금 쿼리는 `chat_room` 전체(ALL)를 읽음을 확인했다. 콘솔 오류는 팀원 1의 `/js/review.js` 404뿐이었다. 견적 → 계약 → 결제 → 마일스톤 클릭은 이 계획이 바꾸지 않아 5단계 점검에 기댔다. Claude API는 부르지 않았다(키 없음). GitHub Actions는 아직 돌려 보지 않았다.

**브랜치:** `feat/outsourcing`(016965b) 위에 `feat/wrapup`을 만들어 작업한다. Task 1을 시작하기 전에 `git checkout -b feat/wrapup`.

## 이 단계에서 정한 것

| 주제 | 결정 | 이유 |
|---|---|---|
| 범위 | 본인 몫만 다룬다. 팀원 PR(리뷰·정책·오류 페이지, P01·P03, X01·제작자 목록)의 검토와 수정은 스펙 13장의 "팀원 코드 수정"으로 따로 한다. 팀원 폴더와 템플릿은 건드리지 않는다 | 팀원 코드는 아직 없다. 이 계획의 모든 변경은 팀원 폴더를 지워도 동작한다(경계 규칙 1) |
| Mockito 경고 | `build.gradle`에 `mockitoAgent` 구성을 두고 테스트 JVM에 `-javaagent:mockito-core.jar`와 `-Xshare:off`를 준다 | Mockito 문서의 JDK 21 방식이다. `-javaagent`만으로는 "A Java agent has been loaded dynamically" 경고는 사라지지만 "Sharing is only supported for boot loader classes because bootstrap classpath has been appended"(CDS) 경고가 남는다(직접 확인). Mockito가 부트스트랩 경로에 자기 파일을 더하기 때문이라 테스트 JVM에서만 CDS를 끈다 |
| Gradle 래퍼 | `./gradlew wrapper --gradle-version 9.7.1`로 다시 만든다. `gradle-wrapper.jar`가 9.8.2의 것(sha256 `3b8a2577…`)에서 9.7.1의 것(`7a9ce74c…`, services.gradle.org의 공식 값과 같다)으로, `gradlew.bat`이 9.7.1 판으로 바뀐다. `gradlew`와 `gradle-wrapper.properties`는 그대로다 | 1단계 최종 리뷰. 배포판(9.7.1)과 래퍼 jar를 맞춘다. 바이너리라 파일 블록 대신 명령으로 만든다 |
| 탭 | `.tabs`의 아래 선을 테두리 대신 안쪽 그림자(`box-shadow: inset 0 -1px 0`)로 그리고, `.tab`의 `margin-bottom: -1px`을 빼고, `overflow-y: hidden`을 둔다 | `-1px` 여백이 칸 밖으로 1px 넘쳐 Windows Chromium에서 세로 스크롤바가 생겼다(O01, U01, M02). `overflow-y: hidden`만 넣으면 활성 탭의 밑줄이 1px 잘린다 |
| `.page` 여백 | `.page`는 위아래 여백만 정하고, 720px 이하의 `.container`는 좌우 여백만 정한다. 720px 이하의 `.page`는 위 24px, 아래 48px | 모든 화면이 `class="container page"`를 쓴다. `.page { padding: 32px 0 64px }`가 `.container`의 좌우 24px를 지워 721~1247px에서 내용이 화면 끝에 붙었고, 720px 이하에서는 반대로 `.container { padding: 0 16px }`가 `.page`의 위아래 여백을 지워 제목이 머리글에 붙었다 |
| 어두운 테마의 브라우저 부품 | `[data-theme="dark"]`에 `color-scheme: dark`를 둔다 | 브라우저 점검에서 어두운 테마인데 화면 오른쪽 스크롤바와 탭 줄의 가로 스크롤바가 흰색으로 그려졌다. 브라우저가 그리는 스크롤바, 날짜·선택 칸의 펼침 목록이 테마를 따른다 |
| 휴대전화 테마 전환 | 720px 이하에서는 지금처럼 머리글의 ◐를 숨기고, ☰로 펼친 메뉴 맨 아래에 같은 동작의 "◐ 다크 모드 전환" 버튼을 둔다. ☰에 `aria-controls`, `aria-expanded`를 붙인다 | 390px 머리글에는 로그인 전 버튼 둘(로그인, 회원가입)과 로고로 자리가 없다. 시스템 다크 모드를 따르게 하는 것은 하지 않았다(시연 PC 설정에 따라 첫 화면이 바뀐다. 사람에게 묻는다) |
| 파비콘 | `static/images/favicon.svg`(상단 로고의 `</>`를 선으로 그린 그림)를 레이아웃의 `<link rel="icon">`으로 걸고, `/favicon.ico`는 `FaviconController`가 302로 그 그림에 보낸다 | 레이아웃이 없는 응답(Whitelabel 오류 화면 등)에서 브라우저가 관례대로 `/favicon.ico`를 찾아 404가 콘솔에 남았다(4단계 브라우저 점검). 바이너리 `.ico` 대신 계획에 글로 담을 수 있는 SVG를 쓴다. Safari는 SVG 파비콘을 쓰지 않아 기본 아이콘이 보인다. `/images/**`와 `/favicon.ico`는 이미 공개다 |
| 랜드마크 | `chat.html`의 `div.chat-layout`을 `main`으로 바꾼다. 본인 화면마다 `<main>`이 하나인지 테스트로 고정한다(공개 10개, 회원 6개, 판매자 3개 화면) | 5단계 브라우저 점검. 다른 본인 화면은 이미 `<main>`이 하나다 |
| 다운로드 실패 | `DownloadFailurePage`가 Accept에 `text/html`이 있는 요청(링크 클릭, 주소 이동)이면 `file/download-failed.html`(상태 코드 그대로, 서버가 정한 문장, 돌아갈 곳)을, 아니면 지금의 공통 JSON을 준다. 상품 파일은 "구매 내역으로"(`/me#purchases`), 채팅·납품 파일은 "채팅으로"(`/chat`). 두 컨트롤러가 `@ExceptionHandler(BusinessException)`로 부른다. 로그인 없이 또는 끊긴 세션으로 그 두 주소를 브라우저로 열면 `SecurityConfig`가 JSON 401 대신 `/login`(`/login?expired`)으로 보낸다 | 2단계 최종 리뷰 M5. 리뷰의 "`/me?download=failed`로 보내기"는 판매자·관리자의 M02 링크와 채팅 파일에 맞지 않고, 이유(파일 없음, 다른 사이트, 구매하지 않음)를 잃는다. 다른 API와 테스트는 JSON 그대로다. 로그인한 뒤에는 저장된 `/api/` 주소를 따르지 않고 홈으로 간다(2단계에서 만든 규칙) |
| 한국어 굵게 | 파싱 전에 문장 부호와 한글·한자·가나 사이의 `*` 묶음 옆에만 폭 없는 공백(U+200B)을 넣고, 그린 HTML에서 U+200B를 모두 지운다 | CommonMark는 닫는 `**`가 문장 부호 뒤에 있고 바로 글자가 이어지면 강조로 보지 않는다. commonmark-java 0.32.0에는 이를 바꾸는 확장이 없고 구분자 판정은 파서 안이다. 그린 뒤 AST에서 남은 `**`를 찾는 방법은 백슬래시로 이스케이프한 `\*\*`(계약서에 채우는 사용자 값이 그렇다)와 구별할 수 없어 버렸다. 넣는 글자가 U+200B 하나라 HTML 이스케이프와 주소 검사는 그대로이고, 코드 안에 들어간 것도 지울 때 사라져 원문과 같다. `_`는 다루지 않는다(단어 안 밑줄 강조는 원래 막혀 있다). 한쪽이 한글·한자·가나일 때만 넣으므로 영어 글의 결과는 바뀌지 않는다 |
| O01 상한 | 판매 상품은 판매량 순 20개(`findTop20BySellerIdAndStatusOrderBySalesCountDescIdDesc`), 탭의 수는 `countBySellerIdAndStatus`, 평균 별점은 집계 쿼리 `ratingTotals`(공개 상품 전부)로 센다. 넘치면 "판매량 순으로 20개만 보입니다. 마켓에서 더 찾아보기 →"(`/market`). 외주 이력은 이미 최근 20건이라 넘칠 때 "최근 20건만 보입니다."만 더한다 | 3단계 S3T5. 상품 엔티티를 모두 읽어 자바에서 더하던 것을 쿼리 세 번으로 바꾼다. 마켓에 판매자 조건을 더해 "이 제작자 상품 모두 보기"로 잇는 것은 하지 않았다(`MarketQuery`, 마켓 화면의 폼과 칩이 함께 바뀐다. 사람에게 묻는다) |
| 포트폴리오 주소 | `SellerProfileRequest.portfolioUrl`에 `@Pattern("(?i)https?://\\S+")`(O01의 `safeUrl`과 같은 식)를 두고, 앞뒤 공백을 지우고 빈 값은 null로 받는다. U01 입력칸은 `type="url"` | 1단계 T9. O01은 http(s) 주소만 링크로 그리므로, 잘못 쓰면 저장할 때 알려 준다. 이미 저장된 잘못된 값은 그대로 두고(O01은 링크로 그리지 않는다) 다음 저장 때 400이 난다 |
| 홈 이슈 응답률 | `IssueRepository.sellerResponseNumbers`(판매자별로 묶은 쿼리 한 번)와 `IssueStatsService.responseRates`로 카드마다 "이슈 응답 N%"를 보인다. 모델 값 `sellerResponseRates`(판매자 id → %)로 넘기고 `SellerCard`는 바꾸지 않는다 | 3단계 계획의 빈틈. 시안 `design/index.html`의 카드 문구다. 값은 O01의 `forSeller(id).responseRate()`와 같다(테스트). `SellerCard`는 AI 추천 카드도 쓴다 |
| 💬 쿼리 | `countRoomsWithUnread`(메시지 전체를 방과 이어 OR로 거르기)를 `countClientRoomsWithUnread`와 `countSellerRoomsWithUnread`(내 방을 `chat_room`의 인덱스로 고르고, 방마다 읽은 위치 뒤 메시지가 있는지 EXISTS)의 합으로 바꾼다 | 5단계 S5T7·최종 리뷰 M5, 스펙 15장. 로그인한 모든 화면이 부른다. 결과는 같다(한 방의 의뢰인과 제작자가 같은 사람일 수 없어 두 수가 겹치지 않는다) |
| 1단계에서 미룬 로그인 제한과 가입 409 | 넣지 않는다 | 스펙 6.1의 "5회 연속 실패하면 10분 잠금"은 1단계에 있다. 동시 요청으로 5회를 넘는 문제와 잠금 안내가 계정 존재를 드러내는 문제는 스펙 15장 "로그인 제한 보강"에 있다. 6.2는 인증이 꺼졌을 때 중복 이메일에 409를 요구하고 지금 그렇다. 10장의 횟수 제한 대상은 로그인, AI 견적, 메일 발송뿐이다 |
| 문서 | 스펙(6.5, 7.12, 8.4, 10, 11, 12, 14, 15장)을 바꾼 동작에 맞춘다. 팀원 안내는 바뀐 것만 고친다: 템플릿 뼈대의 `<main class="container page">`, 외주 계약·승인된 마일스톤을 만드는 테스트 도우미(`TestOutsourcing`, `MilestoneService`), `forSeller().openCount()`의 뜻. `docs/demo-guide.md`(스펙 14장의 준비, 계정, 클릭 순서, 문제 대응)를 새로 쓰고 `CLAUDE.md`의 문서 표에 한 줄 더한다 | `CLAUDE.md`의 팀 역할 표는 이름이 정해지지 않아 그대로 둔다 |

## 앞 단계에서 넘어온 항목

| 출처 | 항목 | 처리 |
|---|---|---|
| 1단계 T3, 2단계 S2T6, 3단계 S3T1 | 테스트 출력의 JVM CDS 경고(Mockito·ByteBuddy가 실행 중에 붙음) | Task 1 |
| 1단계 최종 리뷰 | `gradle-wrapper.jar`가 9.8.x, 배포판은 9.7.1 | Task 1 |
| 3단계 계획의 빈틈, 3단계 브라우저 점검 | `.tabs`의 1px 세로 스크롤바(O01, U01, M02), 390px O01 탭 줄 | Task 2 |
| 1단계(3단계 브라우저 점검에서 발견) | 720px 이하에서 테마 버튼이 숨어 휴대전화로 테마를 못 바꾼다 | Task 2 |
| 5단계 계획의 빈틈 | `.page`가 721~1247px에서 좌우 여백을 잃는다 | Task 2 |
| 4단계 브라우저 점검 | `/favicon.ico` 404 | Task 2 |
| 5단계 브라우저 점검 | `/chat/{id}`에 `<main>`이 없다 | Task 2 |
| 2단계 최종 리뷰 M5 | 실패한 다운로드가 JSON으로 보인다 | Task 3 |
| 3단계 계획의 빈틈 | `**40%**에서`가 굵게 되지 않는다 | Task 4 |
| 3단계 S3T5 | O01 판매 상품 목록에 끝이 없다. "외주 이력" 탭 수(전체)와 목록(20건)이 다르다 | Task 5 |
| 3단계 계획의 빈틈 | 홈 제작자 카드에 이슈 응답률이 없다 | Task 5 |
| 1단계 T9 | 포트폴리오 주소를 검사하지 않는다 | Task 5 |
| 5단계 S5T7, 5단계 최종 리뷰 M5, 스펙 15장 | `countRoomsWithUnread`가 화면마다 메시지를 훑는다 | Task 6 |
| 1단계 T3, T5 | 로그인 제한 보강, 인증이 꺼졌을 때 가입 409에 횟수 제한 없음 | 넣지 않는다(위 표). 스펙 15장에 이미 있다 |
| 2단계 최종 리뷰 M6, 5단계 | 팀원 안내의 테스트 도우미, `IssueStats.openCount`의 뜻 | Task 7 |

**이 계획에서 하지 않는 것:** 이슈·댓글·채팅의 회원별 횟수 제한(스펙이 요구하지 않는다, 15장에 있다), 마켓의 판매자 조건, 시스템 다크 모드 따르기, `role="tablist"`의 탭 역할 정리(팀원 화면도 쓰는 `app.js`와 함께 한 번에), 로그인 화면 "회원가입" 탭의 `next` 이어 가기, 실제 메일 발송(사이트 이름이 정해진 뒤), 실제 AI 키로 응답 시간 재기(키를 받은 뒤), GitHub 저장소와 CI 실행(사람이 정한다).

## Global Constraints

- Java 21, Spring Boot `4.1.1`, Gradle `9.7.1`, MySQL `8.0`. 버전을 올리지 않는다. 새 라이브러리를 넣지 않는다(Task 1의 `mockitoAgent`는 이미 테스트에 있는 `mockito-core`를 에이전트로 붙이는 구성이다).
- 루트 패키지 `kr.ac.mjc.codemarket`. 기능 폴더 안은 `controller/service/repository/model/dto`.
- 테이블 구조는 동결이다(스펙 13장). 엔티티를 바꾸지 않는다. 이 단계는 쿼리, DTO, 템플릿, CSS, 설정만 바꾼다.
- API 응답은 항상 `{ "success", "message", "data" }`. 실패도 같은 형식이고 400, 401, 403, 404(남의 비공개 자원 포함), 409를 구분한다. 브라우저가 연 다운로드 주소의 실패 화면(Task 3)만 예외이고, 그때도 상태 코드는 같다.
- 엔티티에 공개 setter를 두지 않는다. 템플릿과 API에는 엔티티가 아니라 DTO를 넘긴다. `spring.jpa.open-in-view`는 `false`다.
- 금액은 `long` 원 단위, 요율과 평균은 `BigDecimal`이다. 현재 시각은 `Clock` 빈에서 얻는다.
- `th:utext`는 `MarkdownRenderer.render()`의 결과에만 쓴다. 사용자가 쓴 글과 서버 메시지는 `th:text`로 넣는다. 링크(`href`)에는 서버가 정한 경로나 http·https로 확인한 주소만 넣는다.
- 핵심 코드는 팀원 코드에 의존하지 않는다. 팀원 폴더(`review/`, `policy/`, `seller/`, `admin/`, `creator/`)와 템플릿(`templates/error/` 등)을 만들거나 고치지 않는다.
- 프로젝트 리드 파일(`SecurityConfig`, `templates/layout/`, `style.css`, `api.js`, `build.gradle`, `application.yaml`)은 이 계획이 적은 곳만 바꾼다. `api.js`와 `application.yaml`은 바꾸지 않는다.
- 테스트는 `docker compose up -d db`로 띄운 MySQL(3307)을 쓴다. H2를 쓰지 않는다. 결제는 `FakePaymentGateway`, AI는 `FakeAiEstimator`다.
- Git Bash에서 Gradle을 실행할 때는 먼저 `export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1"`을 실행한다. IntelliJ에서는 JDK 21을 고른다.
- 작업 시작 전에 Docker Desktop을 켠다. 커밋 메시지는 `type: 설명` 형식으로 쓴다.
- 요청 DTO의 숫자와 참·거짓은 감싼 타입과 `@NotNull`로 받는다(Jackson 3은 원시 타입 값이 빠지면 이유 없는 400을 낸다).
- 템플릿에서 `th:each`와 `th:replace`를 한 요소에 같이 쓰지 않는다. `th:if`는 `th:with`보다 먼저 계산되므로 같은 요소에서 `th:with`의 변수를 `th:if`에 쓰지 않는다.
- 자바 소스와 테스트에 폭 없는 문자를 그대로 쓰지 않고 `\u200B`처럼 이스케이프로 적는다(눈에 보이지 않아 리뷰에서 놓친다).
- 이 계획은 2026-11-08의 `feat/outsourcing` 016965b(5단계와 그 수정 완료, 테스트 728개)를 기준으로 썼다. 기존 코드 파일을 바꾸는 블록은 그 파일 전체이므로 그대로 덮어쓴다. 문서는 파일 전체 대신 바꿀 문장을 적었다.

## 단계를 마친 뒤 점검

모든 Task가 끝나면 앱을 키 없이 띄워 브라우저로 확인한다(스펙 12장의 "브라우저 점검"). Task 7의 `docs/demo-guide.md` 순서를 그대로 따라가면 아래 항목도 함께 지나간다. 샘플 데이터를 처음 상태로 돌리려면 `docker compose down -v`부터 한다(DB와 업로드 파일이 지워진다).

```bash
docker compose down -v
docker compose up -d db
cd codemarket && ./gradlew bootRun --args='--spring.profiles.active=dev'
```

Windows Chromium(스크롤바가 보이는 설정)에서 1280px, 1000px, 390px 폭과 밝은·어두운 테마로 본다.

- 1000px: 모든 화면(홈, 마켓, 상품, 이슈, AI 견적, 외주, 제작자, 내 정보, 알림, 계약)의 내용이 화면 끝에 붙지 않고 좌우 24px 여백이 있다. 1280px은 지금과 같다.
- 390px: 제목이 머리글에 붙지 않고 위 여백이 있다. ☰를 누르면 메뉴 맨 아래에 "◐ 다크 모드 전환"이 있고, 누르면 테마가 바뀌고 새로 고쳐도 유지된다. 가로 스크롤이 없다.
- O01(`/creators/{id}`), U01(`/me`), M02(`/products/{id}`)의 탭 줄에 세로 스크롤바가 없고, 활성 탭의 밑줄(2px)이 회색 선을 덮는다. 390px O01에서 탭 줄은 가로로만 밀린다.
- 어두운 테마에서는 화면 오른쪽 스크롤바와 탭 줄의 가로 스크롤바도 어둡게 그려진다.
- 브라우저 탭에 `</>` 파비콘이 보인다. 개발자 도구 콘솔과 네트워크에 `/favicon.ico` 404가 없다(오류 화면에서도).
- 김민준으로 아직 사지 않은 디스코드 운영 봇의 다운로드 주소(`/api/products/3/versions/4/download`, 처음 샘플 기준)를 주소창에 열면 403과 함께 "내려받지 못했습니다", "구매한 회원만 내려받을 수 있습니다.", "구매 내역으로", "홈으로"가 보인다(JSON이 아니다). 로그아웃한 창에서 같은 주소를 열면 로그인 화면이 나오고, 로그인하면 홈으로 간다.
- 이슈나 판매자 소개에 `매출이 **40%**에서 늘었습니다`를 쓰면 "40%"가 굵게 보인다.
- 홈 "외주 가능한 인기 제작자" 카드에 "이슈 응답 N%"가 보인다(이슈가 있는 제작자만). U01 설정에서 포트폴리오 주소에 `github.com/me`를 넣고 저장하면 오류 문구가 보인다.
- 다른 계정이 보낸 채팅이 있으면 상단 💬에 점이 보이고, 방을 열면 사라진다.
- 콘솔 오류는 팀원 1의 `/js/review.js` 404 말고는 없다.

---

### Task 1: 테스트 JVM 경고와 Gradle 래퍼 정리

테스트를 돌리면 Gradle 콘솔에 `OpenJDK 64-Bit Server VM warning: Sharing is only supported for boot loader classes because bootstrap classpath has been appended`가, 테스트 보고서(XML)에 `WARNING: A Java agent has been loaded dynamically …`가 남는다. `AiEstimateSaveFailureTest`의 `@MockitoSpyBean`이 Mockito의 인라인 목 생성기를 깨우고, Mockito가 실행 중에 ByteBuddy 에이전트를 붙이기 때문이다. JDK 21은 이 방식을 앞으로 막을 예정이라 Mockito 문서는 `-javaagent`로 미리 붙이라고 한다. 그래도 Mockito가 부트스트랩 경로에 자기 파일을 더하면 CDS 경고가 남으므로 테스트 JVM에서만 `-Xshare:off`로 CDS를 끈다.

래퍼 jar는 start.spring.io가 만든 9.8.2의 것이다(배포판은 9.7.1). 9.7.1로 다시 만든다. 이 Task는 동작을 바꾸지 않으므로 실패하는 테스트 대신 경고와 체크섬을 확인한다.

**Files:**
- Modify: `codemarket/build.gradle`
- Modify (명령으로 다시 만든다): `codemarket/gradle/wrapper/gradle-wrapper.jar`, `codemarket/gradlew.bat`

**Interfaces:**
- Consumes: 없음
- Produces: 테스트 JVM 인자 `-javaagent:<mockito-core.jar>`, `-Xshare:off`. 뒤 Task의 테스트 출력에 JVM 경고가 없다

- [ ] **Step 1: 지금의 경고와 래퍼 버전을 확인한다**

Run:

```bash
cd codemarket
./gradlew test --tests '*AiEstimateSaveFailureTest' --tests '*CodemarketApplicationTests' 2>&1 | grep 'VM warning'
grep -h -o 'WARNING: A Java agent has been loaded dynamically' build/test-results/test/*.xml
sha256sum gradle/wrapper/gradle-wrapper.jar
```

Expected: `OpenJDK 64-Bit Server VM warning: Sharing is only supported for boot loader classes because bootstrap classpath has been appended` 한 줄, `WARNING: A Java agent has been loaded dynamically` 한 줄, `3b8a25775a69158b5ad2b1d17a80a88dc7b40a352a73eb27d06c612a7ce68e98`(9.8.2의 래퍼 jar).

- [ ] **Step 2: `build.gradle`에 Mockito 에이전트를 붙인다**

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

// 테스트 JVM에 Mockito를 에이전트로 미리 붙인다(아래 test 작업). 버전은 Spring Boot가 관리하는 mockito-core와 같다.
configurations {
	mockitoAgent
}

dependencies {
	implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
	implementation 'org.springframework.boot:spring-boot-starter-security'
	implementation 'org.springframework.boot:spring-boot-starter-thymeleaf'
	implementation 'org.springframework.boot:spring-boot-starter-validation'
	implementation 'org.springframework.boot:spring-boot-starter-webmvc'
	// 마크다운 렌더링(스펙 2장, 7.12). Spring Boot가 버전을 관리하지 않아 직접 적는다.
	implementation 'org.commonmark:commonmark:0.32.0'
	// AI 견적(스펙 7.4). 공식 Java SDK. 안에서 Jackson 2(com.fasterxml)를 쓰고, 버전은 Spring Boot가 관리하는 2.x로 맞춰진다.
	implementation 'com.anthropic:anthropic-java:3.6.0'
	runtimeOnly 'com.mysql:mysql-connector-j'
	testImplementation 'org.springframework.boot:spring-boot-starter-data-jpa-test'
	testImplementation 'org.springframework.boot:spring-boot-starter-security-test'
	testImplementation 'org.springframework.boot:spring-boot-starter-thymeleaf-test'
	testImplementation 'org.springframework.boot:spring-boot-starter-validation-test'
	testImplementation 'org.springframework.boot:spring-boot-starter-webmvc-test'
	testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
	mockitoAgent('org.mockito:mockito-core') {
		transitive = false
	}
}

// plain jar를 만들지 않아 Dockerfile이 jar 하나만 복사하게 한다.
tasks.named('jar') {
	enabled = false
}

// JDK 21은 실행 중에 붙는 에이전트에 경고를 내고 앞으로 막을 예정이다. Mockito 문서대로 -javaagent로 미리 붙인다.
// Mockito는 그 뒤에도 부트스트랩 클래스 경로에 자기 파일을 더하므로 CDS(클래스 데이터 공유) 경고가 남는다. 테스트 JVM에서만 CDS를 끈다.
tasks.named('test') {
	useJUnitPlatform()
	jvmArgs "-javaagent:${configurations.mockitoAgent.asPath}", '-Xshare:off'
}
```

- [ ] **Step 3: 래퍼를 9.7.1로 다시 만든다**

Run:

```bash
cd codemarket
./gradlew wrapper --gradle-version 9.7.1
./gradlew --version | grep '^Gradle'
sha256sum gradle/wrapper/gradle-wrapper.jar
git status --short
git ls-files -s gradlew
```

Expected: `Gradle 9.7.1`, `7a9ce74cff467ca1bf60a4fcd9f05185acceda4d0f382434d393e17864262c5d`(https://services.gradle.org/distributions/gradle-9.7.1-wrapper.jar.sha256 의 값과 같다), 바뀐 파일은 `build.gradle`, `gradle/wrapper/gradle-wrapper.jar`, `gradlew.bat` 셋이다(`gradlew`와 `gradle-wrapper.properties`는 그대로). `gradlew`의 모드는 계속 `100755`다. 다른 파일이 바뀌었으면 되돌리고 원인을 찾는다.

- [ ] **Step 4: 경고가 사라졌는지 확인한다**

Run:

```bash
cd codemarket
./gradlew test --tests '*AiEstimateSaveFailureTest' --tests '*CodemarketApplicationTests' 2>&1 | grep -c 'VM warning'
grep -l 'loaded dynamically' build/test-results/test/*.xml | wc -l
./gradlew dependencies --configuration mockitoAgent | grep mockito-core
```

Expected: `0`, `0`, `\--- org.mockito:mockito-core -> 5.23.0`(테스트가 쓰는 `mockito-core`와 같은 판). 테스트 2개 통과.

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 728개 통과, 콘솔에 `VM warning`이 없다

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket/build.gradle codemarket/gradle/wrapper/gradle-wrapper.jar codemarket/gradlew.bat
git commit -m "chore: 테스트 JVM에 Mockito 에이전트를 붙여 경고를 없애고 Gradle 래퍼를 9.7.1로 맞춘다"
```

---

### Task 2: 공통 레이아웃: 탭, 여백, 휴대전화 테마 전환, 파비콘, 채팅의 본문 영역

모든 화면이 쓰는 `style.css`와 `layout/fragments.html`의 빈틈을 고친다.

- `.tabs`: 아래 선을 안쪽 그림자로 그리고 `.tab`의 `margin-bottom: -1px`을 뺀다. 탭이 칸 밖으로 넘치지 않으니 세로 스크롤바가 생기지 않고, 활성 탭의 2px 밑줄은 여전히 회색 선을 덮는다. `overflow-y: hidden`도 둔다.
- `.page`: `padding-top`, `padding-bottom`만 정한다. 720px 이하에서 `.container`는 좌우만, `.page`는 위 24px·아래 48px.
- 어두운 테마(`[data-theme="dark"]`)에 `color-scheme: dark`를 둔다. 브라우저가 그리는 스크롤바와 입력 부품이 어둡게 그려진다.
- ☰ 메뉴 맨 아래에 `class="gnb-theme" data-theme-toggle` 버튼을 둔다. 넓은 화면에서는 숨고, 720px 이하에서만 보인다. `app.js`는 ☰를 누를 때 `aria-expanded`를 바꾼다(테마 전환은 이미 `[data-theme-toggle]`을 모두 듣는다).
- 파비콘: `static/images/favicon.svg`, 레이아웃의 `<link rel="icon" type="image/svg+xml">`, `/favicon.ico` → 302 `/images/favicon.svg`.
- `chat.html`: `div.chat-layout` → `main.chat-layout`. CSS는 클래스로 고르므로 바뀌지 않는다.

**Files:**
- Modify: `codemarket/src/main/resources/static/css/style.css`
- Modify: `codemarket/src/main/resources/templates/layout/fragments.html`
- Modify: `codemarket/src/main/resources/static/js/app.js`
- Modify: `codemarket/src/main/resources/templates/chat/chat.html`
- Create: `codemarket/src/main/resources/static/images/favicon.svg`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/web/FaviconController.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/LayoutTest.java`

**Interfaces:**
- Consumes: 테스트는 `TestOutsourcing.requestRoom(User, User, String)`, `TestOutsourcing.draftContract(long)`, `TestProducts.published(User, String, long)`
- Produces: `GET /favicon.ico` → 302 `/images/favicon.svg`. 레이아웃의 `#gnb-menu` 안 `.gnb-theme` 버튼. CSS 클래스 `.gnb-theme`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/LayoutTest.java`**

```java
package kr.ac.mjc.codemarket.common.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.util.StringUtils;

/** 모든 화면이 함께 쓰는 레이아웃: 파비콘, 화면마다 하나인 본문 영역(main), 좁은 화면의 테마 전환 버튼, 공통 CSS의 여백과 탭. */
class LayoutTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;

    private String page(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void theFaviconIsServedAndTheIcoAddressLeadsToIt() throws Exception {
        mvc.perform(get("/images/favicon.svg"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("image/svg+xml"))
                .andExpect(content().string(containsString("<svg")));
        mvc.perform(get("/favicon.ico"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/images/favicon.svg"));
    }

    @Test
    void theHeaderLinksTheFaviconAndPutsAThemeToggleInTheMobileMenu() throws Exception {
        assertThat(page(get("/")))
                .contains("<link rel=\"icon\" type=\"image/svg+xml\" href=\"/images/favicon.svg\">")
                .doesNotContain("href=\"data:,\"")
                .contains("aria-controls=\"gnb-menu\" aria-expanded=\"false\" data-menu-toggle", "<nav class=\"gnb-menu\" id=\"gnb-menu\"")
                .contains("<button type=\"button\" class=\"gnb-theme\" data-theme-toggle>◐ 다크 모드 전환</button>");
    }

    @Test
    void everyPageHasExactlyOneMainLandmark() throws Exception {
        User client = testUsers.create("client@example.com", "김민준");
        User seller = testUsers.createSeller("seller@example.com", "이서연");
        Product product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        long roomId = outsourcing.requestRoom(client, seller, "미용실 예약 앱");
        long contractId = outsourcing.draftContract(roomId);

        List<String> publicPages = List.of("/", "/market", "/products/" + product.getId(), "/products/" + product.getId() + "/issues",
                "/ai/estimate", "/creators/" + seller.getId(), "/outsourcing", "/login", "/join", "/password/forgot");
        for (String path : publicPages) {
            assertThat(StringUtils.countOccurrencesOf(page(get(path)), "<main")).as(path).isEqualTo(1);
        }
        List<String> clientPages = List.of("/chat", "/chat/" + roomId, "/contracts/" + contractId, "/me", "/notifications", "/outsourcing/new");
        for (String path : clientPages) {
            assertThat(StringUtils.countOccurrencesOf(page(get(path).with(user(testUsers.principal(client)))), "<main")).as(path).isEqualTo(1);
        }
        List<String> sellerPages = List.of("/seller/products", "/seller/products/new", "/seller/products/" + product.getId() + "/edit");
        for (String path : sellerPages) {
            assertThat(StringUtils.countOccurrencesOf(page(get(path).with(user(testUsers.principal(seller)))), "<main")).as(path).isEqualTo(1);
        }
    }

    /** CSS는 브라우저로 확인하고, 여기서는 고친 규칙이 되돌아가지 않았는지만 본다. */
    @Test
    void theStyleSheetKeepsSidePaddingTabsWithoutAVerticalScrollbarAndTheMobileToggle() throws Exception {
        assertThat(page(get("/css/style.css")))
                .contains(".page { padding-top: 32px; padding-bottom: 64px; }").doesNotContain(".page { padding: 32px 0 64px; }")
                .contains(".container { padding-left: 16px; padding-right: 16px; }")
                .contains("box-shadow: inset 0 -1px 0 var(--border); margin-bottom: 24px; overflow-x: auto; overflow-y: hidden; }")
                .doesNotContain("margin-bottom: -1px")
                .contains(".gnb-theme { display: none; }", ".gnb-theme { display: block;")
                .contains("[data-theme=\"dark\"] {\n  color-scheme: dark;");
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*LayoutTest'`

Expected: FAIL. 4개 모두 실패한다. `everyPageHasExactlyOneMainLandmark`는 `[/chat] expected: 1 but was: 0`(공개 화면은 통과하고 채팅에서 멈춘다), `theFaviconIsServedAndTheIcoAddressLeadsToIt`는 `Status expected:<200> but was:<404>`, `theHeaderLinksTheFaviconAndPutsAThemeToggleInTheMobileMenu`는 `<link rel="icon" type="image/svg+xml" …>`를 찾지 못하고, `theStyleSheetKeepsSidePaddingTabsWithoutAVerticalScrollbarAndTheMobileToggle`는 `.page { padding-top: 32px; padding-bottom: 64px; }`를 찾지 못한다.

- [ ] **Step 3: 구현한다**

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

/* 어두운 테마에서는 브라우저가 그리는 스크롤바와 입력 칸도 어둡게 그린다(밝은 스크롤바가 탭 줄과 화면 오른쪽에 남지 않게). */
[data-theme="dark"] {
  color-scheme: dark;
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
/* .page는 .container와 함께 쓰므로 위아래 여백만 정한다. 좌우까지 정하면 .container의 좌우 여백이 지워져 721~1247px에서 내용이 화면 끝에 붙는다. */
.page { padding-top: 32px; padding-bottom: 64px; }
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
.kv dd, .prose, .comment-body, .page-title, .crumbs { overflow-wrap: anywhere; }
.muted { color: var(--text-2); }
.visually-hidden { position: absolute; width: 1px; height: 1px; overflow: hidden; clip: rect(0 0 0 0); white-space: nowrap; }
label:has(> .visually-hidden:focus-visible) { outline: 2px solid var(--primary-600); outline-offset: 2px; }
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
/* 좁은 화면에서는 상단의 ◐ 버튼을 숨기고 펼친 메뉴 맨 아래에 같은 동작의 버튼을 둔다. */
.gnb-theme { display: none; }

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
/* .tabs 아래 선은 테두리 대신 안쪽 그림자로 그린다. 탭의 2px 밑줄이 그 선을 덮으면서도 탭이 칸 밖으로 넘치지 않아, Windows Chromium에서 1px 세로 스크롤바가 생기지 않는다. */
.tabs { display: flex; gap: 4px; box-shadow: inset 0 -1px 0 var(--border); margin-bottom: 24px; overflow-x: auto; overflow-y: hidden; }
.tab { padding: 12px 14px; border: 0; background: none; color: var(--text-2); font-weight: 600; font-size: 15px; cursor: pointer; border-bottom: 2px solid transparent; white-space: nowrap; }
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
.gallery-thumbs button { aspect-ratio: 16 / 10; border-radius: var(--radius-sm); border: 1px solid var(--border); cursor: pointer; padding: 0; background: none; }
.gallery-thumbs button.active { border: 2px solid var(--primary); }

/* ---------- Prose (markdown) ---------- */
.prose h1 { font-size: 22px; margin: 28px 0 10px; }
.prose h2 { font-size: 19px; margin: 26px 0 8px; }
.prose h3 { font-size: 17px; margin: 24px 0 8px; }
.prose h4, .prose h5, .prose h6 { font-size: 15px; margin: 20px 0 6px; }
.prose a { color: var(--primary-600); text-decoration: underline; text-underline-offset: 2px; }
.prose p { margin-bottom: 12px; color: var(--text); }
.prose ul { list-style: disc; padding-left: 20px; margin-bottom: 12px; }
.prose ol { list-style: decimal; padding-left: 20px; margin-bottom: 12px; }
.prose li { margin-bottom: 4px; }
.prose blockquote { border-left: 3px solid var(--border); padding-left: 12px; color: var(--text-2); margin-bottom: 12px; }
.prose hr { border: 0; border-top: 1px solid var(--border); margin: 20px 0; }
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
  .container { padding-left: 16px; padding-right: 16px; }
  .page { padding-top: 24px; padding-bottom: 48px; }
  .gnb-menu { display: none; position: absolute; top: 64px; left: 0; right: 0; background: var(--bg); border-bottom: 1px solid var(--border); flex-direction: column; padding: 8px 16px 16px; }
  .gnb.menu-open .gnb-menu { display: flex; }
  .menu-toggle { display: grid; }
  .gnb-inner { gap: 6px; }
  .logo { font-size: 17px; margin-right: auto; }
  .gnb-actions { gap: 0; }
  .gnb-actions .icon-btn { width: 34px; }
  .gnb-actions [data-theme-toggle] { display: none; }
  .gnb-theme { display: block; margin-top: 8px; padding: 12px 12px 4px; border: 0; border-top: 1px solid var(--border); background: none;
    color: var(--text-2); font-weight: 500; font-size: 15px; text-align: left; cursor: pointer; }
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

**`codemarket/src/main/resources/templates/layout/fragments.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:fragment="head(title, css)">
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <meta th:if="${_csrf != null}" name="_csrf" th:content="${_csrf.token}">
  <meta th:if="${_csrf != null}" name="_csrf_header" th:content="${_csrf.headerName}">
  <title th:text="${title} + ' — ' + ${appName}">제목</title>
  <link rel="icon" type="image/svg+xml" th:href="@{/images/favicon.svg}">
  <link rel="stylesheet" th:href="@{/css/style.css}">
  <link th:if="${css != null}" rel="stylesheet" th:href="@{${css}}">
  <script th:src="@{/js/app.js}"></script>
  <script th:src="@{/js/api.js}"></script>
</head>
<body>

<header th:fragment="gnb(active)" id="gnb" class="gnb">
  <div class="container gnb-inner">
    <button type="button" class="icon-btn menu-toggle" aria-label="메뉴 열기" aria-controls="gnb-menu" aria-expanded="false" data-menu-toggle>☰</button>
    <a th:href="@{/}" class="logo"><span class="logo-mark">&lt;/&gt;</span><span th:text="${appName}">Codemarket</span></a>
    <nav class="gnb-menu" id="gnb-menu" aria-label="주 메뉴">
      <a th:href="@{/market}" th:classappend="${active == 'market'} ? 'active'">마켓</a>
      <a th:href="@{/outsourcing}" th:classappend="${active == 'outsourcing'} ? 'active'">외주</a>
      <a th:href="@{/creators}" th:classappend="${active == 'creators'} ? 'active'">제작자</a>
      <a th:href="@{/ai/estimate}" class="ai" th:classappend="${active == 'ai'} ? 'active'">✦ AI 견적</a>
      <button type="button" class="gnb-theme" data-theme-toggle>◐ 다크 모드 전환</button>
    </nav>
    <form class="gnb-search" role="search" th:action="@{/market}" method="get">
      <input type="search" name="q" placeholder="소프트웨어 검색" aria-label="검색">
    </form>
    <div class="gnb-actions">
      <button type="button" class="icon-btn" aria-label="다크 모드 전환" data-theme-toggle>◐</button>
      <th:block th:if="${currentUser == null}">
        <a th:href="@{/login}" class="btn btn-ghost btn-sm">로그인</a>
        <a th:href="@{/join}" class="btn btn-primary btn-sm">회원가입</a>
      </th:block>
      <th:block th:if="${currentUser != null}">
        <a th:href="@{/chat}" class="icon-btn" th:aria-label="${headerBadges.chats > 0} ? '채팅, 안 읽은 대화 ' + ${headerBadges.chats} + '개' : '채팅'">💬<span
            th:if="${headerBadges.chats > 0}" class="dot"></span></a>
        <a th:href="@{/notifications}" class="icon-btn" th:aria-label="${headerBadges.notifications > 0} ? '알림, 안 읽은 알림 ' + ${headerBadges.notifications} + '개' : '알림'">🔔<span
            th:if="${headerBadges.notifications > 0}" class="unread" style="position:absolute;top:0;right:-2px" aria-hidden="true"
            th:text="${headerBadges.notificationLabel}">3</span></a>
        <div class="dropdown">
          <button class="icon-btn" aria-label="내 정보" data-dropdown>
            <span class="avatar avatar-sm" th:text="${#strings.substring(currentUser.nickname, 0, 1)}">김</span>
          </button>
          <div class="dropdown-menu">
            <div style="padding:8px 12px"><b th:text="${currentUser.nickname}">닉네임</b></div>
            <hr>
            <a th:href="@{/me}">구매 내역 · 라이선스</a>
            <a th:href="@{/me#outsourcing}">내 외주</a>
            <a th:href="@{/chat}">채팅</a>
            <a th:href="@{/notifications}">알림</a>
            <a th:href="@{/me#issues}">내 이슈</a>
            <th:block th:if="${currentUser.seller}"><hr><a th:href="@{/seller}"><b>판매자 센터</b></a></th:block>
            <th:block th:if="${currentUser.admin}"><hr><a th:href="@{/admin}" class="subtle">관리자</a></th:block>
            <hr>
            <form th:action="@{/logout}" method="post"><button class="btn btn-ghost btn-sm btn-block">로그아웃</button></form>
          </div>
        </div>
      </th:block>
    </div>
  </div>
</header>

<!-- 판매자 센터 왼쪽 메뉴. active: dashboard | products | settlements -->
<aside th:fragment="sellerNav(active)">
  <nav class="side-nav" aria-label="판매자 메뉴">
    <a th:href="@{/seller}" th:classappend="${active == 'dashboard'} ? 'active'">대시보드</a>
    <a th:href="@{/seller/products}" th:classappend="${active == 'products'} ? 'active'">상품 관리</a>
    <a th:href="@{/seller#requests}">외주 요청함</a>
    <a th:href="@{/seller#issues}">이슈함</a>
    <a th:href="@{/seller/settlements}" th:classappend="${active == 'settlements'} ? 'active'">정산</a>
    <a th:href="@{/me#settings}">프로필 관리</a>
  </nav>
</aside>

<footer th:fragment="footer" id="footer" class="footer">
  <div class="container">
    <div class="footer-grid">
      <div>
        <a th:href="@{/}" class="logo mb-8"><span class="logo-mark">&lt;/&gt;</span><span th:text="${appName}">Codemarket</span></a>
        <p class="mt-8">소프트웨어를 사고, 팔고, 맡기는 가장 안전한 방법.</p>
      </div>
      <div><h4>서비스</h4><ul><li><a th:href="@{/market}">마켓</a></li><li><a th:href="@{/outsourcing}">외주</a></li><li><a th:href="@{/ai/estimate}">AI 견적</a></li></ul></div>
      <div><h4>판매자</h4><ul><li><a th:href="@{/seller}">판매자 센터</a></li><li><a th:href="@{/seller/products/new}">상품 등록</a></li><li><a th:href="@{/seller/settlements}">정산</a></li></ul></div>
      <div><h4>고객지원</h4><ul><li><a th:href="@{/policies/terms}">이용약관</a></li><li><a th:href="@{/policies/privacy}"><b>개인정보처리방침</b></a></li><li><a th:href="@{/policies/safe-trade}">안전거래 정책</a></li><li><a th:href="@{/policies/refund}">환불 정책</a></li></ul></div>
    </div>
    <p class="biz"><span th:text="${appName}">Codemarket</span>는 수업 과제로 만든 서비스이며 실제 결제가 이루어지지 않습니다.</p>
  </div>
</footer>

</body>
</html>
```

**`codemarket/src/main/resources/static/js/app.js`**

```javascript
/* 시안의 app.js에서 상단 메뉴와 푸터 생성 코드를 뺀 화면 동작 모음.
   - 탭: [data-tabs] 안의 .tab[data-tab="x"] ↔ .tab-panel[data-panel="x"]
   - 모달: [data-modal-open="id"] → #id.modal-backdrop, [data-modal-close]
   - 칩: .chip[data-toggle], 세그먼트: .seg button
   - 갤러리: .gallery-thumbs > div (data-th="th-2" → .gallery-main 클래스 교체)
*/
(function () {
  const saved = localStorage.getItem("cm-theme");
  if (saved) document.documentElement.setAttribute("data-theme", saved);

  document.addEventListener("DOMContentLoaded", () => {
    document.querySelectorAll("[data-tabs]").forEach((root) => {
      const tabs = root.querySelectorAll(":scope .tab[data-tab]");
      const activate = (name) => {
        tabs.forEach((t) => t.classList.toggle("active", t.dataset.tab === name));
        root.querySelectorAll(":scope .tab-panel[data-panel]").forEach((p) =>
          p.classList.toggle("active", p.dataset.panel === name));
      };
      tabs.forEach((t) => t.addEventListener("click", () => activate(t.dataset.tab)));
      const hash = location.hash.slice(1);
      if (hash && root.querySelector(`.tab[data-tab="${CSS.escape(hash)}"]`)) activate(hash);
    });

    document.addEventListener("click", (e) => {
      const t = e.target;
      if (t.closest("[data-theme-toggle]")) {
        const cur = document.documentElement.getAttribute("data-theme") === "dark" ? "light" : "dark";
        document.documentElement.setAttribute("data-theme", cur);
        localStorage.setItem("cm-theme", cur);
      }
      const menuToggle = t.closest("[data-menu-toggle]");
      if (menuToggle) {
        const open = document.getElementById("gnb")?.classList.toggle("menu-open");
        menuToggle.setAttribute("aria-expanded", String(Boolean(open)));
      }
      const dd = t.closest("[data-dropdown]");
      document.querySelectorAll(".dropdown.open").forEach((d) => {
        if (!dd || d !== dd.parentElement) d.classList.remove("open");
      });
      if (dd) dd.parentElement.classList.toggle("open");
      const mo = t.closest("[data-modal-open]");
      if (mo) {
        e.preventDefault();
        document.getElementById(mo.dataset.modalOpen)?.classList.add("open");
      }
      if (t.closest("[data-modal-close]") || t.classList.contains("modal-backdrop")) {
        t.closest(".modal-backdrop")?.classList.remove("open");
      }
      const chip = t.closest(".chip[data-toggle]");
      if (chip) chip.classList.toggle("active");
      const sb = t.closest(".seg button");
      if (sb) sb.parentElement.querySelectorAll("button").forEach((b) => b.classList.toggle("active", b === sb));
      const th = t.closest(".gallery-thumbs > div");
      if (th) {
        th.parentElement.querySelectorAll("div").forEach((d) => d.classList.toggle("active", d === th));
        const main = th.closest(".gallery")?.querySelector(".gallery-main");
        if (main && th.dataset.th) main.className = "gallery-main " + th.dataset.th;
      }
    });
    document.addEventListener("keydown", (e) => {
      if (e.key === "Escape") document.querySelectorAll(".modal-backdrop.open").forEach((m) => m.classList.remove("open"));
    });
  });
})();
```

**`codemarket/src/main/resources/templates/chat/chat.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head('채팅', '/css/chat.css')}"></head>
<body class="chat-page">
<header th:replace="~{layout/fragments :: gnb('outsourcing')}"></header>

<main class="chat-layout" th:classappend="${page.room != null} ? 'has-room' : 'no-room'">
  <aside class="chat-list" aria-label="대화 목록">
    <div class="chat-list-head">
      <h1 class="chat-list-title">채팅</h1>
      <span class="small muted" th:text="'안 읽음 ' + ${page.unreadTotal}">안 읽음 3</span>
    </div>
    <a th:each="r : ${page.rooms}" th:href="@{/chat/{id}(id=${r.id})}" class="conv" th:classappend="${r.active} ? 'active'"
       th:aria-current="${r.active} ? 'page'">
      <span class="avatar" th:text="${r.initial}" aria-hidden="true">이</span>
      <div class="conv-body">
        <div class="row-between">
          <b class="small conv-name" th:text="${r.counterpart}">이서연</b>
          <span th:if="${r.unread > 0}" class="unread" th:text="${r.unread}" th:aria-label="'안 읽은 메시지 ' + ${r.unread}">2</span>
          <span th:if="${r.unread == 0}" class="xs subtle" th:text="${r.time}">오후 2:14</span>
        </div>
        <div class="xs muted conv-preview" th:text="${r.preview}">마일스톤 2 납품했습니다.</div>
        <span class="badge mt-8 conv-badge" th:classappend="${r.badgeClass}" th:text="${r.badge}">미용실 예약 관리 앱 · 진행 중</span>
      </div>
    </a>
    <p th:if="${#lists.isEmpty(page.rooms)}" class="chat-empty small muted">아직 대화가 없습니다. 제작자 프로필이나 상품 화면의 "문의하기"로 대화를 시작해 보세요.</p>
  </aside>

  <section class="chat-room" th:if="${page.room != null}" th:with="room=${page.room}" id="chat-room" th:data-room-id="${room.id}">
    <div class="chat-room-head">
      <a th:href="@{/chat}" class="icon-btn chat-back" aria-label="대화 목록으로">←</a>
      <span class="avatar avatar-sm" th:text="${room.initial}" aria-hidden="true">이</span>
      <div class="chat-room-title">
        <a th:if="${room.profileUserId != null}" th:href="@{/creators/{id}(id=${room.profileUserId})}" class="bold" th:text="${room.counterpart}">이서연</a>
        <b th:if="${room.profileUserId == null}" th:text="${room.counterpart}">김민준</b>
        <div class="xs muted chat-subtitle" th:text="${room.subtitle}">요청 · 미용실 예약 관리 앱</div>
      </div>
      <a th:if="${room.contract != null}" th:href="@{${room.contract.url}}" class="btn btn-outline btn-sm">계약 보기</a>
      <button th:if="${room.canQuote}" type="button" class="btn btn-primary btn-sm" data-modal-open="quote-modal">📋 견적 보내기</button>
    </div>

    <div class="chat-thread" id="chat-thread">
      <div th:if="${room.request != null}" class="system-card request-card" th:with="q=${room.request}">
        <div class="system-card-head quote">📄 외주 요청서</div>
        <div class="system-card-body">
          <b class="chat-wrap" th:text="${q.title}">미용실 예약 관리 앱</b>
          <p class="small mt-8 request-body" th:text="${q.body}">요구사항</p>
          <div class="xs muted mt-8" th:text="${q.platform} + ' · 예산 ' + ${q.budget} + (${q.dueDate != null} ? ' · 희망 마감 ' + ${q.dueDate} : '') + ' · ' + ${q.statusLabel}">모바일 앱 · 예산 협의 · 모집 중</div>
        </div>
      </div>
      <div th:if="${room.masking}" class="system-note">⚠ 계약 결제 전에는 전화번호, 이메일, 계좌번호, 메신저 ID가 자동으로 가려집니다.</div>
      <div id="chat-messages" class="chat-messages" aria-live="polite"></div>
    </div>

    <form class="chat-input" id="chat-form" th:if="${room.counterpartActive}">
      <label class="icon-btn chat-attach" title="파일 첨부 (최대 100MB)">📎<input type="file" id="chat-file" class="visually-hidden" aria-label="파일 첨부"></label>
      <textarea id="chat-text" class="input chat-text" rows="1" maxlength="2000" placeholder="메시지를 입력하세요" aria-label="메시지"></textarea>
      <button type="submit" class="btn btn-primary" id="chat-send">전송</button>
    </form>
    <div class="chat-input chat-closed small muted" th:unless="${room.counterpartActive}">탈퇴한 회원에게는 메시지를 보낼 수 없습니다.</div>
  </section>

  <section class="chat-room chat-placeholder" th:if="${page.room == null}">
    <p class="muted">왼쪽에서 대화를 고르세요.</p>
  </section>

  <aside class="chat-side" th:if="${page.room != null}" th:with="room=${page.room}">
    <th:block th:if="${room.contract != null}" th:with="c=${room.contract}">
      <div class="label mb-8">계약</div>
      <div class="card card-pad mb-16">
        <b class="chat-wrap" th:text="${c.title}">미용실 예약 관리 앱</b>
        <div class="row mt-8"><span class="badge" th:classappend="${c.statusBadge}" th:text="${c.statusLabel}">진행 중</span>
          <span class="xs muted" th:text="'마일스톤 ' + ${c.approvedCount} + '/' + ${c.milestoneCount}">마일스톤 1/4</span></div>
        <div class="progress mt-16"><span th:style="'width:' + ${c.percent} + '%'"></span></div>
        <div class="row-between xs muted mt-8"><span th:text="'지급 완료 ₩' + ${#numbers.formatInteger(c.paidOut, 1, 'COMMA')}">지급 완료 ₩600,000</span>
          <span th:text="'총 ₩' + ${#numbers.formatInteger(c.total, 1, 'COMMA')}">총 ₩3,800,000</span></div>
        <div class="divider"></div>
        <dl class="kv small chat-kv">
          <dt>보관 중</dt><dd class="price" th:text="'₩' + ${#numbers.formatInteger(c.held, 1, 'COMMA')}">₩3,200,000</dd>
        </dl>
        <a th:href="@{${c.url}}" class="btn btn-primary btn-block btn-sm mt-16">계약 진행 페이지 →</a>
      </div>
    </th:block>
    <div th:if="${room.contract == null}" class="card card-pad mb-16 small muted">
      <th:block th:if="${room.seller}">요구사항을 맞췄으면 견적을 보내 주세요. 의뢰인이 수락하면 계약서가 만들어집니다.</th:block>
      <th:block th:unless="${room.seller}">제작자가 견적을 보내면 이 대화에 견적 카드가 나타납니다. 수락하면 계약서가 만들어집니다.</th:block>
    </div>
    <p class="xs subtle">대화 기록은 거래 증빙이 되므로 고치거나 지울 수 없고, 탈퇴한 뒤에도 남습니다.</p>
  </aside>
</main>
<div th:if="${page.room != null and page.room.canQuote}" class="modal-backdrop" id="quote-modal">
  <div class="modal quote-modal" role="dialog" aria-modal="true" aria-labelledby="quote-title">
    <div class="modal-head"><h3 id="quote-title">견적 보내기</h3><button type="button" class="icon-btn" data-modal-close aria-label="닫기">✕</button></div>
    <form id="quote-form" novalidate>
      <div class="modal-body">
        <p class="small muted mb-16">단계(마일스톤)별 금액의 합이 총액이 됩니다. 의뢰인이 수락하면 이 내용으로 계약서가 만들어지고, 새 견적을 보내면 검토 중인 이전 견적은 쓸 수 없게 됩니다.</p>
        <div class="label mb-8">마일스톤 <span class="subtle small">(1~10개)</span></div>
        <div id="quote-items" class="stack quote-items"></div>
        <button type="button" class="btn btn-ghost btn-sm mt-8" id="quote-add">+ 단계 추가</button>
        <div class="row-between mt-16"><span class="bold">총액</span><span class="price" id="quote-total">₩0</span></div>
        <div class="field mt-16"><label class="label" for="quote-revisions">단계별 수정 횟수</label>
          <input id="quote-revisions" type="number" class="input quote-revisions" min="0" max="10" value="2">
          <span class="hint">계약서에 표시만 하고, 넘겨도 막지 않습니다.</span></div>
        <div class="field"><label class="label" for="quote-deliverables">납품물<span class="req">*</span></label>
          <textarea id="quote-deliverables" class="textarea" maxlength="1000" placeholder="예: 앱 소스코드, 관리자 웹, 배포 가이드"></textarea></div>
      </div>
      <div class="modal-foot"><button type="button" class="btn btn-ghost" data-modal-close>취소</button>
        <button type="submit" class="btn btn-primary">견적 보내기</button></div>
    </form>
  </div>
</div>
<template id="quote-item-template">
  <div class="quote-item">
    <div class="quote-item-row">
      <input class="input" data-field="title" maxlength="100" placeholder="단계 이름 (예: 기획·화면 설계)" aria-label="단계 이름">
      <input class="input" data-field="amount" type="number" min="1000" step="1000" placeholder="금액(원)" aria-label="금액(원)">
      <input class="input" data-field="dueDate" type="date" aria-label="기한">
      <button type="button" class="icon-btn" data-remove aria-label="이 단계 빼기">✕</button>
    </div>
    <input class="input mt-8" data-field="description" maxlength="1000" placeholder="설명 (선택)" aria-label="단계 설명">
  </div>
</template>
<script th:src="@{/js/chat.js}"></script>
<script th:if="${page.room != null and page.room.canQuote}" th:src="@{/js/quote-form.js}"></script>
</body>
</html>
```

**`codemarket/src/main/resources/static/images/favicon.svg`**

```xml
<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 32 32">
  <!-- 상단 로고의 </> 표시와 같은 모양. 글꼴에 기대지 않도록 선으로 그린다. -->
  <rect width="32" height="32" rx="7" fill="#1e3a8a"/>
  <path d="M11.5 10 5.5 16l6 6M20.5 10l6 6-6 6M18 8.5l-4 15" fill="none" stroke="#fff" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"/>
</svg>
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/web/FaviconController.java`**

```java
package kr.ac.mjc.codemarket.common.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 화면은 공통 레이아웃의 링크로 /images/favicon.svg를 쓴다. 레이아웃이 없는 응답(파일, 다른 서버의 오류 화면 등)에서
 * 브라우저가 관례대로 /favicon.ico를 찾으면 같은 그림으로 보낸다. 없으면 404가 콘솔에 남는다.
 */
@Controller
public class FaviconController {

    @GetMapping("/favicon.ico")
    public String favicon() {
        return "redirect:/images/favicon.svg";
    }
}
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*LayoutTest' --tests '*ChatPageTest' --tests '*CommonAssetsTest'`

Expected: `BUILD SUCCESSFUL`, 12개 통과

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 732개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "fix: 탭의 세로 스크롤바와 중간 폭의 좌우 여백을 고치고 휴대전화 메뉴에 테마 전환, 파비콘, 채팅 화면의 main을 더한다"
```

---

### Task 3: 다운로드 실패 화면과 로그인 이동(2단계 M5)

상품 파일과 채팅·납품 파일의 "내려받기"는 브라우저가 `/api/…/download` 주소를 그대로 여는 링크다. 실패하면(파일이 없음, 구매하지 않음, 다른 사이트에서 온 요청, 남의 파일) 지금은 `{"success":false,…}`가 화면에 그대로 보인다.

- `common/file/DownloadFailurePage`: `wantsPage(request)`는 Accept에 `text/html`이 있는지다(링크 클릭과 주소 이동은 넣고, `api.js`의 fetch는 `application/json`만 보낸다). `respond(...)`는 화면이면 `file/download-failed`(상태 코드는 예외의 것, 메시지는 `BusinessException`의 문장, 돌아갈 곳)를, 아니면 `ApiExceptionHandler`와 같은 JSON을 돌려준다. 예외 처리 메서드에는 `@ModelAttribute`가 돌지 않으므로 레이아웃이 읽는 `appName`, `currentUser`, `headerBadges`를 `GlobalModelAdvice`에서 받아 넣는다.
- `DownloadController`, `ChatFileController`: `@ExceptionHandler(BusinessException.class)`가 `respond`를 부른다. 반환형이 `Object`라 Spring이 실제 값(`ModelAndView` 또는 `ResponseEntity`)으로 처리기를 고른다.
- `SecurityConfig`: 로그인이 없거나 세션이 끊긴 채 두 다운로드 주소를 브라우저로 열면 JSON 401 대신 `/login`(`/login?expired`)으로 보낸다. 다른 `/api/**`는 그대로 401 JSON이다.

**Files:**
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/file/DownloadFailurePage.java`
- Create: `codemarket/src/main/resources/templates/file/download-failed.html`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/controller/DownloadController.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/ChatFileController.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/security/SecurityConfig.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/common/file/DownloadFailurePageTest.java`

**Interfaces:**
- Consumes: `GlobalModelAdvice.appName()`, `GlobalModelAdvice.headerBadges(UserPrincipal)`; 테스트는 `TestIssues.pay(Product, User)`, `SessionTerminator.expireSessions(long, String)`, `IntegrationTestBase.loginSession(String, String)`
- Produces: `DownloadFailurePage.wantsPage(HttpServletRequest) → boolean`(static), `DownloadFailurePage.respond(BusinessException, HttpServletRequest, UserPrincipal, String backUrl, String backLabel) → Object`, 템플릿 `file/download-failed`(모델 `message`, `backUrl`, `backLabel`)

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/common/file/DownloadFailurePageTest.java`**

```java
package kr.ac.mjc.codemarket.common.file;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.common.security.SessionTerminator;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

/**
 * 다운로드 링크가 실패하면(2단계 최종 리뷰 M5) 브라우저에는 JSON 대신 이유와 돌아갈 곳이 있는 화면을, 로그인이 끊겼으면 로그인 화면을 보인다.
 * fetch처럼 화면을 바라지 않는 요청은 지금처럼 공통 JSON을 받는다.
 */
class DownloadFailurePageTest extends IntegrationTestBase {

    /** Chromium이 링크를 열 때 보내는 Accept. */
    private static final String BROWSER_ACCEPT =
            "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8";

    @Autowired
    private ProductVersionRepository versions;
    @Autowired
    private StoredFileRepository files;
    @Autowired
    private FileStorage storage;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private SessionTerminator terminator;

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

    private String downloadPath() {
        return "/api/products/" + product.getId() + "/versions/" + version.getId() + "/download";
    }

    private String html(MockHttpServletResponse response) throws Exception {
        return response.getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void aMissingFileShowsAPageWithTheReasonAndTheWayBack() throws Exception {
        long orderId = testIssues.pay(product, buyer);
        storage.delete(files.findById(version.getFile().getId()).orElseThrow().getStorageKey());

        MockHttpServletResponse response = mvc.perform(get(downloadPath()).with(user(testUsers.principal(buyer)))
                        .header("Accept", BROWSER_ACCEPT).header("Sec-Fetch-Site", "same-origin").header("Sec-Fetch-Mode", "navigate"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andReturn().getResponse();

        assertThat(html(response)).contains("<title>내려받지 못했습니다 — ", "<h1 class=\"page-title\">내려받지 못했습니다</h1>",
                        "파일을 찾을 수 없습니다.", "href=\"/me#purchases\"", "구매 내역으로", "김민준", "<main")
                .doesNotContain("\"success\"");
        assertThat(orders.findById(orderId).orElseThrow().getStatus()).isEqualTo(OrderStatus.PAID);
    }

    @Test
    void refusalsAlsoShowThePageWithTheirOwnStatus() throws Exception {
        mvc.perform(get(downloadPath()).with(user(testUsers.principal(buyer))).header("Accept", BROWSER_ACCEPT))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("구매한 회원만 내려받을 수 있습니다.")));

        testIssues.pay(product, buyer);
        mvc.perform(get(downloadPath()).with(user(testUsers.principal(buyer))).header("Accept", BROWSER_ACCEPT)
                        .header("Sec-Fetch-Site", "cross-site").header("Sec-Fetch-Mode", "navigate"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString("이 사이트 안에서 내려받아 주세요.")));
    }

    @Test
    void requestsThatDoNotAskForAPageStillGetJson() throws Exception {
        mvc.perform(get(downloadPath()).with(user(testUsers.principal(buyer))).header("Accept", "application/json"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("구매한 회원만 내려받을 수 있습니다."));
        mvc.perform(get("/api/files/999999/download").with(user(testUsers.principal(buyer))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("파일을 찾을 수 없습니다."));
    }

    @Test
    void aChatFileThatCannotBeOpenedLeadsBackToTheChat() throws Exception {
        MockHttpServletResponse response = mvc.perform(get("/api/files/999999/download").with(user(testUsers.principal(buyer)))
                        .header("Accept", BROWSER_ACCEPT))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andReturn().getResponse();

        assertThat(html(response)).contains("내려받지 못했습니다", "파일을 찾을 수 없습니다.", "href=\"/chat\"", "채팅으로");
    }

    @Test
    void aBrowserWithoutALoginGoesToTheLoginPageButApiCallsGet401() throws Exception {
        mvc.perform(get(downloadPath()).header("Accept", BROWSER_ACCEPT)).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/api/files/1/download").header("Accept", BROWSER_ACCEPT)).andExpect(redirectedUrl("/login"));

        mvc.perform(get(downloadPath())).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value("로그인이 필요합니다."));
        mvc.perform(get("/api/chat/rooms").header("Accept", BROWSER_ACCEPT)).andExpect(status().isUnauthorized());
    }

    @Test
    void anEndedSessionOpeningADownloadGoesToTheExpiredLoginPage() throws Exception {
        MockHttpSession session = loginSession("buyer@example.com", TestUsers.PASSWORD);
        terminator.expireSessions(buyer.getId(), null);

        mvc.perform(get(downloadPath()).session(session).header("Accept", BROWSER_ACCEPT)).andExpect(redirectedUrl("/login?expired"));
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*DownloadFailurePageTest'`

Expected: FAIL. 6개 중 5개가 실패한다. `aMissingFileShowsAPageWithTheReasonAndTheWayBack`, `refusalsAlsoShowThePageWithTheirOwnStatus`, `aChatFileThatCannotBeOpenedLeadsBackToTheChat`는 `Content type [application/json] is not compatible with [text/html]`, `aBrowserWithoutALoginGoesToTheLoginPageButApiCallsGet401`는 `Redirected URL expected:</login> but was:<null>`, `anEndedSessionOpeningADownloadGoesToTheExpiredLoginPage`는 `Redirected URL expected:</login?expired> but was:<null>`. `requestsThatDoNotAskForAPageStillGetJson`는 지금도 통과한다(바꾸지 않을 동작).

- [ ] **Step 3: 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/file/DownloadFailurePage.java`**

```java
package kr.ac.mjc.codemarket.common.file;

import jakarta.servlet.http.HttpServletRequest;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.common.web.GlobalModelAdvice;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.ModelAndView;

/**
 * 다운로드 링크(상품 파일, 채팅·납품 파일)는 브라우저가 /api/ 주소를 그대로 여는 것이라, 실패를 JSON으로 주면 사용자가 날것의 응답을 본다.
 * 브라우저가 화면을 기대하는 요청(Accept에 text/html)이면 이유와 돌아갈 곳을 적은 화면을, 아니면 다른 API처럼 공통 JSON을 준다.
 * 상태 코드는 그대로 두고, 메시지는 서버가 정한 BusinessException 문장만 싣는다.
 * <p>
 * 예외 처리 메서드에는 @ModelAttribute가 돌지 않으므로 공통 레이아웃이 읽는 값(appName, currentUser, headerBadges)을 여기서 넣는다.
 */
@Component
public class DownloadFailurePage {

    private final GlobalModelAdvice layout;

    public DownloadFailurePage(GlobalModelAdvice layout) {
        this.layout = layout;
    }

    /** 주소 이동과 링크 클릭은 Accept에 text/html을 넣는다. api.js의 fetch는 application/json만 보낸다. */
    public static boolean wantsPage(HttpServletRequest request) {
        String accept = request.getHeader(HttpHeaders.ACCEPT);
        return accept != null && accept.contains(MediaType.TEXT_HTML_VALUE);
    }

    /** 화면(ModelAndView)이나 JSON(ResponseEntity)을 돌려준다. backUrl은 이 사이트의 경로다. */
    public Object respond(BusinessException failure, HttpServletRequest request, UserPrincipal principal, String backUrl, String backLabel) {
        if (!wantsPage(request)) {
            return ResponseEntity.status(failure.getStatusCode()).body(ApiResponse.fail(failure.getMessage()));
        }
        ModelAndView page = new ModelAndView("file/download-failed");
        page.setStatus(failure.getStatusCode());
        page.addObject("appName", layout.appName());
        page.addObject("currentUser", principal);
        page.addObject("headerBadges", layout.headerBadges(principal));
        page.addObject("message", failure.getMessage());
        page.addObject("backUrl", backUrl);
        page.addObject("backLabel", backLabel);
        return page;
    }
}
```

**`codemarket/src/main/resources/templates/file/download-failed.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head('내려받지 못했습니다', null)}"></head>
<body>
<header th:replace="~{layout/fragments :: gnb('home')}"></header>

<!-- 다운로드 링크가 실패했을 때(DownloadFailurePage). 메시지는 서버가 정한 문장이다. -->
<main class="container page">
  <section class="card card-pad" style="max-width:560px;margin:40px auto;text-align:center">
    <div style="font-size:40px" aria-hidden="true">⚠</div>
    <h1 class="page-title">내려받지 못했습니다</h1>
    <p class="muted mb-24" th:text="${message}">파일을 찾을 수 없습니다.</p>
    <div class="row wrap" style="justify-content:center">
      <a th:href="@{${backUrl}}" class="btn btn-primary" th:text="${backLabel}">구매 내역으로</a>
      <a th:href="@{/}" class="btn btn-outline">홈으로</a>
    </div>
  </section>
</main>

<footer th:replace="~{layout/fragments :: footer}"></footer>
</body>
</html>
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/controller/DownloadController.java`**

```java
package kr.ac.mjc.codemarket.order.controller;

import jakarta.servlet.http.HttpServletRequest;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.file.DownloadFailurePage;
import kr.ac.mjc.codemarket.common.file.FileResponses;
import kr.ac.mjc.codemarket.common.file.FileStorage;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.order.dto.DownloadFile;
import kr.ac.mjc.codemarket.order.service.DownloadService;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DownloadController {

    private final DownloadService downloads;
    private final FileStorage storage;
    private final DownloadFailurePage failurePage;

    public DownloadController(DownloadService downloads, FileStorage storage, DownloadFailurePage failurePage) {
        this.downloads = downloads;
        this.storage = storage;
        this.failurePage = failurePage;
    }

    /** 권한 확인과 구매 확정은 트랜잭션 안에서 끝내고, 파일은 트랜잭션 밖에서 보낸다. */
    @GetMapping("/api/products/{productId}/versions/{versionId}/download")
    public ResponseEntity<Resource> download(@PathVariable long productId, @PathVariable long versionId,
            @AuthenticationPrincipal UserPrincipal principal, HttpServletRequest request) {
        rejectOtherSites(request);
        DownloadFile file = downloads.prepare(productId, versionId, principal.getId(), principal.isAdmin());
        return FileResponses.attachment(storage.open(file.storageKey()), file.filename());
    }

    /** 내려받기는 링크로 여는 주소라, 실패하면 브라우저에는 이유와 구매 내역 링크가 있는 화면을 보인다. API 요청은 지금처럼 JSON이다. */
    @ExceptionHandler(BusinessException.class)
    public Object failed(BusinessException e, HttpServletRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        return failurePage.respond(e, request, principal, "/me#purchases", "구매 내역으로");
    }

    /**
     * 다운로드는 GET이라 다른 사이트의 링크로도 일어난다. 그러면 구매가 확정되어 환불 기간이 끝나므로,
     * 브라우저가 알려 주는 출처가 같은 출처도 주소 직접 입력(none)도 아니면 권한 확인 전에 거절한다.
     * 같은 출처여도 요청 방식(Sec-Fetch-Mode)이 있고 navigate(링크 클릭, 주소 이동)가 아니면 거절한다. 설명 속 이미지(no-cors)가 확정시키지 못하게 한다.
     * 헤더가 없으면 통과시킨다.
     */
    private static void rejectOtherSites(HttpServletRequest request) {
        String site = request.getHeader("Sec-Fetch-Site");
        String mode = request.getHeader("Sec-Fetch-Mode");
        if ((site != null && !site.equals("same-origin") && !site.equals("none")) || (mode != null && !mode.equals("navigate"))) {
            throw BusinessException.forbidden("이 사이트 안에서 내려받아 주세요.");
        }
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/ChatFileController.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.controller;

import jakarta.servlet.http.HttpServletRequest;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.file.DownloadFailurePage;
import kr.ac.mjc.codemarket.common.file.FileResponses;
import kr.ac.mjc.codemarket.common.file.FileStorage;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.order.dto.DownloadFile;
import kr.ac.mjc.codemarket.outsourcing.service.ChatFileService;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** 채팅·납품 파일 다운로드. 권한 확인은 트랜잭션 안에서 끝내고 파일은 트랜잭션 밖에서 보낸다. 받기만 하므로 구매 확정 같은 부수 효과는 없다. */
@RestController
public class ChatFileController {

    private final ChatFileService chatFiles;
    private final FileStorage storage;
    private final DownloadFailurePage failurePage;

    public ChatFileController(ChatFileService chatFiles, FileStorage storage, DownloadFailurePage failurePage) {
        this.chatFiles = chatFiles;
        this.storage = storage;
        this.failurePage = failurePage;
    }

    @GetMapping("/api/files/{id}/download")
    public ResponseEntity<Resource> download(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        DownloadFile file = chatFiles.prepare(id, principal.getId());
        Resource resource = storage.open(file.storageKey());
        if (!resource.isReadable()) {
            throw BusinessException.notFound("파일을 찾을 수 없습니다.");
        }
        return FileResponses.attachment(resource, file.filename());
    }

    /** 채팅 카드와 계약 화면의 파일 링크가 실패하면 브라우저에는 JSON 대신 안내 화면을 보인다. */
    @ExceptionHandler(BusinessException.class)
    public Object failed(BusinessException e, HttpServletRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        return failurePage.respond(e, request, principal, "/chat", "채팅으로");
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/security/SecurityConfig.java`**

```java
package kr.ac.mjc.codemarket.common.security;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import kr.ac.mjc.codemarket.common.file.DownloadFailurePage;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.MissingCsrfTokenException;
import org.springframework.security.web.session.SessionInformationExpiredStrategy;
import org.springframework.security.web.session.SimpleRedirectSessionInformationExpiredStrategy;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * 권한의 첫 번째 단계. 공개 목록만 열어 두고 나머지는 로그인을 요구한다.
 * "내 것인가"는 서비스에서 확인한다. 이 파일은 프로젝트 리드만 고친다.
 */
@Configuration
public class SecurityConfig {

    private static final String[] PUBLIC_PAGES = {
            "/", "/market", "/products/**", "/ai/estimate", "/creators", "/creators/*",
            "/outsourcing", "/outsourcing/{id:\\d+}", "/policies/**",
            "/login", "/join", "/password/**", "/files/*",
            "/css/**", "/js/**", "/images/**", "/favicon.ico", "/error", "/error/**"
    };

    private static final String[] PUBLIC_POST_APIS = {"/api/auth/**", "/api/ai/estimates"};

    private static final String[] PUBLIC_GET_APIS = {"/api/products/*/reviews", "/api/sellers/*/reviews"};

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    @Bean
    public HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, LoginSuccessHandler loginSuccess, LoginFailureHandler loginFailure,
            SessionRegistry sessionRegistry, SecurityContextRepository contextRepository) throws Exception {
        RequestMatcher api = PathPatternRequestMatcher.withDefaults().matcher("/api/**");
        RequestMatcher downloads = new OrRequestMatcher(
                PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/api/products/*/versions/*/download"),
                PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/api/files/*/download"));
        // 다운로드 링크는 브라우저가 /api/ 주소를 여는 것이라, 로그인이 끊긴 채 누르면 JSON 대신 로그인 화면으로 보낸다.
        // 로그인한 뒤에는 저장된 /api/ 주소를 따라가지 않고 홈으로 간다(LoginSuccessHandler).
        RequestMatcher jsonApi = request -> api.matches(request) && !(downloads.matches(request) && DownloadFailurePage.wantsPage(request));
        AuthenticationEntryPoint loginPage = new LoginUrlAuthenticationEntryPoint("/login");
        AccessDeniedHandler errorPage = new AccessDeniedHandlerImpl();

        // 경로로 나눈다. API는 JSON, 페이지는 로그인 화면이나 오류 페이지로 보낸다. 브라우저가 연 다운로드 주소(Accept에 text/html)만 페이지로 본다.
        AuthenticationEntryPoint unauthorized = (request, response, e) -> {
            if (jsonApi.matches(request)) {
                ApiSecurityResponses.write(response, HttpServletResponse.SC_UNAUTHORIZED, "로그인이 필요합니다.");
            } else {
                loginPage.commence(request, response, e);
            }
        };
        AccessDeniedHandler forbidden = (request, response, e) -> {
            // 세션이 만료된 뒤의 쓰기는 CSRF 토큰이 없어 403이 되지만, 사용자에게는 로그인 요청(401)이어야 한다.
            if (e instanceof MissingCsrfTokenException && carriesDeadSession(request)) {
                unauthorized.commence(request, response, null);
            } else if (api.matches(request)) {
                ApiSecurityResponses.write(response, HttpServletResponse.SC_FORBIDDEN, "권한이 없습니다.");
            } else {
                errorPage.handle(request, response, e);
            }
        };

        // 만료되거나 종료된 세션: API는 JSON 401, 페이지는 만료 안내가 붙은 로그인 화면.
        SessionInformationExpiredStrategy pageExpired = new SimpleRedirectSessionInformationExpiredStrategy("/login?expired");
        SessionInformationExpiredStrategy expired = event -> {
            if (jsonApi.matches(event.getRequest())) {
                ApiSecurityResponses.write(event.getResponse(), HttpServletResponse.SC_UNAUTHORIZED, "로그인이 필요합니다.");
            } else {
                pageExpired.onExpiredSessionDetected(event);
            }
        };

        http
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_PAGES).permitAll()
                        .requestMatchers(HttpMethod.HEAD, PUBLIC_PAGES).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_GET_APIS).permitAll()
                        .requestMatchers(HttpMethod.POST, PUBLIC_POST_APIS).permitAll()
                        .requestMatchers("/seller/**", "/api/seller/**").hasRole("SELLER")
                        .requestMatchers("/admin/**", "/api/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .successHandler(loginSuccess)
                        .failureHandler(loginFailure)
                        .permitAll())
                .logout(logout -> logout.logoutUrl("/logout").logoutSuccessUrl("/"))
                .securityContext(context -> context.securityContextRepository(contextRepository))
                .sessionManagement(session -> session
                        .maximumSessions(-1)
                        .sessionRegistry(sessionRegistry)
                        .expiredSessionStrategy(expired))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden));
        return http.build();
    }

    /** 요청이 세션 쿠키를 들고 왔지만 서버에는 그 세션이 없는 경우(타임아웃 등). */
    private static boolean carriesDeadSession(HttpServletRequest request) {
        return request.getRequestedSessionId() != null && !request.isRequestedSessionIdValid();
    }
}
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*DownloadFailurePageTest' --tests '*DownloadTest' --tests '*ChatFileTest' --tests '*SecurityRulesTest' --tests '*LoginFlowTest' --tests '*LoginReturnTest'`

Expected: `BUILD SUCCESSFUL`, 106개 통과(기존 다운로드·보안 테스트는 JSON 그대로라 바뀌지 않는다)

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 738개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "fix: 브라우저로 연 다운로드가 실패하면 JSON 대신 안내 화면을, 로그인이 없으면 로그인 화면을 보인다"
```

---

### Task 4: 한국어 굵게(`**40%**에서`)

CommonMark는 닫는 `**`가 문장 부호(`%`, `)`, `"` 등) 뒤에 있고 바로 글자가 이어지면 닫는 구분자로 보지 않는다. 조사를 붙여 쓰는 한국어에서는 `**40%**에서`, `**"인용"**입니다`, `**(필수)**항목`이 흔한데 모두 별표가 그대로 보인다.

`MarkdownRenderer.render`가 파싱 전에 `joinCjkEmphasis`로 다음 두 자리에만 폭 없는 공백(U+200B)을 넣고, 그린 HTML에서 U+200B를 모두 지운다.

- `*` 묶음 앞이 문장 부호이고 뒤가 한글·한자·가나: 묶음 앞에 넣는다. CommonMark는 U+200B를 공백도 문장 부호도 아닌 보통 글자로 보므로 그 묶음이 강조를 닫을 수 있다.
- `*` 묶음 앞이 한글·한자·가나이고 뒤가 문장 부호: 묶음 뒤에 넣는다(`이건**"인용"**`의 여는 쪽).
- 바로 앞이 `\`인 묶음(이스케이프한 별표)은 건드리지 않는다. 계약서는 사용자 값을 `\*`로 이스케이프해 채우므로 그대로 글자로 보인다.

넣는 글자는 U+200B 하나라 원본 HTML 이스케이프, 링크·이미지 주소 검사는 그대로다. 코드 안에 들어간 U+200B도 지울 때 사라져 코드가 원문과 같다. 알려진 한계: 링크 주소나 자동 링크 안에 "문장 부호 + `**` + 한글"이 있으면 그 주소에 U+200B가 들어간다(퍼센트 인코딩되어 지워지지 않는다). 매우 드물어 그대로 둔다.

**Files:**
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/markdown/MarkdownRenderer.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/common/markdown/MarkdownRendererTest.java`

**Interfaces:**
- Consumes: 없음
- Produces: 없음(`MarkdownRenderer.render(String) → String`의 결과만 바뀐다)

- [ ] **Step 1: 실패하는 테스트를 작성한다**

기존 테스트(XSS 벡터 포함)는 그대로 두고 아래 네 개를 더한 파일 전체다.

**`codemarket/src/test/java/kr/ac/mjc/codemarket/common/markdown/MarkdownRendererTest.java`**

````java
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
    void onlyExternalAndUploadedImagesKeepTheirSource() {
        assertThat(renderer.render("![x](/api/products/1/versions/2/download)")).contains("src=\"\"").doesNotContain("/api/");
        assertThat(renderer.render("![x][r]\n\n[r]: /api/x")).contains("src=\"\"").doesNotContain("/api/");
        assertThat(renderer.render("![x](data:image/png;base64,AAAA)")).contains("src=\"\"").doesNotContain("data:");
        assertThat(renderer.render("![x](/files/3)")).contains("src=\"/files/3\"");
        assertThat(renderer.render("![x](HTTPS://cdn.example.com/a.png)")).contains("src=\"HTTPS://cdn.example.com/a.png\"");
        assertThat(renderer.render("![x](/files/3/../../api/x)")).doesNotContain("/api/");
    }

    @Test
    void autolinksAndReferenceLinksAreSanitizedToo() {
        assertThat(renderer.render("<javascript:alert(1)>")).contains("href=\"\"").doesNotContainIgnoringCase("href=\"javascript");
        assertThat(renderer.render("[r]\n\n[r]: javascript:alert(1)")).doesNotContainIgnoringCase("javascript:").contains("href=\"\"");
    }

    @Test
    void relativeLinksStayLinks() {
        assertThat(renderer.render("[상품](/products/1)")).contains("href=\"/products/1\"");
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

    /** CommonMark만으로는 닫는 **가 문장 부호 뒤에 있고 바로 한글이 이어지면 강조가 되지 않는다. */
    @Test
    void koreanTextRightAfterEmphasisEndingInPunctuationStillGetsEmphasis() {
        assertThat(renderer.render("매출이 **40%**에서 50%로 늘었습니다")).isEqualTo("<p>매출이 <strong>40%</strong>에서 50%로 늘었습니다</p>\n");
        assertThat(renderer.render("이건**\"인용\"**입니다")).isEqualTo("<p>이건<strong>&quot;인용&quot;</strong>입니다</p>\n");
        assertThat(renderer.render("*\"강조\"*이다")).isEqualTo("<p><em>&quot;강조&quot;</em>이다</p>\n");
        assertThat(renderer.render("**(필수)**항목과 **v2.3.1**에서")).isEqualTo("<p><strong>(필수)</strong>항목과 <strong>v2.3.1</strong>에서</p>\n");
        assertThat(renderer.render("日本**「語」**です")).isEqualTo("<p>日本<strong>「語」</strong>です</p>\n");
    }

    @Test
    void emphasisThatAlreadyWorkedAndLiteralAsterisksAreUnchanged() {
        assertThat(renderer.render("**굵게**입니다")).isEqualTo("<p><strong>굵게</strong>입니다</p>\n");
        assertThat(renderer.render("2**10 and 3**4")).isEqualTo("<p>2<strong>10 and 3</strong>4</p>\n");
        assertThat(renderer.render("**a** \"**b**\"")).isEqualTo("<p><strong>a</strong> &quot;<strong>b</strong>&quot;</p>\n");
        assertThat(renderer.render("함수(*args, **kwargs)를 씁니다")).isEqualTo("<p>함수(*args, **kwargs)를 씁니다</p>\n");
        assertThat(renderer.render("별표(*)를 누르세요")).isEqualTo("<p>별표(*)를 누르세요</p>\n");
    }

    /** 이스케이프한 별표는 글자 그대로, 코드 안은 원문 그대로다. 넣었던 폭 없는 공백은 결과 어디에도 남지 않는다. */
    @Test
    void escapedAsterisksAndCodeStayExactlyAsWritten() {
        assertThat(renderer.render("\\*\\*40%\\*\\*에서")).isEqualTo("<p>**40%**에서</p>\n");
        assertThat(renderer.render("`**40%**에서`")).isEqualTo("<p><code>**40%**에서</code></p>\n");
        assertThat(renderer.render("```\n합계 **40%**에서\n```")).isEqualTo("<pre><code>합계 **40%**에서\n</code></pre>\n");
        assertThat(renderer.render("**40%**에서 `a%**b`와 **\"c\"**다")).doesNotContain("\u200B");
    }

    /** 강조가 닫히게 된 뒤에도 그 안의 HTML, 위험한 링크와 이미지는 그대로 무력하다. */
    @ParameterizedTest
    @ValueSource(strings = {
            "**<script>alert(1)</script>**에서",
            "**<img src=x onerror=alert(1)>%**에서",
            "**[링크](javascript:alert(1))**에서",
            "**[링크](data:text/html;base64,PHNjcmlwdD4=)**에서",
            "**![x](/api/products/1/versions/2/download)**에서",
            "**<javascript:alert(1)>**에서",
            "**\"><svg onload=alert(1)>**에서"})
    void dangerousInputInsideKoreanEmphasisStaysHarmless(String markdown) {
        String html = renderer.render(markdown);
        assertThat(html).contains("<strong>").doesNotContain("<script", "<img src=\"x\"", "<svg", "\u200B", "/api/")
                .doesNotContainIgnoringCase("href=\"javascript", "href=\"data:");
    }
}
````

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*MarkdownRendererTest'`

Expected: FAIL. 23개 중 8개가 실패한다. `koreanTextRightAfterEmphasisEndingInPunctuationStillGetsEmphasis`는 `expected: "<p>매출이 <strong>40%</strong>에서 50%로 늘었습니다</p>…" but was: "<p>매출이 **40%**에서 50%로 늘었습니다</p>…"`, `dangerousInputInsideKoreanEmphasisStaysHarmless`의 7개는 `to contain: "<strong>"`로 실패한다. 나머지(기존 13개와 바뀌지 않아야 하는 두 테스트)는 통과한다.

- [ ] **Step 3: 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/markdown/MarkdownRenderer.java`**

```java
package kr.ac.mjc.codemarket.common.markdown;

import java.util.List;
import java.util.regex.Pattern;
import org.commonmark.node.Link;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.DefaultUrlSanitizer;
import org.commonmark.renderer.html.HtmlRenderer;
import org.commonmark.renderer.html.UrlSanitizer;
import org.springframework.stereotype.Component;

/**
 * 상품 설명, 이슈 본문, 판매자 소개의 마크다운을 HTML로 바꾸는 유일한 곳(스펙 7.12).
 * 원본 HTML은 이스케이프하고, 링크 주소는 http, https, mailto만 남긴다(javascript:, data: 제거).
 * 이미지 주소는 http(s)와 업로드 파일(/files/{id})만 남긴다. 상대 주소의 /api/ 이미지를 읽는 것만으로 다운로드가 일어나 구매가 확정되는 것을 막는다.
 * 템플릿의 th:utext는 이 클래스의 결과에만 쓴다.
 * <p>
 * 한국어 강조: CommonMark는 "**40%**에서"처럼 닫는 **가 문장 부호 뒤에 있고 바로 한글이 이어지면 강조로 보지 않는다(조사를 띄어 쓰지 않는
 * 한국어에서 흔하다). 그래서 파싱 전에 문장 부호와 한글·한자·가나 사이에 놓인 * 묶음 옆에만 폭 없는 공백(U+200B)을 넣어 강조가 닫히게 하고,
 * 그린 HTML에서 U+200B를 모두 지운다. 넣는 것은 그 글자 하나뿐이라 HTML 이스케이프와 주소 검사는 그대로이고, 코드 안에 들어간 것도
 * 지울 때 사라져 원문과 같아진다. 백슬래시로 이스케이프한 \*는 건드리지 않는다.
 */
@Component
public class MarkdownRenderer {

    /** 파싱 전에 넣고 그린 뒤에 지우는 폭 없는 공백. CommonMark는 이 글자를 공백도 문장 부호도 아닌 보통 글자로 본다. */
    private static final char JOINER = '\u200B';

    private final Parser parser = Parser.builder().build();

    private final HtmlRenderer renderer = HtmlRenderer.builder()
            .escapeHtml(true)
            .sanitizeUrls(true)
            .urlSanitizer(new ImageRestrictingSanitizer(new DefaultUrlSanitizer(List.of("http", "https", "mailto"))))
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
        return renderer.render(parser.parse(joinCjkEmphasis(markdown))).replace(String.valueOf(JOINER), "");
    }

    /**
     * 별표(*) 묶음의 앞이 문장 부호이고 뒤가 한글·한자·가나면 묶음 앞에, 앞이 한글·한자·가나이고 뒤가 문장 부호면 묶음 뒤에 JOINER를 넣는다.
     * 그러면 CommonMark가 그 묶음을 강조를 닫는(앞의 경우) 또는 여는(뒤의 경우) 쪽으로도 쓸 수 있다. 다른 글자 사이의 *는 그대로 둔다.
     */
    private static String joinCjkEmphasis(String markdown) {
        if (markdown.indexOf('*') < 0) {
            return markdown;
        }
        StringBuilder out = new StringBuilder(markdown.length() + 16);
        int i = 0;
        while (i < markdown.length()) {
            if (markdown.charAt(i) != '*') {
                out.append(markdown.charAt(i));
                i++;
                continue;
            }
            int end = i;
            while (end < markdown.length() && markdown.charAt(end) == '*') {
                end++;
            }
            boolean escaped = i > 0 && markdown.charAt(i - 1) == '\\';
            int before = i > 0 ? markdown.codePointBefore(i) : -1;
            int after = end < markdown.length() ? markdown.codePointAt(end) : -1;
            boolean candidate = !escaped && before >= 0 && after >= 0;
            if (candidate && isPunctuation(before) && isCjk(after)) {
                out.append(JOINER);
            }
            out.append(markdown, i, end);
            if (candidate && isCjk(before) && isPunctuation(after)) {
                out.append(JOINER);
            }
            i = end;
        }
        return out.toString();
    }

    /** CommonMark의 문장 부호: 유니코드 P(문장 부호)와 S(기호) 분류. */
    private static boolean isPunctuation(int codePoint) {
        return switch (Character.getType(codePoint)) {
            case Character.CONNECTOR_PUNCTUATION, Character.DASH_PUNCTUATION, Character.START_PUNCTUATION, Character.END_PUNCTUATION,
                 Character.INITIAL_QUOTE_PUNCTUATION, Character.FINAL_QUOTE_PUNCTUATION, Character.OTHER_PUNCTUATION,
                 Character.MATH_SYMBOL, Character.CURRENCY_SYMBOL, Character.MODIFIER_SYMBOL, Character.OTHER_SYMBOL -> true;
            default -> false;
        };
    }

    private static boolean isCjk(int codePoint) {
        Character.UnicodeScript script = Character.UnicodeScript.of(codePoint);
        return script == Character.UnicodeScript.HANGUL || script == Character.UnicodeScript.HAN
                || script == Character.UnicodeScript.HIRAGANA || script == Character.UnicodeScript.KATAKANA;
    }

    private static final class ImageRestrictingSanitizer implements UrlSanitizer {

        private static final Pattern ALLOWED_IMAGE = Pattern.compile("(?i)https?://\\S+|/files/\\d+");

        private final UrlSanitizer delegate;

        ImageRestrictingSanitizer(UrlSanitizer delegate) {
            this.delegate = delegate;
        }

        @Override
        public String sanitizeLinkUrl(String url) {
            return delegate.sanitizeLinkUrl(url);
        }

        @Override
        public String sanitizeImageUrl(String url) {
            String sanitized = delegate.sanitizeImageUrl(url);
            return ALLOWED_IMAGE.matcher(sanitized).matches() ? sanitized : "";
        }
    }
}
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*MarkdownRendererTest' --tests '*ContractTermsTest' --tests '*CreatorPageTest' --tests '*ProductPageTest'`

Expected: `BUILD SUCCESSFUL`, 42개 통과(계약서 이스케이프와 마크다운을 그리는 화면은 그대로다)

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 748개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "fix: 문장 부호 뒤에 한글이 바로 붙은 마크다운 강조도 굵게 그린다"
```

---

### Task 5: 제작자 화면: O01 목록 상한, 포트폴리오 주소 검사, 홈 카드의 이슈 응답률

- O01 판매 상품은 판매량 순 20개만 읽는다. 탭의 수는 공개 상품 전체 수(`countBySellerIdAndStatus`), 평균 별점은 집계 쿼리(`ratingTotals`)로 공개 상품 전부를 센다. 20개를 넘으면 목록 아래에 "판매량 순으로 20개만 보입니다." 와 "마켓에서 더 찾아보기 →"(`/market`)를 보인다. 외주 이력은 이미 최근 20건이고 탭의 수는 전체라, 넘치면 "최근 20건만 보입니다."를 보인다. `CreatorProfile`에 `productCount`를 더한다.
- U01 설정의 포트폴리오 주소: `SellerProfileRequest`가 앞뒤 공백을 지우고 빈 값은 null로 받으며, 값이 있으면 `(?i)https?://\S+`여야 한다(아니면 400 "포트폴리오 주소는 http:// 또는 https://로 시작하는 주소로 써 주세요."). 판매자 등록(POST)과 수정(PATCH)이 같은 DTO를 쓴다. 입력칸은 `type="url"`.
- 홈 "외주 가능한 인기 제작자" 카드: `IssueStatsService.responseRates(sellerIds)`가 판매자별로 묶은 쿼리 한 번으로 72시간 응답률을 센다(`forSeller`의 answered·eligible과 같은 정의, 버림). 집계할 이슈가 없는 판매자는 값이 없고 카드에도 나오지 않는다. `HomeController`가 모델 `sellerResponseRates`로 넘긴다.

**Files:**
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/repository/ProductRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/dto/CreatorProfile.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/service/CreatorProfileService.java`
- Modify: `codemarket/src/main/resources/templates/user/creator.html`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/dto/MeRequests.java`
- Modify: `codemarket/src/main/resources/templates/user/mypage.html`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/repository/IssueRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/service/IssueStatsService.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/web/HomeController.java`
- Modify: `codemarket/src/main/resources/templates/home/index.html`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/user/CreatorProfileLimitsTest.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/user/SellerPortfolioUrlTest.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/HomeCreatorResponseRateTest.java`

**Interfaces:**
- Consumes: `IssueStatsService.forSeller(long) → IssueStats`(비교용), `TestIssues.buyer/pay/open`, `IssueService.comment(long, long, boolean, String)`
- Produces: `ProductRepository.findTop20BySellerIdAndStatusOrderBySalesCountDescIdDesc(Long, ProductStatus) → List<Product>`(이전의 `findBySellerIdAndStatusOrderBySalesCountDescIdDesc`는 없앤다), `ProductRepository.ratingTotals(Long, ProductStatus) → RatingTotals(getRatingCount(), getRatingSum())`, `CreatorProfile.productCount()`(16번째 성분, `products` 다음), `IssueRepository.sellerResponseNumbers(Collection<Long>, long, LocalDateTime) → List<SellerResponseNumbers>`, `IssueStatsService.responseRates(Collection<Long>) → Map<Long, Integer>`, 모델 값 `sellerResponseRates`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/user/CreatorProfileLimitsTest.java`**

```java
package kr.ac.mjc.codemarket.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import kr.ac.mjc.codemarket.market.dto.ProductCard;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.model.Quote;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteMilestone;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.QuoteRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.dto.CreatorProfile;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;

/** O01은 판매 상품을 판매량 순 20개, 외주 이력을 최근 20건까지만 싣는다. 탭의 수와 평균 별점은 전체로 세고, 잘린 것은 화면에 알린다. */
class CreatorProfileLimitsTest extends IntegrationTestBase {

    @Autowired
    private OutsourcingRequestRepository requests;
    @Autowired
    private ChatRoomRepository rooms;
    @Autowired
    private QuoteRepository quotes;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private TransactionTemplate tx;

    private User seller;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
    }

    private MvcResult open() throws Exception {
        return mvc.perform(get("/creators/" + seller.getId())).andExpect(status().isOk()).andReturn();
    }

    private static CreatorProfile profile(MvcResult result) {
        return (CreatorProfile) result.getModelAndView().getModel().get("creator");
    }

    private static String html(MvcResult result) throws Exception {
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    /** 판매 수가 index만큼인 공개 상품. */
    private void product(int index, BigDecimal rating, int reviews) {
        testProducts.published(seller, ProductType.SOURCE, ProductCategory.UTILITY, "상품 " + index, 10_000, p -> {
            for (int i = 0; i < index; i++) {
                p.increaseSales();
            }
            if (reviews > 0) {
                p.updateRating(rating, reviews);
            }
        });
    }

    /** 의뢰인과 count건의 외주를 끝낸다(한 단계짜리 계약을 결제하고 바로 승인). */
    private void completedContracts(int count) {
        User client = testUsers.create("client@example.com", "김민준");
        tx.executeWithoutResult(status -> {
            for (int i = 0; i < count; i++) {
                LocalDateTime now = LocalDateTime.now(clock).plusMinutes(i);
                OutsourcingRequest request = requests.save(new OutsourcingRequest(client, seller, "프로젝트 " + i, "요구사항", Platform.WEB,
                        null, null, null, null));
                ChatRoom room = rooms.save(new ChatRoom(client, seller, request));
                Quote quote = quotes.save(new Quote(room, seller, 1_000_000, "[]", 1, "결과물"));
                quote.accept();
                Contract contract = contracts.save(Contract.fromQuote(quote, room, request.getTitle(), "약관",
                        List.of(new QuoteMilestone("전체", "설명", 1_000_000, LocalDate.now(clock)))));
                contract.agree(client.getId(), now);
                contract.agree(seller.getId(), now);
                contract.markPaid(new BigDecimal("0.10"), now);
                Milestone milestone = contract.getMilestones().getFirst();
                milestone.deliver(now);
                contract.approveMilestone(milestone, false, now);
            }
        });
    }

    @Test
    void onlyTheTwentyBestSellersAppearWhileTheCountAndRatingCoverEveryProduct() throws Exception {
        product(0, new BigDecimal("1.0"), 10);
        for (int i = 1; i < 20; i++) {
            product(i, null, 0);
        }
        product(20, new BigDecimal("5.0"), 10);

        MvcResult result = open();

        CreatorProfile profile = profile(result);
        assertThat(profile.products()).hasSize(20).extracting(ProductCard::title).startsWith("상품 20").doesNotContain("상품 0");
        assertThat(profile.productCount()).isEqualTo(21);
        assertThat(profile.ratingCount()).isEqualTo(20);
        assertThat(profile.ratingAvg()).isEqualByComparingTo("3.0");
        assertThat(html(result)).contains("판매 상품 <span class=\"count\">21</span>", "판매량 순으로 20개만 보입니다.", "href=\"/market\"");
    }

    @Test
    void theHistoryShowsTheLatestTwentyAndSaysSo() throws Exception {
        completedContracts(21);

        MvcResult result = open();

        CreatorProfile profile = profile(result);
        assertThat(profile.history()).hasSize(20);
        assertThat(profile.completedCount()).isEqualTo(21);
        assertThat(html(result)).contains("외주 이력 <span class=\"count\">21</span>", "최근 20건만 보입니다.");
    }

    @Test
    void aSmallShopShowsEverythingWithoutNotes() throws Exception {
        product(1, new BigDecimal("4.0"), 2);
        completedContracts(1);

        MvcResult result = open();

        assertThat(profile(result).products()).hasSize(1);
        assertThat(profile(result).productCount()).isEqualTo(1);
        assertThat(html(result)).contains("판매 상품 <span class=\"count\">1</span>").doesNotContain("개만 보입니다.", "건만 보입니다.");
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/user/SellerPortfolioUrlTest.java`**

```java
package kr.ac.mjc.codemarket.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** U01 설정의 포트폴리오 주소는 비우거나 http(s) 주소만 저장한다. O01은 http(s) 주소만 링크로 그리므로, 잘못 쓰면 저장할 때 알려 준다. */
class SellerPortfolioUrlTest extends IntegrationTestBase {

    @Autowired
    private SellerProfileRepository sellers;

    private Map<String, Object> sellerRequest(String portfolioUrl) {
        Map<String, Object> body = new HashMap<>();
        body.put("sellerType", "INDIVIDUAL");
        body.put("headline", "업무 자동화 전문");
        body.put("bio", "데스크톱 앱을 만듭니다.");
        body.put("portfolioUrl", portfolioUrl);
        body.put("outsourcingAvailable", true);
        body.put("techStack", List.of("Python"));
        return body;
    }

    private ResultActions update(User seller, String portfolioUrl) throws Exception {
        return mvc.perform(patch("/api/me/seller-profile").with(user(testUsers.principal(seller))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(sellerRequest(portfolioUrl))));
    }

    private String storedUrl(User seller) {
        return sellers.findByUserId(seller.getId()).orElseThrow().getPortfolioUrl();
    }

    @ParameterizedTest
    @ValueSource(strings = {"javascript:alert(document.cookie)", "github.com/jihun", "https://", "ftp://example.com/a", "https://exa mple.com"})
    void anAddressThatIsNotAWebLinkIsRefusedWhenSaving(String portfolioUrl) throws Exception {
        User seller = testUsers.createSeller("seller@example.com", "박지훈");

        update(seller, portfolioUrl)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("포트폴리오 주소는 http:// 또는 https://로 시작하는 주소로 써 주세요."));
        assertThat(storedUrl(seller)).isNull();
    }

    @Test
    void registeringAsASellerChecksTheAddressToo() throws Exception {
        User member = testUsers.create("member@example.com", "김민준");

        mvc.perform(post("/api/me/seller-profile").with(user(testUsers.principal(member))).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json(sellerRequest("javascript:alert(1)"))))
                .andExpect(status().isBadRequest());
        assertThat(sellers.existsByUserId(member.getId())).isFalse();
    }

    @Test
    void aWebAddressIsStoredTrimmedAndABlankOneClearsIt() throws Exception {
        User seller = testUsers.createSeller("seller@example.com", "박지훈");

        update(seller, "  HTTPS://github.com/jihun  ").andExpect(status().isOk());
        assertThat(storedUrl(seller)).isEqualTo("HTTPS://github.com/jihun");

        update(seller, "   ").andExpect(status().isOk());
        assertThat(storedUrl(seller)).isNull();
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/common/web/HomeCreatorResponseRateTest.java`**

```java
package kr.ac.mjc.codemarket.common.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.issue.service.IssueService;
import kr.ac.mjc.codemarket.issue.service.IssueStatsService;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

/** 홈의 "외주 가능한 인기 제작자" 카드에 이슈 응답률을 보인다. 여러 명을 쿼리 한 번으로 세고, 값은 O01(IssueStatsService.forSeller)과 같다. */
class HomeCreatorResponseRateTest extends IntegrationTestBase {

    @Autowired
    private IssueService issueService;
    @Autowired
    private IssueStatsService issueStats;

    @Test
    void creatorCardsShowTheSameResponseRateAsTheProfile() throws Exception {
        User answering = testUsers.createSeller("answering@example.com", "응답판매자");
        User silent = testUsers.createSeller("silent@example.com", "조용한판매자");
        User fresh = testUsers.createSeller("fresh@example.com", "새판매자");
        Product answeringProduct = testProducts.published(answering, "빠른 답변 상품", 10_000);
        Product silentProduct = testProducts.published(silent, "느린 답변 상품", 10_000);
        User buyer = testIssues.buyer(answeringProduct, "buyer@example.com", "김민준");
        testIssues.pay(silentProduct, buyer);
        long answered = testIssues.open(answeringProduct, buyer, IssueType.BUG, "답한 이슈");
        issueService.comment(answered, answering.getId(), false, "확인했습니다.");
        testIssues.open(silentProduct, buyer, IssueType.QUESTION, "답이 없는 이슈");
        clock.advance(Duration.ofHours(73));

        MvcResult result = mvc.perform(get("/")).andExpect(status().isOk()).andReturn();

        @SuppressWarnings("unchecked")
        Map<Long, Integer> rates = (Map<Long, Integer>) result.getModelAndView().getModel().get("sellerResponseRates");
        assertThat(rates).containsEntry(answering.getId(), 100).containsEntry(silent.getId(), 0).doesNotContainKey(fresh.getId());
        assertThat(rates.get(answering.getId())).isEqualTo(issueStats.forSeller(answering.getId()).responseRate());
        assertThat(rates.get(silent.getId())).isEqualTo(issueStats.forSeller(silent.getId()).responseRate());
        assertThat(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("이슈 응답 <b>100%</b>", "이슈 응답 <b>0%</b>", "새판매자");
    }

    @Test
    void noSellersMeansNoQueryInput() {
        assertThat(issueStats.responseRates(List.of())).isEmpty();
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*CreatorProfileLimitsTest' --tests '*SellerPortfolioUrlTest' --tests '*HomeCreatorResponseRateTest'`

Expected: FAIL. 컴파일 오류. `CreatorProfileLimitsTest`에서 `cannot find symbol` `method productCount()`, `HomeCreatorResponseRateTest`에서 `cannot find symbol` `method responseRates(List<Object>)`가 난다.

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

    /** 판매자 상품들의 리뷰 수 합과 (평점 × 리뷰 수) 합. 리뷰 수로 가중한 평균 평점을 낸다. */
    interface RatingTotals {
        Number getRatingCount();

        Number getRatingSum();
    }

    List<Product> findBySellerIdAndStatusIn(Long sellerId, Collection<ProductStatus> statuses);

    long countBySellerIdAndStatus(Long sellerId, ProductStatus status);

    /** 제작자 프로필(O01)의 판매 상품: 그 판매자의 공개 상품을 판매 수 순으로 20개까지. 전체 수는 countBySellerIdAndStatus로 센다. */
    List<Product> findTop20BySellerIdAndStatusOrderBySalesCountDescIdDesc(Long sellerId, ProductStatus status);

    /** 제작자 프로필(O01)의 평균 별점 재료. 화면에 보이는 20개가 아니라 그 상태의 상품 전부를 센다. */
    @Query("""
            select coalesce(sum(p.ratingCount), 0) as ratingCount, coalesce(sum(p.ratingAvg * p.ratingCount), 0) as ratingSum
            from Product p where p.seller.id = :sellerId and p.status = :status
            """)
    RatingTotals ratingTotals(@Param("sellerId") Long sellerId, @Param("status") ProductStatus status);

    /** 상품 상세의 "함께 보면 좋은 상품": 같은 카테고리의 다른 공개 상품을 판매 수 순으로. */
    List<Product> findTop4ByStatusAndCategoryAndIdNotOrderBySalesCountDescIdDesc(ProductStatus status, ProductCategory category, Long id);

    /**
     * AI 견적의 추천 상품(스펙 7.4): 공개 상품 중 카테고리가 같거나 기술 태그가 하나라도 겹치는 것을 평점순으로.
     * 태그 비교는 컬럼 정렬 규칙(utf8mb4_0900_ai_ci)을 따라 대소문자를 가리지 않는다. 탈퇴한 판매자의 상품은 숨김이 되지만,
     * 판매자 상태도 함께 본다. tags가 비어 있으면 카테고리로만 고른다.
     */
    @Query("""
            select distinct p from Product p left join p.techStack t
            where p.status = kr.ac.mjc.codemarket.market.model.ProductStatus.PUBLISHED
              and p.seller.status = kr.ac.mjc.codemarket.user.model.UserStatus.ACTIVE
              and (p.category = :category or t in :tags)
            order by p.ratingAvg desc, p.ratingCount desc, p.id desc
            """)
    List<Product> findRecommended(@Param("category") ProductCategory category, @Param("tags") Collection<String> tags, Pageable pageable);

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

    /**
     * 환불하면 판매 수를 1 줄인다. 0 밑으로 내려가지 않는다. version도 올려, 환불 전에 상품을 읽어 둔 요청이
     * 나중에 엔티티를 저장하며 옛 판매 수를 덮어쓰지 못하게 한다(낙관적 잠금으로 실패한다).
     */
    @Modifying
    @Query("update Product p set p.salesCount = p.salesCount - 1, p.version = p.version + 1 where p.id = :id and p.salesCount > 0")
    int decreaseSales(@Param("id") long id);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/dto/CreatorProfile.java`**

```java
package kr.ac.mjc.codemarket.user.dto;

import java.math.BigDecimal;
import java.util.List;
import kr.ac.mjc.codemarket.issue.dto.IssueStats;
import kr.ac.mjc.codemarket.market.dto.ProductCard;

/**
 * 제작자 프로필(O01). bioHtml은 MarkdownRenderer의 결과라 th:utext로 그린다. portfolioUrl은 http(s) 주소일 때만 값이 있다.
 * ratingAvg는 공개 상품의 평점을 리뷰 수로 가중 평균한 값이고 리뷰가 없으면 null이다. history는 끝난 외주로,
 * 의뢰인의 프로젝트 이름은 싣지 않는다. own은 보는 사람이 이 제작자 본인인지다.
 * products는 판매량 순 20개까지이고 productCount는 공개 상품 전체 수다. history는 최근 20건까지이고 completedCount는 끝난 외주 전체 수다.
 */
public record CreatorProfile(long userId, String nickname, String initial, String avatarUrl, String headline, String sellerTypeLabel,
        boolean outsourcingAvailable, String joinedMonth, String priceRange, List<String> techStack, String bioHtml, String portfolioUrl,
        BigDecimal ratingAvg, int ratingCount, List<ProductCard> products, long productCount, long completedCount, long inProgressCount,
        List<History> history, IssueStats issueStats, boolean own) {

    /** title은 "모바일 앱 외주"처럼 분야만, meta는 "4주 · 300만원대 · 2026.09 완료"다. */
    public record History(String title, String meta) {
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/service/CreatorProfileService.java`**

```java
package kr.ac.mjc.codemarket.user.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.regex.Pattern;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.markdown.MarkdownRenderer;
import kr.ac.mjc.codemarket.issue.service.IssueStatsService;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository.RatingTotals;
import kr.ac.mjc.codemarket.market.service.MarketQueryService;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.user.dto.CreatorProfile;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.SellerType;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 제작자 프로필(O01). 누구나 본다. 판매자가 아니거나 탈퇴한 회원은 제작자로 보이지 않도록 404다(스펙 6.4).
 * 외주 이력에는 의뢰인이 쓴 프로젝트 이름을 싣지 않고 분야, 기간, 금액대, 완료 시기만 보인다.
 * 판매 상품은 판매량 순 20개, 외주 이력은 최근 20건까지만 싣는다. 탭의 수와 평균 별점은 전체로 센다.
 */
@Service
public class CreatorProfileService {

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyy.MM");
    private static final Pattern WEB_URL = Pattern.compile("(?i)https?://\\S+");

    private final SellerProfileRepository sellers;
    private final ProductRepository products;
    private final MarketQueryService market;
    private final ContractRepository contracts;
    private final IssueStatsService issueStats;
    private final MarkdownRenderer markdown;

    public CreatorProfileService(SellerProfileRepository sellers, ProductRepository products, MarketQueryService market,
            ContractRepository contracts, IssueStatsService issueStats, MarkdownRenderer markdown) {
        this.sellers = sellers;
        this.products = products;
        this.market = market;
        this.contracts = contracts;
        this.issueStats = issueStats;
        this.markdown = markdown;
    }

    @Transactional(readOnly = true)
    public CreatorProfile profile(long userId, Long viewerId) {
        SellerProfile profile = sellers.findByUserId(userId)
                .filter(p -> p.getUser().isActive())
                .orElseThrow(() -> BusinessException.notFound("제작자를 찾을 수 없습니다."));
        User user = profile.getUser();
        List<Product> published = products.findTop20BySellerIdAndStatusOrderBySalesCountDescIdDesc(userId, ProductStatus.PUBLISHED);
        RatingTotals totals = products.ratingTotals(userId, ProductStatus.PUBLISHED);
        int ratingCount = totals.getRatingCount().intValue();
        BigDecimal ratingAvg = ratingCount == 0 ? null
                : new BigDecimal(totals.getRatingSum().toString()).divide(BigDecimal.valueOf(ratingCount), 1, RoundingMode.HALF_UP);
        List<CreatorProfile.History> history = contracts.findTop20BySellerIdAndStatusOrderByCompletedAtDesc(userId, ContractStatus.COMPLETED)
                .stream().map(CreatorProfileService::history).toList();

        return new CreatorProfile(userId, user.getNickname(), SellerCard.initialOf(user.getNickname()),
                user.getAvatarFile() == null ? null : "/files/" + user.getAvatarFile().getId(), profile.getHeadline(),
                profile.getSellerType() == SellerType.BUSINESS ? "사업자 판매자" : "개인 판매자", profile.isOutsourcingAvailable(),
                user.getCreatedAt().format(MONTH), priceRange(profile.getPriceMin(), profile.getPriceMax()), List.copyOf(profile.getTechStack()),
                markdown.render(profile.getBio()), safeUrl(profile.getPortfolioUrl()), ratingAvg, ratingCount, market.cards(published),
                products.countBySellerIdAndStatus(userId, ProductStatus.PUBLISHED),
                contracts.countBySellerIdAndStatus(userId, ContractStatus.COMPLETED),
                contracts.countBySellerIdAndStatus(userId, ContractStatus.IN_PROGRESS), history, issueStats.forSeller(userId),
                viewerId != null && viewerId == userId);
    }

    private static CreatorProfile.History history(Contract contract) {
        Platform platform = contract.getRequest() == null ? Platform.OTHER : contract.getRequest().getPlatform();
        long days = Duration.between(contract.getPaidAt(), contract.getCompletedAt()).toDays();
        long weeks = Math.max(1, (days + 6) / 7);
        return new CreatorProfile.History(platformLabel(platform) + " 외주",
                weeks + "주 · " + amountBand(contract.getTotal()) + " · " + contract.getCompletedAt().format(MONTH) + " 완료");
    }

    static String platformLabel(Platform platform) {
        return switch (platform) {
            case WEB -> "웹";
            case MOBILE -> "모바일 앱";
            case PC -> "PC 프로그램";
            case OTHER -> "기타";
        };
    }

    /** 3,800,000원은 "300만원대"다. 금액을 그대로 드러내지 않는다. */
    static String amountBand(long total) {
        long millions = total / 1_000_000;
        return millions == 0 ? "100만원 미만" : "%,d만원대".formatted(millions * 100);
    }

    static String priceRange(Long min, Long max) {
        if (min == null && max == null) {
            return "협의";
        }
        if (max == null) {
            return "₩%,d 이상".formatted(min);
        }
        if (min == null) {
            return "₩%,d 이하".formatted(max);
        }
        return "₩%,d ~ ₩%,d".formatted(min, max);
    }

    /** 포트폴리오 주소는 회원이 쓴 값이다. javascript: 같은 주소가 링크가 되지 않도록 http(s)만 남긴다. */
    static String safeUrl(String url) {
        return url != null && WEB_URL.matcher(url.strip()).matches() ? url.strip() : null;
    }
}
```

**`codemarket/src/main/resources/templates/user/creator.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head(${creator.nickname} + ' — 제작자 프로필', null)}"></head>
<body>
<header th:replace="~{layout/fragments :: gnb('creators')}"></header>

<main class="container page" th:with="c=${creator}, s=${creator.issueStats}">
  <section class="card card-pad mb-24">
    <div class="row-between wrap" style="align-items:flex-start;gap:20px">
      <div class="row" style="gap:20px;align-items:flex-start;min-width:0">
        <img th:if="${c.avatarUrl != null}" th:src="@{${c.avatarUrl}}" alt="" class="avatar avatar-lg" style="object-fit:cover">
        <span th:if="${c.avatarUrl == null}" class="avatar avatar-lg" th:text="${c.initial}" aria-hidden="true">박</span>
        <div style="min-width:0">
          <h1 class="page-title" th:text="${c.nickname}">박지훈</h1>
          <p class="muted mb-8" style="overflow-wrap:anywhere" th:text="${c.headline}">업무 자동화 · 데스크톱 앱 개발 8년</p>
          <div class="row wrap">
            <span class="badge badge-gray" th:text="${c.sellerTypeLabel}">개인 판매자</span>
            <span th:if="${c.outsourcingAvailable}" class="badge badge-success">● 외주 가능</span>
            <span th:unless="${c.outsourcingAvailable}" class="badge badge-gray">외주 받지 않음</span>
            <span class="small subtle" th:text="'가입 ' + ${c.joinedMonth}">가입 2023.03</span>
          </div>
        </div>
      </div>
      <div class="row wrap" th:if="${c.own}">
        <a th:href="@{/me#settings}" class="btn btn-outline">프로필 수정</a>
      </div>
      <div class="row wrap" th:unless="${c.own}">
        <button type="button" class="btn btn-outline" data-inquiry th:data-seller-id="${c.userId}">💬 문의하기</button>
        <a th:if="${c.outsourcingAvailable}" th:href="@{/outsourcing/new(sellerId=${c.userId})}" class="btn btn-primary btn-lg">외주 요청</a>
      </div>
    </div>
    <div class="divider"></div>
    <div class="grid grid-4">
      <div><div class="stat-label">평균 별점</div>
        <div class="stat-value" th:text="${c.ratingAvg != null} ? '★ ' + ${#numbers.formatDecimal(c.ratingAvg, 1, 1)} : '-'">★ 4.9</div>
        <div class="xs subtle" th:text="${c.ratingCount > 0} ? '리뷰 ' + ${#numbers.formatInteger(c.ratingCount, 1, 'COMMA')} + '개' : '아직 리뷰가 없습니다'">리뷰 412개</div></div>
      <div><div class="stat-label">외주 완료</div>
        <div class="stat-value" th:text="${c.completedCount} + '건'">48건</div>
        <div class="xs subtle" th:text="'진행 중 ' + ${c.inProgressCount} + '건'">진행 중 1건</div></div>
      <div><div class="stat-label">이슈 응답률</div>
        <div class="stat-value" th:text="${s.responseRateLabel}">98%</div>
        <div class="xs subtle">72시간 안의 첫 답변</div></div>
      <div><div class="stat-label">평균 이슈 해결</div>
        <div class="stat-value" th:text="${s.avgResolveLabel}">2.1일</div>
        <div class="xs subtle">최근 90일 기준</div></div>
    </div>
  </section>

  <div class="layout-aside">
    <div data-tabs>
      <div class="tabs" role="tablist">
        <button class="tab active" data-tab="products">판매 상품 <span class="count" th:text="${c.productCount}">4</span></button>
        <button class="tab" data-tab="history">외주 이력 <span class="count" th:text="${c.completedCount}">48</span></button>
        <button class="tab" data-tab="reviews">리뷰 <span class="count" th:text="${c.ratingCount}">412</span></button>
        <button class="tab" data-tab="about">소개</button>
      </div>

      <div class="tab-panel active" data-panel="products">
        <div class="grid grid-2" th:if="${!#lists.isEmpty(c.products)}">
          <th:block th:each="card : ${c.products}"><a th:replace="~{market/fragments :: productCard(${card})}"></a></th:block>
        </div>
        <p class="card card-pad muted" th:if="${#lists.isEmpty(c.products)}">지금 판매 중인 상품이 없습니다.</p>
        <p class="xs subtle mt-8" th:if="${c.productCount > #lists.size(c.products)}">
          <span th:text="'판매량 순으로 ' + ${#lists.size(c.products)} + '개만 보입니다.'">판매량 순으로 20개만 보입니다.</span>
          <a th:href="@{/market}" class="bold">마켓에서 더 찾아보기 →</a></p>
      </div>

      <div class="tab-panel" data-panel="history">
        <div class="card" th:if="${!#lists.isEmpty(c.history)}">
          <div class="list-item" th:each="h : ${c.history}">
            <div style="flex:1">
              <div class="row-between"><b th:text="${h.title}">모바일 앱 외주</b><span class="badge badge-success">완료</span></div>
              <div class="small muted mt-8" th:text="${h.meta}">4주 · 300만원대 · 2026.09 완료</div>
            </div>
          </div>
        </div>
        <p class="card card-pad muted" th:if="${#lists.isEmpty(c.history)}">아직 끝낸 외주가 없습니다.</p>
        <p class="xs subtle mt-8" th:if="${c.completedCount > #lists.size(c.history)}" th:text="'최근 ' + ${#lists.size(c.history)} + '건만 보입니다.'">최근 20건만 보입니다.</p>
        <p class="xs subtle mt-8">의뢰인의 프로젝트 이름은 보이지 않고 분야, 기간, 금액대, 완료 시기만 보입니다.</p>
      </div>

      <!-- 리뷰 탭은 팀원 1의 review.js가 채운다. 파일이나 API가 없어도 화면은 깨지지 않는다. -->
      <div class="tab-panel" data-panel="reviews">
        <div id="reviews" th:attr="data-seller-id=${c.userId}"></div>
      </div>

      <div class="tab-panel" data-panel="about">
        <div class="card card-pad prose" th:if="${!#strings.isEmpty(c.bioHtml)}" th:utext="${c.bioHtml}"></div>
        <p class="card card-pad muted" th:if="${#strings.isEmpty(c.bioHtml)}">아직 소개를 쓰지 않았습니다.</p>
      </div>
    </div>

    <aside class="stack sticky">
      <div class="card card-pad">
        <h3 class="bold mb-16" style="font-size:16px">외주 정보</h3>
        <dl class="kv">
          <dt>상태</dt>
          <dd><span th:if="${c.outsourcingAvailable}" class="badge badge-success">● 외주 가능</span>
            <span th:unless="${c.outsourcingAvailable}" class="badge badge-gray">외주 받지 않음</span></dd>
          <dt>희망 단가</dt><dd th:text="${c.priceRange}">₩1,000,000 ~ ₩8,000,000</dd>
          <dt>진행 중</dt><dd th:text="${c.inProgressCount} + '건'">1건</dd>
        </dl>
        <a th:if="${c.outsourcingAvailable and !c.own}" th:href="@{/outsourcing/new(sellerId=${c.userId})}" class="btn btn-primary btn-block mt-16">외주 요청하기</a>
        <p class="xs subtle mt-16">외주 대금은 단계별로 승인된 뒤 제작자에게 정산됩니다.</p>
      </div>
      <div class="card card-pad">
        <h3 class="bold mb-16" style="font-size:16px">기술 스택</h3>
        <div class="row wrap">
          <span class="tag" th:each="t : ${c.techStack}" th:text="${t}">Python</span>
          <span class="small muted" th:if="${#lists.isEmpty(c.techStack)}">적지 않았습니다.</span>
        </div>
      </div>
      <div class="card card-pad">
        <h3 class="bold mb-16" style="font-size:16px">이슈 대응 지표</h3>
        <div class="small row-between mb-8"><span class="muted">응답률 (72시간)</span><b th:text="${s.responseRateLabel}">98%</b></div>
        <div class="progress mb-8" role="presentation"><span th:style="'width:' + ${s.responseRate == null ? 0 : s.responseRate} + '%'" style="width:98%"></span></div>
        <div class="xs subtle mb-16" th:text="'답한 이슈 ' + ${s.answered} + ' / 대상 ' + ${s.eligible}">답한 이슈 49 / 대상 50</div>
        <div class="small row-between"><span class="muted">평균 해결 시간</span><b th:text="${s.avgResolveLabel}">2.1일</b></div>
        <div class="small row-between mt-8"><span class="muted">열린 이슈</span><b th:text="${s.openCount} + '개'">3개</b></div>
      </div>
      <div class="card card-pad small muted" th:if="${c.portfolioUrl != null}">
        <a th:href="${c.portfolioUrl}" target="_blank" rel="nofollow noopener noreferrer" class="row" style="overflow-wrap:anywhere">🔗 <span th:text="${c.portfolioUrl}">github.com/jihoon-park</span></a>
      </div>
    </aside>
  </div>
</main>

<footer th:replace="~{layout/fragments :: footer}"></footer>
<script th:src="@{/js/inquiry.js}"></script>
<script th:src="@{/js/review.js}" defer></script>
</body>
</html>
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/dto/MeRequests.java`**

```java
package kr.ac.mjc.codemarket.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import kr.ac.mjc.codemarket.user.model.SellerType;

public final class MeRequests {

    private MeRequests() {
    }

    public record ProfileRequest(
            @NotBlank(message = "닉네임을 입력해 주세요.") @Size(min = 2, max = 12, message = "닉네임은 2~12자로 입력해 주세요.") String nickname,
            @Size(max = 120, message = "한 줄 소개는 120자까지 쓸 수 있습니다.") String bio,
            Long avatarFileId) {
        public ProfileRequest {
            nickname = nickname == null ? null : nickname.strip();
        }
    }

    public record ChangePasswordRequest(
            @NotBlank(message = "현재 비밀번호를 입력해 주세요.") String currentPassword,
            @NotBlank(message = "새 비밀번호를 입력해 주세요.") String newPassword) {
    }

    /** 포트폴리오 주소는 비우거나 http(s) 주소만 받는다. O01은 http(s) 주소만 링크로 그리므로, 저장할 때 알려 준다. */
    public record SellerProfileRequest(
            @NotNull(message = "판매자 유형을 선택해 주세요.") SellerType sellerType,
            @NotBlank(message = "한 줄 소개를 입력해 주세요.") @Size(max = 60, message = "한 줄 소개는 60자까지 쓸 수 있습니다.") String headline,
            String bio,
            @Size(max = 500, message = "주소가 너무 깁니다.")
            @Pattern(regexp = "(?i)https?://\\S+", message = "포트폴리오 주소는 http:// 또는 https://로 시작하는 주소로 써 주세요.") String portfolioUrl,
            boolean outsourcingAvailable,
            Long priceMin,
            Long priceMax,
            @NotNull(message = "기술 스택을 입력해 주세요.") List<@NotBlank @Size(max = 50) String> techStack) {
        public SellerProfileRequest {
            portfolioUrl = portfolioUrl == null || portfolioUrl.isBlank() ? null : portfolioUrl.strip();
        }
    }

    public record WithdrawRequest(@NotBlank(message = "비밀번호를 입력해 주세요.") String password) {
    }
}
```

**`codemarket/src/main/resources/templates/user/mypage.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head('내 정보', '/css/mypage.css')}"></head>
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
        <a href="#outsourcing">내 외주 <span class="badge badge-gray" th:text="${outsourcing.count()}">2</span></a>
        <a href="#issues">내 이슈 <span class="badge badge-gray" th:text="${#lists.size(myIssues)}">3</span></a>
        <div class="side-title">계정</div>
        <a href="#settings">설정</a>
        <a th:if="${me.sellerForm != null}" th:href="@{/seller/products}">내 상품 관리 →</a>
      </nav>
    </aside>

    <section>
      <h1 class="page-title">내 정보</h1>
      <p class="page-desc">구매한 소프트웨어와 라이선스, 외주, 내가 남긴 이슈, 계정 설정을 한곳에서 관리하세요.</p>
      <div th:if="${param.paid != null}" class="alert alert-success mb-16" role="status">✓ <div>결제를 마쳤습니다. 아래에서 내려받거나 라이선스 키를 확인할 수 있어요.</div></div>

      <div class="tabs" role="tablist">
        <button class="tab active" data-tab="purchases">구매 내역<span class="count" th:text="${#lists.size(purchases)}">3</span></button>
        <button class="tab" data-tab="outsourcing">내 외주<span class="count" th:text="${outsourcing.count()}">2</span></button>
        <button class="tab" data-tab="issues">내 이슈<span class="count" th:text="${#lists.size(myIssues)}">3</span></button>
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
                     th:attr="data-confirm-download=${p.refundable}" th:text="'⬇ 다운로드 v' + ${p.downloadVersion}">⬇ 다운로드</a>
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
                  <a th:href="@{/products/{id}/issues(id=${p.productId})} + '#new'" class="btn btn-ghost btn-sm">이슈 남기기</a>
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

      <div class="tab-panel" data-panel="outsourcing" th:with="o=${outsourcing}">
        <div class="stack" th:if="${!#lists.isEmpty(o.contracts)}">
          <div class="card" th:each="k : ${o.contracts}">
            <div class="card-head">
              <div class="row wrap my-out-title"><span class="badge" th:classappend="${k.statusBadge}" th:text="${k.statusLabel}">진행 중</span>
                <h3 th:text="${k.title}">미용실 예약 관리 앱</h3></div>
              <span th:if="${k.note != null}" class="badge" th:classappend="${k.noteBadge}" th:text="${k.note}">승인 대기 · D-3</span>
            </div>
            <div class="card-body">
              <div class="row-between wrap mb-8 small">
                <span th:text="${k.role} + ' · ' + (${k.role == '의뢰'} ? '제작자 ' : '의뢰인 ') + ${k.counterpart}">의뢰 · 제작자 이서연</span>
                <span class="muted">계약 금액 <b class="price" th:text="'₩' + ${#numbers.formatInteger(k.total, 1, 'COMMA')}">₩3,800,000</b></span>
              </div>
              <div class="row-between small mb-8"><span th:text="'승인한 단계 ' + ${k.approvedCount} + ' / ' + ${k.milestoneCount}">승인한 단계 1 / 4</span>
                <span class="muted" th:text="${k.percent} + '%'">16%</span></div>
              <div class="progress"><span th:style="'width:' + ${k.percent} + '%'"></span></div>
              <div class="row wrap mt-16">
                <a th:href="@{/contracts/{id}(id=${k.id})}" class="btn btn-primary btn-sm">계약 보기</a>
                <a th:href="@{/chat/{id}(id=${k.roomId})}" class="btn btn-outline btn-sm">💬 채팅</a>
              </div>
            </div>
          </div>
        </div>

        <h3 class="my-out-head" th:if="${!#lists.isEmpty(o.requests)}">내가 올린 요청</h3>
        <div class="card" th:if="${!#lists.isEmpty(o.requests)}">
          <a th:each="r : ${o.requests}" th:href="@{/outsourcing/{id}(id=${r.id})}" class="list-item">
            <div class="my-out-body">
              <div class="row wrap mb-8"><span class="badge" th:classappend="${r.statusBadge}" th:text="${r.kind} + ' · ' + ${r.statusLabel}">공개 요청 · 모집 중</span>
                <span class="badge badge-gray" th:text="${r.platform}">웹</span></div>
              <div class="bold my-out-title" th:text="${r.title}">사내 출퇴근 기록 웹앱</div>
              <div class="xs muted mt-8" th:text="${r.createdDate} + ' 등록 · 예산 ' + ${r.budget} + (${r.dueDate != null} ? ' · 희망 마감 ' + ${r.dueDate} : '')">2026-11-01 등록 · 예산 ₩1,500,000 ~ ₩2,500,000</div>
            </div>
            <span th:if="${r.publicRequest}" class="badge badge-primary" th:text="'받은 제안 ' + ${r.proposalCount} + '건'">받은 제안 3건</span>
          </a>
        </div>

        <h3 class="my-out-head" th:if="${!#lists.isEmpty(o.proposals)}">내가 보낸 제안</h3>
        <div class="card" th:if="${!#lists.isEmpty(o.proposals)}">
          <a th:each="p : ${o.proposals}" th:href="@{/outsourcing/{id}(id=${p.requestId})}" class="list-item">
            <div class="my-out-body">
              <div class="bold my-out-title" th:text="${p.requestTitle}">동네 헬스장 회원 출석 앱</div>
              <div class="xs muted mt-8" th:text="${p.date} + ' 제안 · ₩' + ${#numbers.formatInteger(p.price, 1, 'COMMA')}">2026-11-02 제안 · ₩4,500,000</div>
            </div>
            <span class="badge" th:classappend="${p.statusBadge}" th:text="${p.statusLabel}">검토 중</span>
          </a>
        </div>

        <div class="card card-pad" th:if="${o.count() == 0}" style="text-align:center">
          <p class="bold mb-8">아직 외주가 없습니다.</p>
          <p class="small muted">공개 요청을 올려 제안을 받거나, 제작자 프로필에서 바로 외주를 요청해 보세요.</p>
          <div class="row mt-16" style="justify-content:center">
            <a th:href="@{/outsourcing/new}" class="btn btn-primary btn-sm">요청 올리기</a>
            <a th:href="@{/creators}" class="btn btn-outline btn-sm">제작자 둘러보기</a>
          </div>
        </div>
      </div>

      <div class="tab-panel" data-panel="issues">
        <div class="card" th:if="${!#lists.isEmpty(myIssues)}">
          <a th:each="i : ${myIssues}" th:href="${i.canOpen} ? @{${i.url}} : null" class="list-item">
            <span class="issue-state" th:classappend="${i.stateClass}" th:text="${i.stateIcon}" aria-hidden="true">✓</span>
            <div style="flex:1;min-width:0">
              <div class="bold" style="overflow-wrap:anywhere"><span th:text="${i.title}">시트 이름에 공백이 있으면 매크로가 멈춤</span>
                <span class="subtle" th:text="'#' + ${i.id}">#42</span></div>
              <div class="xs muted" style="overflow-wrap:anywhere">
                <span th:text="${i.productTitle}">ExcelBot Pro</span> ·
                <span class="badge" th:classappend="${i.typeBadge}" th:text="${i.typeLabel}">버그</span>
                <th:block th:if="${i.resolvedVersion != null}"> · <span th:text="'v' + ${i.resolvedVersion} + '에서 해결됨'">v2.4.0에서 해결됨</span></th:block>
                <th:block th:if="${i.privateIssue}"> · 🔒 비공개</th:block>
                · <span th:text="'댓글 ' + ${i.commentCount}">댓글 4</span> · <span th:text="${i.date}">2026-11-01</span>
                <th:block th:if="${!i.canOpen}"> · 상품이 내려가 더는 볼 수 없습니다</th:block>
              </div>
            </div>
            <span class="badge" th:classappend="${i.statusBadge}" th:text="${i.statusLabel}">해결됨</span>
          </a>
        </div>
        <div class="card card-pad" th:if="${#lists.isEmpty(myIssues)}" style="text-align:center">
          <p class="bold mb-8">아직 남긴 이슈가 없습니다.</p>
          <p class="small muted">구매한 상품에 문제가 있으면 구매 내역의 "이슈 남기기"로 판매자에게 알려 주세요.</p>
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
                <label class="btn btn-outline btn-sm">이미지 변경<input type="file" id="avatar-input" accept="image/png,image/jpeg,image/webp" class="visually-hidden"></label>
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
                <input id="seller-portfolio" type="url" class="input" maxlength="500" placeholder="https://" th:value="${me.sellerForm?.portfolioUrl}"></div>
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

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/repository/IssueRepository.java`**

```java
package kr.ac.mjc.codemarket.issue.repository;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.issue.model.Issue;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IssueRepository extends JpaRepository<Issue, Long> {

    /** 판매자 한 명의 이슈 수치. 이슈가 하나도 없으면 합계와 평균이 null이다. */
    interface SellerIssueNumbers {
        Number getAnswered();

        Number getEligible();

        Number getOpenCount();

        Number getAvgResolveSeconds();
    }

    /** 여러 판매자의 응답률 재료(sellerNumbers의 answered, eligible과 같은 정의). */
    interface SellerResponseNumbers {
        Long getSellerId();

        Number getAnswered();

        Number getEligible();
    }

    List<Issue> findByProductIdOrderByIdDesc(Long productId);

    /**
     * 상품의 열린 이슈 수. seeAll(판매자, 관리자)이 아니면 비공개 이슈는 viewerId가 쓴 것만 센다(비회원은 -1).
     */
    @Query("""
            select count(i) from Issue i where i.product.id = :productId and i.status in :statuses
              and (:seeAll = true or i.privateIssue = false or i.author.id = :viewerId)
            """)
    long countVisible(@Param("productId") long productId, @Param("statuses") Collection<IssueStatus> statuses,
            @Param("seeAll") boolean seeAll, @Param("viewerId") long viewerId);

    /** M03 목록. 비공개 이슈는 seeAll이거나 viewerId가 쓴 것만 읽는다(비회원은 viewerId -1). */
    @Query(value = """
            select i from Issue i where i.product.id = :productId and i.status in :statuses and i.type in :types
              and (:seeAll = true or i.privateIssue = false or i.author.id = :viewerId)
            """, countQuery = """
            select count(i) from Issue i where i.product.id = :productId and i.status in :statuses and i.type in :types
              and (:seeAll = true or i.privateIssue = false or i.author.id = :viewerId)
            """)
    Page<Issue> findVisible(@Param("productId") long productId, @Param("statuses") Collection<IssueStatus> statuses,
            @Param("types") Collection<IssueType> types, @Param("seeAll") boolean seeAll, @Param("viewerId") long viewerId,
            Pageable pageable);

    /** 유형 필터를 건 개수. 보이는 범위 규칙은 findVisible과 같다. */
    @Query("""
            select count(i) from Issue i where i.product.id = :productId and i.status in :statuses and i.type in :types
              and (:seeAll = true or i.privateIssue = false or i.author.id = :viewerId)
            """)
    long countVisibleOfTypes(@Param("productId") long productId, @Param("statuses") Collection<IssueStatus> statuses,
            @Param("types") Collection<IssueType> types, @Param("seeAll") boolean seeAll, @Param("viewerId") long viewerId);

    /** 내 정보(U01)의 내 이슈: 내가 쓴 이슈를 최근 것부터 100개까지. */
    List<Issue> findTop100ByAuthorIdOrderByIdDesc(Long authorId);

    /**
     * 행 잠금으로 같은 이슈의 댓글, 상태 변경, 재오픈, 공개 전환을 한 줄로 세운다. Hibernate는 바뀐 엔티티의 모든 컬럼을
     * UPDATE하므로, 잠그지 않으면 동시에 끝난 두 요청 중 나중 것이 앞 요청의 상태나 첫 답변 시각을 옛 값으로 덮어쓴다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Issue> findWithLockById(Long id);

    /**
     * 이슈 응답률(스펙 7.3)과 평균 해결 시간의 재료를 판매자의 모든 상품에서 한 번에 센다.
     * answered: 등록 후 windowSeconds 안에 판매자가 첫 댓글을 단 이슈. eligible: 판매자가 답했거나 answerableBefore 전에 등록된 이슈.
     * avgResolveSeconds: resolvedSince 뒤에 해결된 이슈의 등록부터 해결까지 평균 초. 비공개 이슈도 센다(openCount만 공개된 상품의 공개 이슈로 센다: O01이 공개 화면이라서).
     */
    @Query("""
            select sum(case when i.firstSellerReplyAt is not null and (i.firstSellerReplyAt - i.createdAt) by second <= :windowSeconds
                            then 1 else 0 end) as answered,
                   sum(case when i.firstSellerReplyAt is not null or i.createdAt <= :answerableBefore then 1 else 0 end) as eligible,
                   sum(case when i.status in :openStatuses and i.privateIssue = false
                                 and i.product.status = kr.ac.mjc.codemarket.market.model.ProductStatus.PUBLISHED then 1 else 0 end) as openCount,
                   avg(case when i.status = kr.ac.mjc.codemarket.issue.model.IssueStatus.RESOLVED and i.resolvedAt >= :resolvedSince
                            then (i.resolvedAt - i.createdAt) by second end) as avgResolveSeconds
            from Issue i where i.product.seller.id = :sellerId
            """)
    SellerIssueNumbers sellerNumbers(@Param("sellerId") long sellerId, @Param("windowSeconds") long windowSeconds,
            @Param("answerableBefore") LocalDateTime answerableBefore, @Param("resolvedSince") LocalDateTime resolvedSince,
            @Param("openStatuses") Collection<IssueStatus> openStatuses);

    /** 홈의 제작자 카드: 판매자 여러 명의 응답률 재료를 한 번에 센다. 이슈가 없는 판매자는 결과에 없다. */
    @Query("""
            select i.product.seller.id as sellerId,
                   sum(case when i.firstSellerReplyAt is not null and (i.firstSellerReplyAt - i.createdAt) by second <= :windowSeconds
                            then 1 else 0 end) as answered,
                   sum(case when i.firstSellerReplyAt is not null or i.createdAt <= :answerableBefore then 1 else 0 end) as eligible
            from Issue i where i.product.seller.id in :sellerIds
            group by i.product.seller.id
            """)
    List<SellerResponseNumbers> sellerResponseNumbers(@Param("sellerIds") Collection<Long> sellerIds,
            @Param("windowSeconds") long windowSeconds, @Param("answerableBefore") LocalDateTime answerableBefore);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/service/IssueStatsService.java`**

```java
package kr.ac.mjc.codemarket.issue.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import kr.ac.mjc.codemarket.issue.dto.IssueLabels;
import kr.ac.mjc.codemarket.issue.dto.IssueStats;
import kr.ac.mjc.codemarket.issue.repository.IssueRepository;
import kr.ac.mjc.codemarket.issue.repository.IssueRepository.SellerIssueNumbers;
import kr.ac.mjc.codemarket.issue.repository.IssueRepository.SellerResponseNumbers;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 판매자의 이슈 대응 지표. M02 판매자 카드, M03 상품 머리, O01 프로필이 쓰고, 팀원 2의 대시보드도 이 메서드로 읽는다.
 * 이슈 응답률 = 등록 후 72시간 안에 판매자가 답한 이슈 수 ÷ (판매자가 답했거나 등록 후 72시간이 지난 이슈 수)(스펙 7.3).
 * "답했다"는 판매자의 첫 댓글이다. 상태 변경만으로는 답한 것으로 세지 않는다.
 */
@Service
public class IssueStatsService {

    static final Duration RESPONSE_WINDOW = Duration.ofHours(72);
    static final Duration RESOLVE_PERIOD = Duration.ofDays(90);
    private static final BigDecimal SECONDS_PER_DAY = BigDecimal.valueOf(Duration.ofDays(1).toSeconds());

    private final IssueRepository issues;
    private final Clock clock;

    public IssueStatsService(IssueRepository issues, Clock clock) {
        this.issues = issues;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public IssueStats forSeller(long sellerId) {
        LocalDateTime now = LocalDateTime.now(clock);
        SellerIssueNumbers numbers = issues.sellerNumbers(sellerId, RESPONSE_WINDOW.toSeconds(), now.minus(RESPONSE_WINDOW),
                now.minus(RESOLVE_PERIOD), IssueLabels.OPEN_STATUSES);
        long answered = count(numbers.getAnswered());
        long eligible = count(numbers.getEligible());
        Integer rate = eligible == 0 ? null : (int) (answered * 100 / eligible);
        BigDecimal days = numbers.getAvgResolveSeconds() == null ? null
                : new BigDecimal(numbers.getAvgResolveSeconds().toString()).divide(SECONDS_PER_DAY, 1, RoundingMode.HALF_UP);
        return new IssueStats(rate, answered, eligible, days, count(numbers.getOpenCount()));
    }

    /**
     * 여러 판매자의 72시간 응답률(%, 버림)을 한 번의 쿼리로. 홈의 "외주 가능한 인기 제작자" 카드가 쓴다.
     * forSeller(id).responseRate()와 같은 값이고, 집계할 이슈가 없는 판매자는 결과에 없다.
     */
    @Transactional(readOnly = true)
    public Map<Long, Integer> responseRates(Collection<Long> sellerIds) {
        if (sellerIds.isEmpty()) {
            return Map.of();
        }
        LocalDateTime now = LocalDateTime.now(clock);
        Map<Long, Integer> rates = new HashMap<>();
        for (SellerResponseNumbers numbers : issues.sellerResponseNumbers(sellerIds, RESPONSE_WINDOW.toSeconds(), now.minus(RESPONSE_WINDOW))) {
            long eligible = count(numbers.getEligible());
            if (eligible > 0) {
                rates.put(numbers.getSellerId(), (int) (count(numbers.getAnswered()) * 100 / eligible));
            }
        }
        return rates;
    }

    /**
     * 상품의 열린 이슈 수. M02와 M03의 이슈 탭에 쓴다. 비공개 이슈는 seeAll(판매자, 관리자)이거나 보는 사람이 쓴 것만 센다.
     * 비회원은 viewerId가 null이다.
     */
    @Transactional(readOnly = true)
    public long openCount(long productId, Long viewerId, boolean seeAll) {
        return issues.countVisible(productId, IssueLabels.OPEN_STATUSES, seeAll, viewerId == null ? -1 : viewerId);
    }

    private static long count(Number value) {
        return value == null ? 0 : value.longValue();
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/web/HomeController.java`**

```java
package kr.ac.mjc.codemarket.common.web;

import java.util.List;
import kr.ac.mjc.codemarket.issue.service.IssueStatsService;
import kr.ac.mjc.codemarket.market.service.MarketQueryService;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.service.SellerQueryService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    private final MarketQueryService market;
    private final SellerQueryService sellers;
    private final IssueStatsService issueStats;

    public HomeController(MarketQueryService market, SellerQueryService sellers, IssueStatsService issueStats) {
        this.market = market;
        this.sellers = sellers;
        this.issueStats = issueStats;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("categories", market.categories());
        model.addAttribute("popularProducts", market.popularThisWeek(4));
        List<SellerCard> popularSellers = sellers.popular(3);
        model.addAttribute("popularSellers", popularSellers);
        // 제작자 카드의 이슈 응답률. 카드 수와 관계없이 쿼리 한 번이다. 집계할 이슈가 없는 제작자는 값이 없다.
        model.addAttribute("sellerResponseRates", issueStats.responseRates(popularSellers.stream().map(SellerCard::userId).toList()));
        return "home/index";
    }
}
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
            <span th:if="${sellerResponseRates[s.userId] != null}">이슈 응답 <b th:text="${sellerResponseRates[s.userId]} + '%'">98%</b></span>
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

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*CreatorProfileLimitsTest' --tests '*SellerPortfolioUrlTest' --tests '*HomeCreatorResponseRateTest' --tests '*CreatorPageTest' --tests '*HomePageTest' --tests '*MeApiTest' --tests '*IssueStatsTest' --tests '*MyPageTest'`

Expected: `BUILD SUCCESSFUL`, 50개 통과(새 테스트 12개와 O01·홈·U01·지표의 기존 테스트)

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 760개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 제작자 프로필 목록에 상한을 두고 포트폴리오 주소를 저장할 때 검사하며 홈 제작자 카드에 이슈 응답률을 보인다"
```

---

### Task 6: 💬 안 읽은 대화 수를 방마다 EXISTS로 센다

상단 💬 점은 로그인한 모든 화면이 `UnreadChats.rooms`로 읽는다. 지금 쿼리(`countRoomsWithUnread`)는 메시지를 방과 이어 의뢰인 쪽과 제작자 쪽을 OR로 거르므로 인덱스 범위로 줄일 수 없어, 대화가 쌓이면 화면마다 내 방의 메시지를 모두(나쁘면 표 전체를) 읽는다(5단계 최종 리뷰 M5, 스펙 15장).

의뢰인 쪽과 제작자 쪽을 두 쿼리로 나눠 더한다. 각 쿼리는 `chat_room`의 `client_id`(또는 `seller_id`) 인덱스로 내 방을 고르고, 방마다 읽은 위치 뒤에 상대나 시스템의 메시지가 하나라도 있는지 `exists`로 본다. `message`의 `(room_id, id)` 인덱스에서 읽은 위치 뒤의 범위만 읽고 첫 행에서 멈춘다(MySQL 8.0의 EXPLAIN: `chat_room`은 `ref`, `message`는 그 인덱스의 `ref`와 `FirstMatch`. 지금 쿼리는 `chat_room` 전체를 읽는 `ALL`이다). 결과는 이전과 같다. 한 방의 의뢰인과 제작자가 같은 사람일 수 없으므로(본인에게 문의하거나 요청할 수 없다) 두 수가 겹치지 않는다.

**Files:**
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/MessageRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/UnreadChats.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/UnreadChatsTest.java`

**Interfaces:**
- Consumes: 테스트는 `TestOutsourcing.requestRoom(User, User, String)`, `TestOutsourcing.inquiryRoom(User, User)`, `MessageRepository.findMaxIdByRoomId(Long)`
- Produces: `MessageRepository.countClientRoomsWithUnread(Long) → long`, `MessageRepository.countSellerRoomsWithUnread(Long) → long`(이전의 `countRoomsWithUnread`는 없앤다). `UnreadChats.rooms(long)`의 시그니처와 뜻은 그대로다

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/UnreadChatsTest.java`**

```java
package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import kr.ac.mjc.codemarket.outsourcing.repository.MessageRepository;
import kr.ac.mjc.codemarket.outsourcing.service.UnreadChats;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

/**
 * 상단 메뉴의 💬 수(스펙 7.7): 마지막으로 읽은 메시지 뒤에 상대나 시스템이 남긴 메시지가 있는 방의 수. 의뢰인으로 연 방과 제작자로 받은 방을 모두 센다.
 * 화면마다 도는 쿼리라, 메시지를 세지 않고 방마다 하나라도 있는지(EXISTS)만 본다.
 */
class UnreadChatsTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private MessageRepository messages;
    @Autowired
    private UnreadChats unreadChats;

    private void say(long roomId, User as, String text) throws Exception {
        mvc.perform(post("/api/chat/rooms/" + roomId + "/messages").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("body", text)))).andExpect(status().isOk());
    }

    private void read(long roomId, User as) throws Exception {
        long last = messages.findMaxIdByRoomId(roomId).orElseThrow();
        mvc.perform(post("/api/chat/rooms/" + roomId + "/read").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("lastMessageId", last)))).andExpect(status().isOk());
    }

    @Test
    void roomsWithAnUnreadMessageFromTheOtherSideOrTheSystemAreCountedOnBothSides() throws Exception {
        User minjun = testUsers.create("minjun@example.com", "김민준");
        User seoyeon = testUsers.createSeller("seoyeon@example.com", "이서연");
        User jihun = testUsers.createSeller("jihun@example.com", "박지훈");
        long request = outsourcing.requestRoom(minjun, seoyeon, "미용실 예약 앱");
        long inquiry = outsourcing.inquiryRoom(seoyeon, jihun);

        assertThat(messages.countSellerRoomsWithUnread(seoyeon.getId())).isEqualTo(1);
        assertThat(messages.countClientRoomsWithUnread(seoyeon.getId())).isZero();
        assertThat(unreadChats.rooms(minjun.getId())).isZero();

        say(inquiry, jihun, "문의 감사합니다");
        assertThat(messages.countClientRoomsWithUnread(seoyeon.getId())).isEqualTo(1);
        assertThat(unreadChats.rooms(seoyeon.getId())).isEqualTo(2);

        say(inquiry, seoyeon, "네, 반갑습니다");
        read(request, seoyeon);
        assertThat(unreadChats.rooms(seoyeon.getId())).isZero();
        assertThat(unreadChats.rooms(jihun.getId())).isEqualTo(1);
    }

    @Test
    void manyMessagesInOneRoomStillCountAsOneRoom() throws Exception {
        User minjun = testUsers.create("minjun@example.com", "김민준");
        User seoyeon = testUsers.createSeller("seoyeon@example.com", "이서연");
        long request = outsourcing.requestRoom(minjun, seoyeon, "미용실 예약 앱");
        for (int i = 0; i < 5; i++) {
            say(request, minjun, "메시지 " + i);
        }

        assertThat(unreadChats.rooms(seoyeon.getId())).isEqualTo(1);
        assertThat(unreadChats.rooms(minjun.getId())).isZero();
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*UnreadChatsTest'`

Expected: FAIL. 컴파일 오류. `UnreadChatsTest`에서 `cannot find symbol` `method countSellerRoomsWithUnread(Long)`, `method countClientRoomsWithUnread(Long)`가 난다.

- [ ] **Step 3: 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/MessageRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.outsourcing.model.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MessageRepository extends JpaRepository<Message, Long> {

    /** 방별 안 읽은 메시지 수. */
    interface RoomUnread {
        Long getRoomId();

        Number getUnread();
    }

    List<Message> findByRoomIdAndIdGreaterThanOrderByIdAsc(Long roomId, Long afterId);

    /** 방을 처음 열 때: 최근 300개(새것부터). 화면은 뒤집어서 오래된 것부터 그린다. */
    List<Message> findTop300ByRoomIdOrderByIdDesc(Long roomId);

    /** 3초마다 가져오는 새 메시지(스펙 7.5). 한 번에 300개까지, 오래된 것부터. */
    List<Message> findTop300ByRoomIdAndIdGreaterThanOrderByIdAsc(Long roomId, Long afterId);

    @Query("select max(m.id) from Message m where m.room.id = :roomId")
    Optional<Long> findMaxIdByRoomId(@Param("roomId") Long roomId);

    /** 대화 목록의 미리 보기: 방마다 마지막 메시지. */
    @Query("select m from Message m where m.id in (select max(x.id) from Message x where x.room.id in :roomIds group by x.room.id)")
    List<Message> findLatestInRooms(@Param("roomIds") Collection<Long> roomIds);

    /** 내가 마지막으로 읽은 메시지 뒤에 상대나 시스템이 남긴 메시지 수. 내가 보낸 것은 세지 않는다. */
    @Query("""
            select r.id as roomId, count(m) as unread
            from Message m join m.room r left join m.sender s
            where r.id in :roomIds and (s is null or s.id <> :userId)
              and ((r.client.id = :userId and m.id > coalesce(r.clientLastReadId, 0))
                or (r.seller.id = :userId and m.id > coalesce(r.sellerLastReadId, 0)))
            group by r.id
            """)
    List<RoomUnread> countUnread(@Param("roomIds") Collection<Long> roomIds, @Param("userId") Long userId);

    /**
     * 상단 메뉴의 💬 표시: 내가 의뢰인인 방 중 안 읽은 메시지가 있는 방의 수. 화면마다 도는 쿼리라 메시지를 세지 않고, 방마다
     * 마지막으로 읽은 메시지 뒤에 상대나 시스템의 메시지가 하나라도 있는지(EXISTS)만 본다. chat_room의 client_id 인덱스로 내 방을 고르고,
     * 방마다 message의 (room_id, id) 인덱스에서 읽은 위치 뒤의 범위만 읽는다.
     */
    @Query("""
            select count(r) from ChatRoom r
            where r.client.id = :userId
              and exists (select 1 from Message m
                          where m.room = r and m.id > coalesce(r.clientLastReadId, 0) and (m.sender is null or m.sender.id <> :userId))
            """)
    long countClientRoomsWithUnread(@Param("userId") Long userId);

    /** countClientRoomsWithUnread의 제작자 쪽: 내가 제작자인 방 중 안 읽은 메시지가 있는 방의 수. */
    @Query("""
            select count(r) from ChatRoom r
            where r.seller.id = :userId
              and exists (select 1 from Message m
                          where m.room = r and m.id > coalesce(r.sellerLastReadId, 0) and (m.sender is null or m.sender.id <> :userId))
            """)
    long countSellerRoomsWithUnread(@Param("userId") Long userId);

    /** 이 파일이 userId가 들어 있는 방의 메시지로 오갔는지. 채팅 파일 다운로드 권한(스펙 10장)에 쓴다. */
    @Query("select count(m) > 0 from Message m where m.file.id = :fileId and (m.room.client.id = :userId or m.room.seller.id = :userId)")
    boolean existsFileForMember(@Param("fileId") Long fileId, @Param("userId") Long userId);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/UnreadChats.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import kr.ac.mjc.codemarket.outsourcing.repository.MessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 상단 메뉴의 💬 표시(스펙 7.7 "일반 채팅 메시지는 💬 표시로만 알린다"). 안 읽은 메시지가 있는 방의 수다.
 * 의뢰인으로 연 방과 제작자로 받은 방을 따로 센다. 둘을 OR로 묶으면 인덱스를 쓰지 못해 메시지를 모두 읽게 된다.
 * 한 방에서 의뢰인과 제작자가 같은 사람일 수는 없으므로(본인에게 문의·요청할 수 없다) 두 수를 더해도 겹치지 않는다.
 */
@Service
public class UnreadChats {

    private final MessageRepository messages;

    public UnreadChats(MessageRepository messages) {
        this.messages = messages;
    }

    @Transactional(readOnly = true)
    public long rooms(long userId) {
        return messages.countClientRoomsWithUnread(userId) + messages.countSellerRoomsWithUnread(userId);
    }
}
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*UnreadChatsTest' --tests '*NotificationPageTest' --tests '*ChatPageTest' --tests '*DevOutsourcingSampleTest'`

Expected: `BUILD SUCCESSFUL`, 15개 통과(상단 💬 표시와 샘플의 안 읽은 방은 그대로다)

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 762개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "refactor: 상단 안 읽은 대화 수를 의뢰인·제작자 방마다 EXISTS로 세어 메시지를 훑지 않는다"
```

---

### Task 7: 시연 안내, 스펙과 팀원 안내 맞추기

코드가 바뀐 곳에 맞춰 문서를 고치고, 스펙 14장의 시연을 그대로 따라 할 수 있는 안내서를 쓴다. 코드는 바꾸지 않는다.

- `docs/demo-guide.md`(새 파일): 준비(Docker, `.env`, `docker compose down -v`로 샘플 되돌리기), 샘플 계정, 클릭 순서(마켓 → 구매 → 이슈 → AI 견적(키 없음: 예시) → 외주 → 계약 → 마일스톤 → 알림, 공개 요청과 제안, 팀원 화면이 합쳐진 뒤의 판매자·관리자), 문제가 생겼을 때, 끝낸 뒤.
- 스펙: 6.5(포트폴리오 주소), 7.12(한국어 강조), 8.4(다운로드 주소의 로그인 이동), 10장(다운로드 실패 화면), 11장 O01(목록 상한, 낡은 "외주 단계에서 붙인다" 문장 교체), 12장(브라우저 점검 순서), 14장(시연 안내 위치), 15장(고친 💬 문장 삭제).
- 팀원 안내: `README.md`의 템플릿 뼈대(`<main class="container page">`)와 테스트 절(외주 계약과 승인된 마일스톤 만들기), `member-2-seller.md`(`openCount`의 뜻, 테스트 준비). `CLAUDE.md`의 문서 표에 안내서 한 줄.

**Files:**
- Create: `docs/demo-guide.md`
- Modify: `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md`
- Modify: `docs/team/README.md`
- Modify: `docs/team/member-2-seller.md`
- Modify: `CLAUDE.md`

**Interfaces:**
- Consumes: Task 2~6이 만든 동작. 안내서의 계정과 숫자는 `DevDataLoader`의 샘플이다
- Produces: 없음

- [ ] **Step 1: 안내서를 쓴다**

**`docs/demo-guide.md`**

````markdown
# 시연 안내

스펙 14장의 시연을 그대로 따라 할 수 있게 적었다. 핵심 흐름 4개(스펙 1장) 가운데 기성품 구매, 제작자 지정 외주, AI 견적에서 외주까지를 이 순서로 보이고, 판매자 상품 등록과 정산은 팀원 화면(P01, P03, X01)이 합쳐진 뒤 7번으로 덧붙인다. 전체 15~20분이다.

## 준비 (시연 30분 전)

1. Docker Desktop을 켠다.
2. 저장소 루트에서 `.env.example`을 `.env`로 복사한다. `APP_AI_API_KEY`는 비워 둔다. 키가 없으면 AI 견적은 고정 예시를 안내와 함께 보인다(스펙 14장). 실제 견적을 보이려면 스펙 15장의 "AI 호출 비용"부터 처리한다.
3. 샘플 데이터를 처음 상태로 되돌리고 앱을 띄운다. **DB와 업로드 파일이 모두 지워진다.**

   ```bash
   docker compose down -v
   docker compose up --build
   ```

   로그에 "개발용 샘플 데이터를 넣었습니다"가 보이면 http://localhost:8080 을 연다.
4. 브라우저 창을 두 개 연다(일반 창과 시크릿 창처럼 세션이 따로인 창). 한쪽은 구매자·의뢰인 김민준, 다른 쪽은 판매자로 로그인한다.
5. 메일(비밀번호 찾기)은 보내지 않고 로그에 찍힌다: `docker compose logs -f app`.
6. 발표 화면은 폭 1280px 이상으로 둔다. 휴대전화 화면은 개발자 도구의 기기 모드(390px)로 보인다.

## 샘플 계정

비밀번호는 모두 `password12`다.

| 계정 | 역할 | 샘플 |
|---|---|---|
| minjun@example.com | 김민준, 구매자·의뢰인 | ExcelBot Pro(구매 확정 전, 환불 가능), Next.js 쇼핑몰 스타터(구매 확정), ExcelBot Pro 이슈, 이서연과 진행 중인 계약, 정하은과의 문의 방, 공개 요청 2건(제안 1건), 저장된 AI 견적 1건, 안 읽은 알림 |
| jihun@example.com | 박지훈, 판매자 | ExcelBot Pro(v2.3.1, 1대 ₩29,000, 3대 ₩59,000), 심사 중인 소상공인 POS, 헬스장 앱 공개 요청에 보낸 제안 |
| seoyeon@example.com | 이서연, 판매자 | Next.js 쇼핑몰 스타터, 김민준과의 "미용실 예약 관리 앱" 계약(₩3,800,000, 4단계: 1단계 승인, 2단계 승인 대기) |
| haeun@example.com | 정하은, 판매자 | 디스코드 운영 봇(₩19,000부터), 김민준의 문의 방 |
| admin@example.com | 운영자, 관리자 | 관리자 화면(팀원 3)의 상품 심사 |

`dev` 프로필은 새 상품을 심사 없이 공개한다. 소상공인 POS만 심사 대기로 넣어 두었다.

## 클릭 순서

### 1. 마켓과 구매 (김민준)

1. 홈의 "이번 주 인기 소프트웨어"와 "외주 가능한 인기 제작자"(이슈 응답률)를 보인다. 상단 "마켓" → "디스코드 운영 봇".
2. 상품 화면에서 라이선스 등급, 버전, 이슈 탭을 보이고 "구매하기"를 누른다.
3. 주문/결제 화면: 결제 수단은 모의 결제이고 "테스트 결제입니다" 안내가 있다. 청약철회 제한 내용에 동의하고 "₩19,000 결제하기"를 누른다.
4. 내 정보 > 구매 내역: "결제를 마쳤습니다" 배너가 보이고 카드는 "구매 확정 전"이다. 라이선스 키(소스코드 상품은 라이선스 번호)는 가려져 있다. "키 보기"를 누르면 구매가 확정되어 환불할 수 없다고 먼저 묻는다. "⬇ 다운로드"도 확정 전이면 같은 안내 뒤에 파일을 받는다.
5. (선택) 확정 전인 ExcelBot Pro 카드의 "환불 요청"을 보인다. 환불하면 라이선스가 무효가 된다.

### 2. 이슈 (김민준 → 박지훈 → 김민준)

1. 구매 내역의 ExcelBot Pro "이슈 남기기" → 이슈 목록: 진행 중, 열림, 해결됨(v2.3.0에서 생겨 v2.3.1에서 해결) 샘플과 판매자의 이슈 응답률. 비공개로 돌린 보안 이슈는 작성자인 김민준에게만 보인다.
2. 새 이슈: 유형 "버그", 제목, 내용에 `진행률이 **40%**에서 멈춥니다`처럼 마크다운을 쓰고 발생 버전을 골라 등록한다. "40%"가 굵게 보인다.
3. 박지훈 창: 상단 🔔에 새 이슈 알림 → 이슈 화면에서 댓글을 달고 상태를 "확인됨"으로 바꾼다.
4. 김민준 창: 새로 고치면 🔔에 상태 변경과 댓글 알림이 온다.

### 3. AI 견적 (비회원도 된다)

1. 상단 "✦ AI 견적" → 만들고 싶은 서비스 설명(예: "미용실 예약 앱이 필요해요. 손님은 앱으로 디자이너와 시간을 골라 예약하고…")과 플랫폼 → "✦ 예상 견적 받기".
2. 키가 없으므로 "AI 연결에 실패해 예시를 보여 드립니다" 안내와 고정 예시가 보인다: ₩5,700,000 ~ ₩10,100,000, 4~7주, 기능별 비용 비중, 추천 상품과 제작자. 결과에는 "참고용 예상치" 문구가 있다.
3. 김민준은 `/ai/estimate/1`(샘플 데이터가 저장해 둔 같은 내용의 견적)을 연다. 추천 제작자 이서연의 "외주 요청"을 누르면 요청서에 설명, 플랫폼, 예산이 미리 채워지고 "견적 다시 보기" 링크가 있다. 그대로 4번으로 넘어간다.

### 4. 제작자 지정 외주와 계약 (김민준 ↔ 이서연)

1. 요청서(3번에서 이어지거나 이서연 프로필 `/creators/3`의 "외주 요청")에 제목을 쓰고, 요구사항에 `010-1234-5678` 같은 연락처를 넣어 "요청 보내고 대화 시작"을 누른다. 채팅방이 열리고 요청서 카드의 연락처가 `***`로 가려져 있다.
2. 이서연 창: 🔔의 "외주를 요청했습니다"를 누르면 그 방이 열린다. 메시지를 보내면 3초 안에 김민준 쪽에 나타난다. "📋 견적 보내기"로 두 단계 견적을 보낸다(총액은 단계 합).
3. 김민준: 견적 카드의 "수락" → 계약 화면(요약과 표준 약관 전문) → "계약서에 동의". 이서연도 동의하면 김민준에게 "결제하기"가 보이고, 확인 창에 "테스트 결제입니다"가 있다. 결제하면 진행 중이 되고 대금은 보관된다. 이제 채팅에 연락처를 보내도 가리지 않는다.

### 5. 마일스톤과 알림 (샘플 계약)

1. 김민준: 🔔의 "이서연님이 '화면 개발' 단계를 납품했습니다"를 누르면 샘플 계약 화면이 열린다. 1단계 승인, 2단계 "승인 대기 중"과 자동 승인까지 남은 날, 예치 총액과 보관 중 금액.
2. "수정 요청"(사유) → 이서연 창의 같은 계약에서 "수정 시작" → 다시 납품 → 김민준이 "✔ 승인하기"(확인 체크를 해야 버튼이 열린다). 3단계가 시작되고 보관 중 금액이 줄어든다.
3. 이서연의 🔔 목록(`/notifications`)에 수정 요청과 승인 알림이 차례로 있고 "모두 읽음"으로 지운다. 상단 💬 점은 안 읽은 대화가 있는 동안만 보인다.

### 6. 공개 요청과 제안 (선택)

1. 박지훈: 상단 "외주" → "스마트스토어 주문 → 택배 송장 자동 등록 프로그램" → 금액과 메시지로 제안한다. 메시지에 메일 주소를 쓰면 저장된 제안에는 `***`로 보인다.
2. 김민준: 같은 요청 상세에서 박지훈의 제안을 "선택"하면 박지훈과의 채팅방이 열린다.

### 7. 판매자와 관리자 (팀원 화면이 합쳐진 뒤)

- 박지훈: 내 상품 → 새 상품 등록(P02)은 `dev`에서 바로 공개된다. 판매자 센터(P01)와 정산(P03)은 팀원 2의 화면이다.
- 운영자: 관리자 화면(X01, 팀원 3)에서 심사 대기 "소상공인 POS"를 승인하거나 사유와 함께 반려한다.
- 리뷰 탭(M02, O01)과 404·500 화면은 팀원 1의 화면이다.

## 문제가 생기면

| 증상 | 조치 |
|---|---|
| AI 견적이 예시만 나온다 | 키가 없으면 정상이다. 화면의 안내 문구가 그 사실을 알린다 |
| 다운로드가 "내려받지 못했습니다" 화면으로 간다 | `docker compose up`과 `bootRun`은 파일 저장 위치가 달라 샘플 파일이 없을 수 있다. `docker compose down -v` 뒤에 다시 띄운다 |
| 샘플이 이미 바뀌어 있다(결제, 승인, 읽은 알림) | 시연 전에 `docker compose down -v`로 되돌린다 |
| 로그인이 풀렸다 | 세션은 30분이다. 다시 로그인하면 된다(다운로드 링크는 로그인 화면으로 간다) |
| 리뷰 탭이 비어 있거나 콘솔에 `/js/review.js` 404 | 팀원 1의 PR 전에는 정상이다 |
| 포트 8080이 이미 쓰인다 | 다른 실행(`bootRun` 등)을 끈다. DB는 3307이다 |

## 끝낸 뒤

`docker compose down`으로 끈다. 볼륨(DB와 업로드 파일)은 남으므로 다음 시연 전에 `docker compose down -v`로 다시 시작한다.
````

- [ ] **Step 2: 문서를 고친다**

각 "찾을 문장"은 그 파일에 정확히 한 번 있다. 그 문장을 "바꿀 문장"으로 바꾼다.

**문서 수정 1** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 6.5 판매자 등록

찾을 문장:

```text
본인인증과 정산 계좌를 뺐으므로 U01 설정 탭에서 유형, 소개, 기술 스택을 입력하면 바로 판매자가 된다. 등록 즉시 세션의 권한을 갱신한다. 판매자 프로필 수정도 같은 탭에서 한다.
```

바꿀 문장:

```text
본인인증과 정산 계좌를 뺐으므로 U01 설정 탭에서 유형, 소개, 기술 스택을 입력하면 바로 판매자가 된다. 등록 즉시 세션의 권한을 갱신한다. 판매자 프로필 수정도 같은 탭에서 한다. 포트폴리오 주소는 비우거나 `http://`·`https://` 주소만 저장한다(O01이 그 주소만 링크로 그린다. 다른 값은 400).
```

**문서 수정 2** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 7.12 마크다운

찾을 문장:

```text
상품 설명, 이슈 본문, 판매자 소개에 쓴다. `MarkdownRenderer` 한곳에서 원본 HTML을 이스케이프하고 위험한 URL을 제거한다. `th:utext`는 이 렌더러의 결과에만 쓴다. 링크는 `http`, `https`, `mailto`만 남기고, 이미지는 `http(s)`와 업로드 파일 `/files/{id}`만 남긴다. 상대 주소의 `/api/...` 이미지를 읽는 것만으로 다운로드가 일어나 구매가 확정되는 일을 막는다.
```

바꿀 문장:

```text
상품 설명, 이슈 본문, 판매자 소개에 쓴다. `MarkdownRenderer` 한곳에서 원본 HTML을 이스케이프하고 위험한 URL을 제거한다. `th:utext`는 이 렌더러의 결과에만 쓴다. 링크는 `http`, `https`, `mailto`만 남기고, 이미지는 `http(s)`와 업로드 파일 `/files/{id}`만 남긴다. 상대 주소의 `/api/...` 이미지를 읽는 것만으로 다운로드가 일어나 구매가 확정되는 일을 막는다.

한국어는 조사를 붙여 쓰므로 `**40%**에서`처럼 닫는 `*`가 문장 부호 뒤에 있고 바로 한글이 이어져도 강조로 그린다. CommonMark 규칙으로는 강조가 되지 않으므로, 파싱 전에 문장 부호와 한글·한자·가나 사이에 놓인 `*` 묶음 옆에만 폭 없는 공백(U+200B)을 넣고, 그린 HTML에서 U+200B를 모두 지운다. 넣는 글자는 그것 하나라 이스케이프와 주소 검사는 그대로다. 백슬래시로 이스케이프한 `\*`와 코드 안은 원문 그대로 보인다.
```

**문서 수정 3** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 8.4 요청과 응답, 로그인 만료

찾을 문장:

```text
- 로그인 만료: 페이지는 `/login`을 거쳐 원래 화면으로 돌아온다. API는 401을 보내고 `api.js`가 로그인 화면으로 보낸다.
```

바꿀 문장:

```text
- 로그인 만료: 페이지는 `/login`을 거쳐 원래 화면으로 돌아온다. API는 401을 보내고 `api.js`가 로그인 화면으로 보낸다. 다운로드 주소(상품 파일, 채팅·납품 파일)는 링크로 여는 `/api/` 주소라, 브라우저가 연 요청(Accept에 `text/html`)이면 페이지처럼 `/login`(세션이 끊겼으면 `/login?expired`)으로 보낸다. 로그인한 뒤에는 저장된 `/api/` 주소로 돌아가지 않고 홈으로 간다.
```

**문서 수정 4** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 10장 비공개 파일

찾을 문장:

```text
- 비공개 파일은 권한 확인 후 `Content-Disposition: attachment`로 내려보낸다. 상품 파일은 상품 다운로드 API로, 채팅·납품 파일은 `GET /api/files/{id}/download`로 받는다.
```

바꿀 문장:

```text
- 비공개 파일은 권한 확인 후 `Content-Disposition: attachment`로 내려보낸다. 상품 파일은 상품 다운로드 API로, 채팅·납품 파일은 `GET /api/files/{id}/download`로 받는다. 두 주소는 링크로 여는 주소라, 브라우저가 연 요청(Accept에 `text/html`)이 실패하면 JSON 대신 이유와 돌아갈 곳(구매 내역, 채팅)을 적은 화면을 같은 상태 코드로 보인다. 다른 요청은 공통 JSON이다.
```

**문서 수정 5** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 11장 표, O01 줄

찾을 문장:

```text
| O01 | 본인인증 배지, 평균 응답 시간, 재의뢰율, 해결률, 선호 기간, 신고 링크 제거. 외주 이력은 의뢰인의 프로젝트 이름 없이 분야·기간·금액대·완료 시기만 보인다. 문의하기와 외주 요청 버튼은 외주 단계에서 붙인다 |
```

바꿀 문장:

```text
| O01 | 본인인증 배지, 평균 응답 시간, 재의뢰율, 해결률, 선호 기간, 신고 링크 제거. 외주 이력은 의뢰인의 프로젝트 이름 없이 분야·기간·금액대·완료 시기만 보인다. 판매 상품은 판매량 순 20개, 외주 이력은 최근 20건까지 보이고(넘치면 그렇다고 알린다), 탭의 수와 평균 별점은 전체로 센다 |
```

**문서 수정 6** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 12장 표, 브라우저 줄

찾을 문장:

```text
| 브라우저 | 제출 전 점검 | 4개 흐름, 390px 폭, 다크 모드 |
```

바꿀 문장:

```text
| 브라우저 | 제출 전 점검 | 4개 흐름, 390px 폭, 다크 모드. 순서는 `docs/demo-guide.md` |
```

**문서 수정 7** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 14장 시연, 실행 뒤에 한 줄

찾을 문장:

```text
- **실행:** `docker compose up --build`로 앱과 DB를 함께 띄운다. 업로드 파일과 DB는 볼륨에 남는다.
```

바꿀 문장:

```text
- **실행:** `docker compose up --build`로 앱과 DB를 함께 띄운다. 업로드 파일과 DB는 볼륨에 남는다.
- **순서:** 샘플 계정, 준비, 클릭 순서(마켓 → 구매 → 이슈 → AI 견적 → 외주 → 계약 → 마일스톤 → 알림)는 `docs/demo-guide.md`에 적었다.
```

**문서 수정 8** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 15장 외주 채팅 보완(💬 수는 Task 6의 EXISTS 쿼리로 고쳐 문장을 뺀다)

찾을 문장:

```text
- [ ] **외주 채팅 보완.** 방을 처음 열 때 최근 300개만 보이므로 이전 메시지 불러오기를 둔다. 연락처 가림은 파일 이름과 내용, 이미지 속 연락처, 숫자를 한 자씩 띄운 번호를 막지 못하고, 한글로 쓴 숫자는 휴대전화("공일공 …")만 가릴 뿐 계좌번호·대표번호·지역번호는 막지 못한다. 닉네임(2~12자라 "01012345678"도 쓸 수 있다), 판매자 소개, 상품 글은 가리지 않은 채 채팅과 게시판에 보인다. 그러므로 신고와 운영자 확인을 둔다. 💬 안 읽은 방 수는 화면마다 메시지를 세므로 대화가 많아지면 읽은 위치 기준의 집계를 따로 둔다. `milestone(status, delivered_at)` 인덱스를 Flyway 전환 때 추가한다.
```

바꿀 문장:

```text
- [ ] **외주 채팅 보완.** 방을 처음 열 때 최근 300개만 보이므로 이전 메시지 불러오기를 둔다. 연락처 가림은 파일 이름과 내용, 이미지 속 연락처, 숫자를 한 자씩 띄운 번호를 막지 못하고, 한글로 쓴 숫자는 휴대전화("공일공 …")만 가릴 뿐 계좌번호·대표번호·지역번호는 막지 못한다. 닉네임(2~12자라 "01012345678"도 쓸 수 있다), 판매자 소개, 상품 글은 가리지 않은 채 채팅과 게시판에 보인다. 그러므로 신고와 운영자 확인을 둔다. `milestone(status, delivered_at)` 인덱스를 Flyway 전환 때 추가한다.
```

**문서 수정 9** · `docs/team/README.md` · 팀원 공통 안내, 템플릿 뼈대

찾을 문장:

```text
    <head th:replace="~{layout/fragments :: head('제목', null)}"></head>
    <header th:replace="~{layout/fragments :: gnb('home')}"></header>
    <footer th:replace="~{layout/fragments :: footer}"></footer>

`gnb(...)`에 쓸 수 있는 값은
```

바꿀 문장:

```text
    <head th:replace="~{layout/fragments :: head('제목', null)}"></head>
    <header th:replace="~{layout/fragments :: gnb('home')}"></header>
    <main class="container page">본문</main>
    <footer th:replace="~{layout/fragments :: footer}"></footer>

본문은 화면마다 하나인 `<main class="container page">`로 감싼다. 화면 읽기 프로그램이 본문으로 바로 건너간다. `.container`가 최대 폭과 좌우 여백을, `.page`가 위아래 여백을 맡으므로 두 클래스를 함께 쓴다. `gnb(...)`에 쓸 수 있는 값은
```

**문서 수정 10** · `docs/team/README.md` · 팀원 공통 안내, 테스트

찾을 문장:

```text
결제를 마친 회원만 있으면 되면 `testIssues.buyer(product, "buyer@example.com", "김민준")` 한 줄로 만든다(주문 id가 필요하면 `testIssues.pay(product, user)`).
```

바꿀 문장:

```text
결제를 마친 회원만 있으면 되면 `testIssues.buyer(product, "buyer@example.com", "김민준")` 한 줄로 만든다(주문 id가 필요하면 `testIssues.pay(product, user)`). 외주 계약이 필요하면 `@Autowired TestOutsourcing testOutsourcing`을 주입하고 `testOutsourcing.startedContract(testOutsourcing.requestRoom(client, seller, "제목"))`로 결제까지 끝난 진행 중 계약(설계 600,000원, 개발 400,000원 두 단계, 첫 단계 진행 중)을 만든다. 단계를 승인하려면 `@Autowired MilestoneService milestoneService`로 `milestoneService.deliver(milestoneId, sellerId, new DeliverRequest("납품 설명", null, null))` 뒤에 `milestoneService.approve(milestoneId, clientId)`를 부른다. 단계 id는 `TransactionTemplate` 안에서 `contractRepository.findById(contractId).orElseThrow().getMilestones()`로 읽는다. `startedContract`, `deliver`, `approve`도 `pay`처럼 `@Transactional` 테스트 메서드나 `TransactionTemplate` 안에서 부르지 않는다.
```

**문서 수정 11** · `docs/team/member-2-seller.md` · 팀원 2 안내, 대시보드 요약

찾을 문장:

```text
이슈 응답률과 평균 해결 시간은 직접 계산하지 않고 `IssueStatsService.forSeller(sellerId)`(`issue/service`)를 부른다.
```

바꿀 문장:

```text
이슈 응답률과 평균 해결 시간은 직접 계산하지 않고 `IssueStatsService.forSeller(sellerId)`(`issue/service`)를 부른다. 그 결과의 `openCount`는 공개된 상품의 공개 이슈만 센 값(누구나 보는 O01용)이라 대시보드의 미응답 수로 쓰지 않는다.
```

**문서 수정 12** · `docs/team/member-2-seller.md` · 팀원 2 안내, 테스트

찾을 문장:

```text
- 판매자 A의 화면에 판매자 B의 주문이 나오지 않는다.
```

바꿀 문장:

```text
- 판매자 A의 화면에 판매자 B의 주문이 나오지 않는다.
- 승인된 마일스톤과 진행 중 계약은 `docs/team/README.md`의 테스트 절에 적은 `TestOutsourcing`과 `MilestoneService`로 만든다.
```

**문서 수정 13** · `CLAUDE.md` · CLAUDE.md 문서 표

찾을 문장:

```text
| `docs/team/` | 팀원별 작업 안내서 |
```

바꿀 문장:

```text
| `docs/team/` | 팀원별 작업 안내서 |
| `docs/demo-guide.md` | 시연 준비와 클릭 순서(스펙 14장) |
```


- [ ] **Step 3: 고친 문서를 확인한다**

Run:

```bash
grep -c 'docs/demo-guide.md' docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md CLAUDE.md
grep -c '화면마다 메시지를 세므로' docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md
grep -c 'TestOutsourcing' docs/team/README.md docs/team/member-2-seller.md
git diff --stat
```

Expected: 스펙 `2`, `CLAUDE.md` `1`; `0`; `README.md` `1`, `member-2-seller.md` `1`; 바뀐 파일은 위 다섯 개(새 파일 `docs/demo-guide.md`는 `git status`에 `??`로 보인다). 코드 파일은 바뀌지 않는다.

- [ ] **Step 4: 안내서대로 따라가 본다**

"단계를 마친 뒤 점검"의 명령으로 앱을 키 없이 띄우고, 두 브라우저 창(계정마다 따로 세션)으로 `docs/demo-guide.md`의 클릭 순서 1~6을 그대로 따라간다. 안내서의 단추 이름, 금액, 알림 문구가 화면과 다르면 안내서를 화면에 맞게 고친다.

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 762개 통과(코드는 바뀌지 않았다)

- [ ] **Step 6: 커밋한다**

```bash
git add docs CLAUDE.md
git commit -m "docs: 시연 안내를 쓰고 스펙과 팀원 안내를 마무리 단계의 동작에 맞춘다"
```
