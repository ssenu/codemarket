# Codemarket 이슈·제작자 프로필 단계 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 상품 이슈(M03: 목록, 상세, 작성, 댓글, 판매자의 상태 변경과 비공개 전환, 작성자의 재오픈)와 제작자 프로필(O01)을 만들고, 상품 상세(M02)의 이슈 탭과 판매자 카드의 이슈 응답률, 내 정보(U01)의 내 이슈 탭을 붙인다. 구매자가 문제를 남기고 판매자가 상태를 바꿔 가며 답하는 흐름(U01 → M03 → 알림 → M03)이 실제 DB로 끝까지 동작한다.

**Architecture:** 1단계의 `Issue`, `IssueComment` 엔티티와 상태 메서드를 그대로 쓴다(엔티티는 바꾸지 않는다). 열람 권한은 `IssueAccess` 한곳, 쓰기는 `IssueService`, 화면 읽기는 `IssueQueryService`, 판매자 지표는 `IssueStatsService`가 맡는다. 이미 있는 이슈를 바꾸는 요청은 이슈 행을 잠근 뒤 처리한다. M03은 목록과 상세가 한 화면(`/products/{id}/issues`, `/products/{id}/issues/{issueId}`)이고, 쓰기는 `api.js`로 `/api/**`를 부른다. O01은 `user` 패키지에 둔다(`creator/`는 팀원 3의 제작자 목록이다).

**Tech Stack:** Java 21, Gradle 9.7.1, Spring Boot 4.1.1(Web MVC, Thymeleaf, Data JPA, Security, Validation), Hibernate 7(HQL의 `(a - b) by second`), Jackson 3, JUnit 6, MySQL 8.0, commonmark 0.32.0

**Spec:** `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` (5.2 이슈 테이블, 5.3 상태 흐름, 6.4, 7.1, 7.3, 7.7, 7.11, 7.12, 8, 11, 12장). 이전 단계 계획: `docs/superpowers/plans/2026-11-07-codemarket-market.md`

**검증:** 이 계획의 코드는 2026-11-07에 `feat/market`을 복사한 임시 폴더에서, Task마다 이 문서의 브리프를 `task-brief`로 뽑아 Step 1과 Step 3의 파일 블록을 `apply-step.py`로 그대로 적용하는 방식으로 확인했다(MySQL 8.0 컨테이너, 별도 DB). 작성 중에 `feat/market`이 e599597에서 109ba6a로 움직여(로그인 뒤 저장된 요청 정리, `?paid` 정리, 포커스 표시, 메시지 상수, 팀원 안내서) 109ba6a 위에서 처음부터 다시 확인했다. 이 계획이 바꾸는 파일 가운데 그 두 커밋과 겹치는 것은 `docs/team/README.md` 하나이고, 109ba6a의 문장을 기준으로 썼다. 모든 Task에서 Step 2는 적힌 대로 실패했고 Step 4는 통과했으며, 전체 테스트는 424개에서 Task마다 늘어 462개가 되었다. 마지막에 저장한 이 문서에서 모든 Task를 새 복사본에 다시 뽑아 적용하고 문서 수정을 적용해, 확인한 트리와 같음을 diff로 확인했다. `dev` 프로필로 앱을 띄워 curl(로그인 세션과 CSRF 토큰)로 M02의 이슈 수와 응답률, M03 목록·필터·상세, 비회원의 비공개 이슈 404, 구매자의 이슈 작성과 댓글, 구매자의 상태 변경 403, 판매자의 확인됨 → 건너뛴 해결 409 → 댓글 → 비공개 → 반려, 작성자의 재오픈, O01(판매자 200, 구매자와 `/creators/abc` 404), U01의 내 이슈 탭을 확인했다. 브라우저로는 판매자의 확인됨 → 진행 중 → 해결됨(v2.3.1) 버튼, U01 "이슈 남기기"로 열린 작성 창에서 질문 등록과 댓글을 따라갔고, M03 목록·상세(좁은 화면에서 상세가 먼저), 작성 창, O01, U01 내 이슈 탭이 390px 폭에서 가로 스크롤이 없음을 봤다. GitHub Actions는 아직 돌려 보지 않았다.

**브랜치:** `feat/market`(109ba6a) 위에 `feat/issues`를 만들어 작업한다. Task 1을 시작하기 전에 `git checkout -b feat/issues`.

## 이 단계에서 정한 것

| 주제 | 결정 | 이유 |
|---|---|---|
| 공개되지 않은 상품의 이슈 | 공개 상품의 이슈는 누구나 본다. 숨김·재심사 중인 상품의 이슈는 판매자, 관리자, 구매자(결제·구매 확정)만 보고 쓴다. 그 밖에는 404 | 스펙 7.1에 따라 내려간 상품의 구매자도 다운로드를 유지한다. M02의 "미공개 상품은 판매자·관리자"를 그대로 따르면, 판매자가 새 버전을 올려 재심사에 들어간 동안 모든 구매자의 이슈 창구가 닫힌다 |
| 발생 버전, 해결 버전 | 둘 다 이 상품의 승인된 버전만 고를 수 있다. 다른 상품의 버전이나 심사 대기 버전은 400 | 2단계 Task 10에서 넘어온 항목. "해결됨"은 구매자가 그 버전을 받을 수 있어야 의미가 있다. 판매자 화면에 "새 버전은 심사를 통과한 뒤에 고르세요"를 보인다 |
| 상태 변경 권한 | 판매자만 바꾼다(관리자도 바꾸지 않는다). 화면에는 다음 단계 버튼만 보이고, 닫히기 전이면 반려할 수 있다. `PATCH`로 `OPEN`을 보내면 400 | 스펙 7.3과 화면 흐름("판매자가 상태를 바꿔 가며 응답"). 순서가 틀리면 엔티티가 409를 던진다. 다시 열기는 작성자의 `/reopen`이다 |
| 상태 변경 기록 | `STATUS_CHANGE` 본문은 "상태를 확인됨으로 바꿨습니다." 같은 문장이고, 화면은 "{이름}님이 " 뒤에 붙인다. 반려는 "반려했습니다. 사유: …"로 사유를 함께 남긴다 | 재오픈하면 `rejectReason`이 지워져도 기록은 남는다. 1단계 샘플 데이터와 같은 형식이다 |
| 응답률의 "답" | 판매자의 첫 댓글(`firstSellerReplyAt`)만 센다. 상태 변경과 관리자 댓글은 세지 않는다. 등록 후 정확히 72시간의 답도 기한 안이다. 집계할 이슈가 없으면 "-". 백분율은 버린다 | 스펙 7.3 "판매자의 첫 댓글", 기존 스펙의 "72시간 내 첫 판매자 댓글 비율". 버리면 199/200이 100%로 보이지 않는다 |
| 평균 해결 시간 | 최근 90일 안에 해결한 이슈의 등록부터 해결까지 평균 일수(소수 첫째 자리 반올림). 하루가 안 되면 "1일 미만" | 시안("평균 해결 2.1일 · 최근 90일 기준")과 기존 스펙의 판매자 자동 지표. 정의가 없는 해결률은 뺐다 |
| 동시 변경 | 댓글, 상태 변경, 재오픈, 공개 전환은 `IssueRepository.findWithLockById`(`PESSIMISTIC_WRITE`)로 이슈 행을 잠근 뒤 처리한다 | Hibernate는 바뀐 엔티티의 모든 컬럼을 UPDATE한다. 판매자의 첫 댓글과 상태 변경이 동시에 끝나면 한쪽이 다른 쪽을 옛 값으로 덮어쓴다. 잠금을 빼면 `commentAndStatusChangeAtTheSameMomentDoNotOverwriteEachOther`가 실패하는 것을 확인했다 |
| 알림 | 새 이슈는 판매자(`ISSUE_OPENED`, 새 값), 새 댓글은 작성자와 판매자 가운데 쓴 사람이 아닌 쪽, 상태 변경은 작성자, 재오픈은 판매자에게 간다. 탈퇴한 회원에게는 보내지 않는다. 문구에 이슈 제목은 넣지 않는다 | 스펙 7.7은 상태 변경과 새 댓글만 적었지만, 72시간 응답률을 지키려면 판매자가 새 이슈를 알아야 한다. enum 컬럼이 `varchar(30)`이라 값 추가는 스키마 변경이 아니다. 제목을 빼면 비공개 이슈와 `message` 255자를 신경 쓰지 않아도 된다 |
| 닉네임 가림 | 이슈 목록, 본문, 댓글에서 구매자 닉네임은 "윤**"으로 보인다. 판매자, 관리자, 탈퇴한 회원("탈퇴한 회원"), 보는 사람 자신은 그대로 | 시안. 누가 무엇을 샀는지가 공개 페이지에 드러나지 않는다 |
| 구매 인증 배지 | 지금 그 상품의 결제·구매 확정 주문이 있는 사람에게만 붙는다. 환불하면 사라진다 | 작성 당시가 아니라 지금 상태를 보여 준다 |
| 댓글 | 구매자(작성자가 아니어도 된다), 판매자, 관리자가 쓴다. 환불한 회원은 쓰지 못한다. 닫힌 이슈에도 쓸 수 있다. 본문과 같이 마크다운이다 | 스펙 7.3. 시안의 "댓글을 입력하세요 (마크다운 지원)" |
| 길이 | 제목 100자, 본문 10,000자, 환경 100자, 댓글 5,000자, 반려 사유 500자 | 컬럼(varchar 100·500, TEXT 64KB)을 넘지 않는다. TEXT는 4바이트 문자로 채워도 여유가 있다 |
| 목록 | 상태 필터는 열림(열림·확인됨·진행 중), 닫힘(해결됨·반려), 전체. 유형 칩은 여러 개를 고르는 링크다. 최신순, 20개씩. 다른 사람의 비공개 이슈는 목록과 이슈 수에서 빠진다(작성자, 판매자, 관리자는 본다) | 스펙 11장(공감, 라벨 제거)에 따라 공감순 정렬도 뺐다. 반려도 들어가므로 "해결" 대신 "닫힘"이라 부른다 |
| M03 화면 | 목록과 상세를 한 템플릿(`issue/issues.html`)으로 그린다. 상세 주소는 목록의 조건과 페이지를 이어받는다. 960px 이하에서는 고른 이슈가 목록보다 먼저 나온다 | 시안의 두 칸 배치. 시안은 `.layout-aside`에 인라인 `grid-template-columns`를 줘서 좁은 화면 규칙을 덮어쓰므로 `issues.css`의 `.issue-layout`으로 옮겼다 |
| 이슈 번호 | `#{issue.id}`(사이트 전체 일련번호) | 상품별 번호에는 컬럼이 필요하다(테이블 동결) |
| 작성자의 비공개 신청 | 하지 않는다. 비공개 전환은 판매자만 한다 | 스펙 7.3. 보안 제보가 판매자가 전환하기 전까지 공개되는 점은 사람에게 묻는다 |
| O01 위치 | `user/controller/CreatorPageController`, `user/service/CreatorProfileService`, `templates/user/creator.html`, 주소 `/creators/{userId:\d+}` | `creator/`와 `templates/creator/`는 팀원 3의 것이다. 숫자가 아닌 주소는 404 |
| O01 대상 | 판매자 프로필이 있고 활동 중인 회원만. 일반 회원, 탈퇴한 판매자, 없는 id는 404. M02와 M03은 탈퇴한 판매자에게 프로필 링크를 걸지 않는다 | 스펙 6.4: 탈퇴한 판매자는 제작자로 보이지 않는다 |
| O01 지표 | 평균 별점(공개 상품 평점을 리뷰 수로 가중 평균), 외주 완료·진행 중 건수, 이슈 응답률, 평균 이슈 해결. 시안의 재의뢰율, 해결률, 선호 기간, 최대 진행 수, 신고 링크는 뺐다 | 데이터나 정의가 없다. 스펙 11장의 본인인증 배지, 평균 응답 시간 제거 |
| O01 외주 이력 | 끝난 계약만, 의뢰인의 프로젝트 이름 없이 "모바일 앱 외주 · 4주 · 300만원대 · 2026.09 완료"로 보인다 | 계약 제목은 의뢰인이 쓴 것이고 계약 당사자만 보는 정보다(스펙 8.1의 O04). 이름까지 공개할지는 사람에게 묻는다 |
| O01 버튼 | "문의하기", "외주 요청"은 외주 단계에서 붙인다. 본인이 보면 "프로필 수정"(`/me#settings`)이 보인다 | 채팅방과 요청 API가 아직 없다. M02의 "문의하기"와 같은 처리 |
| 포트폴리오 링크 | `http://`나 `https://`로 시작할 때만 링크로 보이고, 아니면 숨긴다 | U01 입력은 주소 형식을 검사하지 않는다(T9 리뷰). `javascript:` 주소가 클릭으로 실행되지 않게 한다 |
| 리뷰 탭 | M02처럼 `<div id="reviews" data-seller-id="{userId}">`와 `review.js`만 둔다 | 스펙 7.11. 내용은 팀원 1이 채운다 |
| 테스트 도우미 | `testProducts.pendingVersion(product, "2.0.0")`(실제 `addVersion`을 거친다), `testProducts.productFile(...)`, `testIssues.buyer/pay/open` | 2단계 최종 리뷰에서 넘어온 항목. 이슈 테스트마다 구매자 준비를 반복하지 않는다 |
| 엔티티 | `Issue`, `IssueComment`는 바꾸지 않는다 | 필요한 상태 메서드와 검사가 1단계에 모두 있다. 버전 소속과 승인, 길이, 권한은 서비스와 DTO가 확인한다 |

## 앞 단계에서 넘어온 항목

| 출처 | 항목 | 처리 |
|---|---|---|
| 2단계 최종 리뷰(S2T10) | 이슈 "발생 버전" 선택지는 승인된 버전만 | Task 1(`pendingOrOtherProductsVersionCannotBeChosen`), Task 4(작성 창 선택지, `buyerGetsTheFormWithApprovedVersionsEvenWhileTheProductIsUnderReview`). 해결 버전도 같다(Task 2 `statusesCannotBeSkippedAndResolveNeedsAnApprovedVersion`, Task 4) |
| 2단계 최종 리뷰(S2T10) | `testProducts.pendingVersion(product, "2.0.0")`을 만들어 Task 10의 두 테스트에서 쓰기 | Task 1 Step 1. `ProductVersionApprovalTest`와 `ProductVersionAutoApprovalTest`의 "파일 저장 + `addVersion`" 반복을 대신한다 |
| 2단계 최종 리뷰(S2T10) | `ProductDetailService`의 방문자용 버전 필터에 닿는 테스트가 없음 | 남긴다. 공개 상품에 버전을 올리면 `addVersion`이 상품을 재심사로 보내므로, 공개 상품이 심사 대기 버전을 갖는 상태는 여전히 만들 수 없다 |
| T9 리뷰, 스펙 6.4 | 탈퇴한 판매자는 제작자로 보이지 않기 | Task 5(O01 404, `nonSellersWithdrawnSellersAndUnknownIdsAreNotFound`), Task 3과 4(M02·M03에서 링크 없음, `withdrawnSellersCardHasNoProfileLink`). 제작자 목록은 팀원 3, AI 추천은 4단계 |
| T9 리뷰 | 탈퇴 뒤에도 남는 판매자 소개, 포트폴리오, 한 줄 소개 | O01이 404라 보이지 않는다. 값을 지우는 일은 스펙 15장 후보로 남긴다 |
| T9 리뷰 | `portfolioUrl` 주소 검사 없음 | Task 5: http(s)만 링크로 보인다(`portfolioLinkIsOnlyForWebAddressesAndEmptyProfileHasFallbacks`). 입력 검사는 마무리 단계의 U01 정리로 남긴다 |
| 2단계 알려진 공백 | M02의 이슈 탭과 제작자 링크가 404 | Task 4(M03), Task 5(O01) |
| 2단계 결정 | M02 판매자 카드의 이슈 응답률 | Task 3(평균 해결 시간과 이슈 탭의 열린 수도, `productPageShowsOpenIssueCountAndSellerMetrics`) |
| 2단계 결정 | U01 "내 이슈" 탭 | Task 6. 구매 내역의 "이슈 남기기"(`/products/{id}/issues#new`가 작성 창을 바로 연다)도 함께 |
| 2단계 결정 | M02 "문의하기", O01 "문의하기·외주 요청" | 외주 단계로 넘긴다. 채팅방 API가 그때 생긴다 |
| 스펙 7.12 | 이슈 본문과 판매자 소개는 `MarkdownRenderer` | Task 4(본문과 댓글. `detailShowsSafeMarkdownAndTheStatusHistory`가 스크립트 이스케이프와 `/api/` 이미지 제거를 본다), Task 5(소개) |
| 스펙 7.7 | 이슈 상태 변경과 새 댓글 알림 | Task 2. 새 이슈 알림은 Task 1 |
| 팀원 2 안내서 | "미응답 이슈"의 정의 | Task 7: "판매자 댓글이 없는 열린 이슈"로 맞추고, 응답률은 `IssueStatsService.forSeller`를 부르게 한다 |

## Global Constraints

- Java 21, Spring Boot `4.1.1`, Gradle `9.7.1`, MySQL `8.0`. 버전을 올리지 않는다. 이 단계에서 새 라이브러리는 없다.
- 루트 패키지 `kr.ac.mjc.codemarket`. 기능 폴더 안은 `controller/service/repository/model/dto`.
- API 응답은 항상 `{ "success", "message", "data" }`. 실패도 같은 형식이고 HTTP 상태 코드를 구분한다.
- 엔티티에 공개 setter를 두지 않는다. 상태는 도메인 메서드로만 바꾸고, 잘못된 순서면 `BusinessException.conflict`를 던진다.
- 금액은 `long` 원 단위. 요율 계산은 `BigDecimal`이고 원 미만은 버린다.
- 현재 시각은 `Clock` 빈에서 얻는다. 시간대는 `Asia/Seoul`이다.
- 비밀값을 Git에 올리지 않는다. 비밀번호와 토큰은 로그와 API 응답에 넣지 않는다.
- enum 컬럼은 `columnDefinition = "varchar(30)"`으로 둔다.
- `spring.jpa.open-in-view`는 `false`다. 템플릿과 API에는 엔티티가 아니라 DTO를 넘기고, 지연 로딩은 `@Transactional(readOnly = true)` 서비스 안에서 끝낸다. 테스트에서 지연 컬렉션을 고칠 때는 `TransactionTemplate` 안에서 한다.
- 테스트는 `docker compose up -d db`로 띄운 MySQL(3307)을 쓴다. H2를 쓰지 않는다. 결제는 테스트에서 `FakePaymentGateway`를 쓴다.
- Git Bash에서 Gradle을 실행할 때는 먼저 `export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1"`을 실행한다. IntelliJ에서는 JDK 21을 고른다.
- 작업 시작 전에 Docker Desktop을 켠다. 커밋 메시지는 `type: 설명` 형식으로 쓴다.
- 요청 DTO의 숫자와 참·거짓은 감싼 타입(`Long`, `Integer`, `Boolean`)과 `@NotNull`, `@AssertTrue`로 받는다. Jackson 3은 원시 타입 값이 빠지면 이유 없는 400을 낸다.
- 화면에서 API를 부르는 버튼은 모두 `api.busy(button, async () => { ... })`로 감싸고, 성공 뒤 동작은 같은 함수 안에 쓴다. 요청 전에 묻는 `confirm()`은 `api.busy` 밖에서 한다.
- `th:utext`는 `MarkdownRenderer.render()`의 결과에만 쓴다. 나머지 사용자 입력은 `th:text`, 스크립트에서는 `textContent`로 넣고 `innerHTML`에 넣지 않는다. 회원이 쓴 주소를 `href`에 넣을 때는 http(s)인지 먼저 확인한다.
- 남의 비공개 자원(볼 수 없는 상품의 이슈, 남의 비공개 이슈)은 404로 숨긴다. 볼 수는 있지만 할 수 없는 일(구매하지 않은 회원의 이슈 작성, 판매자가 아닌 사람의 상태 변경)은 403이다.
- 템플릿에서 `th:each`와 `th:replace`를 한 요소에 같이 쓰지 않는다. `<th:block th:each="...">` 안에 둔다.
- `SecurityConfig`는 바꾸지 않는다. `/products/**`와 `/creators/*`는 이미 공개이고, `/api/**`의 쓰기는 로그인이 필요하다.
- 이슈의 열람 권한은 `IssueAccess`, 쓰기는 `IssueService`, 화면 읽기는 `IssueQueryService`, 판매자 지표는 `IssueStatsService`에만 둔다. 컨트롤러는 권한을 판단하지 않는다.
- 핵심 코드는 팀원 코드에 의존하지 않는다. O01의 리뷰 탭은 자리와 스크립트 태그뿐이다.
- 이 계획은 2026-11-07의 `feat/market` 109ba6a(2단계 완료, 테스트 424개)를 기준으로 썼다. 기존 코드 파일을 바꾸는 블록은 그 파일 전체이므로 그대로 덮어쓴다. 문서(스펙, 팀원 안내서)는 파일 전체 대신 바꿀 문장을 적었다.

## 단계를 마친 뒤 점검

모든 Task가 끝나면 앱을 띄워 이슈 흐름과 프로필을 브라우저로 따라간다(스펙 12장의 브라우저 점검은 마무리 단계에서 다시 한다). Task 7이 샘플 이슈를 바꾸므로 기존 개발 DB는 `docker compose down -v`로 지우고 시작한다.

```bash
docker compose up -d db
cd codemarket && ./gradlew bootRun --args='--spring.profiles.active=dev'
```

- 비회원: ExcelBot Pro 상세 → 이슈 탭("3 열림") → 목록에 다른 사람의 비공개 이슈가 없음, 마스킹된 이름("김**") → 닫힘 필터의 "v2.3.1에서 해결" → 이슈 상세 → "로그인하고 이슈 남기기" → 로그인 뒤 같은 목록으로 돌아온다.
- `minjun@example.com`: `/me#issues`에서 내 이슈 4개 → 구매 내역의 "이슈 남기기" → 작성 창이 바로 열리고 발생 버전은 v2.3.1(최신), v2.3.0만 → 이슈 등록 → 댓글.
- `jihun@example.com`: 그 이슈에서 확인됨 → 진행 중 → 해결됨(v2.3.1), 다른 이슈는 반려(사유) → 비공개로 바꾸기. 비회원 창에서 비공개 이슈가 404인지 본다. `minjun`으로 반려된 이슈를 다시 연다.
- `/creators/2`(박지훈), `/creators/3`(이서연): 지표, 판매 상품, 외주 이력, 소개, 기술 스택. `/creators/1`(구매자)은 404.
- 390px 폭과 다크 모드에서 가로 스크롤과 깨진 색이 없는지 본다. M03 상세는 좁은 화면에서 이슈가 목록보다 먼저 나온다.
- `/js/review.js` 404는 팀원 1의 파일이 아직 없어서이므로 정상이다.


---

### Task 1: 이슈 작성 API와 이슈 테스트 도우미

구매자가 `POST /api/products/{id}/issues`로 이슈를 남긴다. 결제했고 환불하지 않은 회원만 쓰고(403), 볼 수 없는 상품이면 404다. 공개 상품은 누구나 보지만, 숨김·재심사 중인 상품은 판매자, 관리자, 구매자만 본다. 이 열람 규칙은 이후 Task가 모두 쓰므로 `IssueAccess` 한곳에 둔다. 발생 버전은 고르지 않아도 되고, 고르면 이 상품의 승인된 버전이어야 한다(심사 대기 버전과 다른 상품의 버전은 400). 이슈가 올라오면 판매자에게 새 알림 종류 `ISSUE_OPENED`로 알린다(탈퇴한 판매자는 제외).

함께 테스트 도우미를 만든다. `testProducts.pendingVersion(product, "2.0.0")`은 판매자가 버전을 올리는 것과 똑같이 `SellerProductService.addVersion`을 거친다(자동 승인이 꺼진 테스트에서는 심사 대기 버전이 되고 공개 상품은 재심사로 간다). 2단계 Task 10의 두 테스트에 있던 "파일 저장 + `addVersion`" 반복을 이 도우미로 바꾼다. `testIssues`는 결제를 마친 구매자와 그 구매자의 이슈를 한 줄로 만든다.

**Files:**
- Modify (test): `codemarket/src/test/java/kr/ac/mjc/codemarket/support/TestProducts.java`
- Modify (test): `codemarket/src/test/java/kr/ac/mjc/codemarket/support/TestSupportConfig.java`
- Modify (test): `codemarket/src/test/java/kr/ac/mjc/codemarket/support/IntegrationTestBase.java`
- Create (test): `codemarket/src/test/java/kr/ac/mjc/codemarket/support/TestIssues.java`
- Modify (test): `codemarket/src/test/java/kr/ac/mjc/codemarket/market/ProductVersionApprovalTest.java`
- Modify (test): `codemarket/src/test/java/kr/ac/mjc/codemarket/market/ProductVersionAutoApprovalTest.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/notification/model/NotificationType.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/repository/IssueRepository.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/service/IssueAccess.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/dto/IssueRequests.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/service/IssueService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/controller/IssueApiController.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/issue/IssueCreateTest.java`

**Interfaces:**
- Consumes: `OrderQueryService.hasPurchased(userId, productId)`, `NotificationService.notify(userId, type, message, link)`, `Issue` 생성자, `ProductVersion.isApproved()`, `SellerProductService.addVersion`(테스트 도우미)
- Produces: `IssueAccess.viewableProduct(long productId, Long viewerId, boolean admin) → Product`(볼 수 없으면 404 "상품을 찾을 수 없습니다."), `canViewProduct(Product, Long, boolean)`, `canViewIssue(Issue, Long, boolean)`, `viewableIssue(long issueId, Long viewerId, boolean admin) → Issue`(404 "이슈를 찾을 수 없습니다."), `lockedIssue(...)`(같은 검사 + 행 잠금), `canWrite(Product, Long viewerId)`
- Produces: `IssueService.create(long productId, long userId, boolean admin, CreateIssueRequest) → IssueCreated(long id)`, `POST /api/products/{productId}/issues` 본문 `{type, title, body, environment, affectedVersionId}`
- Produces: `NotificationType.ISSUE_OPENED`, `IssueRepository.findWithLockById(Long)`
- Produces (test): `testProducts.pendingVersion(Product, String version) → ProductVersion`, `testProducts.productFile(User owner, String name, String content) → StoredFile`, `testIssues.buyer(Product, String email, String nickname) → User`, `testIssues.pay(Product, User) → long`(주문 id), `testIssues.open(Product, User, IssueType, String title) → long`(이슈 id), `IntegrationTestBase.testIssues`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

테스트 도우미와 2단계 테스트 두 개를 고치고, 새 테스트를 쓴다.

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
import kr.ac.mjc.codemarket.market.dto.ProductRequests.VersionRequest;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.market.service.SellerProductService;
import kr.ac.mjc.codemarket.user.model.User;

/** 테스트용 상품을 DB에 바로 만든다. 만든 상품은 공개 상태이고, 등급 하나와 실제 파일이 있는 버전 1.0.0을 가진다. */
public class TestProducts {

    private final ProductRepository products;
    private final LicenseTierRepository tiers;
    private final ProductVersionRepository versions;
    private final StoredFileRepository files;
    private final FileStorage storage;
    private final SellerProductService sellerProducts;
    private final Clock clock;

    public TestProducts(ProductRepository products, LicenseTierRepository tiers, ProductVersionRepository versions,
            StoredFileRepository files, FileStorage storage, SellerProductService sellerProducts, Clock clock) {
        this.products = products;
        this.tiers = tiers;
        this.versions = versions;
        this.files = files;
        this.storage = storage;
        this.sellerProducts = sellerProducts;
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

    /** 내용이 "<제목> <버전>"인 실제 파일을 저장소에 쓰고 버전을 만든다. 공개 상품의 버전은 승인된 상태로 만든다. */
    public ProductVersion version(Product product, String version) {
        StoredFile file = productFile(product.getSeller(), product.getTitle() + "-" + version + ".zip", product.getTitle() + " " + version);
        ProductVersion created = new ProductVersion(product, version, version + " 변경 내용", file);
        if (product.getStatus() == ProductStatus.PUBLISHED) {
            created.approve(LocalDateTime.now(clock));
        }
        return versions.save(created);
    }

    /**
     * 판매자가 새 버전을 올리는 것과 똑같이 SellerProductService.addVersion을 거친다. 테스트 기본값(자동 승인 꺼짐)이면
     * 이 버전은 심사 대기이고, 공개 상품은 재심사(IN_REVIEW)로 돌아간다. 자동 승인을 켠 테스트에서는 바로 승인된다.
     * product는 testProducts.published가 돌려준 객체를 넘긴다(판매자를 트랜잭션 밖에서 읽는다).
     */
    public ProductVersion pendingVersion(Product product, String version) {
        StoredFile file = productFile(product.getSeller(), product.getTitle() + "-" + version + ".zip", product.getTitle() + " " + version);
        long id = sellerProducts.addVersion(product.getId(), product.getSeller().getId(),
                new VersionRequest(version, version + " 변경 내용", file.getId())).id();
        return versions.findById(id).orElseThrow();
    }

    /** 실제 내용이 있는 비공개 상품 파일. 버전 등록 API에 넘길 파일 id가 필요할 때 쓴다. */
    public StoredFile productFile(User owner, String name, String content) {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        String key = storage.save(new ByteArrayInputStream(bytes));
        return files.save(new StoredFile(owner, name, key, bytes.length, "application/octet-stream", false));
    }

    public StoredFile image(User owner) {
        return files.save(new StoredFile(owner, "shot.png", UUID.randomUUID().toString(), 10, "image/png", true));
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/support/TestIssues.java`**

```java
package kr.ac.mjc.codemarket.support;

import kr.ac.mjc.codemarket.issue.dto.IssueRequests.CreateIssueRequest;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.issue.service.IssueService;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.order.service.OrderService;
import kr.ac.mjc.codemarket.user.model.User;

/** 이슈 테스트의 준비: 결제를 마친 구매자와, 그 구매자가 API와 같은 경로(IssueService.create)로 남긴 이슈. */
public class TestIssues {

    private final TestUsers testUsers;
    private final TestProducts testProducts;
    private final OrderService orders;
    private final IssueService issues;

    public TestIssues(TestUsers testUsers, TestProducts testProducts, OrderService orders, IssueService issues) {
        this.testUsers = testUsers;
        this.testProducts = testProducts;
        this.orders = orders;
        this.issues = issues;
    }

    /** 상품의 첫 등급을 결제까지 마친 회원을 만든다. */
    public User buyer(Product product, String email, String nickname) {
        User buyer = testUsers.create(email, nickname);
        pay(product, buyer);
        return buyer;
    }

    /** 이미 있는 회원이 상품의 첫 등급을 결제한다. 주문 id를 돌려준다. */
    public long pay(Product product, User buyer) {
        long orderId = orders.create(buyer.getId(), testProducts.firstTier(product).getId());
        orders.pay(orderId, buyer.getId(), true);
        return orderId;
    }

    /** 구매자가 발생 버전 없이 이슈를 남긴다. 이슈 id를 돌려준다. */
    public long open(Product product, User author, IssueType type, String title) {
        return issues.create(product.getId(), author.getId(), false,
                new CreateIssueRequest(type, title, title + " 본문", null, null)).id();
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/support/TestSupportConfig.java`**

```java
package kr.ac.mjc.codemarket.support;

import java.time.Clock;
import kr.ac.mjc.codemarket.common.file.FileStorage;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.issue.service.IssueService;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.market.service.SellerProductService;
import kr.ac.mjc.codemarket.order.service.OrderService;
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
            StoredFileRepository files, FileStorage storage, SellerProductService sellerProducts, Clock clock) {
        return new TestProducts(products, tiers, versions, files, storage, sellerProducts, clock);
    }

    @Bean
    public TestIssues testIssues(TestUsers testUsers, TestProducts testProducts, OrderService orders, IssueService issues) {
        return new TestIssues(testUsers, testProducts, orders, issues);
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
    protected TestIssues testIssues;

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

**`codemarket/src/test/java/kr/ac/mjc/codemarket/market/ProductVersionApprovalTest.java`**

```java
package kr.ac.mjc.codemarket.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.ProductRequest;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.TierRequest;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.market.service.MarketQueryService;
import kr.ac.mjc.codemarket.market.service.ProductService;
import kr.ac.mjc.codemarket.market.service.SellerProductService;
import kr.ac.mjc.codemarket.order.dto.PurchaseView;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.order.service.MyPurchaseService;
import kr.ac.mjc.codemarket.order.service.OrderService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** 새 버전은 상품이 승인될 때까지 기존 구매자에게 열리지 않고, 다른 사이트에서 연 다운로드는 거절된다. */
class ProductVersionApprovalTest extends IntegrationTestBase {

    @Autowired
    private SellerProductService sellerProducts;
    @Autowired
    private ProductService productService;
    @Autowired
    private MarketQueryService market;
    @Autowired
    private MyPurchaseService purchases;
    @Autowired
    private OrderService orderService;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private ProductRepository products;
    @Autowired
    private ProductVersionRepository versions;

    private User seller;
    private User buyer;
    private User admin;
    private Product product;
    private ProductVersion v1;
    private long orderId;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        buyer = testUsers.create("buyer@example.com", "김민준");
        admin = testUsers.createAdmin("admin@example.com", "운영자");
        product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        v1 = versions.findByProductIdOrderByIdDesc(product.getId()).getFirst();
        orderId = orderService.create(buyer.getId(), testProducts.firstTier(product).getId());
        orderService.pay(orderId, buyer.getId(), true);
    }

    private ResultActions download(User as, ProductVersion version) throws Exception {
        return mvc.perform(get("/api/products/" + product.getId() + "/versions/" + version.getId() + "/download")
                .with(user(testUsers.principal(as))));
    }

    private ResultActions downloadFrom(String site, ProductVersion version) throws Exception {
        return mvc.perform(get("/api/products/" + product.getId() + "/versions/" + version.getId() + "/download")
                .with(user(testUsers.principal(buyer))).header("Sec-Fetch-Site", site));
    }

    private ProductStatus statusOf() {
        return products.findById(product.getId()).orElseThrow().getStatus();
    }

    private OrderStatus orderStatus() {
        return orders.findById(orderId).orElseThrow().getStatus();
    }

    private boolean approved(ProductVersion version) {
        return versions.findById(version.getId()).orElseThrow().isApproved();
    }

    private PurchaseView purchase() {
        return purchases.purchases(buyer.getId()).getFirst();
    }

    private String cardMeta() {
        return market.cards(List.of(product)).getFirst().meta();
    }

    @Test
    void buyerCannotGetPendingVersionButKeepsLastApproved() throws Exception {
        ProductVersion v2 = testProducts.pendingVersion(product, "2.0.0");

        assertThat(statusOf()).isEqualTo(ProductStatus.IN_REVIEW);
        assertThat(approved(v2)).isFalse();

        download(buyer, v2).andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("파일을 찾을 수 없습니다."));
        assertThat(orderStatus()).isEqualTo(OrderStatus.PAID);

        assertThat(purchase().downloadVersion()).isEqualTo("1.0.0");
        assertThat(purchase().downloadVersionId()).isEqualTo(v1.getId());
        assertThat(cardMeta()).contains("v1.0.0").doesNotContain("2.0.0");

        download(seller, v2).andExpect(status().isOk());
        download(admin, v2).andExpect(status().isOk());
        download(buyer, v1).andExpect(status().isOk());
        assertThat(orderStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void adminApprovalOpensPendingVersionToBuyers() throws Exception {
        ProductVersion v2 = testProducts.pendingVersion(product, "2.0.0");

        productService.approve(product.getId());

        assertThat(statusOf()).isEqualTo(ProductStatus.PUBLISHED);
        ProductVersion approvedVersion = versions.findById(v2.getId()).orElseThrow();
        assertThat(approvedVersion.getApprovedAt()).isEqualTo(LocalDateTime.now(clock));
        download(buyer, v2).andExpect(status().isOk());
        assertThat(cardMeta()).contains("v2.0.0");
        assertThat(purchase().downloadVersion()).isEqualTo("2.0.0");
    }

    @Test
    void versionStaysPendingThroughRejectionUntilApproved() throws Exception {
        ProductVersion v2 = testProducts.pendingVersion(product, "2.0.0");
        productService.reject(product.getId(), "파일을 다시 확인해 주세요.");

        assertThat(approved(v2)).isFalse();
        download(buyer, v2).andExpect(status().isNotFound());

        long shot = testProducts.image(seller).getId();
        sellerProducts.update(product.getId(), seller.getId(), new ProductRequest(ProductType.SOURCE, ProductCategory.AUTOMATION, "ExcelBot Pro",
                "요약", "설명", null, List.of(shot), List.of("Windows"), List.of("Python"),
                List.of(new TierRequest(LicenseTierType.PERSONAL, 29_000L, null))));
        sellerProducts.submit(product.getId(), seller.getId());
        assertThat(statusOf()).isEqualTo(ProductStatus.IN_REVIEW);
        assertThat(approved(v2)).isFalse();
        download(buyer, v2).andExpect(status().isNotFound());

        productService.approve(product.getId());

        assertThat(approved(v2)).isTrue();
        download(buyer, v2).andExpect(status().isOk());
    }

    @Test
    void downloadFromAnotherSiteIsRefusedBeforeConfirming() throws Exception {
        downloadFrom("cross-site", v1).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("이 사이트 안에서 내려받아 주세요."));
        downloadFrom("same-site", v1).andExpect(status().isForbidden());
        assertThat(orderStatus()).isEqualTo(OrderStatus.PAID);

        downloadFrom("same-origin", v1).andExpect(status().isOk());
        assertThat(orderStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void subresourceRequestsFromThisSiteDoNotConfirmThePurchase() throws Exception {
        String url = "/api/products/" + product.getId() + "/versions/" + v1.getId() + "/download";
        mvc.perform(get(url).with(user(testUsers.principal(buyer)))
                        .header("Sec-Fetch-Site", "same-origin").header("Sec-Fetch-Mode", "no-cors").header("Sec-Fetch-Dest", "image"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("이 사이트 안에서 내려받아 주세요."));
        assertThat(orderStatus()).isEqualTo(OrderStatus.PAID);

        mvc.perform(get(url).with(user(testUsers.principal(buyer)))
                        .header("Sec-Fetch-Site", "same-origin").header("Sec-Fetch-Mode", "navigate").header("Sec-Fetch-Dest", "document"))
                .andExpect(status().isOk());
        assertThat(orderStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void crossSiteIsRefusedWithSiteMessageEvenForNonBuyerOrMissingVersion() throws Exception {
        User stranger = testUsers.create("stranger@example.com", "낯선이");
        mvc.perform(get("/api/products/" + product.getId() + "/versions/" + v1.getId() + "/download")
                        .with(user(testUsers.principal(stranger))).header("Sec-Fetch-Site", "cross-site"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("이 사이트 안에서 내려받아 주세요."));
        mvc.perform(get("/api/products/" + product.getId() + "/versions/999999999/download")
                        .with(user(testUsers.principal(buyer))).header("Sec-Fetch-Site", "cross-site"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("이 사이트 안에서 내려받아 주세요."));
    }

    @Test
    void sellerAndAdminGetDownloadLinkForPendingVersionButVisitorsDoNot() throws Exception {
        ProductVersion v2 = testProducts.pendingVersion(product, "2.0.0");
        String href = "/api/products/" + product.getId() + "/versions/" + v2.getId() + "/download";
        String path = "/products/" + product.getId();

        mvc.perform(get(path).with(user(testUsers.principal(admin))))
                .andExpect(status().isOk()).andExpect(content().string(containsString(href)));
        mvc.perform(get(path).with(user(testUsers.principal(seller))))
                .andExpect(status().isOk()).andExpect(content().string(containsString(href)));

        productService.approve(product.getId());
        mvc.perform(get(path)).andExpect(status().isOk()).andExpect(content().string(not(containsString("/download"))));
        mvc.perform(get(path).with(user(testUsers.principal(buyer))))
                .andExpect(status().isOk()).andExpect(content().string(not(containsString("/download"))));
    }

    @Test
    void downloadWithNoneOrNoHeaderProceeds() throws Exception {
        downloadFrom("none", v1).andExpect(status().isOk());
        download(buyer, v1).andExpect(status().isOk());
    }

    @Test
    void sellerAndAdminSeePendingVersionOnDetailAndFormButVisitorsDoNot() throws Exception {
        testProducts.pendingVersion(product, "2.0.0");
        String path = "/products/" + product.getId();

        mvc.perform(get(path).with(user(testUsers.principal(seller))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("심사 대기")))
                .andExpect(content().string(containsString("v2.0.0")));
        mvc.perform(get(path).with(user(testUsers.principal(admin))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("심사 대기")));
        mvc.perform(get("/seller/products/" + product.getId() + "/edit").with(user(testUsers.principal(seller))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("심사 대기")));

        // 재심사 중인 상품은 일반 방문자에게 404이고, 승인되면 방문자에게도 새 버전이 보인다.
        mvc.perform(get(path)).andExpect(status().isNotFound());
        productService.approve(product.getId());
        mvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("v2.0.0")))
                .andExpect(content().string(not(containsString("심사 대기"))));
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/market/ProductVersionAutoApprovalTest.java`**

```java
package kr.ac.mjc.codemarket.market;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.ProductRequest;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.TierRequest;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.VersionRequest;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.market.service.SellerProductService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

/** 자동 승인이 켜져 있으면 공개 상품에 올린 새 버전은 바로 승인된다. */
@TestPropertySource(properties = "app.product.auto-approve=true")
class ProductVersionAutoApprovalTest extends IntegrationTestBase {

    @Autowired
    private SellerProductService sellerProducts;
    @Autowired
    private ProductRepository products;
    @Autowired
    private ProductVersionRepository versions;

    @Test
    void newVersionIsApprovedAtOnceWhenProductStaysPublished() {
        User seller = testUsers.createSeller("seller@example.com", "박지훈");
        Product product = testProducts.published(seller, "ExcelBot Pro", 29_000);

        ProductVersion version = testProducts.pendingVersion(product, "2.0.0");

        assertThat(products.findById(product.getId()).orElseThrow().getStatus()).isEqualTo(ProductStatus.PUBLISHED);
        assertThat(version.isApproved()).isTrue();
    }

    @Test
    void submitPublishesDraftAndApprovesItsVersion() {
        User seller = testUsers.createSeller("seller@example.com", "박지훈");
        long shot = testProducts.image(seller).getId();
        long productId = sellerProducts.create(seller.getId(), new ProductRequest(ProductType.SOURCE, ProductCategory.AUTOMATION, "ExcelBot Pro",
                "요약", "설명", null, List.of(shot), List.of("Windows"), List.of("Python"),
                List.of(new TierRequest(LicenseTierType.PERSONAL, 29_000L, null))));
        long fileId = testProducts.productFile(seller, "v1.zip", "v1").getId();
        long versionId = sellerProducts.addVersion(productId, seller.getId(), new VersionRequest("1.0.0", "첫 버전", fileId)).id();

        sellerProducts.submit(productId, seller.getId());

        assertThat(products.findById(productId).orElseThrow().getStatus()).isEqualTo(ProductStatus.PUBLISHED);
        assertThat(versions.findById(versionId).orElseThrow().isApproved()).isTrue();
    }

    @Test
    void updatingPublishedProductKeepsItPublishedAndApprovesPendingVersion() {
        User seller = testUsers.createSeller("seller@example.com", "박지훈");
        Product product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        long shot = testProducts.image(seller).getId();
        long versionId = testProducts.pendingVersion(product, "2.0.0").getId();

        sellerProducts.update(product.getId(), seller.getId(), new ProductRequest(ProductType.SOURCE, ProductCategory.AUTOMATION, "ExcelBot Pro",
                "요약", "설명", null, List.of(shot), List.of("Windows"), List.of("Python"),
                List.of(new TierRequest(LicenseTierType.PERSONAL, 29_000L, null))));

        assertThat(products.findById(product.getId()).orElseThrow().getStatus()).isEqualTo(ProductStatus.PUBLISHED);
        assertThat(versions.findById(versionId).orElseThrow().isApproved()).isTrue();
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/issue/IssueCreateTest.java`**

```java
package kr.ac.mjc.codemarket.issue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.issue.model.Issue;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.issue.repository.IssueRepository;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.service.PurchaseService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.ResultActions;

/** 이슈는 결제했고 환불하지 않은 구매자만 남긴다. 발생 버전은 구매자에게 열린 버전만 고른다(스펙 7.3, 2단계 Task 10). */
class IssueCreateTest extends IntegrationTestBase {

    @Autowired
    private IssueRepository issues;
    @Autowired
    private ProductRepository products;
    @Autowired
    private ProductVersionRepository versions;
    @Autowired
    private PurchaseService purchases;
    @Autowired
    private JdbcTemplate jdbc;

    private User seller;
    private User buyer;
    private Product product;
    private ProductVersion v1;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        v1 = versions.findByProductIdOrderByIdDesc(product.getId()).getFirst();
        buyer = testIssues.buyer(product, "buyer@example.com", "김민준");
    }

    private Map<String, Object> bug(Long versionId) {
        Map<String, Object> body = new HashMap<>();
        body.put("type", "BUG");
        body.put("title", "  암호가 걸린 파일에서 멈춥니다  ");
        body.put("body", "**재현 방법**\n1. 암호 파일 열기");
        body.put("environment", " Windows 11 ");
        body.put("affectedVersionId", versionId);
        return body;
    }

    private MockHttpServletRequestBuilder request(Map<String, Object> body) {
        return post("/api/products/" + product.getId() + "/issues").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(body));
    }

    private ResultActions create(User as, Map<String, Object> body) throws Exception {
        return mvc.perform(request(body).with(user(testUsers.principal(as))));
    }

    private static long id(ResultActions result) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.data.id")).longValue();
    }

    /** 이슈 알림의 "받는 사람 id 종류 링크" 줄. 구매할 때 판매자에게 가는 주문 알림은 뺀다. */
    private List<String> notifications() {
        return jdbc.queryForList("select concat(user_id, ' ', type, ' ', link) from notification where type like 'ISSUE%' order by id", String.class);
    }

    @Test
    void buyerOpensIssueAndSellerIsNotified() throws Exception {
        long id = id(create(buyer, bug(v1.getId())).andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true)));

        Issue issue = issues.findById(id).orElseThrow();
        assertThat(issue.getTitle()).isEqualTo("암호가 걸린 파일에서 멈춥니다");
        assertThat(issue.getBody()).isEqualTo("**재현 방법**\n1. 암호 파일 열기");
        assertThat(issue.getEnvironment()).isEqualTo("Windows 11");
        assertThat(issue.getType()).isEqualTo(IssueType.BUG);
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.OPEN);
        assertThat(issue.isPrivateIssue()).isFalse();
        assertThat(jdbc.queryForObject("select affected_version_id from issue where id = ?", Long.class, id)).isEqualTo(v1.getId());
        assertThat(jdbc.queryForObject("select author_id from issue where id = ?", Long.class, id)).isEqualTo(buyer.getId());
        assertThat(notifications()).containsExactly(seller.getId() + " ISSUE_OPENED /products/" + product.getId() + "/issues/" + id);
    }

    @Test
    void versionIsOptionalAndBlankEnvironmentIsStoredAsNull() throws Exception {
        Map<String, Object> body = bug(null);
        body.put("environment", "   ");
        long id = id(create(buyer, body).andExpect(status().isOk()));

        assertThat(jdbc.queryForObject("select affected_version_id from issue where id = ?", Long.class, id)).isNull();
        assertThat(issues.findById(id).orElseThrow().getEnvironment()).isNull();
    }

    @Test
    void onlyBuyersWhoKeptTheirPurchaseCanOpenIssues() throws Exception {
        mvc.perform(request(bug(null))).andExpect(status().isUnauthorized());
        create(testUsers.create("stranger@example.com", "구경꾼"), bug(null))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("이 상품을 구매한 회원만 이슈를 남길 수 있습니다."));
        create(seller, bug(null)).andExpect(status().isForbidden());
        create(testUsers.createAdmin("admin@example.com", "운영자"), bug(null)).andExpect(status().isForbidden());

        User refunded = testUsers.create("refunded@example.com", "환불회원");
        purchases.refund(testIssues.pay(product, refunded), refunded.getId());
        create(refunded, bug(null)).andExpect(status().isForbidden());

        assertThat(issues.count()).isZero();
        assertThat(notifications()).isEmpty();
    }

    @Test
    void pendingOrOtherProductsVersionCannotBeChosen() throws Exception {
        ProductVersion pending = testProducts.pendingVersion(product, "2.0.0");
        assertThat(pending.isApproved()).isFalse();
        create(buyer, bug(pending.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("발생 버전을 다시 골라 주세요."));

        Product other = testProducts.published(seller, "다른 상품", 10_000);
        ProductVersion otherVersion = versions.findByProductIdOrderByIdDesc(other.getId()).getFirst();
        create(buyer, bug(otherVersion.getId())).andExpect(status().isBadRequest());
        create(buyer, bug(999_999L)).andExpect(status().isBadRequest());

        assertThat(issues.count()).isZero();
    }

    @Test
    void buyerKeepsReportingWhileProductIsUnderReviewButOthersSeeNothing() throws Exception {
        testProducts.pendingVersion(product, "2.0.0");
        assertThat(products.findById(product.getId()).orElseThrow().getStatus()).isEqualTo(ProductStatus.IN_REVIEW);

        create(buyer, bug(v1.getId())).andExpect(status().isOk());
        create(testUsers.create("stranger@example.com", "구경꾼"), bug(null))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("상품을 찾을 수 없습니다."));
        mvc.perform(post("/api/products/999999/issues").with(csrf()).with(user(testUsers.principal(buyer)))
                .contentType(MediaType.APPLICATION_JSON).content(json(bug(null)))).andExpect(status().isNotFound());
    }

    @Test
    void requestIsValidated() throws Exception {
        Map<String, Object> blankTitle = bug(null);
        blankTitle.put("title", "   ");
        create(buyer, blankTitle).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("제목을 입력해 주세요."));

        Map<String, Object> noType = bug(null);
        noType.remove("type");
        create(buyer, noType).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("유형을 골라 주세요."));

        Map<String, Object> unknownType = bug(null);
        unknownType.put("type", "PRAISE");
        create(buyer, unknownType).andExpect(status().isBadRequest());

        Map<String, Object> longBody = bug(null);
        longBody.put("body", "가".repeat(10_001));
        create(buyer, longBody).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("내용은 10,000자까지 쓸 수 있습니다."));

        Map<String, Object> longTitle = bug(null);
        longTitle.put("title", "가".repeat(101));
        create(buyer, longTitle).andExpect(status().isBadRequest());

        assertThat(issues.count()).isZero();
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*IssueCreateTest' --tests '*ProductVersionApprovalTest' --tests '*ProductVersionAutoApprovalTest'`

Expected: FAIL. 컴파일 오류. `TestIssues.java`와 `TestSupportConfig.java`에서 `package kr.ac.mjc.codemarket.issue.service does not exist`, `cannot find symbol` `class IssueService`가 난다. `IssueService`와 `IssueRequests`가 아직 없다.

- [ ] **Step 3: 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/notification/model/NotificationType.java`**

```java
package kr.ac.mjc.codemarket.notification.model;

public enum NotificationType {
    ORDER_RECEIVED,
    PROPOSAL_RECEIVED,
    PROPOSAL_SELECTED,
    QUOTE_RECEIVED,
    CONTRACT_AGREED,
    CONTRACT_PAID,
    DELIVERY_SUBMITTED,
    DELIVERY_APPROVED,
    REVISION_REQUESTED,
    /** 판매자에게: 내 상품에 새 이슈가 올라왔다. 72시간 응답률이 이 알림부터 시작된다. */
    ISSUE_OPENED,
    ISSUE_STATUS_CHANGED,
    ISSUE_COMMENTED,
    PRODUCT_APPROVED,
    PRODUCT_REJECTED
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/repository/IssueRepository.java`**

```java
package kr.ac.mjc.codemarket.issue.repository;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.issue.model.Issue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface IssueRepository extends JpaRepository<Issue, Long> {

    List<Issue> findByProductIdOrderByIdDesc(Long productId);

    /**
     * 행 잠금으로 같은 이슈의 댓글, 상태 변경, 재오픈, 공개 전환을 한 줄로 세운다. Hibernate는 바뀐 엔티티의 모든 컬럼을
     * UPDATE하므로, 잠그지 않으면 동시에 끝난 두 요청 중 나중 것이 앞 요청의 상태나 첫 답변 시각을 옛 값으로 덮어쓴다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Issue> findWithLockById(Long id);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/service/IssueAccess.java`**

```java
package kr.ac.mjc.codemarket.issue.service;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.issue.model.Issue;
import kr.ac.mjc.codemarket.issue.repository.IssueRepository;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.order.service.OrderQueryService;
import org.springframework.stereotype.Component;

/**
 * 이슈 화면과 API가 같이 쓰는 열람 권한. 볼 수 없는 상품과 비공개 이슈는 있는지조차 알리지 않는다(404).
 * 공개 상품의 이슈는 누구나 본다. 숨김·재심사 중인 상품은 판매자, 관리자, 산 사람(결제·구매 확정)만 본다.
 * 구매자는 상품이 내려가도 다운로드를 유지하므로(스펙 7.1) 이슈도 계속 보고 쓴다.
 * 호출하는 쪽의 트랜잭션 안에서 쓴다.
 */
@Component
public class IssueAccess {

    private final ProductRepository products;
    private final IssueRepository issues;
    private final OrderQueryService orderQueries;

    public IssueAccess(ProductRepository products, IssueRepository issues, OrderQueryService orderQueries) {
        this.products = products;
        this.issues = issues;
        this.orderQueries = orderQueries;
    }

    public Product viewableProduct(long productId, Long viewerId, boolean admin) {
        Product product = products.findById(productId).orElseThrow(IssueAccess::productNotFound);
        if (!canViewProduct(product, viewerId, admin)) {
            throw productNotFound();
        }
        return product;
    }

    public boolean canViewProduct(Product product, Long viewerId, boolean admin) {
        if (product.getStatus() == ProductStatus.PUBLISHED || admin) {
            return true;
        }
        return viewerId != null && (product.isOwnedBy(viewerId) || orderQueries.hasPurchased(viewerId, product.getId()));
    }

    public boolean canViewIssue(Issue issue, Long viewerId, boolean admin) {
        return viewerId == null ? !issue.isPrivateIssue() : issue.canView(viewerId, admin);
    }

    /** 이슈와 그 상품을 모두 볼 수 있을 때만 돌려준다. */
    public Issue viewableIssue(long issueId, Long viewerId, boolean admin) {
        return check(issues.findById(issueId).orElseThrow(IssueAccess::issueNotFound), viewerId, admin);
    }

    /** viewableIssue와 같지만 행을 잠근다. 같은 이슈의 댓글, 상태 변경, 재오픈이 서로 덮어쓰지 않게 바꾸는 쪽에서 쓴다. */
    public Issue lockedIssue(long issueId, Long viewerId, boolean admin) {
        return check(issues.findWithLockById(issueId).orElseThrow(IssueAccess::issueNotFound), viewerId, admin);
    }

    /** 이슈를 남길 수 있는 사람: 결제했고 환불하지 않은 구매자. 판매자는 자기 상품을 살 수 없으므로 여기에 들지 않는다. */
    public boolean canWrite(Product product, Long viewerId) {
        return viewerId != null && orderQueries.hasPurchased(viewerId, product.getId());
    }

    private Issue check(Issue issue, Long viewerId, boolean admin) {
        if (!canViewProduct(issue.getProduct(), viewerId, admin) || !canViewIssue(issue, viewerId, admin)) {
            throw issueNotFound();
        }
        return issue;
    }

    private static BusinessException productNotFound() {
        return BusinessException.notFound("상품을 찾을 수 없습니다.");
    }

    private static BusinessException issueNotFound() {
        return BusinessException.notFound("이슈를 찾을 수 없습니다.");
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/dto/IssueRequests.java`**

```java
package kr.ac.mjc.codemarket.issue.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import kr.ac.mjc.codemarket.issue.model.IssueType;

/** 이슈 API의 요청과 응답. 감싼 타입과 @NotNull을 쓴다(Jackson 3은 원시 타입 값이 빠지면 이유 없는 400을 낸다). */
public final class IssueRequests {

    private IssueRequests() {
    }

    /** affectedVersionId는 고르지 않아도 된다. 고르면 이 상품의 승인된 버전이어야 한다. 본문은 마크다운이다. */
    public record CreateIssueRequest(
            @NotNull(message = "유형을 골라 주세요.") IssueType type,
            @NotBlank(message = "제목을 입력해 주세요.") @Size(max = 100, message = "제목은 100자까지 쓸 수 있습니다.") String title,
            @NotBlank(message = "내용을 입력해 주세요.") @Size(max = 10000, message = "내용은 10,000자까지 쓸 수 있습니다.") String body,
            @Size(max = 100, message = "환경은 100자까지 쓸 수 있습니다.") String environment,
            Long affectedVersionId) {
        public CreateIssueRequest {
            title = title == null ? null : title.strip();
            environment = environment == null || environment.isBlank() ? null : environment.strip();
        }
    }

    public record IssueCreated(long id) {
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/service/IssueService.java`**

```java
package kr.ac.mjc.codemarket.issue.service;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.CreateIssueRequest;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.IssueCreated;
import kr.ac.mjc.codemarket.issue.model.Issue;
import kr.ac.mjc.codemarket.issue.repository.IssueRepository;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 이슈 쓰기(스펙 7.3). 볼 수 없는 상품과 이슈는 404, 볼 수는 있지만 할 수 없는 일은 403이다. */
@Service
public class IssueService {

    private final IssueRepository issues;
    private final ProductVersionRepository versions;
    private final UserRepository users;
    private final IssueAccess access;
    private final NotificationService notifications;

    public IssueService(IssueRepository issues, ProductVersionRepository versions, UserRepository users, IssueAccess access,
            NotificationService notifications) {
        this.issues = issues;
        this.versions = versions;
        this.users = users;
        this.access = access;
        this.notifications = notifications;
    }

    /** 결제했고 환불하지 않은 구매자만 쓴다. 발생 버전은 구매자에게 열린(승인된) 이 상품의 버전만 고를 수 있다. */
    @Transactional
    public IssueCreated create(long productId, long userId, boolean admin, CreateIssueRequest request) {
        Product product = access.viewableProduct(productId, userId, admin);
        if (!access.canWrite(product, userId)) {
            throw BusinessException.forbidden("이 상품을 구매한 회원만 이슈를 남길 수 있습니다.");
        }
        ProductVersion affected = null;
        if (request.affectedVersionId() != null) {
            affected = versions.findById(request.affectedVersionId())
                    .filter(v -> v.getProduct().getId() == productId && v.isApproved())
                    .orElseThrow(() -> BusinessException.badRequest("발생 버전을 다시 골라 주세요."));
        }
        Issue issue = issues.save(new Issue(product, users.getReferenceById(userId), request.type(), request.title(), request.body(),
                request.environment(), affected));
        notifyIfActive(product.getSeller(), NotificationType.ISSUE_OPENED,
                "'%s'에 새 이슈(#%d)가 올라왔습니다.".formatted(product.getTitle(), issue.getId()), link(issue));
        return new IssueCreated(issue.getId());
    }

    static String link(Issue issue) {
        return "/products/" + issue.getProduct().getId() + "/issues/" + issue.getId();
    }

    /** 탈퇴한 회원에게는 알림을 남기지 않는다. */
    private void notifyIfActive(User user, NotificationType type, String message, String link) {
        if (user.isActive()) {
            notifications.notify(user.getId(), type, message, link);
        }
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/controller/IssueApiController.java`**

```java
package kr.ac.mjc.codemarket.issue.controller;

import jakarta.validation.Valid;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.CreateIssueRequest;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.IssueCreated;
import kr.ac.mjc.codemarket.issue.service.IssueService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** 이슈 API. 로그인은 SecurityConfig가 확인하고, 누가 무엇을 할 수 있는지는 IssueService가 확인한다. */
@RestController
public class IssueApiController {

    private final IssueService issues;

    public IssueApiController(IssueService issues) {
        this.issues = issues;
    }

    @PostMapping("/api/products/{productId}/issues")
    public ApiResponse<IssueCreated> create(@PathVariable long productId, @Valid @RequestBody CreateIssueRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(issues.create(productId, principal.getId(), principal.isAdmin(), request));
    }
}
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*IssueCreateTest' --tests '*ProductVersionApprovalTest' --tests '*ProductVersionAutoApprovalTest'`

Expected: `BUILD SUCCESSFUL`, 18개 통과(`IssueCreateTest` 6, `ProductVersionApprovalTest` 9, `ProductVersionAutoApprovalTest` 3)

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 430개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 구매자의 이슈 작성 API와 이슈 테스트 도우미 추가"
```


---

### Task 2: 댓글, 상태 변경, 재오픈, 비공개 전환

이슈를 바꾸는 API 네 개를 붙인다. 모두 이슈를 볼 수 없으면 404, 볼 수는 있지만 할 수 없으면 403이다. 같은 이슈를 바꾸는 요청이 겹치지 않도록 `IssueAccess.lockedIssue`로 행을 잠근 뒤 처리한다.

- 댓글(`POST /api/issues/{id}/comments`): 구매자(작성자가 아니어도 된다), 판매자, 관리자. 판매자의 첫 댓글 시각을 `recordSellerReply`로 남긴다. 작성자와 판매자 가운데 쓴 사람이 아닌 쪽에 `ISSUE_COMMENTED`를 보낸다.
- 상태 변경(`PATCH /api/issues/{id}/status`): 판매자만. 확인됨, 진행 중은 엔티티의 순서를 따르고, 해결됨은 이 상품의 승인된 버전이 필요하며, 반려는 사유가 필요하다(앞뒤 공백을 지우고 500자까지). `OPEN`은 400이다. 바뀔 때마다 `STATUS_CHANGE` 기록을 남기고 작성자에게 `ISSUE_STATUS_CHANGED`를 보낸다. 상태 변경은 응답률의 "답"이 아니다.
- 재오픈(`POST /api/issues/{id}/reopen`): 작성자가 해결·반려된 이슈를 한 번. 기록을 남기고 판매자에게 알린다.
- 비공개 전환(`POST /api/issues/{id}/private`, 본문 `{"privateIssue": true}`): 판매자만.

화면과 알림이 같이 쓰는 상태·유형 이름은 `IssueLabels`에 둔다.

**Files:**
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/dto/IssueLabels.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/dto/IssueRequests.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/service/IssueService.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/controller/IssueApiController.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/issue/IssueWorkflowTest.java`

**Interfaces:**
- Consumes: Task 1의 `IssueAccess`, `IssueService.create`, `testIssues`; `Issue.acknowledge/startProgress/resolve/reject/reopen/recordSellerReply/changePrivacy`, `IssueCommentRepository`, `Races.run`
- Produces: `IssueService.comment(long issueId, long userId, boolean admin, String body) → CommentCreated(long id)`, `changeStatus(long issueId, long userId, boolean admin, StatusRequest)`, `reopen(long issueId, long userId, boolean admin)`, `changePrivacy(long issueId, long userId, boolean admin, boolean privateIssue)`
- Produces: `IssueRequests.CommentRequest(String body)`, `StatusRequest(IssueStatus status, Long resolvedVersionId, String reason)`, `PrivacyRequest(Boolean privateIssue)`, `CommentCreated(long id)`
- Produces: `IssueLabels.OPEN_STATUSES`, `CLOSED_STATUSES`, `statusLabel/statusBadge/stateIcon/stateClass(IssueStatus)`, `typeLabel/typeBadge/typeIcon(IssueType)`
- Produces: `POST /api/issues/{id}/comments`, `PATCH /api/issues/{id}/status`, `POST /api/issues/{id}/reopen`, `POST /api/issues/{id}/private`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/issue/IssueWorkflowTest.java`**

```java
package kr.ac.mjc.codemarket.issue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.StatusRequest;
import kr.ac.mjc.codemarket.issue.model.Issue;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.issue.repository.IssueRepository;
import kr.ac.mjc.codemarket.issue.service.IssueService;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.service.PurchaseService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.Races;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

/** 판매자의 상태 변경과 비공개 전환, 작성자의 재오픈, 구매자·판매자·관리자의 댓글(스펙 7.3, 7.7). */
class IssueWorkflowTest extends IntegrationTestBase {

    @Autowired
    private IssueRepository issues;
    @Autowired
    private IssueService issueService;
    @Autowired
    private ProductVersionRepository versions;
    @Autowired
    private PurchaseService purchases;
    @Autowired
    private JdbcTemplate jdbc;

    private User seller;
    private User author;
    private User admin;
    private Product product;
    private ProductVersion v1;
    private long issueId;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        admin = testUsers.createAdmin("admin@example.com", "운영자");
        product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        v1 = versions.findByProductIdOrderByIdDesc(product.getId()).getFirst();
        author = testIssues.buyer(product, "author@example.com", "윤서준");
        issueId = testIssues.open(product, author, IssueType.BUG, "정렬하면 멈춥니다");
    }

    private ResultActions changeStatus(User as, String status, Long versionId, String reason) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("status", status);
        body.put("resolvedVersionId", versionId);
        body.put("reason", reason);
        return mvc.perform(patch("/api/issues/" + issueId + "/status").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private ResultActions comment(User as, String body) throws Exception {
        return mvc.perform(post("/api/issues/" + issueId + "/comments").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("body", body))));
    }

    private ResultActions reopen(User as) throws Exception {
        return mvc.perform(post("/api/issues/" + issueId + "/reopen").with(user(testUsers.principal(as))).with(csrf()));
    }

    private ResultActions privacy(User as, boolean value) throws Exception {
        return mvc.perform(post("/api/issues/" + issueId + "/private").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("privateIssue", value))));
    }

    private Issue issue() {
        return issues.findById(issueId).orElseThrow();
    }

    /** "종류|본문" 줄. 작성 순서대로. */
    private List<String> history() {
        return jdbc.queryForList("select concat(kind, '|', body) from issue_comment where issue_id = ? order by id", String.class, issueId);
    }

    /** 이슈 알림의 "받는 사람 id 종류" 줄. 새 이슈 알림과 주문 알림은 뺀다. */
    private List<String> notifications() {
        return jdbc.queryForList("""
                select concat(user_id, ' ', type) from notification
                where type in ('ISSUE_STATUS_CHANGED', 'ISSUE_COMMENTED') order by id
                """, String.class);
    }

    private void moveToInProgress() throws Exception {
        changeStatus(seller, "ACKNOWLEDGED", null, null).andExpect(status().isOk());
        changeStatus(seller, "IN_PROGRESS", null, null).andExpect(status().isOk());
    }

    @Test
    void sellerMovesIssueThroughStatusesAndEveryStepIsRecorded() throws Exception {
        moveToInProgress();
        changeStatus(seller, "RESOLVED", v1.getId(), null).andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));

        Issue issue = issue();
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.RESOLVED);
        assertThat(issue.getResolvedAt()).isEqualTo(LocalDateTime.now(clock));
        assertThat(jdbc.queryForObject("select resolved_version_id from issue where id = ?", Long.class, issueId)).isEqualTo(v1.getId());
        assertThat(history()).containsExactly(
                "STATUS_CHANGE|상태를 확인됨으로 바꿨습니다.",
                "STATUS_CHANGE|상태를 진행 중으로 바꿨습니다.",
                "STATUS_CHANGE|v1.0.0에서 해결됨으로 표시했습니다.");
        assertThat(notifications()).containsExactly(
                author.getId() + " ISSUE_STATUS_CHANGED", author.getId() + " ISSUE_STATUS_CHANGED", author.getId() + " ISSUE_STATUS_CHANGED");
        assertThat(jdbc.queryForObject("select message from notification where type = 'ISSUE_STATUS_CHANGED' order by id desc limit 1",
                String.class)).isEqualTo("'ExcelBot Pro' 이슈(#" + issueId + ")가 해결됨 상태가 되었습니다.");
        assertThat(issue.getFirstSellerReplyAt()).as("상태 변경은 답변으로 세지 않는다").isNull();
    }

    @Test
    void statusesCannotBeSkippedAndResolveNeedsAnApprovedVersion() throws Exception {
        changeStatus(seller, "RESOLVED", v1.getId(), null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이슈 상태를 이 순서로 바꿀 수 없습니다."));
        changeStatus(seller, "IN_PROGRESS", null, null).andExpect(status().isConflict());
        changeStatus(seller, "OPEN", null, null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("다시 열기는 작성자만 할 수 있습니다."));

        moveToInProgress();
        changeStatus(seller, "RESOLVED", null, null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("해결된 버전을 선택해 주세요."));
        ProductVersion other = versions.findByProductIdOrderByIdDesc(testProducts.published(seller, "다른 상품", 10_000).getId()).getFirst();
        changeStatus(seller, "RESOLVED", other.getId(), null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("해결 버전은 이 상품의 승인된 버전에서 골라 주세요."));
        ProductVersion pending = testProducts.pendingVersion(product, "2.0.0");
        changeStatus(seller, "RESOLVED", pending.getId(), null).andExpect(status().isBadRequest());

        assertThat(issue().getStatus()).isEqualTo(IssueStatus.IN_PROGRESS);
        assertThat(history()).hasSize(2);
    }

    @Test
    void rejectNeedsReasonAndKeepsItInTheHistory() throws Exception {
        changeStatus(seller, "REJECTED", null, "   ").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("반려 사유를 입력해 주세요."));
        changeStatus(seller, "REJECTED", null, "가".repeat(501)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("반려 사유는 500자까지 쓸 수 있습니다."));

        changeStatus(seller, "REJECTED", null, "  Excel COM 의존이라 지원할 수 없습니다.  ").andExpect(status().isOk());

        assertThat(issue().getStatus()).isEqualTo(IssueStatus.REJECTED);
        assertThat(issue().getRejectReason()).isEqualTo("Excel COM 의존이라 지원할 수 없습니다.");
        assertThat(history()).containsExactly("STATUS_CHANGE|반려했습니다. 사유: Excel COM 의존이라 지원할 수 없습니다.");
        changeStatus(seller, "REJECTED", null, "다시").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이미 닫힌 이슈입니다."));
    }

    @Test
    void onlyTheSellerChangesStatusAndPrivacy() throws Exception {
        User otherBuyer = testIssues.buyer(product, "other@example.com", "서지우");
        for (User user : List.of(author, otherBuyer, admin, testUsers.create("stranger@example.com", "구경꾼"))) {
            changeStatus(user, "ACKNOWLEDGED", null, null).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message").value("판매자만 이슈 상태를 바꿀 수 있습니다."));
            privacy(user, true).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message").value("판매자만 공개 여부를 바꿀 수 있습니다."));
        }
        mvc.perform(patch("/api/issues/" + issueId + "/status").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("status", "ACKNOWLEDGED")))).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/issues/999999/reopen").with(user(testUsers.principal(author))).with(csrf())).andExpect(status().isNotFound());

        assertThat(issue().getStatus()).isEqualTo(IssueStatus.OPEN);
        assertThat(issue().isPrivateIssue()).isFalse();
    }

    @Test
    void authorReopensOnceAndTheSellerIsTold() throws Exception {
        reopen(author).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("닫힌 이슈만 다시 열 수 있습니다."));
        moveToInProgress();
        changeStatus(seller, "RESOLVED", v1.getId(), null).andExpect(status().isOk());

        reopen(seller).andExpect(status().isForbidden()).andExpect(jsonPath("$.message").value("작성자만 다시 열 수 있습니다."));
        reopen(author).andExpect(status().isOk());

        Issue issue = issue();
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.OPEN);
        assertThat(issue.isReopened()).isTrue();
        assertThat(issue.getResolvedAt()).isNull();
        assertThat(jdbc.queryForObject("select resolved_version_id from issue where id = ?", Long.class, issueId)).isNull();
        assertThat(history()).last().isEqualTo("STATUS_CHANGE|이슈를 다시 열었습니다.");
        assertThat(notifications()).last().isEqualTo(seller.getId() + " ISSUE_STATUS_CHANGED");

        changeStatus(seller, "REJECTED", null, "재현되지 않습니다.").andExpect(status().isOk());
        reopen(author).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("이슈는 한 번만 다시 열 수 있습니다."));
    }

    @Test
    void buyersSellerAndAdminCommentAndTheSellersFirstReplyIsKept() throws Exception {
        User otherBuyer = testIssues.buyer(product, "other@example.com", "서지우");
        comment(author, "추가 정보: 병합 셀이 있으면 멈춥니다.").andExpect(status().isOk()).andExpect(jsonPath("$.data.id").isNumber());
        comment(otherBuyer, "저도 같은 문제를 겪었어요.").andExpect(status().isOk());
        LocalDateTime firstReply = LocalDateTime.now(clock).plusHours(5);
        clock.advance(Duration.ofHours(5));
        comment(seller, "재현했습니다. 이번 주에 고치겠습니다.").andExpect(status().isOk());
        clock.advance(Duration.ofHours(1));
        comment(seller, "수정 중입니다.").andExpect(status().isOk());
        comment(admin, "운영자가 확인했습니다.").andExpect(status().isOk());

        assertThat(issue().getFirstSellerReplyAt()).isEqualTo(firstReply);
        assertThat(history()).containsExactly(
                "COMMENT|추가 정보: 병합 셀이 있으면 멈춥니다.", "COMMENT|저도 같은 문제를 겪었어요.",
                "COMMENT|재현했습니다. 이번 주에 고치겠습니다.", "COMMENT|수정 중입니다.", "COMMENT|운영자가 확인했습니다.");
        long a = author.getId();
        long s = seller.getId();
        assertThat(notifications()).containsExactly(
                s + " ISSUE_COMMENTED",
                a + " ISSUE_COMMENTED", s + " ISSUE_COMMENTED",
                a + " ISSUE_COMMENTED",
                a + " ISSUE_COMMENTED",
                a + " ISSUE_COMMENTED", s + " ISSUE_COMMENTED");
    }

    @Test
    void peopleWithoutAPurchaseCannotCommentAndBlankOrLongCommentsAreRefused() throws Exception {
        comment(testUsers.create("stranger@example.com", "구경꾼"), "지나가다 남깁니다.").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("이 상품을 구매한 회원과 판매자만 댓글을 쓸 수 있습니다."));
        User refunded = testUsers.create("refunded@example.com", "환불회원");
        purchases.refund(testIssues.pay(product, refunded), refunded.getId());
        comment(refunded, "환불했지만 남깁니다.").andExpect(status().isForbidden());
        comment(author, "   ").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("댓글을 입력해 주세요."));
        comment(author, "가".repeat(5001)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("댓글은 5,000자까지 쓸 수 있습니다."));
        mvc.perform(post("/api/issues/" + issueId + "/comments").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("body", "익명")))).andExpect(status().isUnauthorized());

        assertThat(history()).isEmpty();
    }

    @Test
    void privateIssueLooksMissingToEveryoneButAuthorSellerAndAdmin() throws Exception {
        User otherBuyer = testIssues.buyer(product, "other@example.com", "서지우");
        privacy(seller, true).andExpect(status().isOk());
        assertThat(issue().isPrivateIssue()).isTrue();

        comment(otherBuyer, "볼 수 있나요?").andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("이슈를 찾을 수 없습니다."));
        comment(testUsers.create("stranger@example.com", "구경꾼"), "?").andExpect(status().isNotFound());
        changeStatus(otherBuyer, "ACKNOWLEDGED", null, null).andExpect(status().isNotFound());
        comment(author, "작성자는 씁니다.").andExpect(status().isOk());
        comment(admin, "관리자도 씁니다.").andExpect(status().isOk());

        privacy(seller, false).andExpect(status().isOk());
        comment(otherBuyer, "이제 보입니다.").andExpect(status().isOk());
    }

    @Test
    void commentAndStatusChangeAtTheSameMomentDoNotOverwriteEachOther() throws Exception {
        for (int round = 0; round < 5; round++) {
            long id = testIssues.open(product, author, IssueType.QUESTION, "동시 처리 " + round);
            List<Callable<Boolean>> requests = List.of(
                    () -> {
                        issueService.changeStatus(id, seller.getId(), false, new StatusRequest(IssueStatus.ACKNOWLEDGED, null, null));
                        return true;
                    },
                    () -> {
                        issueService.comment(id, seller.getId(), false, "확인하고 있습니다.");
                        return true;
                    });
            assertThat(Races.run(requests)).containsExactly(true, true);

            Issue issue = issues.findById(id).orElseThrow();
            assertThat(issue.getStatus()).isEqualTo(IssueStatus.ACKNOWLEDGED);
            assertThat(issue.getFirstSellerReplyAt()).isNotNull();
        }
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*IssueWorkflowTest'`

Expected: FAIL. 컴파일 오류 `cannot find symbol`. `IssueWorkflowTest`가 쓰는 `class StatusRequest`(`IssueRequests` 안)와 `method comment(long,Long,boolean,String)`가 아직 없다.

- [ ] **Step 3: 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/dto/IssueLabels.java`**

```java
package kr.ac.mjc.codemarket.issue.dto;

import java.util.List;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.model.IssueType;

/** 이슈 상태와 유형을 화면에 보여 줄 이름과 표시. 목록, 상세, 내 이슈, 알림이 같은 값을 쓴다. */
public final class IssueLabels {

    /** 열린 이슈: 판매자가 아직 끝내지 않은 것. */
    public static final List<IssueStatus> OPEN_STATUSES = List.of(IssueStatus.OPEN, IssueStatus.ACKNOWLEDGED, IssueStatus.IN_PROGRESS);

    /** 닫힌 이슈: 해결했거나 반려한 것. 작성자가 한 번 다시 열 수 있다. */
    public static final List<IssueStatus> CLOSED_STATUSES = List.of(IssueStatus.RESOLVED, IssueStatus.REJECTED);

    private IssueLabels() {
    }

    public static String statusLabel(IssueStatus status) {
        return switch (status) {
            case OPEN -> "열림";
            case ACKNOWLEDGED -> "확인됨";
            case IN_PROGRESS -> "진행 중";
            case RESOLVED -> "해결됨";
            case REJECTED -> "반려";
        };
    }

    public static String statusBadge(IssueStatus status) {
        return switch (status) {
            case OPEN -> "badge-success";
            case ACKNOWLEDGED, REJECTED -> "badge-gray";
            case IN_PROGRESS -> "badge-warning";
            case RESOLVED -> "badge-ai";
        };
    }

    /** 목록 왼쪽의 동그란 상태 표시(style.css의 .issue-state). */
    public static String stateIcon(IssueStatus status) {
        return switch (status) {
            case OPEN, ACKNOWLEDGED -> "○";
            case IN_PROGRESS -> "●";
            case RESOLVED -> "✓";
            case REJECTED -> "✕";
        };
    }

    public static String stateClass(IssueStatus status) {
        return switch (status) {
            case OPEN, ACKNOWLEDGED -> "state-open";
            case IN_PROGRESS -> "state-progress";
            case RESOLVED -> "state-resolved";
            case REJECTED -> "state-rejected";
        };
    }

    public static String typeLabel(IssueType type) {
        return switch (type) {
            case BUG -> "버그";
            case ENHANCEMENT -> "개선 제안";
            case QUESTION -> "질문";
        };
    }

    public static String typeBadge(IssueType type) {
        return switch (type) {
            case BUG -> "badge-danger";
            case ENHANCEMENT -> "badge-primary";
            case QUESTION -> "badge-gray";
        };
    }

    public static String typeIcon(IssueType type) {
        return switch (type) {
            case BUG -> "🐞";
            case ENHANCEMENT -> "💡";
            case QUESTION -> "❓";
        };
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/dto/IssueRequests.java`**

```java
package kr.ac.mjc.codemarket.issue.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.model.IssueType;

/** 이슈 API의 요청과 응답. 감싼 타입과 @NotNull을 쓴다(Jackson 3은 원시 타입 값이 빠지면 이유 없는 400을 낸다). */
public final class IssueRequests {

    private IssueRequests() {
    }

    /** affectedVersionId는 고르지 않아도 된다. 고르면 이 상품의 승인된 버전이어야 한다. 본문은 마크다운이다. */
    public record CreateIssueRequest(
            @NotNull(message = "유형을 골라 주세요.") IssueType type,
            @NotBlank(message = "제목을 입력해 주세요.") @Size(max = 100, message = "제목은 100자까지 쓸 수 있습니다.") String title,
            @NotBlank(message = "내용을 입력해 주세요.") @Size(max = 10000, message = "내용은 10,000자까지 쓸 수 있습니다.") String body,
            @Size(max = 100, message = "환경은 100자까지 쓸 수 있습니다.") String environment,
            Long affectedVersionId) {
        public CreateIssueRequest {
            title = title == null ? null : title.strip();
            environment = environment == null || environment.isBlank() ? null : environment.strip();
        }
    }

    /** 댓글은 마크다운이다. 앞뒤 공백도 마크다운의 일부라 지우지 않는다. */
    public record CommentRequest(
            @NotBlank(message = "댓글을 입력해 주세요.") @Size(max = 5000, message = "댓글은 5,000자까지 쓸 수 있습니다.") String body) {
    }

    /** 해결(RESOLVED)은 resolvedVersionId, 반려(REJECTED)는 reason이 필요하다. 다시 열기는 작성자가 /reopen으로 한다. */
    public record StatusRequest(
            @NotNull(message = "바꿀 상태를 골라 주세요.") IssueStatus status,
            Long resolvedVersionId,
            @Size(max = 500, message = "반려 사유는 500자까지 쓸 수 있습니다.") String reason) {
        public StatusRequest {
            reason = reason == null ? null : reason.strip();
        }
    }

    public record PrivacyRequest(@NotNull(message = "공개 여부를 골라 주세요.") Boolean privateIssue) {
    }

    public record IssueCreated(long id) {
    }

    public record CommentCreated(long id) {
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/service/IssueService.java`**

```java
package kr.ac.mjc.codemarket.issue.service;

import java.time.Clock;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.issue.dto.IssueLabels;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.CommentCreated;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.CreateIssueRequest;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.IssueCreated;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.StatusRequest;
import kr.ac.mjc.codemarket.issue.model.Issue;
import kr.ac.mjc.codemarket.issue.model.IssueComment;
import kr.ac.mjc.codemarket.issue.model.IssueCommentKind;
import kr.ac.mjc.codemarket.issue.repository.IssueCommentRepository;
import kr.ac.mjc.codemarket.issue.repository.IssueRepository;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 이슈 쓰기(스펙 7.3). 볼 수 없는 상품과 이슈는 404, 볼 수는 있지만 할 수 없는 일은 403, 순서가 맞지 않으면 409다.
 * 이미 있는 이슈를 바꾸는 요청은 이슈 행을 잠근 뒤 처리해 서로 덮어쓰지 않는다. 상태가 바뀌면 STATUS_CHANGE 기록을 남긴다.
 */
@Service
public class IssueService {

    private final IssueRepository issues;
    private final IssueCommentRepository comments;
    private final ProductVersionRepository versions;
    private final UserRepository users;
    private final IssueAccess access;
    private final NotificationService notifications;
    private final Clock clock;

    public IssueService(IssueRepository issues, IssueCommentRepository comments, ProductVersionRepository versions, UserRepository users,
            IssueAccess access, NotificationService notifications, Clock clock) {
        this.issues = issues;
        this.comments = comments;
        this.versions = versions;
        this.users = users;
        this.access = access;
        this.notifications = notifications;
        this.clock = clock;
    }

    /** 결제했고 환불하지 않은 구매자만 쓴다. 발생 버전은 구매자에게 열린(승인된) 이 상품의 버전만 고를 수 있다. */
    @Transactional
    public IssueCreated create(long productId, long userId, boolean admin, CreateIssueRequest request) {
        Product product = access.viewableProduct(productId, userId, admin);
        if (!access.canWrite(product, userId)) {
            throw BusinessException.forbidden("이 상품을 구매한 회원만 이슈를 남길 수 있습니다.");
        }
        ProductVersion affected = null;
        if (request.affectedVersionId() != null) {
            affected = versions.findById(request.affectedVersionId())
                    .filter(v -> v.getProduct().getId() == productId && v.isApproved())
                    .orElseThrow(() -> BusinessException.badRequest("발생 버전을 다시 골라 주세요."));
        }
        Issue issue = issues.save(new Issue(product, users.getReferenceById(userId), request.type(), request.title(), request.body(),
                request.environment(), affected));
        notifyIfActive(product.getSeller(), NotificationType.ISSUE_OPENED,
                "'%s'에 새 이슈(#%d)가 올라왔습니다.".formatted(product.getTitle(), issue.getId()), link(issue));
        return new IssueCreated(issue.getId());
    }

    /**
     * 구매자(작성자가 아니어도 된다), 판매자, 관리자가 쓴다. 판매자의 첫 댓글 시각은 이슈 응답률에 쓰인다(상태 변경은 답변으로 세지 않는다).
     * 작성자와 판매자 가운데 댓글을 쓴 사람이 아닌 쪽에 알린다.
     */
    @Transactional
    public CommentCreated comment(long issueId, long userId, boolean admin, String body) {
        Issue issue = access.lockedIssue(issueId, userId, admin);
        Product product = issue.getProduct();
        boolean seller = product.isOwnedBy(userId);
        if (!seller && !admin && !access.canWrite(product, userId)) {
            throw BusinessException.forbidden("이 상품을 구매한 회원과 판매자만 댓글을 쓸 수 있습니다.");
        }
        IssueComment comment = comments.save(new IssueComment(issue, users.getReferenceById(userId), IssueCommentKind.COMMENT, body));
        if (seller) {
            issue.recordSellerReply(LocalDateTime.now(clock));
        }
        String message = "'%s' 이슈(#%d)에 새 댓글이 달렸습니다.".formatted(product.getTitle(), issue.getId());
        if (issue.getAuthor().getId() != userId) {
            notifyIfActive(issue.getAuthor(), NotificationType.ISSUE_COMMENTED, message, link(issue));
        }
        if (!seller) {
            notifyIfActive(product.getSeller(), NotificationType.ISSUE_COMMENTED, message, link(issue));
        }
        return new CommentCreated(comment.getId());
    }

    /** 판매자만 바꾼다. 열림 → 확인됨 → 진행 중 → 해결됨 순서이고, 닫히기 전이면 언제든 사유와 함께 반려할 수 있다. */
    @Transactional
    public void changeStatus(long issueId, long userId, boolean admin, StatusRequest request) {
        Issue issue = access.lockedIssue(issueId, userId, admin);
        Product product = issue.getProduct();
        requireSeller(product, userId, "판매자만 이슈 상태를 바꿀 수 있습니다.");
        String record = switch (request.status()) {
            case ACKNOWLEDGED -> {
                issue.acknowledge();
                yield "상태를 확인됨으로 바꿨습니다.";
            }
            case IN_PROGRESS -> {
                issue.startProgress();
                yield "상태를 진행 중으로 바꿨습니다.";
            }
            case RESOLVED -> {
                ProductVersion version = request.resolvedVersionId() == null ? null : approvedVersion(product, request.resolvedVersionId());
                issue.resolve(version, LocalDateTime.now(clock));
                yield "v" + version.getVersion() + "에서 해결됨으로 표시했습니다.";
            }
            case REJECTED -> {
                issue.reject(request.reason());
                yield "반려했습니다. 사유: " + request.reason();
            }
            case OPEN -> throw BusinessException.badRequest("다시 열기는 작성자만 할 수 있습니다.");
        };
        comments.save(new IssueComment(issue, users.getReferenceById(userId), IssueCommentKind.STATUS_CHANGE, record));
        notifyIfActive(issue.getAuthor(), NotificationType.ISSUE_STATUS_CHANGED,
                "'%s' 이슈(#%d)가 %s 상태가 되었습니다.".formatted(product.getTitle(), issue.getId(), IssueLabels.statusLabel(issue.getStatus())),
                link(issue));
    }

    /** 해결됐거나 반려된 이슈를 작성자가 한 번 다시 연다. */
    @Transactional
    public void reopen(long issueId, long userId, boolean admin) {
        Issue issue = access.lockedIssue(issueId, userId, admin);
        issue.reopen(userId);
        comments.save(new IssueComment(issue, users.getReferenceById(userId), IssueCommentKind.STATUS_CHANGE, "이슈를 다시 열었습니다."));
        Product product = issue.getProduct();
        notifyIfActive(product.getSeller(), NotificationType.ISSUE_STATUS_CHANGED,
                "'%s' 이슈(#%d)가 다시 열렸습니다.".formatted(product.getTitle(), issue.getId()), link(issue));
    }

    /** 보안 문제처럼 공개하면 안 되는 이슈를 판매자가 비공개로 돌린다. 비공개 이슈는 작성자, 판매자, 관리자만 본다. */
    @Transactional
    public void changePrivacy(long issueId, long userId, boolean admin, boolean privateIssue) {
        Issue issue = access.lockedIssue(issueId, userId, admin);
        requireSeller(issue.getProduct(), userId, "판매자만 공개 여부를 바꿀 수 있습니다.");
        issue.changePrivacy(privateIssue);
    }

    static String link(Issue issue) {
        return "/products/" + issue.getProduct().getId() + "/issues/" + issue.getId();
    }

    /** 해결 버전도 구매자가 받을 수 있는(승인된) 버전이어야 한다. 심사 중인 새 버전은 승인된 뒤에 고른다. */
    private ProductVersion approvedVersion(Product product, long versionId) {
        return versions.findById(versionId)
                .filter(v -> v.getProduct().getId().equals(product.getId()) && v.isApproved())
                .orElseThrow(() -> BusinessException.badRequest("해결 버전은 이 상품의 승인된 버전에서 골라 주세요."));
    }

    private static void requireSeller(Product product, long userId, String message) {
        if (!product.isOwnedBy(userId)) {
            throw BusinessException.forbidden(message);
        }
    }

    /** 탈퇴한 회원에게는 알림을 남기지 않는다. */
    private void notifyIfActive(User user, NotificationType type, String message, String link) {
        if (user.isActive()) {
            notifications.notify(user.getId(), type, message, link);
        }
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/controller/IssueApiController.java`**

```java
package kr.ac.mjc.codemarket.issue.controller;

import jakarta.validation.Valid;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.CommentCreated;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.CommentRequest;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.CreateIssueRequest;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.IssueCreated;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.PrivacyRequest;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.StatusRequest;
import kr.ac.mjc.codemarket.issue.service.IssueService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** 이슈 API(스펙 8.2). 로그인은 SecurityConfig가 확인하고, 누가 무엇을 할 수 있는지는 IssueService가 확인한다. */
@RestController
public class IssueApiController {

    private final IssueService issues;

    public IssueApiController(IssueService issues) {
        this.issues = issues;
    }

    @PostMapping("/api/products/{productId}/issues")
    public ApiResponse<IssueCreated> create(@PathVariable long productId, @Valid @RequestBody CreateIssueRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(issues.create(productId, principal.getId(), principal.isAdmin(), request));
    }

    @PostMapping("/api/issues/{id}/comments")
    public ApiResponse<CommentCreated> comment(@PathVariable long id, @Valid @RequestBody CommentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(issues.comment(id, principal.getId(), principal.isAdmin(), request.body()));
    }

    @PatchMapping("/api/issues/{id}/status")
    public ApiResponse<Void> changeStatus(@PathVariable long id, @Valid @RequestBody StatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        issues.changeStatus(id, principal.getId(), principal.isAdmin(), request);
        return ApiResponse.ok();
    }

    @PostMapping("/api/issues/{id}/reopen")
    public ApiResponse<Void> reopen(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        issues.reopen(id, principal.getId(), principal.isAdmin());
        return ApiResponse.ok();
    }

    @PostMapping("/api/issues/{id}/private")
    public ApiResponse<Void> changePrivacy(@PathVariable long id, @Valid @RequestBody PrivacyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        issues.changePrivacy(id, principal.getId(), principal.isAdmin(), request.privateIssue());
        return ApiResponse.ok();
    }
}
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*IssueWorkflowTest'`

Expected: `BUILD SUCCESSFUL`, 9개 통과

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 439개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 이슈 댓글, 상태 변경, 재오픈, 비공개 전환 API 추가"
```


---

### Task 3: 판매자 이슈 지표와 상품 상세(M02)의 이슈 표시

스펙 7.3의 이슈 응답률과 평균 해결 시간을 `IssueStatsService`에서 계산한다. 판매자의 모든 상품 이슈를 한 번의 집계 쿼리로 센다(Hibernate 7 HQL의 `(a - b) by second`로 등록과 답·해결 사이의 초를 구한다). 응답률 = 등록 후 72시간 안에 판매자가 첫 댓글을 단 이슈 ÷ (판매자가 답했거나 등록 후 72시간이 지난 이슈)이고 백분율은 버린다. 평균 해결 시간은 최근 90일 안에 해결한 이슈의 등록부터 해결까지 평균 일수다. 비공개 이슈도 센다.

M02의 이슈 탭에 열린 이슈 수("3 열림")를, 판매자 카드에 이슈 응답률과 평균 해결을 보인다. 탈퇴한 판매자(관리자만 그 상품을 본다)에게는 프로필 링크를 걸지 않는다. 팀원 2의 대시보드도 이 서비스를 부른다(Task 7에서 안내서에 적는다).

**Files:**
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/repository/IssueRepository.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/dto/IssueStats.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/service/IssueStatsService.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/dto/ProductDetail.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/service/ProductDetailService.java`
- Modify: `codemarket/src/main/resources/templates/market/detail.html`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/issue/IssueStatsTest.java`

**Interfaces:**
- Consumes: Task 2의 `IssueService.comment/changeStatus`, `IssueLabels.OPEN_STATUSES`, `StatusRequest`; `WithdrawalService.withdraw`(테스트)
- Produces: `IssueStatsService.forSeller(long sellerId) → IssueStats`, `IssueStatsService.openCount(long productId) → long`
- Produces: `IssueStats(Integer responseRate, long answered, long eligible, BigDecimal avgResolveDays, long openCount)`, `responseRateLabel()`("42%" 또는 "-"), `avgResolveLabel()`("2.6일", "1일 미만" 또는 "-")
- Produces: `IssueRepository.countByProductIdAndStatusIn(...)`, `sellerNumbers(...)`
- Produces: `ProductDetail`의 마지막 값 `long openIssueCount`, `ProductDetail.Seller(long userId, String nickname, String initial, String headline, long productCount, boolean active, IssueStats issueStats)`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/issue/IssueStatsTest.java`**

```java
package kr.ac.mjc.codemarket.issue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Duration;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.StatusRequest;
import kr.ac.mjc.codemarket.issue.dto.IssueStats;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.issue.service.IssueService;
import kr.ac.mjc.codemarket.issue.service.IssueStatsService;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.service.WithdrawalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 이슈 응답률(스펙 7.3), 평균 해결 시간, 열린 이슈 수와 M02 판매자 카드·이슈 탭. */
class IssueStatsTest extends IntegrationTestBase {

    @Autowired
    private IssueStatsService stats;
    @Autowired
    private IssueService issueService;
    @Autowired
    private ProductVersionRepository versions;
    @Autowired
    private WithdrawalService withdrawals;

    private User seller;
    private User buyer;
    private User admin;
    private Product product;
    private ProductVersion v1;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        admin = testUsers.createAdmin("admin@example.com", "운영자");
        product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        v1 = versions.findByProductIdOrderByIdDesc(product.getId()).getFirst();
        buyer = testIssues.buyer(product, "buyer@example.com", "김민준");
    }

    private long open(String title) {
        return testIssues.open(product, buyer, IssueType.BUG, title);
    }

    private void sellerReplies(long issueId) {
        issueService.comment(issueId, seller.getId(), false, "확인했습니다.");
    }

    private void move(long issueId, IssueStatus status) {
        issueService.changeStatus(issueId, seller.getId(), false, new StatusRequest(status, status == IssueStatus.RESOLVED ? v1.getId() : null, null));
    }

    private void resolve(long issueId) {
        move(issueId, IssueStatus.ACKNOWLEDGED);
        move(issueId, IssueStatus.IN_PROGRESS);
        move(issueId, IssueStatus.RESOLVED);
    }

    private void advanceHours(long hours) {
        clock.advance(Duration.ofHours(hours));
    }

    @Test
    void responseRateCountsFirstRepliesWithin72HoursAmongAnsweredOrOverdueIssues() {
        long a = open("10시간 만에 답함");
        long b = open("80시간 만에 답함");
        long c = open("답하지 않고 72시간 지남");
        long f = open("정확히 72시간에 답함");
        long h = open("상태만 바꾸고 답하지 않음");
        advanceHours(10);
        sellerReplies(a);
        issueService.comment(c, admin.getId(), true, "관리자 댓글은 판매자 답변이 아닙니다.");
        move(h, IssueStatus.ACKNOWLEDGED);
        advanceHours(18);
        open("정확히 72시간 전에 등록됨");
        advanceHours(44);
        sellerReplies(f);
        advanceHours(8);
        sellerReplies(b);
        advanceHours(10);
        open("등록 10시간째, 아직 집계 전");
        long e = open("1시간 만에 답함");
        advanceHours(1);
        sellerReplies(e);
        advanceHours(9);

        Product other = testProducts.published(testUsers.createSeller("other@example.com", "이서연"), "다른 판매자 상품", 10_000);
        testIssues.open(other, testIssues.buyer(other, "b2@example.com", "구매자2"), IssueType.BUG, "다른 판매자의 이슈");

        IssueStats result = stats.forSeller(seller.getId());
        assertThat(result.answered()).isEqualTo(3);
        assertThat(result.eligible()).isEqualTo(7);
        assertThat(result.responseRate()).as("3 / 7 = 42.8%%는 버린다").isEqualTo(42);
        assertThat(result.responseRateLabel()).isEqualTo("42%");
        assertThat(result.openCount()).isEqualTo(8);
    }

    @Test
    void averageResolveTimeUsesIssuesResolvedInTheLast90Days() {
        long old = open("오래전에 해결");
        advanceHours(24);
        resolve(old);
        clock.advance(Duration.ofDays(95));

        long twoDays = open("2일 만에 해결");
        long threeDaysAndQuarter = open("3.25일 만에 해결");
        long rejected = open("반려");
        advanceHours(48);
        resolve(twoDays);
        advanceHours(30);
        resolve(threeDaysAndQuarter);
        issueService.changeStatus(rejected, seller.getId(), false, new StatusRequest(IssueStatus.REJECTED, null, "재현되지 않습니다."));

        IssueStats result = stats.forSeller(seller.getId());
        assertThat(result.avgResolveDays()).as("(2 + 3.25) / 2 = 2.625").isEqualByComparingTo(new BigDecimal("2.6"));
        assertThat(result.avgResolveLabel()).isEqualTo("2.6일");
        assertThat(result.openCount()).isZero();
    }

    @Test
    void sellerWithoutIssuesShowsDashes() {
        IssueStats result = stats.forSeller(seller.getId());
        assertThat(result.responseRate()).isNull();
        assertThat(result.avgResolveDays()).isNull();
        assertThat(result.responseRateLabel()).isEqualTo("-");
        assertThat(result.avgResolveLabel()).isEqualTo("-");

        open("방금 올라온 이슈");
        assertThat(stats.forSeller(seller.getId()).responseRate()).as("72시간이 지나기 전에는 집계하지 않는다").isNull();
        assertThat(new IssueStats(null, 0, 0, new BigDecimal("0.4"), 0).avgResolveLabel()).isEqualTo("1일 미만");
    }

    @Test
    void productPageShowsOpenIssueCountAndSellerMetrics() throws Exception {
        long answered = open("답한 이슈");
        sellerReplies(answered);
        open("열린 이슈");
        long closed = open("반려한 이슈");
        issueService.changeStatus(closed, seller.getId(), false, new StatusRequest(IssueStatus.REJECTED, null, "중복입니다."));

        mvc.perform(get("/products/" + product.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("href=\"/products/" + product.getId() + "/issues\""),
                        containsString("2 열림"),
                        containsString("이슈 응답률 <b>100%</b>"),
                        containsString("평균 해결 <b>-</b>"),
                        containsString("href=\"/creators/" + seller.getId() + "\""))));
    }

    @Test
    void withdrawnSellersCardHasNoProfileLink() throws Exception {
        User leaving = testUsers.createSeller("leaving@example.com", "떠나는판매자");
        Product left = testProducts.published(leaving, "남은 상품", 10_000);
        withdrawals.withdraw(leaving.getId(), TestUsers.PASSWORD);

        mvc.perform(get("/products/" + left.getId()).with(user(testUsers.principal(admin))))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("탈퇴한 회원"),
                        not(containsString("/creators/" + leaving.getId())))));
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*IssueStatsTest' --tests '*ProductPageTest'`

Expected: FAIL. 컴파일 오류 `cannot find symbol`. `IssueStatsTest`가 쓰는 `class IssueStats`, `class IssueStatsService`가 아직 없다.

- [ ] **Step 3: 구현한다**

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

    List<Issue> findByProductIdOrderByIdDesc(Long productId);

    long countByProductIdAndStatusIn(Long productId, Collection<IssueStatus> statuses);

    /**
     * 행 잠금으로 같은 이슈의 댓글, 상태 변경, 재오픈, 공개 전환을 한 줄로 세운다. Hibernate는 바뀐 엔티티의 모든 컬럼을
     * UPDATE하므로, 잠그지 않으면 동시에 끝난 두 요청 중 나중 것이 앞 요청의 상태나 첫 답변 시각을 옛 값으로 덮어쓴다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Issue> findWithLockById(Long id);

    /**
     * 이슈 응답률(스펙 7.3)과 평균 해결 시간의 재료를 판매자의 모든 상품에서 한 번에 센다.
     * answered: 등록 후 windowSeconds 안에 판매자가 첫 댓글을 단 이슈. eligible: 판매자가 답했거나 answerableBefore 전에 등록된 이슈.
     * avgResolveSeconds: resolvedSince 뒤에 해결된 이슈의 등록부터 해결까지 평균 초. 비공개 이슈도 센다.
     */
    @Query("""
            select sum(case when i.firstSellerReplyAt is not null and (i.firstSellerReplyAt - i.createdAt) by second <= :windowSeconds
                            then 1 else 0 end) as answered,
                   sum(case when i.firstSellerReplyAt is not null or i.createdAt <= :answerableBefore then 1 else 0 end) as eligible,
                   sum(case when i.status in :openStatuses then 1 else 0 end) as openCount,
                   avg(case when i.status = kr.ac.mjc.codemarket.issue.model.IssueStatus.RESOLVED and i.resolvedAt >= :resolvedSince
                            then (i.resolvedAt - i.createdAt) by second end) as avgResolveSeconds
            from Issue i where i.product.seller.id = :sellerId
            """)
    SellerIssueNumbers sellerNumbers(@Param("sellerId") long sellerId, @Param("windowSeconds") long windowSeconds,
            @Param("answerableBefore") LocalDateTime answerableBefore, @Param("resolvedSince") LocalDateTime resolvedSince,
            @Param("openStatuses") Collection<IssueStatus> openStatuses);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/dto/IssueStats.java`**

```java
package kr.ac.mjc.codemarket.issue.dto;

import java.math.BigDecimal;

/**
 * 판매자의 이슈 대응 지표. responseRate는 72시간 응답률(%, 버림)이고 집계할 이슈가 없으면 null이다(스펙 7.3).
 * avgResolveDays는 최근 90일 안에 해결한 이슈의 등록부터 해결까지 평균 일수(소수 첫째 자리)이고, 없으면 null이다.
 * 하루가 안 되면 "0.4일" 대신 "1일 미만"으로 보인다.
 * openCount는 열린(열림·확인됨·진행 중) 이슈 수다.
 */
public record IssueStats(Integer responseRate, long answered, long eligible, BigDecimal avgResolveDays, long openCount) {

    public String responseRateLabel() {
        return responseRate == null ? "-" : responseRate + "%";
    }

    public String avgResolveLabel() {
        if (avgResolveDays == null) {
            return "-";
        }
        return avgResolveDays.compareTo(BigDecimal.ONE) < 0 ? "1일 미만" : avgResolveDays.toPlainString() + "일";
    }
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
import kr.ac.mjc.codemarket.issue.dto.IssueLabels;
import kr.ac.mjc.codemarket.issue.dto.IssueStats;
import kr.ac.mjc.codemarket.issue.repository.IssueRepository;
import kr.ac.mjc.codemarket.issue.repository.IssueRepository.SellerIssueNumbers;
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

    /** 상품의 열린 이슈 수. M02와 M03의 이슈 탭에 쓴다. 비공개 이슈도 센다(제목은 드러나지 않는다). */
    @Transactional(readOnly = true)
    public long openCount(long productId) {
        return issues.countByProductIdAndStatusIn(productId, IssueLabels.OPEN_STATUSES);
    }

    private static long count(Number value) {
        return value == null ? 0 : value.longValue();
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/dto/ProductDetail.java`**

```java
package kr.ac.mjc.codemarket.market.dto;

import java.math.BigDecimal;
import java.util.List;
import kr.ac.mjc.codemarket.issue.dto.IssueStats;

/**
 * 상품 상세(M02). descriptionHtml은 MarkdownRenderer의 결과라 th:utext로 그린다.
 * buyState는 구매 상자의 버튼을 정한다: OWNER(내 상품), LOGIN(로그인 필요), PURCHASED(이미 구매),
 * UNAVAILABLE(공개 상품이 아니거나 판매 중인 등급이 없음), BUY(구매 가능). openIssueCount는 이슈 탭에 보이는 열린 이슈 수다.
 */
public record ProductDetail(long id, String title, String summary, String typeLabel, boolean executable, String category,
        String categoryLabel, String status, String statusLabel, boolean published, String latestVersion, BigDecimal ratingAvg,
        int ratingCount, int salesCount, String updatedDate, List<String> screenshotUrls, String icon, String thumbClass,
        String descriptionHtml, List<String> operatingSystems, List<String> techStack, String demoUrl, String latestFileSize,
        List<Version> versions, List<Tier> tiers, Seller seller, String buyState, boolean canDownloadVersions,
        List<ProductCard> related, long openIssueCount) {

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

    /** id는 판매자와 관리자의 내려받기 링크에 쓴다. pending은 관리자 심사 전 버전이다. 판매자와 관리자에게만 보인다. */
    public record Version(long id, String version, String date, String changelog, boolean pending) {
    }

    public record Tier(long id, String label, String description, long price) {
    }

    /** active가 false면 탈퇴한 판매자라 프로필(O01) 링크를 걸지 않는다. issueStats는 이슈 응답률과 평균 해결 시간이다. */
    public record Seller(long userId, String nickname, String initial, String headline, long productCount, boolean active,
            IssueStats issueStats) {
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
import kr.ac.mjc.codemarket.issue.service.IssueStatsService;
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
    private final IssueStatsService issueStats;

    public ProductDetailService(ProductRepository products, ProductVersionRepository versions, LicenseTierRepository tiers,
            SellerProfileRepository sellers, OrderQueryService orderQueries, MarketQueryService market, MarkdownRenderer markdown,
            IssueStatsService issueStats) {
        this.products = products;
        this.versions = versions;
        this.tiers = tiers;
        this.sellers = sellers;
        this.orderQueries = orderQueries;
        this.market = market;
        this.markdown = markdown;
        this.issueStats = issueStats;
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

        // 심사 전 버전은 판매자와 관리자에게만 보인다. 최신 버전은 누구에게나 승인된 것 중에서 고른다.
        List<ProductVersion> versionList = versions.findByProductIdOrderByIdDesc(productId).stream()
                .filter(v -> v.isApproved() || owner || admin).toList();
        ProductVersion latest = versionList.stream().filter(ProductVersion::isApproved).findFirst().orElse(null);
        List<ProductDetail.Tier> tierList = tiers.findByProductId(productId).stream()
                .filter(LicenseTier::isActive)
                .sorted(Comparator.comparingLong(LicenseTier::getPrice))
                .map(t -> new ProductDetail.Tier(t.getId(), ProductOptions.tierLabel(t.getTier(), t.getDeviceLimit()),
                        ProductOptions.tierDescription(t.getTier(), t.getDeviceLimit()), t.getPrice()))
                .toList();

        User seller = product.getSeller();
        String headline = sellers.findByUserId(seller.getId()).map(SellerProfile::getHeadline).orElse("");
        ProductDetail.Seller sellerCard = new ProductDetail.Seller(seller.getId(), seller.getNickname(), SellerCard.initialOf(seller.getNickname()),
                headline, products.countBySellerIdAndStatus(seller.getId(), ProductStatus.PUBLISHED), seller.isActive(),
                issueStats.forSeller(seller.getId()));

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
                versionList.stream().map(v -> new ProductDetail.Version(v.getId(), v.getVersion(), v.getCreatedAt().format(DATE), v.getChangelog(), !v.isApproved())).toList(),
                tierList, sellerCard, ProductDetail.buyState(owner, viewerId != null, purchased, published, !tierList.isEmpty()),
                owner || admin, related(product), issueStats.openCount(productId));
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

**`codemarket/src/main/resources/templates/market/detail.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head(${detail.title}, null)}"></head>
<body>
<header th:replace="~{layout/fragments :: gnb('market')}"></header>

<main class="container page">
  <nav class="small muted mb-16 crumbs" aria-label="경로">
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
          <button type="button" th:each="url, stat : ${detail.screenshotUrls}" th:attr="data-gallery-src=@{${url}}, aria-label=|스크린샷 ${stat.count}번 보기|" th:classappend="${stat.first} ? 'active'" style="overflow:hidden">
            <img th:src="@{${url}}" alt="" style="width:100%;height:100%;object-fit:cover">
          </button>
        </div>
      </div>

      <div data-tabs>
        <div class="tabs" role="tablist">
          <button class="tab active" data-tab="intro">소개</button>
          <button class="tab" data-tab="versions">버전 <span class="count" th:text="${#lists.size(detail.versions)}">14</span></button>
          <button class="tab" data-tab="reviews">리뷰 <span class="count" th:text="${detail.ratingCount}">312</span></button>
          <a class="tab" th:href="@{/products/{id}/issues(id=${detail.id})}">이슈 <span class="count" th:text="${detail.openIssueCount} + ' 열림'">3 열림</span></a>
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
              <span class="badge mono" th:classappend="${v.version == detail.latestVersion} ? 'badge-primary' : 'badge-gray'" th:text="'v' + ${v.version}">v2.3.1</span>
              <div style="flex:1">
                <div class="row-between"><span class="tag" th:if="${v.pending}">심사 대기</span><span th:unless="${v.pending}"></span><span class="xs subtle" th:text="${v.date}">2026-10-21</span></div>
                <a class="xs verified" th:if="${detail.canDownloadVersions}" th:href="@{/api/products/{pid}/versions/{vid}/download(pid=${detail.id}, vid=${v.id})}">내려받기</a>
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
        <a th:if="${detail.seller.active}" th:href="@{/creators/{id}(id=${detail.seller.userId})}" class="row mb-16">
          <span class="avatar" th:text="${detail.seller.initial}">박</span>
          <div><div class="bold" th:text="${detail.seller.nickname}">박지훈</div><div class="small muted" th:text="${detail.seller.headline}">업무 자동화</div></div>
        </a>
        <div th:unless="${detail.seller.active}" class="row mb-16">
          <span class="avatar" th:text="${detail.seller.initial}">탈</span>
          <div class="bold" th:text="${detail.seller.nickname}">탈퇴한 회원</div>
        </div>
        <div class="stat-row mb-16" style="flex-wrap:wrap">
          <span>공개 상품 <b th:text="${detail.seller.productCount}">6</b>개</span>
          <span>이슈 응답률 <b th:text="${detail.seller.issueStats.responseRateLabel}">98%</b></span>
          <span>평균 해결 <b th:text="${detail.seller.issueStats.avgResolveLabel}">2.1일</b></span>
        </div>
        <a th:if="${detail.seller.active}" th:href="@{/creators/{id}(id=${detail.seller.userId})}" class="btn btn-ghost btn-block btn-sm">프로필 보기</a>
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

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*IssueStatsTest' --tests '*ProductPageTest'`

Expected: `BUILD SUCCESSFUL`, 13개 통과(`IssueStatsTest` 5, 기존 `ProductPageTest` 8)

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 444개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 판매자 이슈 응답률과 평균 해결 시간, 상품 상세의 이슈 수 표시"
```


---

### Task 4: 상품 이슈 화면(M03)

시안(`design/product-issues.html`)을 옮긴다. 위에 상품 머리(유형, 승인된 최신 버전, 판매자, 이슈 응답률, 평균 해결)와 탭(소개, 버전, 리뷰는 M02로 가는 링크, 이슈는 현재 화면)을 두고, 아래는 왼쪽 목록과 오른쪽 이슈 한 건이다. 스펙 11장에 따라 공감 수, 공감순 정렬, 라벨, 이미지 첨부는 뺐다.

- 목록: 상태 필터(열림·닫힘·전체, 유형 조건을 반영한 개수), 유형 칩(여러 개를 고르는 링크), 최신순 20개, 페이지. 줄마다 상태 표시, 번호, 유형, 구매 인증, 가린 닉네임, 날짜, 상태(해결됐으면 "v2.3.1에서 해결", 반려면 사유), 댓글 수. 다른 사람의 비공개 이슈는 목록과 개수에서 빠진다(작성자, 판매자, 관리자는 본다). 조건과 페이지는 모든 링크에 이어진다.
- 상세: 상태·유형·비공개 표시, 제목과 번호, 발생 버전과 환경, 작성자의 본문과 댓글(마크다운), 상태 변경 기록(시간순), 판매자의 글은 머리를 강조한다. 쓸 수 있는 사람에게 댓글 칸, 작성자에게 "다시 열기"(한 번), 판매자에게 판매자 도구(다음 단계 버튼, 해결 버전 선택, 반려 사유, 비공개 전환)를 보인다.
- 새 이슈: 구매자에게만 "+ 새 이슈"와 작성 창이 있다. 비회원은 "로그인하고 이슈 남기기"(`next`로 돌아온다), 구매하지 않은 회원은 안내 문구, 판매자 본인은 아무것도 없다. 발생 버전은 승인된 버전만(최신이 기본). `#new`로 들어오면 작성 창이 바로 열린다(Task 6의 U01 링크).
- 숨김·재심사 중인 상품을 구매자가 볼 때는 M02가 404이므로 상품 링크와 소개·버전·리뷰 탭을 숨긴다.

"구매 인증"은 지금 결제·구매 확정 주문이 있는 사람이다. 줄마다 묻지 않도록 `OrderQueryService.purchasedAmong`이 한 번에 고른다. 댓글 수도 한 번의 GROUP BY로 센다.

**Files:**
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/repository/IssueRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/repository/IssueCommentRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/repository/OrderRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/service/OrderQueryService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/dto/IssueQuery.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/dto/IssueListPage.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/dto/IssueDetail.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/service/IssueQueryService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/controller/IssuePageController.java`
- Create: `codemarket/src/main/resources/templates/issue/fragments.html`
- Create: `codemarket/src/main/resources/templates/issue/issues.html`
- Create: `codemarket/src/main/resources/static/css/issues.css`
- Create: `codemarket/src/main/resources/static/js/issues.js`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/issue/IssuePageTest.java`

**Interfaces:**
- Consumes: Task 1~3의 `IssueAccess`, `IssueService`, `IssueLabels`, `IssueStatsService`; `MarkdownRenderer.render`, `ProductOptions`, `SellerCard.initialOf`, `ProductVersionRepository.findByProductIdAndApprovedAtIsNotNullOrderByIdDesc`
- Produces: `GET /products/{productId}/issues?state=open|closed|all&type=BUG&type=QUESTION&page=2`, `GET /products/{productId}/issues/{issueId}`(같은 조건). 모델 `page`(`IssueListPage`), `issue`(`IssueDetail` 또는 null), `pageTitle`, `viewerInitial`
- Produces: `IssueQueryService.list(IssueQuery, Long viewerId, boolean admin, Long selectedIssueId) → IssueListPage`, `detail(long productId, long issueId, Long viewerId, boolean admin) → IssueDetail`(다른 상품의 이슈는 404)
- Produces: `IssueQuery.from(long productId, String state, List<String> type, String page)`, `statuses()`, `typesOrAll()`, `listUrl()`, `urlForPage(int)`, `urlForState(String)`, `urlToggling(IssueType)`, `issueUrl(long)`
- Produces: `IssueDetail.canAcknowledge()`, `canStart()`, `canResolve()`, `canReject()`, `closed()`
- Produces: `OrderQueryService.purchasedAmong(long productId, Collection<Long> userIds) → Set<Long>`, `OrderRepository.findBuyerIdsAmong(...)`, `IssueCommentRepository.countCommentsByIssueIds(Collection<Long>)`, `IssueRepository.findByProductIdAndStatusInAndTypeIn(..., Pageable)`, `countByProductIdAndStatusInAndTypeIn(...)`
- Produces: 템플릿 조각 `issue/fragments :: comment(e)`, `static/css/issues.css`, `static/js/issues.js`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/issue/IssuePageTest.java`**

```java
package kr.ac.mjc.codemarket.issue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import kr.ac.mjc.codemarket.issue.dto.IssueDetail;
import kr.ac.mjc.codemarket.issue.dto.IssueListPage;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.CreateIssueRequest;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.StatusRequest;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.issue.service.IssueService;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.service.PurchaseService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** 상품 이슈 화면(M03): 누구나 읽고, 비공개 이슈는 가리고, 구매자·판매자·작성자에게 알맞은 버튼만 보인다. */
class IssuePageTest extends IntegrationTestBase {

    @Autowired
    private IssueService issueService;
    @Autowired
    private ProductVersionRepository versions;
    @Autowired
    private PurchaseService purchases;

    private User seller;
    private User author;
    private User admin;
    private Product product;
    private ProductVersion v1;
    private long bugId;
    private long questionId;
    private long resolvedId;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        admin = testUsers.createAdmin("admin@example.com", "운영자");
        product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        v1 = versions.findByProductIdOrderByIdDesc(product.getId()).getFirst();
        author = testIssues.buyer(product, "author@example.com", "윤서준");
        bugId = issueService.create(product.getId(), author.getId(), false, new CreateIssueRequest(IssueType.BUG, "정렬하면 멈춥니다",
                "**재현 방법**\n\n<script>alert(1)</script>\n\n![다운로드](/api/products/" + product.getId() + "/versions/" + v1.getId() + "/download)",
                "Windows 11", v1.getId())).id();
        questionId = testIssues.open(product, author, IssueType.QUESTION, "맥에서도 쓸 수 있나요");
        resolvedId = testIssues.open(product, author, IssueType.ENHANCEMENT, "CSV 내보내기를 넣어 주세요");
        move(resolvedId, IssueStatus.ACKNOWLEDGED);
        move(resolvedId, IssueStatus.IN_PROGRESS);
        move(resolvedId, IssueStatus.RESOLVED);
    }

    private void move(long issueId, IssueStatus status) {
        issueService.changeStatus(issueId, seller.getId(), false, new StatusRequest(status, status == IssueStatus.RESOLVED ? v1.getId() : null, null));
    }

    private String list() {
        return "/products/" + product.getId() + "/issues";
    }

    private String detail(long issueId) {
        return list() + "/" + issueId;
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, User user) {
        return request.with(user(testUsers.principal(user)));
    }

    private IssueListPage page(MockHttpServletRequestBuilder request) throws Exception {
        return (IssueListPage) mvc.perform(request).andExpect(status().isOk()).andReturn().getModelAndView().getModel().get("page");
    }

    private IssueDetail issue(MockHttpServletRequestBuilder request) throws Exception {
        return (IssueDetail) mvc.perform(request).andExpect(status().isOk()).andReturn().getModelAndView().getModel().get("issue");
    }

    @Test
    void anyoneReadsOpenIssuesWithMaskedBuyerNames() throws Exception {
        mvc.perform(get(list()))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("ExcelBot Pro"),
                        containsString("이슈 응답률"),
                        containsString("2 열림"),
                        containsString("열림 2"), containsString("닫힘 1"), containsString("전체 3"),
                        containsString("정렬하면 멈춥니다"), containsString("맥에서도 쓸 수 있나요"),
                        not(containsString("CSV 내보내기를 넣어 주세요")),
                        containsString("윤**"), not(containsString("윤서준")),
                        containsString("구매 인증"),
                        containsString("href=\"/login?next=/products/" + product.getId() + "/issues\""),
                        not(containsString("id=\"new-issue\"")),
                        containsString("이슈를 고르면 내용이 여기에 보입니다."),
                        containsString("href=\"/products/" + product.getId() + "#versions\""),
                        containsString("/js/issues.js"))));
    }

    @Test
    void stateAndTypeFiltersAndBadParametersFallBackToOpen() throws Exception {
        mvc.perform(get(list()).param("state", "closed"))
                .andExpect(content().string(allOf(containsString("CSV 내보내기를 넣어 주세요"), containsString("v1.0.0에서 해결"),
                        not(containsString("정렬하면 멈춥니다")))));

        IssueListPage questions = page(get(list()).param("state", "all").param("type", "QUESTION"));
        assertThat(questions.rows()).extracting(IssueListPage.Row::id).containsExactly(questionId);
        assertThat(questions.states()).extracting(IssueListPage.Filter::label).containsExactly("열림 1", "닫힘 0", "전체 1");
        assertThat(questions.types()).extracting(IssueListPage.Filter::url).containsExactly(
                list() + "?state=all&type=BUG&type=QUESTION", list() + "?state=all&type=ENHANCEMENT&type=QUESTION", list() + "?state=all");

        IssueListPage fallback = page(get(list()).param("state", "nope").param("type", "PRAISE").param("page", "abc"));
        assertThat(fallback.query().state()).isEqualTo("open");
        assertThat(fallback.rows()).extracting(IssueListPage.Row::id).containsExactly(questionId, bugId);
    }

    @Test
    void detailShowsSafeMarkdownAndTheStatusHistory() throws Exception {
        issueService.comment(bugId, seller.getId(), false, "재현했습니다. **이번 주**에 고치겠습니다.");
        move(bugId, IssueStatus.ACKNOWLEDGED);

        mvc.perform(get(detail(bugId)))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("<title>정렬하면 멈춥니다 · 이슈 · ExcelBot Pro"),
                        containsString("#" + bugId),
                        containsString("v1.0.0"), containsString("Windows 11"),
                        containsString("<strong>재현 방법</strong>"),
                        containsString("&lt;script&gt;alert(1)&lt;/script&gt;"),
                        not(containsString("<script>alert(1)")),
                        not(containsString("src=\"/api/")),
                        containsString("<strong>이번 주</strong>"),
                        containsString("badge badge-primary\">판매자"),
                        containsString("<b>박지훈</b>님이 <span>상태를 확인됨으로 바꿨습니다.</span>"),
                        containsString("list-item selected"),
                        containsString("href=\"/login?next=/products/" + product.getId() + "/issues/" + bugId + "\""),
                        not(containsString("id=\"comment-body\"")),
                        not(containsString("판매자 도구")))));
    }

    @Test
    void buyerGetsTheFormWithApprovedVersionsEvenWhileTheProductIsUnderReview() throws Exception {
        testProducts.pendingVersion(product, "2.0.0");

        mvc.perform(as(get(list()), author))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"new-issue\""),
                        containsString("data-modal-open=\"new-issue\""),
                        containsString("v1.0.0 (최신)"),
                        not(containsString("2.0.0")),
                        containsString("윤서준"),
                        not(containsString("href=\"/products/" + product.getId() + "\"")))));
        mvc.perform(get(list())).andExpect(status().isNotFound());
        mvc.perform(as(get(detail(bugId)), testUsers.create("stranger@example.com", "구경꾼"))).andExpect(status().isNotFound());
        mvc.perform(as(get(detail(bugId)), author)).andExpect(status().isOk()).andExpect(content().string(containsString("id=\"comment-body\"")));
    }

    @Test
    void membersWithoutPurchaseSeeAHintAndTheSellerSeesTools() throws Exception {
        mvc.perform(as(get(detail(bugId)), testUsers.create("stranger@example.com", "구경꾼")))
                .andExpect(content().string(allOf(
                        containsString("이 상품을 구매한 회원만 이슈를 남길 수 있어요"),
                        containsString("이 상품을 구매한 회원과 판매자만 댓글을 쓸 수 있습니다."),
                        not(containsString("id=\"new-issue\"")))));

        mvc.perform(as(get(detail(bugId)), seller))
                .andExpect(content().string(allOf(
                        containsString("판매자 도구"),
                        containsString("data-status=\"ACKNOWLEDGED\""),
                        containsString("비공개로 바꾸기"),
                        containsString("id=\"reject-reason\""),
                        containsString("id=\"comment-body\""),
                        containsString("윤**"),
                        not(containsString("data-modal-open=\"new-issue\"")))));

        move(bugId, IssueStatus.ACKNOWLEDGED);
        move(bugId, IssueStatus.IN_PROGRESS);
        testProducts.pendingVersion(product, "2.0.0");
        IssueDetail forSeller = issue(as(get(detail(bugId)), seller));
        assertThat(forSeller.canResolve()).isTrue();
        assertThat(forSeller.resolveOptions()).extracting(IssueListPage.VersionOption::label).containsExactly("v1.0.0 (최신)");
    }

    @Test
    void privateIssueIsAPlaceholderInTheListAndMissingInDetail() throws Exception {
        issueService.changePrivacy(questionId, seller.getId(), false, true);
        User otherBuyer = testIssues.buyer(product, "other@example.com", "서지우");

        mvc.perform(get(list()))
                .andExpect(content().string(allOf(containsString("비공개 이슈"), containsString("#" + questionId),
                        not(containsString("맥에서도 쓸 수 있나요")))));
        mvc.perform(get(detail(questionId))).andExpect(status().isNotFound());
        mvc.perform(as(get(detail(questionId)), otherBuyer)).andExpect(status().isNotFound());
        for (User allowed : List.of(author, seller, admin)) {
            mvc.perform(as(get(detail(questionId)), allowed)).andExpect(status().isOk())
                    .andExpect(content().string(allOf(containsString("맥에서도 쓸 수 있나요"), containsString("🔒 비공개"))));
        }
    }

    @Test
    void wrongProductOrUnknownIssueIsNotFound() throws Exception {
        Product other = testProducts.published(seller, "다른 상품", 10_000);
        mvc.perform(get("/products/" + other.getId() + "/issues/" + bugId)).andExpect(status().isNotFound());
        mvc.perform(get(list() + "/999999")).andExpect(status().isNotFound());
        mvc.perform(get("/products/999999/issues")).andExpect(status().isNotFound());
        mvc.perform(get("/products/" + other.getId() + "/issues")).andExpect(status().isOk())
                .andExpect(content().string(containsString("아직 올라온 이슈가 없습니다.")));
    }

    @Test
    void reopenButtonIsOnlyForTheAuthorOnceAndRefundedAuthorsLoseTheBadge() throws Exception {
        User otherBuyer = testIssues.buyer(product, "other@example.com", "서지우");
        assertThat(issue(as(get(detail(resolvedId)), author)).canReopen()).isTrue();
        assertThat(issue(as(get(detail(resolvedId)), otherBuyer)).canReopen()).isFalse();
        mvc.perform(as(get(detail(resolvedId)), author)).andExpect(content().string(containsString("data-reopen")));

        issueService.reopen(resolvedId, author.getId(), false);
        move(resolvedId, IssueStatus.ACKNOWLEDGED);
        move(resolvedId, IssueStatus.IN_PROGRESS);
        move(resolvedId, IssueStatus.RESOLVED);
        assertThat(issue(as(get(detail(resolvedId)), author)).canReopen()).isFalse();

        User refunded = testUsers.create("refunded@example.com", "환불회원");
        long orderId = testIssues.pay(product, refunded);
        long refundedIssue = testIssues.open(product, refunded, IssueType.BUG, "환불 전에 남긴 이슈");
        purchases.refund(orderId, refunded.getId());
        IssueListPage page = page(get(list()));
        assertThat(page.rows()).filteredOn(r -> r.id() == refundedIssue).extracting(IssueListPage.Row::verifiedBuyer).containsExactly(false);
        assertThat(page.rows()).filteredOn(r -> r.id() == bugId).extracting(IssueListPage.Row::verifiedBuyer).containsExactly(true);
    }

    @Test
    void pagesKeepTheConditionsInEveryLink() throws Exception {
        for (int i = 0; i < 20; i++) {
            testIssues.open(product, author, IssueType.BUG, "버그 " + i);
        }
        IssueListPage first = page(get(list()).param("type", "BUG"));
        assertThat(first.rows()).hasSize(20);
        assertThat(first.nextUrl()).isEqualTo(list() + "?type=BUG&page=2");
        assertThat(first.pages()).extracting(IssueListPage.PageLink::number).containsExactly(1, 2);

        IssueListPage second = page(get(list()).param("type", "BUG").param("page", "2"));
        assertThat(second.rows()).extracting(IssueListPage.Row::id).containsExactly(bugId);
        assertThat(second.rows().getFirst().url()).isEqualTo(list() + "/" + bugId + "?type=BUG&page=2");
        assertThat(second.previousUrl()).isEqualTo(list() + "?type=BUG");
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*IssuePageTest'`

Expected: FAIL. 컴파일 오류 `cannot find symbol`. `IssuePageTest`가 쓰는 `class IssueDetail`, `class IssueListPage`가 아직 없다.

- [ ] **Step 3: 구현한다**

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

    List<Issue> findByProductIdOrderByIdDesc(Long productId);

    long countByProductIdAndStatusIn(Long productId, Collection<IssueStatus> statuses);

    /** M03 목록. 비공개 이슈도 함께 읽고, 볼 수 없는 사람에게는 화면에서 제목을 가린다. */
    Page<Issue> findByProductIdAndStatusInAndTypeIn(Long productId, Collection<IssueStatus> statuses, Collection<IssueType> types,
            Pageable pageable);

    long countByProductIdAndStatusInAndTypeIn(Long productId, Collection<IssueStatus> statuses, Collection<IssueType> types);

    /**
     * 행 잠금으로 같은 이슈의 댓글, 상태 변경, 재오픈, 공개 전환을 한 줄로 세운다. Hibernate는 바뀐 엔티티의 모든 컬럼을
     * UPDATE하므로, 잠그지 않으면 동시에 끝난 두 요청 중 나중 것이 앞 요청의 상태나 첫 답변 시각을 옛 값으로 덮어쓴다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Issue> findWithLockById(Long id);

    /**
     * 이슈 응답률(스펙 7.3)과 평균 해결 시간의 재료를 판매자의 모든 상품에서 한 번에 센다.
     * answered: 등록 후 windowSeconds 안에 판매자가 첫 댓글을 단 이슈. eligible: 판매자가 답했거나 answerableBefore 전에 등록된 이슈.
     * avgResolveSeconds: resolvedSince 뒤에 해결된 이슈의 등록부터 해결까지 평균 초. 비공개 이슈도 센다.
     */
    @Query("""
            select sum(case when i.firstSellerReplyAt is not null and (i.firstSellerReplyAt - i.createdAt) by second <= :windowSeconds
                            then 1 else 0 end) as answered,
                   sum(case when i.firstSellerReplyAt is not null or i.createdAt <= :answerableBefore then 1 else 0 end) as eligible,
                   sum(case when i.status in :openStatuses then 1 else 0 end) as openCount,
                   avg(case when i.status = kr.ac.mjc.codemarket.issue.model.IssueStatus.RESOLVED and i.resolvedAt >= :resolvedSince
                            then (i.resolvedAt - i.createdAt) by second end) as avgResolveSeconds
            from Issue i where i.product.seller.id = :sellerId
            """)
    SellerIssueNumbers sellerNumbers(@Param("sellerId") long sellerId, @Param("windowSeconds") long windowSeconds,
            @Param("answerableBefore") LocalDateTime answerableBefore, @Param("resolvedSince") LocalDateTime resolvedSince,
            @Param("openStatuses") Collection<IssueStatus> openStatuses);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/repository/IssueCommentRepository.java`**

```java
package kr.ac.mjc.codemarket.issue.repository;

import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.issue.model.IssueComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IssueCommentRepository extends JpaRepository<IssueComment, Long> {

    interface IssueCommentCount {
        Long getIssueId();

        long getCount();
    }

    List<IssueComment> findByIssueIdOrderByIdAsc(Long issueId);

    /** 이슈마다 댓글 수. 상태 변경 기록은 세지 않는다. 목록 화면에서 한 번에 읽는다. */
    @Query("""
            select c.issue.id as issueId, count(c) as count from IssueComment c
            where c.issue.id in :issueIds and c.kind = kr.ac.mjc.codemarket.issue.model.IssueCommentKind.COMMENT
            group by c.issue.id
            """)
    List<IssueCommentCount> countCommentsByIssueIds(@Param("issueIds") Collection<Long> issueIds);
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

    /**
     * 같은 구매자가 같은 상품을 이미 샀는지 잠금 없이 확인한다. 결제(pay)는 READ COMMITTED로 실행하고 상품 행 UPDATE 뒤에 호출하므로
     * 먼저 커밋된 다른 결제를 본다. 잠금 읽기로 바꾸지 않는다: 주문 행을 더 잠그면 환불(주문 행 -> 상품 행)과 잠금 순서가 뒤집혀 교착이 난다.
     */
    boolean existsByBuyerIdAndProductIdAndStatusIn(Long buyerId, Long productId, Collection<OrderStatus> statuses);

    boolean existsByProduct_Seller_IdAndStatus(Long sellerId, OrderStatus status);

    /** 행 잠금으로 같은 주문의 결제·환불·확정이 동시에 진행되지 않게 한다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Order> findWithLockById(Long id);

    Optional<Order> findFirstByBuyerIdAndLicenseTierIdAndStatusOrderByIdDesc(Long buyerId, Long licenseTierId, OrderStatus status);

    /**
     * 다운로드가 구매를 확정할 주문의 id만 잠금 없이 읽는다. 보조 인덱스를 잠그며 읽으면 환불(주문 행 -> 상품 행)과 잠금 순서가 달라
     * 교착이 나므로, 각 id를 {@link #findWithLockById}로 기본 키부터 잠근다.
     */
    @Query("select o.id from Order o where o.buyer.id = :buyerId and o.product.id = :productId and o.status in :statuses order by o.id")
    List<Long> findIdsByBuyerIdAndProductIdAndStatusIn(@Param("buyerId") Long buyerId, @Param("productId") Long productId,
            @Param("statuses") Collection<OrderStatus> statuses);

    @Query("select o.id from Order o where o.status = :status and o.paidAt <= :cutoff order by o.id")
    List<Long> findIdsByStatusPaidBefore(@Param("status") OrderStatus status, @Param("cutoff") LocalDateTime cutoff);

    List<Order> findByBuyerIdAndStatusInOrderByIdDesc(Long buyerId, Collection<OrderStatus> statuses);

    /** 주어진 회원 가운데 이 상품의 주문이 statuses 상태인 사람. 이슈 화면의 "구매 인증" 표시에 쓴다. */
    @Query("select distinct o.buyer.id from Order o where o.product.id = :productId and o.status in :statuses and o.buyer.id in :buyerIds")
    List<Long> findBuyerIdsAmong(@Param("productId") Long productId, @Param("statuses") Collection<OrderStatus> statuses,
            @Param("buyerIds") Collection<Long> buyerIds);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/service/OrderQueryService.java`**

```java
package kr.ac.mjc.codemarket.order.service;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderQueryService {

    private static final List<OrderStatus> PURCHASED = List.of(OrderStatus.PAID, OrderStatus.CONFIRMED);

    private final OrderRepository orders;

    public OrderQueryService(OrderRepository orders) {
        this.orders = orders;
    }

    /** 결제했고 환불하지 않은 구매자인지 확인한다. 리뷰와 이슈 작성 권한에 쓴다. 팀원 1이 호출한다. */
    @Transactional(readOnly = true)
    public boolean hasPurchased(long userId, long productId) {
        return orders.existsByBuyerIdAndProductIdAndStatusIn(userId, productId, PURCHASED);
    }

    /** 주어진 회원 가운데 이 상품을 결제했고 환불하지 않은 사람. 이슈 화면의 "구매 인증" 표시를 한 번에 정한다. */
    @Transactional(readOnly = true)
    public Set<Long> purchasedAmong(long productId, Collection<Long> userIds) {
        if (userIds.isEmpty()) {
            return Set.of();
        }
        return Set.copyOf(orders.findBuyerIdsAmong(productId, PURCHASED, userIds));
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/dto/IssueQuery.java`**

```java
package kr.ac.mjc.codemarket.issue.dto;

import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.model.IssueType;

/**
 * M03 이슈 목록의 조건. state는 open(기본, 열림·확인됨·진행 중), closed(해결됨·반려), all이다. type은 여럿 고를 수 있고
 * 고르지 않으면 전체다. 주소의 값을 너그럽게 읽어 모르는 값은 버리고, 같은 조건의 주소를 다시 만든다.
 */
public record IssueQuery(long productId, String state, List<IssueType> types, int page) {

    public static final int PAGE_SIZE = 20;
    public static final List<String> STATES = List.of("open", "closed", "all");
    private static final int MAX_PAGE = 1000;

    public static IssueQuery from(long productId, String state, List<String> type, String page) {
        String safeState = state != null && STATES.contains(state) ? state : "open";
        List<IssueType> types = new ArrayList<>();
        for (String value : type == null ? List.<String>of() : type) {
            for (IssueType candidate : IssueType.values()) {
                if (candidate.name().equals(value) && !types.contains(candidate)) {
                    types.add(candidate);
                }
            }
        }
        types.sort(null);
        return new IssueQuery(productId, safeState, List.copyOf(types), pageNumber(page));
    }

    private static int pageNumber(String page) {
        if (page == null) {
            return 1;
        }
        try {
            long parsed = Long.parseLong(page.strip());
            return parsed < 1 ? 1 : (int) Math.min(parsed, MAX_PAGE);
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    public List<IssueStatus> statuses() {
        return switch (state) {
            case "closed" -> IssueLabels.CLOSED_STATUSES;
            case "all" -> List.of(IssueStatus.values());
            default -> IssueLabels.OPEN_STATUSES;
        };
    }

    /** 고른 유형이 없으면 모든 유형. 저장소 쿼리에 넘긴다. */
    public List<IssueType> typesOrAll() {
        return types.isEmpty() ? List.of(IssueType.values()) : types;
    }

    public String listUrl() {
        return base() + query(state, types, page);
    }

    public String urlForPage(int targetPage) {
        return base() + query(state, types, targetPage);
    }

    public String urlForState(String targetState) {
        return base() + query(targetState, types, 1);
    }

    /** 유형 하나를 켜거나 끈 주소. 페이지는 처음으로 돌아간다. */
    public String urlToggling(IssueType type) {
        List<IssueType> next = new ArrayList<>(types);
        if (!next.remove(type)) {
            next.add(type);
        }
        next.sort(null);
        return base() + query(state, next, 1);
    }

    /** 이슈 상세 주소. 목록의 조건과 페이지를 그대로 이어 간다. */
    public String issueUrl(long issueId) {
        return base() + "/" + issueId + query(state, types, page);
    }

    private String base() {
        return "/products/" + productId + "/issues";
    }

    private static String query(String state, List<IssueType> types, int page) {
        StringJoiner query = new StringJoiner("&");
        if (!"open".equals(state)) {
            query.add("state=" + state);
        }
        types.forEach(type -> query.add("type=" + type.name()));
        if (page > 1) {
            query.add("page=" + page);
        }
        return query.length() == 0 ? "" : "?" + query;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/dto/IssueListPage.java`**

```java
package kr.ac.mjc.codemarket.issue.dto;

import java.util.List;

/**
 * M03 왼쪽의 이슈 목록과 상품 머리. writeState는 "+ 새 이슈" 자리에 무엇을 보일지 정한다:
 * WRITE(구매자, 작성 창), LOGIN(비회원, 로그인 버튼), BUYERS_ONLY(구매하지 않은 회원, 안내), SELLER(판매자 본인, 아무것도 없음).
 * versions는 작성 창의 발생 버전 선택지다(승인된 버전만, 최신순).
 */
public record IssueListPage(Header product, IssueQuery query, List<Row> rows, String emptyMessage, List<Filter> states,
        List<Filter> types, List<PageLink> pages, String previousUrl, String nextUrl, String writeState, List<VersionOption> versions) {

    /**
     * productVisible이 false면 숨김·재심사 중인 상품을 구매자가 보는 경우라 상품 상세(M02)로 링크를 걸지 않는다.
     * sellerActive가 false면 탈퇴한 판매자라 프로필(O01) 링크를 걸지 않는다. openCount는 유형 조건과 상관없는 열린 이슈 수다.
     */
    public record Header(long id, String title, String typeLabel, boolean executable, String latestVersion, String thumbUrl,
            String thumbClass, String icon, boolean productVisible, long sellerId, String sellerNickname, boolean sellerActive,
            IssueStats sellerStats, int versionCount, int ratingCount, long openCount) {
    }

    /** hidden이면 볼 수 없는 비공개 이슈다. 번호만 보이고 제목, 작성자, 링크가 없다. */
    public record Row(long id, boolean hidden, boolean privateIssue, String title, String url, boolean selected, String typeLabel,
            String typeBadge, String stateIcon, String stateClass, String statusLabel, String statusBadge, String authorName,
            boolean verifiedBuyer, String date, String resolvedVersion, String rejectReason, long commentCount) {
    }

    public record Filter(String label, String url, boolean active) {
    }

    public record PageLink(int number, String url, boolean active) {
    }

    public record VersionOption(long id, String label) {
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/dto/IssueDetail.java`**

```java
package kr.ac.mjc.codemarket.issue.dto;

import java.util.List;
import kr.ac.mjc.codemarket.issue.dto.IssueListPage.VersionOption;

/**
 * M03 오른쪽의 이슈 한 건. opening은 작성자의 본문이고 timeline은 댓글과 상태 변경 기록을 쓴 순서대로 담는다.
 * seller는 보는 사람이 판매자 본인인지다. 판매자 도구(상태 변경, 공개 전환)는 seller일 때만 보인다.
 * resolveOptions는 해결 버전 선택지다(승인된 버전만, 최신순).
 */
public record IssueDetail(long id, String title, String typeLabel, String typeBadge, String typeIcon, String status, String statusLabel,
        String statusBadge, boolean privateIssue, String affectedVersion, String environment, String resolvedVersion, Entry opening,
        List<Entry> timeline, boolean canComment, boolean seller, boolean canReopen, List<VersionOption> resolveOptions) {

    /**
     * 댓글이나 상태 변경 한 줄. kind는 COMMENT 또는 STATUS_CHANGE다. bodyHtml은 MarkdownRenderer의 결과라 th:utext로 그린다(댓글만).
     * text는 상태 변경 기록의 문장이고 "박지훈님이 " 뒤에 이어 붙인다. issueAuthor는 이슈를 쓴 사람인지, verifiedBuyer는 지금 구매자인지다.
     */
    public record Entry(String kind, String authorName, String initial, boolean seller, boolean admin, boolean issueAuthor,
            boolean verifiedBuyer, String date, String bodyHtml, String text) {
    }

    public boolean canAcknowledge() {
        return seller && "OPEN".equals(status);
    }

    public boolean canStart() {
        return seller && "ACKNOWLEDGED".equals(status);
    }

    public boolean canResolve() {
        return seller && "IN_PROGRESS".equals(status);
    }

    /** 해결되거나 반려되기 전이면 언제든 반려할 수 있다. */
    public boolean canReject() {
        return seller && ("OPEN".equals(status) || "ACKNOWLEDGED".equals(status) || "IN_PROGRESS".equals(status));
    }

    public boolean closed() {
        return "RESOLVED".equals(status) || "REJECTED".equals(status);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/service/IssueQueryService.java`**

```java
package kr.ac.mjc.codemarket.issue.service;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.markdown.MarkdownRenderer;
import kr.ac.mjc.codemarket.issue.dto.IssueDetail;
import kr.ac.mjc.codemarket.issue.dto.IssueLabels;
import kr.ac.mjc.codemarket.issue.dto.IssueListPage;
import kr.ac.mjc.codemarket.issue.dto.IssueListPage.Filter;
import kr.ac.mjc.codemarket.issue.dto.IssueListPage.PageLink;
import kr.ac.mjc.codemarket.issue.dto.IssueListPage.VersionOption;
import kr.ac.mjc.codemarket.issue.dto.IssueQuery;
import kr.ac.mjc.codemarket.issue.model.Issue;
import kr.ac.mjc.codemarket.issue.model.IssueComment;
import kr.ac.mjc.codemarket.issue.model.IssueCommentKind;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.issue.repository.IssueCommentRepository;
import kr.ac.mjc.codemarket.issue.repository.IssueCommentRepository.IssueCommentCount;
import kr.ac.mjc.codemarket.issue.repository.IssueRepository;
import kr.ac.mjc.codemarket.market.dto.ProductOptions;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.service.OrderQueryService;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * M03 이슈 목록과 상세. 열람 권한은 IssueAccess와 같다. 볼 수 없는 비공개 이슈는 목록에 번호만 남기고 제목과 작성자를 가린다.
 * 구매자의 닉네임은 첫 글자만 보이고 나머지는 가린다(시안). 판매자, 관리자, 탈퇴한 회원, 보는 사람 자신은 그대로 보인다.
 */
@Service
public class IssueQueryService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final IssueRepository issues;
    private final IssueCommentRepository comments;
    private final ProductVersionRepository versions;
    private final IssueAccess access;
    private final IssueStatsService stats;
    private final OrderQueryService orderQueries;
    private final MarkdownRenderer markdown;

    public IssueQueryService(IssueRepository issues, IssueCommentRepository comments, ProductVersionRepository versions, IssueAccess access,
            IssueStatsService stats, OrderQueryService orderQueries, MarkdownRenderer markdown) {
        this.issues = issues;
        this.comments = comments;
        this.versions = versions;
        this.access = access;
        this.stats = stats;
        this.orderQueries = orderQueries;
        this.markdown = markdown;
    }

    /** selectedIssueId는 오른쪽에 펼친 이슈다. 목록에서 그 줄을 강조한다. */
    @Transactional(readOnly = true)
    public IssueListPage list(IssueQuery query, Long viewerId, boolean admin, Long selectedIssueId) {
        Product product = access.viewableProduct(query.productId(), viewerId, admin);
        long productId = product.getId();
        List<IssueType> types = query.typesOrAll();
        Page<Issue> page = issues.findByProductIdAndStatusInAndTypeIn(productId, query.statuses(), types,
                PageRequest.of(query.page() - 1, IssueQuery.PAGE_SIZE, Sort.by(Sort.Direction.DESC, "id")));
        List<Issue> list = page.getContent();
        Set<Long> buyers = orderQueries.purchasedAmong(productId, list.stream().map(i -> i.getAuthor().getId()).collect(Collectors.toSet()));
        Map<Long, Long> commentCounts = list.isEmpty() ? Map.of()
                : comments.countCommentsByIssueIds(list.stream().map(Issue::getId).toList()).stream()
                        .collect(Collectors.toMap(IssueCommentCount::getIssueId, IssueCommentCount::getCount));
        List<IssueListPage.Row> rows = list.stream()
                .map(issue -> row(issue, query, viewerId, admin, selectedIssueId, buyers, commentCounts.getOrDefault(issue.getId(), 0L)))
                .toList();

        long open = issues.countByProductIdAndStatusInAndTypeIn(productId, IssueLabels.OPEN_STATUSES, types);
        long closed = issues.countByProductIdAndStatusInAndTypeIn(productId, IssueLabels.CLOSED_STATUSES, types);
        List<Filter> states = List.of(
                new Filter("열림 " + open, query.urlForState("open"), "open".equals(query.state())),
                new Filter("닫힘 " + closed, query.urlForState("closed"), "closed".equals(query.state())),
                new Filter("전체 " + (open + closed), query.urlForState("all"), "all".equals(query.state())));
        List<Filter> typeFilters = new ArrayList<>();
        for (IssueType type : IssueType.values()) {
            typeFilters.add(new Filter(IssueLabels.typeIcon(type) + " " + IssueLabels.typeLabel(type), query.urlToggling(type),
                    query.types().contains(type)));
        }
        String empty = open + closed == 0 && query.types().isEmpty() ? "아직 올라온 이슈가 없습니다." : "조건에 맞는 이슈가 없습니다.";

        int totalPages = page.getTotalPages();
        String previous = query.page() > 1 && totalPages > 0 ? query.urlForPage(Math.min(query.page() - 1, totalPages)) : null;
        String next = query.page() < totalPages ? query.urlForPage(query.page() + 1) : null;
        List<ProductVersion> approved = versions.findByProductIdAndApprovedAtIsNotNullOrderByIdDesc(productId);
        return new IssueListPage(header(product, viewerId, admin, approved), query, rows, empty, states, typeFilters,
                pages(query, totalPages), previous, next, writeState(product, viewerId), versionOptions(approved));
    }

    /** 다른 상품의 이슈 번호를 주소에 넣으면 404다. */
    @Transactional(readOnly = true)
    public IssueDetail detail(long productId, long issueId, Long viewerId, boolean admin) {
        Issue issue = access.viewableIssue(issueId, viewerId, admin);
        Product product = issue.getProduct();
        if (product.getId() != productId) {
            throw BusinessException.notFound("이슈를 찾을 수 없습니다.");
        }
        List<IssueComment> entries = comments.findByIssueIdOrderByIdAsc(issueId);
        Set<Long> people = new HashSet<>();
        people.add(issue.getAuthor().getId());
        entries.forEach(c -> people.add(c.getAuthor().getId()));
        Set<Long> buyers = orderQueries.purchasedAmong(productId, people);

        boolean seller = viewerId != null && product.isOwnedBy(viewerId);
        boolean canComment = viewerId != null && (seller || admin || access.canWrite(product, viewerId));
        boolean author = viewerId != null && viewerId.equals(issue.getAuthor().getId());
        boolean closed = IssueLabels.CLOSED_STATUSES.contains(issue.getStatus());

        IssueDetail.Entry opening = new IssueDetail.Entry("COMMENT", displayName(issue.getAuthor(), product, viewerId),
                SellerCard.initialOf(issue.getAuthor().getNickname()), false, issue.getAuthor().isAdmin(), true,
                buyers.contains(issue.getAuthor().getId()), issue.getCreatedAt().format(DATE), markdown.render(issue.getBody()), null);
        List<IssueDetail.Entry> timeline = entries.stream().map(c -> entry(c, issue, product, viewerId, buyers)).toList();
        List<VersionOption> resolveOptions = seller
                ? versionOptions(versions.findByProductIdAndApprovedAtIsNotNullOrderByIdDesc(productId))
                : List.of();
        return new IssueDetail(issue.getId(), issue.getTitle(), IssueLabels.typeLabel(issue.getType()), IssueLabels.typeBadge(issue.getType()),
                IssueLabels.typeIcon(issue.getType()), issue.getStatus().name(), IssueLabels.statusLabel(issue.getStatus()),
                IssueLabels.statusBadge(issue.getStatus()), issue.isPrivateIssue(),
                issue.getAffectedVersion() == null ? null : issue.getAffectedVersion().getVersion(), issue.getEnvironment(),
                issue.getResolvedVersion() == null ? null : issue.getResolvedVersion().getVersion(), opening, timeline, canComment,
                seller, author && closed && !issue.isReopened(), resolveOptions);
    }

    private IssueListPage.Row row(Issue issue, IssueQuery query, Long viewerId, boolean admin, Long selectedIssueId, Set<Long> buyers,
            long commentCount) {
        if (!access.canViewIssue(issue, viewerId, admin)) {
            return new IssueListPage.Row(issue.getId(), true, true, null, null, false, null, null, null, null, null, null, null, false,
                    null, null, null, 0);
        }
        IssueStatus status = issue.getStatus();
        return new IssueListPage.Row(issue.getId(), false, issue.isPrivateIssue(), issue.getTitle(), query.issueUrl(issue.getId()),
                issue.getId().equals(selectedIssueId), IssueLabels.typeLabel(issue.getType()), IssueLabels.typeBadge(issue.getType()),
                IssueLabels.stateIcon(status), IssueLabels.stateClass(status), IssueLabels.statusLabel(status), IssueLabels.statusBadge(status),
                displayName(issue.getAuthor(), issue.getProduct(), viewerId), buyers.contains(issue.getAuthor().getId()),
                issue.getCreatedAt().format(DATE), issue.getResolvedVersion() == null ? null : issue.getResolvedVersion().getVersion(),
                status == IssueStatus.REJECTED ? issue.getRejectReason() : null, commentCount);
    }

    private IssueDetail.Entry entry(IssueComment comment, Issue issue, Product product, Long viewerId, Set<Long> buyers) {
        User user = comment.getAuthor();
        boolean status = comment.getKind() == IssueCommentKind.STATUS_CHANGE;
        return new IssueDetail.Entry(comment.getKind().name(), displayName(user, product, viewerId), SellerCard.initialOf(user.getNickname()),
                product.isOwnedBy(user.getId()), user.isAdmin(), user.getId().equals(issue.getAuthor().getId()), buyers.contains(user.getId()),
                comment.getCreatedAt().format(DATE), status ? null : markdown.render(comment.getBody()), status ? comment.getBody() : null);
    }

    private IssueListPage.Header header(Product product, Long viewerId, boolean admin, List<ProductVersion> approved) {
        User seller = product.getSeller();
        boolean productVisible = product.getStatus() == ProductStatus.PUBLISHED || admin || (viewerId != null && product.isOwnedBy(viewerId));
        String thumbUrl = product.getScreenshotFileIds().isEmpty() ? null : "/files/" + product.getScreenshotFileIds().getFirst();
        return new IssueListPage.Header(product.getId(), product.getTitle(), ProductOptions.typeLabel(product.getType()),
                product.getType() == ProductType.EXECUTABLE, approved.isEmpty() ? null : approved.getFirst().getVersion(), thumbUrl,
                "th-" + (product.getId() % 6 + 1), ProductOptions.categoryIcon(product.getCategory()), productVisible, seller.getId(),
                seller.getNickname(), seller.isActive(), stats.forSeller(seller.getId()), approved.size(), product.getRatingCount(),
                stats.openCount(product.getId()));
    }

    private String writeState(Product product, Long viewerId) {
        if (viewerId == null) {
            return "LOGIN";
        }
        if (product.isOwnedBy(viewerId)) {
            return "SELLER";
        }
        return access.canWrite(product, viewerId) ? "WRITE" : "BUYERS_ONLY";
    }

    private static List<VersionOption> versionOptions(List<ProductVersion> approved) {
        List<VersionOption> options = new ArrayList<>();
        for (int i = 0; i < approved.size(); i++) {
            ProductVersion version = approved.get(i);
            options.add(new VersionOption(version.getId(), "v" + version.getVersion() + (i == 0 ? " (최신)" : "")));
        }
        return options;
    }

    private static List<PageLink> pages(IssueQuery query, int totalPages) {
        List<PageLink> links = new ArrayList<>();
        int first = Math.max(1, Math.min(query.page() - 2, totalPages - 4));
        int last = Math.min(totalPages, first + 4);
        for (int number = first; number <= last; number++) {
            links.add(new PageLink(number, query.urlForPage(number), number == query.page()));
        }
        return links;
    }

    /** 구매자의 닉네임은 "윤**"처럼 가린다. 판매자, 관리자, 탈퇴한 회원("탈퇴한 회원"), 보는 사람 자신은 그대로 보인다. */
    static String displayName(User user, Product product, Long viewerId) {
        String nickname = user.getNickname();
        if (!user.isActive() || user.isAdmin() || product.isOwnedBy(user.getId()) || user.getId().equals(viewerId)) {
            return nickname;
        }
        return SellerCard.initialOf(nickname) + "**";
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/controller/IssuePageController.java`**

```java
package kr.ac.mjc.codemarket.issue.controller;

import java.util.List;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.issue.dto.IssueDetail;
import kr.ac.mjc.codemarket.issue.dto.IssueListPage;
import kr.ac.mjc.codemarket.issue.dto.IssueQuery;
import kr.ac.mjc.codemarket.issue.service.IssueQueryService;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 상품 이슈(M03). 목록과 상세가 한 화면이다: 왼쪽 목록, 오른쪽 이슈 한 건. 열람은 공개이고(SecurityConfig의 /products/**),
 * 누가 무엇을 보는지는 IssueQueryService가 정한다. 조건 값은 문자열로 받아 IssueQuery가 걸러 낸다.
 */
@Controller
public class IssuePageController {

    private final IssueQueryService issues;

    public IssuePageController(IssueQueryService issues) {
        this.issues = issues;
    }

    @GetMapping("/products/{productId}/issues")
    public String list(@PathVariable long productId, @RequestParam(required = false) String state,
            @RequestParam(required = false) List<String> type, @RequestParam(required = false) String page,
            @AuthenticationPrincipal UserPrincipal principal, Model model) {
        IssueListPage list = issues.list(IssueQuery.from(productId, state, type, page), viewerId(principal), admin(principal), null);
        return render(model, list, null, principal);
    }

    @GetMapping("/products/{productId}/issues/{issueId}")
    public String detail(@PathVariable long productId, @PathVariable long issueId, @RequestParam(required = false) String state,
            @RequestParam(required = false) List<String> type, @RequestParam(required = false) String page,
            @AuthenticationPrincipal UserPrincipal principal, Model model) {
        IssueDetail issue = issues.detail(productId, issueId, viewerId(principal), admin(principal));
        IssueListPage list = issues.list(IssueQuery.from(productId, state, type, page), viewerId(principal), admin(principal), issueId);
        return render(model, list, issue, principal);
    }

    private static String render(Model model, IssueListPage list, IssueDetail issue, UserPrincipal principal) {
        model.addAttribute("page", list);
        model.addAttribute("issue", issue);
        model.addAttribute("pageTitle", (issue == null ? "" : issue.title() + " · ") + "이슈 · " + list.product().title());
        model.addAttribute("viewerInitial", principal == null ? null : SellerCard.initialOf(principal.getNickname()));
        return "issue/issues";
    }

    private static Long viewerId(UserPrincipal principal) {
        return principal == null ? null : principal.getId();
    }

    private static boolean admin(UserPrincipal principal) {
        return principal != null && principal.isAdmin();
    }
}
```

**`codemarket/src/main/resources/templates/issue/fragments.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<body>

<!-- 이슈 본문과 댓글 한 개. e는 IssueDetail.Entry. 판매자의 글은 머리를 강조한다. -->
<div th:fragment="comment(e)" class="comment">
  <span class="avatar avatar-sm" th:text="${e.initial}" aria-hidden="true">윤</span>
  <div class="comment-box">
    <div class="comment-head" th:classappend="${e.seller} ? 'seller'">
      <b th:text="${e.authorName}">윤**</b>
      <span th:if="${e.seller}" class="badge badge-primary">판매자</span>
      <span th:if="${e.admin}" class="badge badge-gray">관리자</span>
      <span th:if="${e.verifiedBuyer}" class="badge badge-success">구매 인증</span>
      <span class="subtle" th:text="${e.issueAuthor} ? '작성자 · ' + ${e.date} : ${e.date}">작성자 · 2026-10-15</span>
    </div>
    <div class="comment-body prose" th:utext="${e.bodyHtml}"></div>
  </div>
</div>

</body>
</html>
```

**`codemarket/src/main/resources/templates/issue/issues.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head(${pageTitle}, '/css/issues.css')}"></head>
<body>
<header th:replace="~{layout/fragments :: gnb('market')}"></header>

<main class="container page" th:with="p=${page.product}">
  <div class="card card-pad mb-24 row-between wrap">
    <div class="row" style="min-width:0">
      <div class="issue-thumb" th:classappend="${p.thumbUrl == null} ? ${p.thumbClass}">
        <img th:if="${p.thumbUrl != null}" th:src="@{${p.thumbUrl}}" alt="">
        <th:block th:if="${p.thumbUrl == null}" th:text="${p.icon}">📊</th:block>
      </div>
      <div style="min-width:0">
        <div class="row wrap">
          <span class="badge" th:classappend="${p.executable} ? 'badge-exe' : 'badge-src'" th:text="${p.typeLabel}">실행파일</span>
          <span class="badge badge-outline mono" th:if="${p.latestVersion != null}" th:text="'v' + ${p.latestVersion}">v2.3.1</span>
        </div>
        <a th:if="${p.productVisible}" th:href="@{/products/{id}(id=${p.id})}" class="bold mt-8 issue-product-title" th:text="${p.title}">ExcelBot Pro</a>
        <div th:unless="${p.productVisible}" class="bold mt-8 issue-product-title" th:text="${p.title}">ExcelBot Pro</div>
        <div class="xs muted">
          <a th:if="${p.sellerActive}" th:href="@{/creators/{id}(id=${p.sellerId})}" th:text="${p.sellerNickname}">박지훈</a>
          <span th:unless="${p.sellerActive}" th:text="${p.sellerNickname}">탈퇴한 회원</span>
          · 이슈 응답률 <span th:text="${p.sellerStats.responseRateLabel}">98%</span>
          · 평균 해결 <span th:text="${p.sellerStats.avgResolveLabel}">2.1일</span>
        </div>
      </div>
    </div>
    <a th:if="${p.productVisible}" th:href="@{/products/{id}(id=${p.id})}" class="btn btn-outline btn-sm">상품 페이지로</a>
  </div>

  <nav class="tabs" aria-label="상품 메뉴">
    <th:block th:if="${p.productVisible}">
      <a class="tab" th:href="@{/products/{id}(id=${p.id})}">소개</a>
      <a class="tab" th:href="@{/products/{id}(id=${p.id})} + '#versions'">버전 <span class="count" th:text="${p.versionCount}">14</span></a>
      <a class="tab" th:href="@{/products/{id}(id=${p.id})} + '#reviews'">리뷰 <span class="count" th:text="${p.ratingCount}">312</span></a>
    </th:block>
    <a class="tab active" aria-current="page" th:href="@{/products/{id}/issues(id=${p.id})}">이슈 <span class="count" th:text="${p.openCount} + ' 열림'">3 열림</span></a>
  </nav>

  <div class="issue-layout" th:classappend="${issue != null} ? 'has-detail'">
    <section class="issue-list" aria-label="이슈 목록">
      <div class="row-between wrap mb-16">
        <nav class="seg" aria-label="상태 필터">
          <a th:each="f : ${page.states}" th:href="@{${f.url}}" th:classappend="${f.active} ? 'active'" th:text="${f.label}">열림 3</a>
        </nav>
        <button th:if="${page.writeState == 'WRITE'}" type="button" class="btn btn-primary btn-sm" data-modal-open="new-issue">+ 새 이슈</button>
        <a th:if="${page.writeState == 'LOGIN'}" th:href="@{/login(next=${'/products/' + p.id + '/issues'})}" class="btn btn-primary btn-sm">로그인하고 이슈 남기기</a>
        <span th:if="${page.writeState == 'BUYERS_ONLY'}" class="xs subtle">이 상품을 구매한 회원만 이슈를 남길 수 있어요</span>
      </div>
      <div class="row wrap mb-16">
        <a th:each="f : ${page.types}" th:href="@{${f.url}}" class="chip issue-chip" th:classappend="${f.active} ? 'active'" th:text="${f.label}">🐞 버그</a>
      </div>

      <div class="card">
        <th:block th:each="r : ${page.rows}">
          <div th:if="${r.hidden}" class="list-item">
            <span class="issue-state state-rejected" aria-hidden="true">🔒</span>
            <div style="flex:1;min-width:0">
              <span class="issue-title muted">비공개 이슈</span>
              <div class="issue-meta"><span th:text="'#' + ${r.id}">#48</span> · 작성자·판매자·관리자만 볼 수 있어요</div>
            </div>
          </div>
          <div th:unless="${r.hidden}" class="list-item" th:classappend="${r.selected} ? 'selected'">
            <span class="issue-state" th:classappend="${r.stateClass}" th:text="${r.stateIcon}" aria-hidden="true">○</span>
            <div style="flex:1;min-width:0">
              <a th:href="@{${r.url}}" class="issue-title" th:text="${r.title}" th:attr="aria-current=${r.selected} ? 'true' : null">제목</a>
              <div class="issue-meta">
                <span th:text="'#' + ${r.id}">#42</span> ·
                <span class="badge" th:classappend="${r.typeBadge}" th:text="${r.typeLabel}">버그</span>
                <span th:if="${r.privateIssue}" class="badge badge-gray">🔒 비공개</span>
                <span th:if="${r.verifiedBuyer}" class="badge badge-success">구매 인증</span>
                <span th:text="${r.authorName}">윤**</span> · <span th:text="${r.date}">2026-10-15</span> ·
                <span th:if="${r.resolvedVersion != null}" class="badge badge-ai" th:text="'v' + ${r.resolvedVersion} + '에서 해결'">v2.3.1에서 해결</span>
                <span th:if="${r.resolvedVersion == null}" class="badge" th:classappend="${r.statusBadge}" th:text="${r.statusLabel}">열림</span>
                <span th:if="${r.rejectReason != null}" class="issue-reason" th:text="${r.rejectReason}">반려 사유</span>
              </div>
            </div>
            <span class="issue-comments" th:text="'💬 ' + ${r.commentCount}" th:attr="aria-label='댓글 ' + ${r.commentCount} + '개'">💬 6</span>
          </div>
        </th:block>
        <p th:if="${#lists.isEmpty(page.rows)}" class="card-pad muted small" style="text-align:center" th:text="${page.emptyMessage}">아직 올라온 이슈가 없습니다.</p>
      </div>
      <nav class="pagination" aria-label="페이지" th:if="${#lists.size(page.pages) > 1}">
        <a th:if="${page.previousUrl != null}" th:href="@{${page.previousUrl}}" aria-label="이전 페이지">‹</a>
        <a th:each="n : ${page.pages}" th:href="@{${n.url}}" th:classappend="${n.active} ? 'active'" th:text="${n.number}">1</a>
        <a th:if="${page.nextUrl != null}" th:href="@{${page.nextUrl}}" aria-label="다음 페이지">›</a>
      </nav>
    </section>

    <section th:if="${issue == null}" class="card card-pad issue-placeholder">
      <p class="bold mb-8">이슈를 고르면 내용이 여기에 보입니다.</p>
      <p class="small muted">버그, 개선 제안, 질문을 남기면 판매자가 상태를 바꿔 가며 답합니다. 이슈는 이 상품을 구매한 회원만 남길 수 있고, 비공개 이슈가 아니면 누구나 읽을 수 있습니다.</p>
    </section>

    <section th:if="${issue != null}" class="card issue-detail" th:attr="data-issue-id=${issue.id}" aria-label="이슈 내용">
      <div class="card-body">
        <div class="row wrap mb-8">
          <span th:if="${issue.resolvedVersion != null}" class="badge badge-ai" th:text="'✓ 해결됨 · v' + ${issue.resolvedVersion}">✓ 해결됨 · v2.3.1</span>
          <span th:if="${issue.resolvedVersion == null}" class="badge" th:classappend="${issue.statusBadge}" th:text="${issue.statusLabel}">열림</span>
          <span class="badge" th:classappend="${issue.typeBadge}" th:text="${issue.typeIcon} + ' ' + ${issue.typeLabel}">🐞 버그</span>
          <span th:if="${issue.privateIssue}" class="badge badge-gray">🔒 비공개 · 작성자·판매자·관리자만 봅니다</span>
        </div>
        <h2 class="issue-detail-title"><span th:text="${issue.title}">제목</span> <span class="subtle" th:text="'#' + ${issue.id}">#42</span></h2>
        <dl class="kv small mt-16 mb-16">
          <dt>발생 버전</dt><dd th:classappend="${issue.affectedVersion != null} ? 'mono'" th:text="${issue.affectedVersion != null} ? 'v' + ${issue.affectedVersion} : '고르지 않음'">v2.3.0</dd>
          <dt>환경</dt><dd th:text="${issue.environment != null} ? ${issue.environment} : '적지 않음'">Windows 11</dd>
        </dl>
        <div class="divider"></div>

        <div class="stack" style="gap:16px">
          <div th:replace="~{issue/fragments :: comment(${issue.opening})}"></div>
          <th:block th:each="e : ${issue.timeline}">
            <div th:if="${e.kind == 'STATUS_CHANGE'}" class="timeline-event">🏷️ <b th:text="${e.authorName}">박지훈</b>님이 <span th:text="${e.text}">상태를 확인됨으로 바꿨습니다.</span> · <span th:text="${e.date}">2026-10-15</span></div>
            <th:block th:if="${e.kind == 'COMMENT'}"><div th:replace="~{issue/fragments :: comment(${e})}"></div></th:block>
          </th:block>
        </div>

        <div class="divider"></div>
        <div class="row-between wrap mb-16">
          <button th:if="${issue.canReopen}" type="button" class="btn btn-outline btn-sm" data-reopen>다시 열기</button>
          <span class="xs subtle">해결되거나 반려된 이슈는 작성자가 한 번 다시 열 수 있어요</span>
        </div>

        <div th:if="${issue.canComment}" class="comment">
          <span class="avatar avatar-sm" th:text="${viewerInitial}" aria-hidden="true">김</span>
          <div style="flex:1;min-width:0">
            <label class="visually-hidden" for="comment-body">댓글</label>
            <textarea id="comment-body" class="textarea" style="min-height:80px" maxlength="5000" placeholder="댓글을 입력하세요 (마크다운 지원)"></textarea>
            <div class="row-between mt-8"><span class="xs subtle">마크다운을 쓸 수 있습니다.</span>
              <button type="button" class="btn btn-primary btn-sm" data-comment>댓글 작성</button></div>
          </div>
        </div>
        <p th:if="${!issue.canComment and currentUser == null}" class="small muted">
          <a th:href="@{/login(next=${'/products/' + p.id + '/issues/' + issue.id})}" class="verified">로그인</a>하면 댓글을 쓸 수 있습니다.</p>
        <p th:if="${!issue.canComment and currentUser != null}" class="small muted">이 상품을 구매한 회원과 판매자만 댓글을 쓸 수 있습니다.</p>

        <div th:if="${issue.seller}" class="issue-tools mt-16">
          <div class="label mb-8">판매자 도구</div>
          <div class="row wrap">
            <button th:if="${issue.canAcknowledge}" type="button" class="btn btn-outline btn-sm" data-status="ACKNOWLEDGED">확인됨으로 바꾸기</button>
            <button th:if="${issue.canStart}" type="button" class="btn btn-outline btn-sm" data-status="IN_PROGRESS">진행 중으로 바꾸기</button>
            <button type="button" class="btn btn-ghost btn-sm" data-privacy th:attr="data-private=${!issue.privateIssue}"
                    th:text="${issue.privateIssue} ? '공개로 바꾸기' : '비공개로 바꾸기'">비공개로 바꾸기</button>
          </div>
          <div th:if="${issue.canResolve}" class="field mt-16">
            <label class="label" for="resolve-version">해결 버전</label>
            <div class="input-group">
              <select id="resolve-version" class="select">
                <option th:each="v : ${issue.resolveOptions}" th:value="${v.id}" th:text="${v.label}">v2.3.1 (최신)</option>
              </select>
              <button type="button" class="btn btn-primary btn-sm" data-resolve>해결됨으로 표시</button>
            </div>
            <span class="hint">구매자가 받을 수 있는(승인된) 버전만 고를 수 있습니다. 새 버전은 심사를 통과한 뒤에 고르세요.</span>
          </div>
          <div th:if="${issue.canReject}" class="field mt-16">
            <label class="label" for="reject-reason">반려 사유</label>
            <textarea id="reject-reason" class="textarea" style="min-height:64px" maxlength="500" placeholder="예: Excel COM에 의존해 macOS는 지원할 수 없습니다."></textarea>
            <div class="row mt-8"><button type="button" class="btn btn-danger btn-sm" data-reject>반려</button></div>
          </div>
          <p th:if="${issue.closed}" class="xs subtle mt-8">닫힌 이슈입니다. 작성자가 다시 열면 상태를 바꿀 수 있습니다.</p>
        </div>
      </div>
    </section>
  </div>
</main>

<div th:if="${page.writeState == 'WRITE'}" class="modal-backdrop" id="new-issue" th:attr="data-product-id=${page.product.id}">
  <div class="modal" role="dialog" aria-modal="true" aria-labelledby="ni-title" style="max-width:600px">
    <div class="modal-head"><h3 id="ni-title">새 이슈 작성</h3><button type="button" class="icon-btn" data-modal-close aria-label="닫기">✕</button></div>
    <div class="modal-body">
      <div class="alert alert-info small mb-16"><span>ℹ️</span><div>이슈는 <b>이 상품을 구매한 회원</b>만 작성할 수 있어요. 작성한 이슈에는 "구매 인증" 배지가 표시됩니다.</div></div>
      <div class="field">
        <span class="label" id="ni-type-label">유형<span class="req">*</span></span>
        <div class="seg" role="radiogroup" aria-labelledby="ni-type-label">
          <label><input type="radio" name="issue-type" value="BUG" checked> 🐞 버그</label>
          <label><input type="radio" name="issue-type" value="ENHANCEMENT"> 💡 개선 제안</label>
          <label><input type="radio" name="issue-type" value="QUESTION"> ❓ 질문</label>
        </div>
      </div>
      <div class="field"><label class="label" for="ni-t">제목<span class="req">*</span></label>
        <input class="input" id="ni-t" maxlength="100" placeholder="문제를 한 문장으로 요약해 주세요"></div>
      <div class="grid grid-2" style="gap:12px">
        <div class="field"><label class="label" for="ni-v">발생 버전</label>
          <select class="select" id="ni-v">
            <option value="">모름 · 고르지 않음</option>
            <option th:each="v, vStat : ${page.versions}" th:value="${v.id}" th:text="${v.label}" th:selected="${vStat.first}">v2.3.1 (최신)</option>
          </select></div>
        <div class="field"><label class="label" for="ni-e">환경</label>
          <input class="input" id="ni-e" maxlength="100" placeholder="예: Windows 11, Excel 2021"></div>
      </div>
      <div class="field"><label class="label" for="ni-b">내용<span class="req">*</span></label>
        <textarea class="textarea" id="ni-b" maxlength="10000" placeholder="재현 방법, 기대 동작, 실제 동작을 적어 주세요 (마크다운 지원)"></textarea></div>
    </div>
    <div class="modal-foot"><button type="button" class="btn btn-ghost" data-modal-close>취소</button>
      <button type="button" class="btn btn-primary" data-create-issue>이슈 등록</button></div>
  </div>
</div>

<footer th:replace="~{layout/fragments :: footer}"></footer>
<script th:src="@{/js/issues.js}"></script>
</body>
</html>
```

**`codemarket/src/main/resources/static/css/issues.css`**

```css
/* 상품 이슈(M03). 시안 product-issues.html의 <style>을 옮기고, 목록·상세 두 칸 배치와 좁은 화면의 순서를 더했다.
   공감 수와 라벨은 스펙 11장에 따라 뺐다. */
.issue-layout { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1.15fr); gap: 32px; align-items: start; }
.issue-title { font-weight: 700; font-size: 15px; overflow-wrap: anywhere; }
a.issue-title:hover { color: var(--primary); }
.issue-meta { font-size: 12px; color: var(--text-3); margin-top: 4px; display: flex; flex-wrap: wrap; gap: 6px; align-items: center; }
.issue-reason { overflow-wrap: anywhere; }
.issue-comments { font-size: 13px; color: var(--text-2); white-space: nowrap; }
.list-item.selected { background: var(--primary-50); }
.issue-thumb { width: 56px; height: 56px; border-radius: var(--radius-sm); display: grid; place-items: center; font-size: 24px;
  flex-shrink: 0; overflow: hidden; background: var(--bg-muted); }
.issue-thumb img { width: 100%; height: 100%; object-fit: cover; }
.issue-product-title { display: block; overflow-wrap: anywhere; }
.issue-detail-title { font-size: 20px; line-height: 1.4; overflow-wrap: anywhere; }
.issue-detail .comment-head { flex-wrap: wrap; }
.issue-detail .comment-box { min-width: 0; }
.issue-tools { border: 1px dashed var(--border-strong); border-radius: var(--radius); padding: 16px; }
.issue-chip { height: 30px; }

/* 상태 필터는 주소가 바뀌는 링크, 작성 창의 유형은 라디오다. style.css의 .seg button과 같은 모양을 준다. */
.seg a, .seg label { position: relative; padding: 6px 12px; border-radius: 4px; font-size: 13px; font-weight: 600; color: var(--text-2); cursor: pointer; }
.seg a.active, .seg label:has(input:checked) { background: var(--bg); color: var(--text); box-shadow: var(--shadow-sm); }
.seg label input { position: absolute; opacity: 0; width: 1px; height: 1px; pointer-events: none; }
.seg label:focus-within { outline: 2px solid var(--primary-600); outline-offset: 1px; }

@media (max-width: 960px) {
  .issue-layout { grid-template-columns: minmax(0, 1fr); }
  /* 상세 주소로 들어오면 고른 이슈를 먼저 보인다. 목록은 그 아래에 남는다. */
  .issue-layout.has-detail .issue-detail { order: -1; }
  .issue-placeholder { display: none; }
}
```

**`codemarket/src/main/resources/static/js/issues.js`**

```javascript
/* 상품 이슈(M03). 새 이슈, 댓글, 판매자의 상태 변경과 공개 전환, 작성자의 다시 열기.
   API를 부르는 버튼은 모두 api.busy로 감싸고, 확인 창은 그 밖에서 띄운다. 성공하면 같은 주소를 다시 읽는다. */
document.addEventListener("DOMContentLoaded", () => {
  const $ = (id) => document.getElementById(id);
  const modal = $("new-issue");

  // 내 정보(U01)의 "이슈 남기기"는 #new로 들어온다. 쓸 수 있는 사람이면 바로 작성 창을 연다.
  if (modal && location.hash === "#new") modal.classList.add("open");

  document.querySelector("[data-create-issue]")?.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
    const title = $("ni-t").value.trim();
    const body = $("ni-b").value;
    if (!title || !body.trim()) {
      api.showError("제목과 내용을 입력해 주세요.");
      return;
    }
    const version = $("ni-v").value;
    const created = await api.post(`/api/products/${modal.dataset.productId}/issues`, {
      type: document.querySelector('input[name="issue-type"]:checked').value,
      title,
      body,
      environment: $("ni-e").value,
      affectedVersionId: version ? Number(version) : null,
    });
    location.href = `/products/${modal.dataset.productId}/issues/${created.id}`;
  }));

  const detail = document.querySelector("[data-issue-id]");
  if (!detail) return;
  const issueId = detail.dataset.issueId;

  document.querySelector("[data-comment]")?.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
    const body = $("comment-body").value;
    if (!body.trim()) {
      api.showError("댓글을 입력해 주세요.");
      return;
    }
    await api.post(`/api/issues/${issueId}/comments`, { body });
    location.reload();
  }));

  document.querySelectorAll("[data-status]").forEach((button) => {
    button.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
      await api.patch(`/api/issues/${issueId}/status`, { status: button.dataset.status });
      location.reload();
    }));
  });

  document.querySelector("[data-resolve]")?.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
    const version = $("resolve-version").value;
    await api.patch(`/api/issues/${issueId}/status`, { status: "RESOLVED", resolvedVersionId: version ? Number(version) : null });
    location.reload();
  }));

  document.querySelector("[data-reject]")?.addEventListener("click", (e) => {
    const button = e.currentTarget;
    const reason = $("reject-reason").value.trim();
    if (!reason) {
      api.showError("반려 사유를 입력해 주세요.");
      return;
    }
    if (!confirm("이 이슈를 반려할까요? 작성자는 한 번 다시 열 수 있습니다.")) return;
    api.busy(button, async () => {
      await api.patch(`/api/issues/${issueId}/status`, { status: "REJECTED", reason });
      location.reload();
    });
  });

  document.querySelector("[data-privacy]")?.addEventListener("click", (e) => {
    const button = e.currentTarget;
    const makePrivate = button.dataset.private === "true";
    if (makePrivate && !confirm("비공개로 바꾸면 작성자, 판매자, 관리자만 이 이슈를 볼 수 있습니다. 계속할까요?")) return;
    api.busy(button, async () => {
      await api.post(`/api/issues/${issueId}/private`, { privateIssue: makePrivate });
      location.reload();
    });
  });

  document.querySelector("[data-reopen]")?.addEventListener("click", (e) => {
    const button = e.currentTarget;
    if (!confirm("이슈는 한 번만 다시 열 수 있습니다. 다시 열까요?")) return;
    api.busy(button, async () => {
      await api.post(`/api/issues/${issueId}/reopen`);
      location.reload();
    });
  });
});
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*IssuePageTest'`

Expected: `BUILD SUCCESSFUL`, 9개 통과

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 453개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 상품 이슈 화면 추가"
```


---

### Task 5: 제작자 프로필(O01)

시안(`design/creator.html`)을 옮긴다. 누구나 보지만 판매자가 아니거나 탈퇴한 회원, 없는 id는 404다. 머리에는 닉네임, 한 줄 소개, 판매자 유형, 외주 가능 여부, 가입 월과 네 지표(평균 별점, 외주 완료, 이슈 응답률, 평균 이슈 해결)를, 탭에는 판매 상품(공개 상품 카드), 외주 이력, 리뷰(팀원 1의 `review.js` 자리), 소개(마크다운)를, 오른쪽에는 외주 정보(상태, 희망 단가, 진행 중 건수), 기술 스택, 이슈 대응 지표, 포트폴리오 링크를 둔다.

스펙 11장에 따라 본인인증 배지와 평균 응답 시간을 뺐고, 정의나 데이터가 없는 재의뢰율, 해결률, 선호 기간, 최대 진행 수, 신고 링크도 뺐다. "문의하기"와 "외주 요청"은 외주 단계에서 붙인다(채팅 API가 아직 없다). 본인이 보면 "프로필 수정"이 U01 설정으로 간다. 외주 이력은 끝난 계약만, 의뢰인의 프로젝트 이름 없이 분야, 기간(주), 금액대(100만원 단위), 완료 월만 보인다. 포트폴리오 주소는 http(s)일 때만 링크다.

**Files:**
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/repository/ProductRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/ContractRepository.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/dto/CreatorProfile.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/service/CreatorProfileService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/controller/CreatorPageController.java`
- Create: `codemarket/src/main/resources/templates/user/creator.html`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/user/CreatorPageTest.java`

**Interfaces:**
- Consumes: Task 3의 `IssueStatsService.forSeller`; `MarketQueryService.cards(List<Product>)`, `market/fragments :: productCard`, `MarkdownRenderer.render`, `SellerProfileRepository.findByUserId`, 외주 엔티티(`Contract.fromQuote/agree/markPaid/approveMilestone`, 테스트)
- Produces: `GET /creators/{userId:\d+}` → `user/creator.html`, 모델 `creator`
- Produces: `CreatorProfileService.profile(long userId, Long viewerId) → CreatorProfile`
- Produces: `CreatorProfile(long userId, String nickname, String initial, String avatarUrl, String headline, String sellerTypeLabel, boolean outsourcingAvailable, String joinedMonth, String priceRange, List<String> techStack, String bioHtml, String portfolioUrl, BigDecimal ratingAvg, int ratingCount, List<ProductCard> products, long completedCount, long inProgressCount, List<History> history, IssueStats issueStats, boolean own)`, `CreatorProfile.History(String title, String meta)`
- Produces: `ProductRepository.findBySellerIdAndStatusOrderBySalesCountDescIdDesc(Long, ProductStatus)`, `ContractRepository.countBySellerIdAndStatus(Long, ContractStatus)`, `findTop20BySellerIdAndStatusOrderByCompletedAtDesc(Long, ContractStatus)`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/user/CreatorPageTest.java`**

```java
package kr.ac.mjc.codemarket.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.issue.service.IssueService;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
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
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.dto.CreatorProfile;
import kr.ac.mjc.codemarket.user.model.SellerType;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.service.WithdrawalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/** 제작자 프로필(O01): 누구나 보고, 판매자가 아니거나 탈퇴했으면 404, 회원이 쓴 소개와 주소는 안전하게 그린다. */
class CreatorPageTest extends IntegrationTestBase {

    @Autowired
    private SellerProfileRepository sellers;
    @Autowired
    private ProductRepository products;
    @Autowired
    private IssueService issueService;
    @Autowired
    private WithdrawalService withdrawals;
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
        updateProfile(SellerType.INDIVIDUAL, "업무 자동화 · 데스크톱 앱 개발 8년",
                "## 이런 작업을 잘해요\n- **엑셀** 자동화\n\n<script>alert(1)</script>\n\n[위험](javascript:alert(1))",
                "https://github.com/jihun", true, 500_000L, 5_000_000L, List.of("Python", "C#"));
    }

    /** 기술 스택이 지연 로딩 컬렉션이라 트랜잭션 안에서 고친다. */
    private void updateProfile(SellerType type, String headline, String bio, String portfolioUrl, boolean outsourcing, Long priceMin,
            Long priceMax, List<String> techStack) {
        tx.executeWithoutResult(status -> sellers.findByUserId(seller.getId()).orElseThrow()
                .update(type, headline, bio, portfolioUrl, outsourcing, priceMin, priceMax, techStack));
    }

    private String path(User user) {
        return "/creators/" + user.getId();
    }

    private CreatorProfile profile(User viewer) throws Exception {
        var request = get(path(seller));
        if (viewer != null) {
            request = request.with(user(testUsers.principal(viewer)));
        }
        return (CreatorProfile) mvc.perform(request).andExpect(status().isOk()).andReturn().getModelAndView().getModel().get("creator");
    }

    /** 계약을 결제하고 하나뿐인 마일스톤을 took 뒤에 승인해 끝낸다. 진행 중으로 남기려면 took을 null로 준다. */
    private void contract(User client, Platform platform, long total, Duration took) {
        tx.executeWithoutResult(status -> {
            LocalDateTime now = LocalDateTime.now(clock);
            OutsourcingRequest request = requests.save(new OutsourcingRequest(client, seller, "의뢰인의 비공개 프로젝트", "요구사항", platform,
                    null, null, null, null));
            ChatRoom room = rooms.save(new ChatRoom(client, seller, request));
            Quote quote = quotes.save(new Quote(room, seller, total, "[]", 2, "결과물"));
            quote.accept();
            Contract contract = contracts.save(Contract.fromQuote(quote, room, request.getTitle(), "약관",
                    List.of(new QuoteMilestone("전체", "설명", total, LocalDate.now(clock)))));
            contract.agree(client.getId(), now);
            contract.agree(seller.getId(), now);
            contract.markPaid(new BigDecimal("0.10"), now);
            if (took != null) {
                Milestone milestone = contract.getMilestones().getFirst();
                milestone.deliver(now.plus(took));
                contract.approveMilestone(milestone, false, now.plus(took));
            }
        });
    }

    @Test
    void anyoneSeesTheProfileWithProductsRatingAndSafeBio() throws Exception {
        testProducts.published(seller, ProductType.EXECUTABLE, ProductCategory.AUTOMATION, "ExcelBot Pro", 29_000,
                p -> p.updateRating(new BigDecimal("4.0"), 10));
        testProducts.published(seller, ProductType.SOURCE, ProductCategory.UTILITY, "파일 정리 도우미", 12_000,
                p -> p.updateRating(new BigDecimal("5.0"), 30));
        Product hidden = testProducts.published(seller, "숨긴 상품", 9_000);
        hidden.hide();
        products.save(hidden);

        mvc.perform(get(path(seller)))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("<title>박지훈 — 제작자 프로필"),
                        containsString("업무 자동화 · 데스크톱 앱 개발 8년"),
                        containsString("개인 판매자"), containsString("● 외주 가능"), containsString("가입 2026.11"),
                        containsString("★ 4.8"), containsString("리뷰 40개"),
                        containsString("ExcelBot Pro"), containsString("파일 정리 도우미"), not(containsString("숨긴 상품")),
                        containsString("<h2>이런 작업을 잘해요</h2>"), containsString("<strong>엑셀</strong>"),
                        containsString("&lt;script&gt;"), not(containsString("<script>alert")), not(containsString("javascript:")),
                        containsString("href=\"https://github.com/jihun\""),
                        containsString("₩500,000 ~ ₩5,000,000"),
                        containsString("<span class=\"tag\">Python</span>"),
                        containsString("data-seller-id=\"" + seller.getId() + "\""),
                        containsString("/js/review.js"),
                        not(containsString("본인인증")), not(containsString("평균 응답")),
                        not(containsString("프로필 수정")))));
    }

    @Test
    void portfolioLinkIsOnlyForWebAddressesAndEmptyProfileHasFallbacks() throws Exception {
        updateProfile(SellerType.BUSINESS, "웹 에이전시", null, "javascript:alert(document.cookie)", false, null, null, List.of());

        mvc.perform(get(path(seller)))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        not(containsString("javascript:")),
                        containsString("사업자 판매자"), containsString("외주 받지 않음"), containsString("협의"),
                        containsString("아직 소개를 쓰지 않았습니다."), containsString("지금 판매 중인 상품이 없습니다."),
                        containsString("아직 끝낸 외주가 없습니다."), containsString("아직 리뷰가 없습니다"))));
        assertThat(profile(null).portfolioUrl()).isNull();
    }

    @Test
    void nonSellersWithdrawnSellersAndUnknownIdsAreNotFound() throws Exception {
        mvc.perform(get(path(testUsers.create("buyer@example.com", "김민준")))).andExpect(status().isNotFound());
        mvc.perform(get("/creators/999999")).andExpect(status().isNotFound());
        mvc.perform(get("/creators/abc")).andExpect(status().isNotFound());

        withdrawals.withdraw(seller.getId(), TestUsers.PASSWORD);
        mvc.perform(get(path(seller))).andExpect(status().isNotFound());
    }

    @Test
    void outsourcingHistoryShowsFinishedWorkWithoutTheClientsProjectName() throws Exception {
        User client = testUsers.create("client@example.com", "김민준");
        contract(client, Platform.MOBILE, 3_800_000, Duration.ofDays(25));
        contract(client, Platform.WEB, 800_000, Duration.ofDays(3));
        contract(client, Platform.PC, 12_000_000, null);

        CreatorProfile profile = profile(null);
        assertThat(profile.completedCount()).isEqualTo(2);
        assertThat(profile.inProgressCount()).isEqualTo(1);
        assertThat(profile.history()).extracting(CreatorProfile.History::title, CreatorProfile.History::meta).containsExactly(
                tuple("모바일 앱 외주", "4주 · 300만원대 · 2026.12 완료"),
                tuple("웹 외주", "1주 · 100만원 미만 · 2026.11 완료"));
        mvc.perform(get(path(seller))).andExpect(content().string(allOf(
                containsString("2건"), containsString("진행 중 1건"), not(containsString("의뢰인의 비공개 프로젝트")))));
    }

    @Test
    void ownerSeesEditLinkAndIssueMetricsAppear() throws Exception {
        Product product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        User buyer = testIssues.buyer(product, "buyer@example.com", "김민준");
        long answered = testIssues.open(product, buyer, IssueType.BUG, "답한 이슈");
        issueService.comment(answered, seller.getId(), false, "확인했습니다.");
        testIssues.open(product, buyer, IssueType.QUESTION, "새 질문");

        mvc.perform(get(path(seller)).with(user(testUsers.principal(seller))))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("href=\"/me#settings\""),
                        containsString("답한 이슈 1 / 대상 1"),
                        containsString("width:100%"),
                        containsString("2개"))));
        assertThat(profile(buyer).own()).isFalse();
        assertThat(profile(null).issueStats().responseRate()).isEqualTo(100);
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*CreatorPageTest'`

Expected: FAIL. 컴파일 오류 `cannot find symbol`. `CreatorPageTest`가 쓰는 `class CreatorProfile`이 아직 없다.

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

    List<Product> findBySellerIdAndStatusIn(Long sellerId, Collection<ProductStatus> statuses);

    long countBySellerIdAndStatus(Long sellerId, ProductStatus status);

    /** 제작자 프로필(O01)의 판매 상품: 그 판매자의 공개 상품을 판매 수 순으로. */
    List<Product> findBySellerIdAndStatusOrderBySalesCountDescIdDesc(Long sellerId, ProductStatus status);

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

    /**
     * 환불하면 판매 수를 1 줄인다. 0 밑으로 내려가지 않는다. version도 올려, 환불 전에 상품을 읽어 둔 요청이
     * 나중에 엔티티를 저장하며 옛 판매 수를 덮어쓰지 못하게 한다(낙관적 잠금으로 실패한다).
     */
    @Modifying
    @Query("update Product p set p.salesCount = p.salesCount - 1, p.version = p.version + 1 where p.id = :id and p.salesCount > 0")
    int decreaseSales(@Param("id") long id);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/ContractRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContractRepository extends JpaRepository<Contract, Long> {

    @Query("""
            select count(c) > 0 from Contract c
            where c.status = :status and (c.client.id = :userId or c.seller.id = :userId)
            """)
    boolean existsByStatusForUser(@Param("status") ContractStatus status, @Param("userId") Long userId);

    @Query("""
            select c from Contract c
            where c.status in :statuses and (c.client.id = :userId or c.seller.id = :userId)
            """)
    List<Contract> findByStatusInForUser(@Param("statuses") Collection<ContractStatus> statuses, @Param("userId") Long userId);

    /** 제작자 프로필(O01)의 외주 완료·진행 중 건수. */
    long countBySellerIdAndStatus(Long sellerId, ContractStatus status);

    /** 제작자 프로필(O01)의 외주 이력: 최근에 끝난 계약 20건. */
    List<Contract> findTop20BySellerIdAndStatusOrderByCompletedAtDesc(Long sellerId, ContractStatus status);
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
 */
public record CreatorProfile(long userId, String nickname, String initial, String avatarUrl, String headline, String sellerTypeLabel,
        boolean outsourcingAvailable, String joinedMonth, String priceRange, List<String> techStack, String bioHtml, String portfolioUrl,
        BigDecimal ratingAvg, int ratingCount, List<ProductCard> products, long completedCount, long inProgressCount, List<History> history,
        IssueStats issueStats, boolean own) {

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
        List<Product> published = products.findBySellerIdAndStatusOrderBySalesCountDescIdDesc(userId, ProductStatus.PUBLISHED);
        int ratingCount = published.stream().mapToInt(Product::getRatingCount).sum();
        BigDecimal ratingSum = published.stream().map(p -> p.getRatingAvg().multiply(BigDecimal.valueOf(p.getRatingCount())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal ratingAvg = ratingCount == 0 ? null : ratingSum.divide(BigDecimal.valueOf(ratingCount), 1, RoundingMode.HALF_UP);
        List<CreatorProfile.History> history = contracts.findTop20BySellerIdAndStatusOrderByCompletedAtDesc(userId, ContractStatus.COMPLETED)
                .stream().map(CreatorProfileService::history).toList();

        return new CreatorProfile(userId, user.getNickname(), SellerCard.initialOf(user.getNickname()),
                user.getAvatarFile() == null ? null : "/files/" + user.getAvatarFile().getId(), profile.getHeadline(),
                profile.getSellerType() == SellerType.BUSINESS ? "사업자 판매자" : "개인 판매자", profile.isOutsourcingAvailable(),
                user.getCreatedAt().format(MONTH), priceRange(profile.getPriceMin(), profile.getPriceMax()), List.copyOf(profile.getTechStack()),
                markdown.render(profile.getBio()), safeUrl(profile.getPortfolioUrl()), ratingAvg, ratingCount, market.cards(published),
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

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/controller/CreatorPageController.java`**

```java
package kr.ac.mjc.codemarket.user.controller;

import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.user.service.CreatorProfileService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** 제작자 프로필(O01). 공개 페이지다(SecurityConfig의 /creators/*). 제작자 목록 /creators는 팀원 3의 화면이다. */
@Controller
public class CreatorPageController {

    private final CreatorProfileService creators;

    public CreatorPageController(CreatorProfileService creators) {
        this.creators = creators;
    }

    @GetMapping("/creators/{userId:\\d+}")
    public String profile(@PathVariable long userId, @AuthenticationPrincipal UserPrincipal principal, Model model) {
        model.addAttribute("creator", creators.profile(userId, principal == null ? null : principal.getId()));
        return "user/creator";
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
        <button class="tab active" data-tab="products">판매 상품 <span class="count" th:text="${#lists.size(c.products)}">4</span></button>
        <button class="tab" data-tab="history">외주 이력 <span class="count" th:text="${c.completedCount}">48</span></button>
        <button class="tab" data-tab="reviews">리뷰 <span class="count" th:text="${c.ratingCount}">412</span></button>
        <button class="tab" data-tab="about">소개</button>
      </div>

      <div class="tab-panel active" data-panel="products">
        <div class="grid grid-2" th:if="${!#lists.isEmpty(c.products)}">
          <th:block th:each="card : ${c.products}"><a th:replace="~{market/fragments :: productCard(${card})}"></a></th:block>
        </div>
        <p class="card card-pad muted" th:if="${#lists.isEmpty(c.products)}">지금 판매 중인 상품이 없습니다.</p>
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
<script th:src="@{/js/review.js}" defer></script>
</body>
</html>
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*CreatorPageTest'`

Expected: `BUILD SUCCESSFUL`, 5개 통과

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 458개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 제작자 프로필 화면 추가"
```


---

### Task 6: 내 정보(U01)의 내 이슈 탭과 "이슈 남기기"

U01에 "내 이슈" 탭(`#issues`)을 붙인다. 내가 쓴 이슈를 최근 것부터 100개까지 보여 준다: 상태 표시, 제목과 번호, 상품, 유형, 해결 버전, 비공개 표시, 댓글 수, 날짜, 상태. 비공개 이슈도 내 것이라 보인다. 환불한 뒤 상품이 내려가 더는 볼 수 없는 이슈는 링크 없이 "상품이 내려가 더는 볼 수 없습니다"를 붙인다. 왼쪽 메뉴와 상단 메뉴의 "내 이슈"(`/me#issues`)가 이 탭을 연다. 구매 내역의 환불하지 않은 주문에는 "이슈 남기기"(`/products/{id}/issues#new`)를 둔다. 내 외주 탭은 외주 단계에서 붙인다.

**Files:**
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/repository/IssueRepository.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/dto/MyIssueView.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/service/IssueQueryService.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/controller/MyPageController.java`
- Modify: `codemarket/src/main/resources/templates/user/mypage.html`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/user/MyIssuesTest.java`

**Interfaces:**
- Consumes: Task 4의 `IssueQueryService`, `IssueCommentRepository.countCommentsByIssueIds`, `IssueAccess.canViewProduct`; Task 4의 `issues.js`(`#new`로 작성 창 열기)
- Produces: `IssueQueryService.mine(long userId) → List<MyIssueView>`, `IssueRepository.findTop100ByAuthorIdOrderByIdDesc(Long)`
- Produces: `MyIssueView(long id, String title, String url, boolean canOpen, String productTitle, String typeLabel, String typeBadge, String stateIcon, String stateClass, String statusLabel, String statusBadge, String resolvedVersion, boolean privateIssue, long commentCount, String date)`
- Produces: U01 모델 `myIssues`, 탭 `data-tab="issues"`, 구매 카드의 `/products/{id}/issues#new`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/user/MyIssuesTest.java`**

```java
package kr.ac.mjc.codemarket.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.StatusRequest;
import kr.ac.mjc.codemarket.issue.dto.MyIssueView;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.issue.service.IssueService;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.service.PurchaseService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** 내 정보(U01)의 내 이슈 탭과 구매 내역의 "이슈 남기기". */
class MyIssuesTest extends IntegrationTestBase {

    @Autowired
    private IssueService issueService;
    @Autowired
    private ProductRepository products;
    @Autowired
    private ProductVersionRepository versions;
    @Autowired
    private PurchaseService purchases;

    private User seller;
    private User buyer;
    private Product product;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        buyer = testIssues.buyer(product, "buyer@example.com", "김민준");
    }

    private ResultActions open(User user) throws Exception {
        return mvc.perform(get("/me").with(user(testUsers.principal(user)))).andExpect(status().isOk());
    }

    @SuppressWarnings("unchecked")
    private List<MyIssueView> myIssues(User user) throws Exception {
        return (List<MyIssueView>) open(user).andReturn().getModelAndView().getModel().get("myIssues");
    }

    private void move(long issueId, IssueStatus status, Long versionId) {
        issueService.changeStatus(issueId, seller.getId(), false, new StatusRequest(status, versionId, null));
    }

    @Test
    void myIssuesAreListedNewestFirstWithStatusAndComments() throws Exception {
        ProductVersion v1 = versions.findByProductIdOrderByIdDesc(product.getId()).getFirst();
        long resolved = testIssues.open(product, buyer, IssueType.BUG, "시트 이름에 공백이 있으면 멈춤");
        issueService.comment(resolved, seller.getId(), false, "고쳤습니다.");
        move(resolved, IssueStatus.ACKNOWLEDGED, null);
        move(resolved, IssueStatus.IN_PROGRESS, null);
        move(resolved, IssueStatus.RESOLVED, v1.getId());
        long privateOne = testIssues.open(product, buyer, IssueType.QUESTION, "보안 문의");
        issueService.changePrivacy(privateOne, seller.getId(), false, true);
        User other = testIssues.buyer(product, "other@example.com", "서지우");
        testIssues.open(product, other, IssueType.ENHANCEMENT, "다른 사람의 이슈");

        assertThat(myIssues(buyer)).extracting(MyIssueView::id).containsExactly(privateOne, resolved);
        open(buyer).andExpect(content().string(allOf(
                containsString("data-tab=\"issues\""),
                containsString("href=\"#issues\""),
                containsString("시트 이름에 공백이 있으면 멈춤"),
                containsString("v1.0.0에서 해결됨"),
                containsString("댓글 1"),
                containsString("🔒 비공개"),
                containsString("href=\"/products/" + product.getId() + "/issues/" + resolved + "\""),
                not(containsString("다른 사람의 이슈")))));
    }

    @Test
    void emptyTabAndPurchaseCardsOfferToReportAnIssue() throws Exception {
        open(buyer).andExpect(content().string(allOf(
                containsString("아직 남긴 이슈가 없습니다."),
                containsString("href=\"/products/" + product.getId() + "/issues#new\""))));

        User refunded = testUsers.create("refunded@example.com", "환불회원");
        purchases.refund(testIssues.pay(product, refunded), refunded.getId());
        open(refunded).andExpect(content().string(not(containsString("/issues#new"))));
    }

    @Test
    void issueOfAHiddenProductBoughtThenRefundedIsShownWithoutALink() throws Exception {
        User refunded = testUsers.create("refunded@example.com", "환불회원");
        long orderId = testIssues.pay(product, refunded);
        long issueId = testIssues.open(product, refunded, IssueType.BUG, "환불 전에 남긴 이슈");
        purchases.refund(orderId, refunded.getId());
        Product hidden = products.findById(product.getId()).orElseThrow();
        hidden.hide();
        products.save(hidden);

        assertThat(myIssues(refunded)).extracting(MyIssueView::canOpen).containsExactly(false);
        open(refunded).andExpect(content().string(allOf(
                containsString("환불 전에 남긴 이슈"),
                containsString("상품이 내려가 더는 볼 수 없습니다"),
                not(containsString("/issues/" + issueId + "\"")))));
        assertThat(myIssues(buyer)).isEmpty();
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*MyIssuesTest' --tests '*MyPageTest'`

Expected: FAIL. 컴파일 오류 `cannot find symbol`. `MyIssuesTest`가 쓰는 `class MyIssueView`가 아직 없다.

- [ ] **Step 3: 구현한다**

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

    List<Issue> findByProductIdOrderByIdDesc(Long productId);

    long countByProductIdAndStatusIn(Long productId, Collection<IssueStatus> statuses);

    /** M03 목록. 비공개 이슈도 함께 읽고, 볼 수 없는 사람에게는 화면에서 제목을 가린다. */
    Page<Issue> findByProductIdAndStatusInAndTypeIn(Long productId, Collection<IssueStatus> statuses, Collection<IssueType> types,
            Pageable pageable);

    long countByProductIdAndStatusInAndTypeIn(Long productId, Collection<IssueStatus> statuses, Collection<IssueType> types);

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
     * avgResolveSeconds: resolvedSince 뒤에 해결된 이슈의 등록부터 해결까지 평균 초. 비공개 이슈도 센다.
     */
    @Query("""
            select sum(case when i.firstSellerReplyAt is not null and (i.firstSellerReplyAt - i.createdAt) by second <= :windowSeconds
                            then 1 else 0 end) as answered,
                   sum(case when i.firstSellerReplyAt is not null or i.createdAt <= :answerableBefore then 1 else 0 end) as eligible,
                   sum(case when i.status in :openStatuses then 1 else 0 end) as openCount,
                   avg(case when i.status = kr.ac.mjc.codemarket.issue.model.IssueStatus.RESOLVED and i.resolvedAt >= :resolvedSince
                            then (i.resolvedAt - i.createdAt) by second end) as avgResolveSeconds
            from Issue i where i.product.seller.id = :sellerId
            """)
    SellerIssueNumbers sellerNumbers(@Param("sellerId") long sellerId, @Param("windowSeconds") long windowSeconds,
            @Param("answerableBefore") LocalDateTime answerableBefore, @Param("resolvedSince") LocalDateTime resolvedSince,
            @Param("openStatuses") Collection<IssueStatus> openStatuses);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/dto/MyIssueView.java`**

```java
package kr.ac.mjc.codemarket.issue.dto;

/**
 * 내 정보(U01)의 "내 이슈" 한 줄. url은 M03 상세 주소다. canOpen이 false면 환불한 뒤 상품이 내려가 더는 볼 수 없는 이슈라
 * 링크를 걸지 않는다. commentCount는 상태 변경 기록을 뺀 댓글 수다.
 */
public record MyIssueView(long id, String title, String url, boolean canOpen, String productTitle, String typeLabel, String typeBadge,
        String stateIcon, String stateClass, String statusLabel, String statusBadge, String resolvedVersion, boolean privateIssue,
        long commentCount, String date) {
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/service/IssueQueryService.java`**

```java
package kr.ac.mjc.codemarket.issue.service;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.markdown.MarkdownRenderer;
import kr.ac.mjc.codemarket.issue.dto.IssueDetail;
import kr.ac.mjc.codemarket.issue.dto.IssueLabels;
import kr.ac.mjc.codemarket.issue.dto.IssueListPage;
import kr.ac.mjc.codemarket.issue.dto.IssueListPage.Filter;
import kr.ac.mjc.codemarket.issue.dto.IssueListPage.PageLink;
import kr.ac.mjc.codemarket.issue.dto.IssueListPage.VersionOption;
import kr.ac.mjc.codemarket.issue.dto.IssueQuery;
import kr.ac.mjc.codemarket.issue.dto.MyIssueView;
import kr.ac.mjc.codemarket.issue.model.Issue;
import kr.ac.mjc.codemarket.issue.model.IssueComment;
import kr.ac.mjc.codemarket.issue.model.IssueCommentKind;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.issue.repository.IssueCommentRepository;
import kr.ac.mjc.codemarket.issue.repository.IssueCommentRepository.IssueCommentCount;
import kr.ac.mjc.codemarket.issue.repository.IssueRepository;
import kr.ac.mjc.codemarket.market.dto.ProductOptions;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.service.OrderQueryService;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * M03 이슈 목록과 상세. 열람 권한은 IssueAccess와 같다. 볼 수 없는 비공개 이슈는 목록에 번호만 남기고 제목과 작성자를 가린다.
 * 구매자의 닉네임은 첫 글자만 보이고 나머지는 가린다(시안). 판매자, 관리자, 탈퇴한 회원, 보는 사람 자신은 그대로 보인다.
 */
@Service
public class IssueQueryService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final IssueRepository issues;
    private final IssueCommentRepository comments;
    private final ProductVersionRepository versions;
    private final IssueAccess access;
    private final IssueStatsService stats;
    private final OrderQueryService orderQueries;
    private final MarkdownRenderer markdown;

    public IssueQueryService(IssueRepository issues, IssueCommentRepository comments, ProductVersionRepository versions, IssueAccess access,
            IssueStatsService stats, OrderQueryService orderQueries, MarkdownRenderer markdown) {
        this.issues = issues;
        this.comments = comments;
        this.versions = versions;
        this.access = access;
        this.stats = stats;
        this.orderQueries = orderQueries;
        this.markdown = markdown;
    }

    /** selectedIssueId는 오른쪽에 펼친 이슈다. 목록에서 그 줄을 강조한다. */
    @Transactional(readOnly = true)
    public IssueListPage list(IssueQuery query, Long viewerId, boolean admin, Long selectedIssueId) {
        Product product = access.viewableProduct(query.productId(), viewerId, admin);
        long productId = product.getId();
        List<IssueType> types = query.typesOrAll();
        Page<Issue> page = issues.findByProductIdAndStatusInAndTypeIn(productId, query.statuses(), types,
                PageRequest.of(query.page() - 1, IssueQuery.PAGE_SIZE, Sort.by(Sort.Direction.DESC, "id")));
        List<Issue> list = page.getContent();
        Set<Long> buyers = orderQueries.purchasedAmong(productId, list.stream().map(i -> i.getAuthor().getId()).collect(Collectors.toSet()));
        Map<Long, Long> commentCounts = list.isEmpty() ? Map.of()
                : comments.countCommentsByIssueIds(list.stream().map(Issue::getId).toList()).stream()
                        .collect(Collectors.toMap(IssueCommentCount::getIssueId, IssueCommentCount::getCount));
        List<IssueListPage.Row> rows = list.stream()
                .map(issue -> row(issue, query, viewerId, admin, selectedIssueId, buyers, commentCounts.getOrDefault(issue.getId(), 0L)))
                .toList();

        long open = issues.countByProductIdAndStatusInAndTypeIn(productId, IssueLabels.OPEN_STATUSES, types);
        long closed = issues.countByProductIdAndStatusInAndTypeIn(productId, IssueLabels.CLOSED_STATUSES, types);
        List<Filter> states = List.of(
                new Filter("열림 " + open, query.urlForState("open"), "open".equals(query.state())),
                new Filter("닫힘 " + closed, query.urlForState("closed"), "closed".equals(query.state())),
                new Filter("전체 " + (open + closed), query.urlForState("all"), "all".equals(query.state())));
        List<Filter> typeFilters = new ArrayList<>();
        for (IssueType type : IssueType.values()) {
            typeFilters.add(new Filter(IssueLabels.typeIcon(type) + " " + IssueLabels.typeLabel(type), query.urlToggling(type),
                    query.types().contains(type)));
        }
        String empty = open + closed == 0 && query.types().isEmpty() ? "아직 올라온 이슈가 없습니다." : "조건에 맞는 이슈가 없습니다.";

        int totalPages = page.getTotalPages();
        String previous = query.page() > 1 && totalPages > 0 ? query.urlForPage(Math.min(query.page() - 1, totalPages)) : null;
        String next = query.page() < totalPages ? query.urlForPage(query.page() + 1) : null;
        List<ProductVersion> approved = versions.findByProductIdAndApprovedAtIsNotNullOrderByIdDesc(productId);
        return new IssueListPage(header(product, viewerId, admin, approved), query, rows, empty, states, typeFilters,
                pages(query, totalPages), previous, next, writeState(product, viewerId), versionOptions(approved));
    }

    /** 다른 상품의 이슈 번호를 주소에 넣으면 404다. */
    @Transactional(readOnly = true)
    public IssueDetail detail(long productId, long issueId, Long viewerId, boolean admin) {
        Issue issue = access.viewableIssue(issueId, viewerId, admin);
        Product product = issue.getProduct();
        if (product.getId() != productId) {
            throw BusinessException.notFound("이슈를 찾을 수 없습니다.");
        }
        List<IssueComment> entries = comments.findByIssueIdOrderByIdAsc(issueId);
        Set<Long> people = new HashSet<>();
        people.add(issue.getAuthor().getId());
        entries.forEach(c -> people.add(c.getAuthor().getId()));
        Set<Long> buyers = orderQueries.purchasedAmong(productId, people);

        boolean seller = viewerId != null && product.isOwnedBy(viewerId);
        boolean canComment = viewerId != null && (seller || admin || access.canWrite(product, viewerId));
        boolean author = viewerId != null && viewerId.equals(issue.getAuthor().getId());
        boolean closed = IssueLabels.CLOSED_STATUSES.contains(issue.getStatus());

        IssueDetail.Entry opening = new IssueDetail.Entry("COMMENT", displayName(issue.getAuthor(), product, viewerId),
                SellerCard.initialOf(issue.getAuthor().getNickname()), false, issue.getAuthor().isAdmin(), true,
                buyers.contains(issue.getAuthor().getId()), issue.getCreatedAt().format(DATE), markdown.render(issue.getBody()), null);
        List<IssueDetail.Entry> timeline = entries.stream().map(c -> entry(c, issue, product, viewerId, buyers)).toList();
        List<VersionOption> resolveOptions = seller
                ? versionOptions(versions.findByProductIdAndApprovedAtIsNotNullOrderByIdDesc(productId))
                : List.of();
        return new IssueDetail(issue.getId(), issue.getTitle(), IssueLabels.typeLabel(issue.getType()), IssueLabels.typeBadge(issue.getType()),
                IssueLabels.typeIcon(issue.getType()), issue.getStatus().name(), IssueLabels.statusLabel(issue.getStatus()),
                IssueLabels.statusBadge(issue.getStatus()), issue.isPrivateIssue(),
                issue.getAffectedVersion() == null ? null : issue.getAffectedVersion().getVersion(), issue.getEnvironment(),
                issue.getResolvedVersion() == null ? null : issue.getResolvedVersion().getVersion(), opening, timeline, canComment,
                seller, author && closed && !issue.isReopened(), resolveOptions);
    }

    /** 내 정보(U01)의 내 이슈. 비공개 이슈도 내 것이라 보인다. 환불한 뒤 상품이 내려가 볼 수 없게 된 이슈는 링크 없이 보인다. */
    @Transactional(readOnly = true)
    public List<MyIssueView> mine(long userId) {
        List<Issue> list = issues.findTop100ByAuthorIdOrderByIdDesc(userId);
        if (list.isEmpty()) {
            return List.of();
        }
        Map<Long, Long> commentCounts = comments.countCommentsByIssueIds(list.stream().map(Issue::getId).toList()).stream()
                .collect(Collectors.toMap(IssueCommentCount::getIssueId, IssueCommentCount::getCount));
        return list.stream().map(issue -> {
            Product product = issue.getProduct();
            IssueStatus status = issue.getStatus();
            return new MyIssueView(issue.getId(), issue.getTitle(), "/products/" + product.getId() + "/issues/" + issue.getId(),
                    access.canViewProduct(product, userId, false), product.getTitle(), IssueLabels.typeLabel(issue.getType()),
                    IssueLabels.typeBadge(issue.getType()), IssueLabels.stateIcon(status), IssueLabels.stateClass(status),
                    IssueLabels.statusLabel(status), IssueLabels.statusBadge(status),
                    issue.getResolvedVersion() == null ? null : issue.getResolvedVersion().getVersion(), issue.isPrivateIssue(),
                    commentCounts.getOrDefault(issue.getId(), 0L), issue.getCreatedAt().format(DATE));
        }).toList();
    }

    private IssueListPage.Row row(Issue issue, IssueQuery query, Long viewerId, boolean admin, Long selectedIssueId, Set<Long> buyers,
            long commentCount) {
        if (!access.canViewIssue(issue, viewerId, admin)) {
            return new IssueListPage.Row(issue.getId(), true, true, null, null, false, null, null, null, null, null, null, null, false,
                    null, null, null, 0);
        }
        IssueStatus status = issue.getStatus();
        return new IssueListPage.Row(issue.getId(), false, issue.isPrivateIssue(), issue.getTitle(), query.issueUrl(issue.getId()),
                issue.getId().equals(selectedIssueId), IssueLabels.typeLabel(issue.getType()), IssueLabels.typeBadge(issue.getType()),
                IssueLabels.stateIcon(status), IssueLabels.stateClass(status), IssueLabels.statusLabel(status), IssueLabels.statusBadge(status),
                displayName(issue.getAuthor(), issue.getProduct(), viewerId), buyers.contains(issue.getAuthor().getId()),
                issue.getCreatedAt().format(DATE), issue.getResolvedVersion() == null ? null : issue.getResolvedVersion().getVersion(),
                status == IssueStatus.REJECTED ? issue.getRejectReason() : null, commentCount);
    }

    private IssueDetail.Entry entry(IssueComment comment, Issue issue, Product product, Long viewerId, Set<Long> buyers) {
        User user = comment.getAuthor();
        boolean status = comment.getKind() == IssueCommentKind.STATUS_CHANGE;
        return new IssueDetail.Entry(comment.getKind().name(), displayName(user, product, viewerId), SellerCard.initialOf(user.getNickname()),
                product.isOwnedBy(user.getId()), user.isAdmin(), user.getId().equals(issue.getAuthor().getId()), buyers.contains(user.getId()),
                comment.getCreatedAt().format(DATE), status ? null : markdown.render(comment.getBody()), status ? comment.getBody() : null);
    }

    private IssueListPage.Header header(Product product, Long viewerId, boolean admin, List<ProductVersion> approved) {
        User seller = product.getSeller();
        boolean productVisible = product.getStatus() == ProductStatus.PUBLISHED || admin || (viewerId != null && product.isOwnedBy(viewerId));
        String thumbUrl = product.getScreenshotFileIds().isEmpty() ? null : "/files/" + product.getScreenshotFileIds().getFirst();
        return new IssueListPage.Header(product.getId(), product.getTitle(), ProductOptions.typeLabel(product.getType()),
                product.getType() == ProductType.EXECUTABLE, approved.isEmpty() ? null : approved.getFirst().getVersion(), thumbUrl,
                "th-" + (product.getId() % 6 + 1), ProductOptions.categoryIcon(product.getCategory()), productVisible, seller.getId(),
                seller.getNickname(), seller.isActive(), stats.forSeller(seller.getId()), approved.size(), product.getRatingCount(),
                stats.openCount(product.getId()));
    }

    private String writeState(Product product, Long viewerId) {
        if (viewerId == null) {
            return "LOGIN";
        }
        if (product.isOwnedBy(viewerId)) {
            return "SELLER";
        }
        return access.canWrite(product, viewerId) ? "WRITE" : "BUYERS_ONLY";
    }

    private static List<VersionOption> versionOptions(List<ProductVersion> approved) {
        List<VersionOption> options = new ArrayList<>();
        for (int i = 0; i < approved.size(); i++) {
            ProductVersion version = approved.get(i);
            options.add(new VersionOption(version.getId(), "v" + version.getVersion() + (i == 0 ? " (최신)" : "")));
        }
        return options;
    }

    private static List<PageLink> pages(IssueQuery query, int totalPages) {
        List<PageLink> links = new ArrayList<>();
        int first = Math.max(1, Math.min(query.page() - 2, totalPages - 4));
        int last = Math.min(totalPages, first + 4);
        for (int number = first; number <= last; number++) {
            links.add(new PageLink(number, query.urlForPage(number), number == query.page()));
        }
        return links;
    }

    /** 구매자의 닉네임은 "윤**"처럼 가린다. 판매자, 관리자, 탈퇴한 회원("탈퇴한 회원"), 보는 사람 자신은 그대로 보인다. */
    static String displayName(User user, Product product, Long viewerId) {
        String nickname = user.getNickname();
        if (!user.isActive() || user.isAdmin() || product.isOwnedBy(user.getId()) || user.getId().equals(viewerId)) {
            return nickname;
        }
        return SellerCard.initialOf(nickname) + "**";
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/controller/MyPageController.java`**

```java
package kr.ac.mjc.codemarket.user.controller;

import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.issue.service.IssueQueryService;
import kr.ac.mjc.codemarket.order.service.MyPurchaseService;
import kr.ac.mjc.codemarket.user.service.MyPageQueryService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** 내 정보(U01). 탭마다 주소(#purchases, #issues, #settings)가 있다. 내 외주 탭은 외주 단계에서 붙인다. */
@Controller
public class MyPageController {

    private final MyPageQueryService myPage;
    private final MyPurchaseService purchases;
    private final IssueQueryService issues;

    public MyPageController(MyPageQueryService myPage, MyPurchaseService purchases, IssueQueryService issues) {
        this.myPage = myPage;
        this.purchases = purchases;
        this.issues = issues;
    }

    @GetMapping("/me")
    public String me(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        model.addAttribute("me", myPage.profile(principal.getId()));
        model.addAttribute("purchases", purchases.purchases(principal.getId()));
        model.addAttribute("myIssues", issues.mine(principal.getId()));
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
        <a href="#issues">내 이슈 <span class="badge badge-gray" th:text="${#lists.size(myIssues)}">3</span></a>
        <div class="side-title">계정</div>
        <a href="#settings">설정</a>
        <a th:if="${me.sellerForm != null}" th:href="@{/seller/products}">내 상품 관리 →</a>
      </nav>
    </aside>

    <section>
      <h1 class="page-title">내 정보</h1>
      <p class="page-desc">구매한 소프트웨어와 라이선스, 내가 남긴 이슈, 계정 설정을 한곳에서 관리하세요.</p>
      <div th:if="${param.paid != null}" class="alert alert-success mb-16" role="status">✓ <div>결제를 마쳤습니다. 아래에서 내려받거나 라이선스 키를 확인할 수 있어요.</div></div>

      <div class="tabs" role="tablist">
        <button class="tab active" data-tab="purchases">구매 내역<span class="count" th:text="${#lists.size(purchases)}">3</span></button>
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

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*MyIssuesTest' --tests '*MyPageTest'`

Expected: `BUILD SUCCESSFUL`, 14개 통과(`MyIssuesTest` 3, 기존 `MyPageTest` 11)

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 461개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 내 정보에 내 이슈 탭과 이슈 남기기 추가"
```


---

### Task 7: 샘플 이슈와 스펙, 팀원 안내서

`dev` 샘플 데이터의 이슈를 시연에 맞게 늘린다. ExcelBot Pro에 승인된 v2.3.0을 v2.3.1 앞에 더하고, 이슈 네 건을 만든다: 진행 중(확인됨 → 판매자 댓글 → 진행 중, 기록 포함), 열림(질문), 해결됨(v2.3.0에서 생겨 v2.3.1에서 해결), 판매자가 비공개로 돌린 보안 문제. 그리고 이 단계에서 정한 규칙을 스펙과 팀원 안내서에 옮긴다.

**Files:**
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/dev/DevDataLoader.java`
- Modify: `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md`(아래 문장 교체)
- Modify: `docs/team/member-2-seller.md`(아래 문장 교체)
- Modify: `docs/team/README.md`(아래 문장 교체)
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/common/dev/DevDataLoaderTest.java`

**Interfaces:**
- Consumes: `Issue` 상태 메서드, `IssueComment`, `DevDataLoader.version(...)`
- Produces: dev 샘플 이슈 4건(id 순서: 진행 중, 열림, 해결됨, 비공개), ExcelBot Pro 버전 v2.3.0·v2.3.1
- Produces: 스펙 7.3, 7.7, 8.1, 11장과 팀원 2 안내서, 공통 안내서의 문장

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/common/dev/DevDataLoaderTest.java`**

```java
package kr.ac.mjc.codemarket.common.dev;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import kr.ac.mjc.codemarket.ai.repository.AiEstimateRepository;
import kr.ac.mjc.codemarket.issue.model.Issue;
import kr.ac.mjc.codemarket.issue.model.IssueComment;
import kr.ac.mjc.codemarket.issue.model.IssueCommentKind;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.repository.IssueCommentRepository;
import kr.ac.mjc.codemarket.issue.repository.IssueRepository;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.repository.LicenseRepository;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.model.MilestoneStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ProposalRepository;
import kr.ac.mjc.codemarket.support.DatabaseCleaner;
import kr.ac.mjc.codemarket.support.TestSupportConfig;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles({"test", "dev"})
@Import(TestSupportConfig.class)
class DevDataLoaderTest {

    @Autowired
    private DevDataLoader loader;
    @Autowired
    private DatabaseCleaner cleaner;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private PasswordEncoder encoder;
    @Autowired
    private UserRepository users;
    @Autowired
    private ProductRepository products;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private LicenseRepository licenses;
    @Autowired
    private IssueRepository issues;
    @Autowired
    private IssueCommentRepository issueComments;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private ProposalRepository proposals;
    @Autowired
    private AiEstimateRepository estimates;

    @BeforeEach
    void loadFresh() throws Exception {
        cleaner.clean();
        loader.run(null);
    }

    @Test
    void sampleAccountsCanLogIn() {
        for (String email : List.of("minjun@example.com", "jihun@example.com", "seoyeon@example.com", "haeun@example.com", "admin@example.com")) {
            User user = users.findByEmail(email).orElseThrow();
            assertThat(encoder.matches(DevDataLoader.SAMPLE_PASSWORD, user.getPasswordHash())).isTrue();
        }
        assertThat(users.findByEmail("admin@example.com").orElseThrow().isAdmin()).isTrue();
    }

    @Test
    void marketHasPublishedProductsAndOneInReview() {
        List<Product> all = products.findAll();
        assertThat(all).extracting(Product::getTitle).contains("ExcelBot Pro");
        assertThat(all).filteredOn(p -> p.getStatus() == ProductStatus.PUBLISHED).hasSize(3);
        assertThat(all).filteredOn(p -> p.getStatus() == ProductStatus.IN_REVIEW).hasSize(1);
        assertThat(all).filteredOn(p -> p.getTitle().equals("ExcelBot Pro")).first()
                .satisfies(p -> assertThat(p.getMinPrice()).isEqualTo(29_000));
    }

    @Test
    void buyerHasPurchasesWithLicenses() {
        assertThat(orders.findAll()).extracting(o -> o.getStatus()).containsExactlyInAnyOrder(OrderStatus.PAID, OrderStatus.CONFIRMED);
        assertThat(licenses.count()).isEqualTo(2);
    }

    @Test
    void sampleContractMatchesDesign() {
        tx.executeWithoutResult(status -> {
            Contract contract = contracts.findAll().getFirst();
            assertThat(contract.getTitle()).isEqualTo("미용실 예약 관리 앱");
            assertThat(contract.getStatus()).isEqualTo(ContractStatus.IN_PROGRESS);
            assertThat(contract.getTotal()).isEqualTo(3_800_000);
            assertThat(contract.paidOutAmount()).isEqualTo(600_000);
            assertThat(contract.heldAmount()).isEqualTo(3_200_000);
            assertThat(contract.getMilestones()).extracting(Milestone::getStatus).containsExactly(
                    MilestoneStatus.APPROVED, MilestoneStatus.DELIVERED, MilestoneStatus.PENDING, MilestoneStatus.PENDING);
        });
    }

    @Test
    void sampleIssuesCoverEveryStateWithHistory() {
        tx.executeWithoutResult(status -> {
            List<Issue> all = issues.findAll(Sort.by("id"));
            assertThat(all).extracting(Issue::getStatus)
                    .containsExactly(IssueStatus.IN_PROGRESS, IssueStatus.OPEN, IssueStatus.RESOLVED, IssueStatus.OPEN);
            assertThat(all.get(0).getFirstSellerReplyAt()).isNotNull();
            assertThat(issueComments.findByIssueIdOrderByIdAsc(all.get(0).getId())).extracting(IssueComment::getKind)
                    .containsExactly(IssueCommentKind.STATUS_CHANGE, IssueCommentKind.COMMENT, IssueCommentKind.STATUS_CHANGE);
            assertThat(all.get(2).getAffectedVersion().getVersion()).isEqualTo("2.3.0");
            assertThat(all.get(2).getResolvedVersion().getVersion()).isEqualTo("2.3.1");
            assertThat(all.get(3).isPrivateIssue()).isTrue();
        });
    }

    @Test
    void otherSamplesExist() {
        assertThat(issues.count()).isEqualTo(4);
        assertThat(proposals.count()).isEqualTo(1);
        assertThat(estimates.count()).isEqualTo(1);
    }

    @Test
    void runningTwiceAddsNothing() throws Exception {
        long before = users.count();
        loader.run(null);
        assertThat(users.count()).isEqualTo(before);
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*DevDataLoaderTest'`

Expected: FAIL. 7개 중 2개가 실패한다. `sampleIssuesCoverEveryStateWithHistory`는 이슈 상태가 `[IN_PROGRESS, OPEN]`뿐이라, `otherSamplesExist`는 `expected: 4L but was: 2L`로 실패한다. 나머지 5개는 지금도 통과한다.

- [ ] **Step 3: 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/dev/DevDataLoader.java`**

```java
package kr.ac.mjc.codemarket.common.dev;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.ai.model.AiEstimate;
import kr.ac.mjc.codemarket.ai.repository.AiEstimateRepository;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.file.FileStorage;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.issue.model.Issue;
import kr.ac.mjc.codemarket.issue.model.IssueComment;
import kr.ac.mjc.codemarket.issue.model.IssueCommentKind;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.issue.repository.IssueCommentRepository;
import kr.ac.mjc.codemarket.issue.repository.IssueRepository;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.order.model.License;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.model.Payment;
import kr.ac.mjc.codemarket.order.repository.LicenseRepository;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.order.repository.PaymentRepository;
import kr.ac.mjc.codemarket.order.service.LicenseKeyGenerator;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.Delivery;
import kr.ac.mjc.codemarket.outsourcing.model.Message;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.model.Proposal;
import kr.ac.mjc.codemarket.outsourcing.model.Quote;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteMilestone;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.DeliveryRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.MessageRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ProposalRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.QuoteRepository;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.SellerType;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** dev 프로필에서만 샘플 데이터를 넣는다. 시안의 값을 그대로 쓴다. 회원이 한 명이라도 있으면 아무것도 하지 않는다. */
@Component
@Profile("dev")
public class DevDataLoader implements ApplicationRunner {

    public static final String SAMPLE_PASSWORD = "password12";

    private static final Logger log = LoggerFactory.getLogger(DevDataLoader.class);

    private final UserRepository users;
    private final SellerProfileRepository sellers;
    private final StoredFileRepository files;
    private final FileStorage storage;
    private final ProductRepository products;
    private final LicenseTierRepository tiers;
    private final ProductVersionRepository versions;
    private final OrderRepository orders;
    private final LicenseRepository licenses;
    private final PaymentRepository payments;
    private final LicenseKeyGenerator licenseKeys;
    private final IssueRepository issues;
    private final IssueCommentRepository issueComments;
    private final OutsourcingRequestRepository requests;
    private final ProposalRepository proposals;
    private final ChatRoomRepository rooms;
    private final MessageRepository messages;
    private final QuoteRepository quotes;
    private final ContractRepository contracts;
    private final DeliveryRepository deliveries;
    private final AiEstimateRepository estimates;
    private final NotificationService notifications;
    private final PasswordEncoder encoder;
    private final JsonMapper jsonMapper;
    private final AppProperties properties;
    private final Clock clock;

    public DevDataLoader(UserRepository users, SellerProfileRepository sellers, StoredFileRepository files, FileStorage storage,
            ProductRepository products, LicenseTierRepository tiers, ProductVersionRepository versions, OrderRepository orders,
            LicenseRepository licenses, PaymentRepository payments, LicenseKeyGenerator licenseKeys, IssueRepository issues,
            IssueCommentRepository issueComments, OutsourcingRequestRepository requests, ProposalRepository proposals,
            ChatRoomRepository rooms, MessageRepository messages, QuoteRepository quotes, ContractRepository contracts,
            DeliveryRepository deliveries, AiEstimateRepository estimates, NotificationService notifications,
            PasswordEncoder encoder, JsonMapper jsonMapper, AppProperties properties, Clock clock) {
        this.users = users;
        this.sellers = sellers;
        this.files = files;
        this.storage = storage;
        this.products = products;
        this.tiers = tiers;
        this.versions = versions;
        this.orders = orders;
        this.licenses = licenses;
        this.payments = payments;
        this.licenseKeys = licenseKeys;
        this.issues = issues;
        this.issueComments = issueComments;
        this.requests = requests;
        this.proposals = proposals;
        this.rooms = rooms;
        this.messages = messages;
        this.quotes = quotes;
        this.contracts = contracts;
        this.deliveries = deliveries;
        this.estimates = estimates;
        this.notifications = notifications;
        this.encoder = encoder;
        this.jsonMapper = jsonMapper;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.count() > 0) {
            return;
        }
        LocalDateTime now = LocalDateTime.now(clock);

        User minjun = user("minjun@example.com", "김민준", now);
        User jihun = seller("jihun@example.com", "박지훈", "업무 자동화 · 데스크톱 앱 개발 8년", List.of("Python", "C#", "Electron"), now);
        User seoyeon = seller("seoyeon@example.com", "이서연", "웹 · 커머스 전문", List.of("Next.js", "TypeScript", "AWS"), now);
        User haeun = seller("haeun@example.com", "정하은", "봇 · AI 연동", List.of("Python", "FastAPI", "LLM"), now);
        User admin = user("admin@example.com", "운영자", now);
        admin.grantAdmin();

        Product excelBot = product(jihun, ProductType.EXECUTABLE, ProductCategory.AUTOMATION, "ExcelBot Pro",
                "엑셀 반복작업 자동화", "반복되는 엑셀 작업을 클릭 몇 번으로 끝냅니다.", List.of("Python", "C#"), now);
        excelBot.updateRating(new BigDecimal("4.8"), 312);
        LicenseTier excelOne = tier(excelBot, LicenseTierType.KEY, 29_000, 1);
        tier(excelBot, LicenseTierType.KEY, 59_000, 3);
        excelBot.updateMinPrice(29_000);
        ProductVersion excelOld = version(excelBot, jihun, "2.3.0", "CSV로 저장하는 기능을 넣었습니다.", now);
        ProductVersion excelVersion = version(excelBot, jihun, "2.3.1", "매크로 실행 오류와 CSV 한글 깨짐을 고쳤습니다.", now);

        Product shop = product(seoyeon, ProductType.SOURCE, ProductCategory.WEB_TEMPLATE, "Next.js 쇼핑몰 스타터",
                "결제 연동까지 끝낸 쇼핑몰 템플릿", "상품, 장바구니, 결제가 연결된 쇼핑몰 소스코드입니다.", List.of("Next.js", "TypeScript"), now);
        shop.updateRating(new BigDecimal("4.6"), 128);
        LicenseTier shopPersonal = tier(shop, LicenseTierType.PERSONAL, 89_000, null);
        tier(shop, LicenseTierType.COMMERCIAL, 190_000, null);
        tier(shop, LicenseTierType.EXTENDED, 390_000, null);
        shop.updateMinPrice(89_000);
        version(shop, seoyeon, "1.0.0", "첫 공개 버전입니다.", now);

        Product discordBot = product(haeun, ProductType.SOURCE, ProductCategory.AI_DATA, "디스코드 운영 봇",
                "Python으로 만든 서버 운영 봇", "입장 안내, 경고, 로그를 자동으로 처리합니다.", List.of("Python"), now);
        discordBot.updateRating(new BigDecimal("4.9"), 204);
        tier(discordBot, LicenseTierType.PERSONAL, 19_000, null);
        tier(discordBot, LicenseTierType.COMMERCIAL, 49_000, null);
        discordBot.updateMinPrice(19_000);
        version(discordBot, haeun, "0.9.2", "경고 명령을 추가했습니다.", now);

        Product pos = new Product(jihun, ProductType.EXECUTABLE, ProductCategory.UTILITY, "소상공인 POS",
                "재고까지 함께 관리하는 POS", "매출과 재고를 한 화면에서 관리합니다.");
        pos.updateMinPrice(49_000);
        pos.submit(false, now);
        products.save(pos);
        tier(pos, LicenseTierType.KEY, 49_000, 1);
        version(pos, jihun, "1.0.0", "심사 요청 버전입니다.", null);

        purchase(minjun, excelBot, excelOne, now, false);
        purchase(minjun, shop, shopPersonal, now, true);

        sampleIssues(excelBot, minjun, jihun, excelOld, excelVersion, now);

        sampleContract(minjun, seoyeon, now);

        OutsourcingRequest open = requests.save(new OutsourcingRequest(minjun, null, "동네 헬스장 회원 출석·PT 예약 앱",
                "회원은 QR로 출석 체크하고 PT를 예약합니다. 트레이너는 일정을 관리합니다.", Platform.MOBILE,
                4_000_000L, 6_000_000L, LocalDate.now(clock).plusDays(60), null));
        proposals.save(new Proposal(open, jihun, 4_500_000, "비슷한 앱을 만든 경험이 있습니다. 8주 안에 끝낼 수 있습니다."));

        estimates.save(new AiEstimate(minjun, "sample", "미용실 예약 앱. 손님은 앱으로 예약, 사장님은 웹에서 관리", "MOBILE",
                jsonMapper.writeValueAsString(Map.of("category", "MOBILE", "techTags", List.of("Next.js"))),
                3_300_000, 5_900_000, 3, 4));

        notifications.notify(minjun.getId(), NotificationType.DELIVERY_SUBMITTED,
                "이서연님이 '화면 개발' 단계를 납품했습니다.", "/contracts/" + contracts.findAll().getFirst().getId());
        notifications.notify(jihun.getId(), NotificationType.ORDER_RECEIVED, "ExcelBot Pro 주문이 들어왔습니다.", "/seller");

        log.info("개발용 샘플 데이터를 넣었습니다. 예: minjun@example.com / {}", SAMPLE_PASSWORD);
    }

    /** 이슈 네 건: 진행 중, 열림, 해결됨(v2.3.0에서 생겨 v2.3.1에서 해결), 판매자가 비공개로 돌린 보안 문제. 상태 변경마다 기록을 남긴다. */
    private void sampleIssues(Product product, User buyer, User seller, ProductVersion older, ProductVersion latest, LocalDateTime now) {
        Issue bug = issues.save(new Issue(product, buyer, IssueType.BUG, "암호가 걸린 파일에서 매크로가 멈춥니다",
                "암호가 걸린 xlsx 파일을 열면 진행률이 **40%에서** 멈춥니다.\n\n1. 암호 파일 열기\n2. 매크로 실행", "Windows 11", latest));
        bug.acknowledge();
        issueComments.save(new IssueComment(bug, seller, IssueCommentKind.STATUS_CHANGE, "상태를 확인됨으로 바꿨습니다."));
        bug.recordSellerReply(now);
        issueComments.save(new IssueComment(bug, seller, IssueCommentKind.COMMENT, "재현했습니다. 다음 버전에서 고치겠습니다."));
        bug.startProgress();
        issueComments.save(new IssueComment(bug, seller, IssueCommentKind.STATUS_CHANGE, "상태를 진행 중으로 바꿨습니다."));

        issues.save(new Issue(product, buyer, IssueType.QUESTION, "맥에서도 쓸 수 있나요?", "맥 버전 계획이 있는지 궁금합니다.", null, null));

        Issue csv = issues.save(new Issue(product, buyer, IssueType.BUG, "CSV로 저장하면 한글이 깨집니다",
                "엑셀에서 CSV로 저장한 파일을 메모장으로 열면 한글이 깨집니다.", "Windows 10 · Excel 2019", older));
        csv.acknowledge();
        csv.startProgress();
        csv.recordSellerReply(now);
        issueComments.save(new IssueComment(csv, seller, IssueCommentKind.COMMENT, "UTF-8 BOM을 넣도록 고쳤습니다. 내 정보에서 v2.3.1을 받아 주세요."));
        csv.resolve(latest, now);
        issueComments.save(new IssueComment(csv, seller, IssueCommentKind.STATUS_CHANGE, "v2.3.1에서 해결됨으로 표시했습니다."));

        Issue security = issues.save(new Issue(product, buyer, IssueType.BUG, "라이선스 키 하나로 여러 PC에서 인증됩니다",
                "키를 다른 PC에 넣어도 인증됩니다. 알려지면 악용될 수 있어 비공개로 남깁니다.", "Windows 11", latest));
        security.changePrivacy(true);
    }

    private User user(String email, String nickname, LocalDateTime now) {
        return users.save(User.register(email, encoder.encode(SAMPLE_PASSWORD), nickname, now, false, now));
    }

    private User seller(String email, String nickname, String headline, List<String> tech, LocalDateTime now) {
        User user = user(email, nickname, now);
        SellerProfile profile = new SellerProfile(user, SellerType.INDIVIDUAL, headline, headline + " 제작자입니다.");
        profile.update(SellerType.INDIVIDUAL, headline, headline + " 제작자입니다.", null, true, 500_000L, 5_000_000L, tech);
        sellers.save(profile);
        return user;
    }

    private Product product(User seller, ProductType type, ProductCategory category, String title, String summary,
            String description, List<String> tech, LocalDateTime now) {
        Product product = new Product(seller, type, category, title, summary, description);
        product.updateDetails(category, title, summary, description, null, List.of(), List.of("Windows"), tech);
        product.submit(true, now);
        return products.save(product);
    }

    private LicenseTier tier(Product product, LicenseTierType type, long price, Integer deviceLimit) {
        return tiers.save(new LicenseTier(product, type, price, deviceLimit));
    }

    /** approvedAt이 null이면 심사 전 버전이다. 공개 상품의 버전은 승인된 상태로 만든다. */
    private ProductVersion version(Product product, User seller, String version, String changelog, LocalDateTime approvedAt) {
        byte[] content = "개발용 샘플 파일입니다.".getBytes(StandardCharsets.UTF_8);
        String key = storage.save(new ByteArrayInputStream(content));
        StoredFile file = files.save(new StoredFile(seller, product.getTitle() + "-" + version + ".zip", key, content.length,
                "application/octet-stream", false));
        ProductVersion created = new ProductVersion(product, version, changelog, file);
        if (approvedAt != null) {
            created.approve(approvedAt);
        }
        return versions.save(created);
    }

    private void purchase(User buyer, Product product, LicenseTier tier, LocalDateTime now, boolean confirmed) {
        Order order = orders.save(new Order(buyer, tier));
        order.pay(properties.fee().market(), now);
        if (confirmed) {
            order.confirm(now);
        }
        product.increaseSales();
        licenses.save(new License(order, licenseKeys.generate()));
        payments.save(Payment.forOrder(order, "MOCK", "mock", "mock-seed-order-" + order.getId(), now));
    }

    /** 시안의 계약: 3,800,000원, 1단계 승인, 2단계 납품 후 승인 대기(2일 전 납품), 나머지 대기. */
    private void sampleContract(User client, User seller, LocalDateTime now) {
        LocalDate today = LocalDate.now(clock);
        OutsourcingRequest request = requests.save(new OutsourcingRequest(client, seller, "미용실 예약 관리 앱",
                "손님은 앱으로 예약하고, 사장님은 웹에서 예약을 관리합니다.", Platform.MOBILE, 3_000_000L, 5_000_000L, today.plusDays(60), null));
        ChatRoom room = rooms.save(new ChatRoom(client, seller, request));
        messages.save(Message.system(room, "외주 요청이 도착했습니다."));
        messages.save(Message.text(room, client, "안녕하세요. 요청서를 보고 연락드립니다.", false));
        messages.save(Message.text(room, seller, "네, 단계별 견적을 보내 드릴게요.", false));

        List<QuoteMilestone> items = List.of(
                new QuoteMilestone("기획·설계", "화면 구성과 데이터 설계", 600_000, today.minusDays(10)),
                new QuoteMilestone("화면 개발", "예약 화면과 관리자 화면", 1_600_000, today.plusDays(5)),
                new QuoteMilestone("연동", "알림과 결제 연동", 1_100_000, today.plusDays(25)),
                new QuoteMilestone("마무리", "테스트와 배포", 500_000, today.plusDays(40)));
        Quote quote = quotes.save(new Quote(room, seller, 3_800_000, jsonMapper.writeValueAsString(items), 2, "모바일 앱과 관리자 웹"));
        messages.save(Message.quote(room, seller, quote));
        quote.accept();

        Contract contract = contracts.save(Contract.fromQuote(quote, room, request.getTitle(), "표준 외주 계약 약관(샘플)", items));
        messages.save(Message.contract(room, contract));
        contract.agree(client.getId(), now);
        contract.agree(seller.getId(), now);
        contract.markPaid(properties.fee().outsourcing(), now);
        request.markMatched();
        payments.save(Payment.forContract(contract, "MOCK", "mock", "mock-seed-contract-" + contract.getId(), now));

        Milestone first = contract.getMilestones().get(0);
        first.deliver(now.minusDays(7));
        messages.save(Message.delivery(room, seller, deliveries.save(new Delivery(first, "기획서를 올렸습니다.", "https://example.com/plan", null))));
        contract.approveMilestone(first, false, now.minusDays(6));

        Milestone second = contract.getMilestones().get(1);
        second.deliver(now.minusDays(2));
        messages.save(Message.delivery(room, seller, deliveries.save(new Delivery(second, "화면 개발을 마쳤습니다.", "https://example.com/build", null))));
        room.touch(now);
    }
}
```

문서는 파일 전체를 덮어쓰지 않고 아래 문장만 바꾼다(편집기의 찾아 바꾸기). "찾을 문장"은 각 파일에 정확히 한 번 나온다. 찾지 못하면 그 파일이 이 계획을 쓴 뒤에 바뀐 것이니, 뜻을 살려 가장 가까운 자리에 넣고 보고한다.

**문서 수정 1** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 7.3 이슈, 마지막 줄 뒤에 네 줄을 붙인다

찾을 문장:

```text
- 이슈 응답률 = 등록 후 72시간 안에 판매자가 답한 이슈 수 ÷ (판매자가 답했거나 등록 후 72시간이 지난 이슈 수).
```

바꿀 문장:

```text
- 이슈 응답률 = 등록 후 72시간 안에 판매자가 답한 이슈 수 ÷ (판매자가 답했거나 등록 후 72시간이 지난 이슈 수).
- 공개되지 않은(숨김·재심사 중) 상품의 이슈는 그 상품의 구매자, 판매자, 관리자만 보고 쓴다. 구매자는 다운로드와 함께 이슈도 계속 쓴다(7.1).
- 상태 변경과 비공개 전환은 판매자만 한다. 열림 → 확인됨 → 진행 중 → 해결됨 순서이고, 닫히기 전이면 언제든 반려할 수 있다. 발생 버전과 해결 버전은 구매자에게 열린(승인된) 버전에서만 고른다.
- "답했다"는 판매자의 첫 댓글이다. 상태 변경만으로는 답한 것으로 세지 않는다. 72시간째의 답도 기한 안이다. 평균 해결 시간은 최근 90일 안에 해결한 이슈의 등록부터 해결까지 평균 일수다.
- 이슈 목록과 댓글에서 구매자 닉네임은 첫 글자만 보이고 나머지는 가린다. 판매자, 관리자, 탈퇴한 회원, 보는 사람 자신은 그대로 보인다.
```

**문서 수정 2** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 7.7 알림, 대상 이벤트

찾을 문장:

```text
계약 동의와 결제, 납품, 승인, 수정 요청, 이슈 상태 변경과 새 댓글, 상품 승인과 반려.
```

바꿀 문장:

```text
계약 동의와 결제, 납품, 승인, 수정 요청, 새 이슈(판매자에게), 이슈 상태 변경과 새 댓글, 상품 승인과 반려.
```

**문서 수정 3** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 8.1 페이지 표, M03 줄

찾을 문장:

```text
| 열람 공개, 비공개 이슈는 작성자·판매자·관리자 | 본인 |
```

바꿀 문장:

```text
| 열람 공개(공개되지 않은 상품은 구매자·판매자·관리자), 비공개 이슈는 작성자·판매자·관리자 | 본인 |
```

**문서 수정 4** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 8.1 페이지 표, O01 줄

찾을 문장:

```text
| O01 제작자 프로필 | `/creators/{userId}` | 공개 | 본인 |
```

바꿀 문장:

```text
| O01 제작자 프로필 | `/creators/{userId}` | 공개, 판매자가 아니거나 탈퇴한 회원은 404 | 본인 |
```

**문서 수정 5** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 11장 표, M03 줄

찾을 문장:

```text
| M03 | 공감 수, 라벨 제거 |
```

바꿀 문장:

```text
| M03 | 공감 수, 공감순 정렬, 라벨, 이미지 첨부 제거 |
```

**문서 수정 6** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 11장 표, O01 줄

찾을 문장:

```text
| O01 | 본인인증 배지, 평균 응답 시간 제거 |
```

바꿀 문장:

```text
| O01 | 본인인증 배지, 평균 응답 시간, 재의뢰율, 해결률, 선호 기간, 신고 링크 제거. 외주 이력은 의뢰인의 프로젝트 이름 없이 분야·기간·금액대·완료 시기만 보인다. 문의하기와 외주 요청 버튼은 외주 단계에서 붙인다 |
```

**문서 수정 7** · `docs/team/member-2-seller.md` · 팀원 2 안내서 3장 대시보드, 요약 줄

찾을 문장:

```text
미응답 이슈 수(`firstSellerReplyAt`이 null인 `OPEN` 이슈).
```

바꿀 문장:

```text
미응답 이슈 수(`firstSellerReplyAt`이 null이고 상태가 `OPEN`, `ACKNOWLEDGED`, `IN_PROGRESS`인 이슈. 상태만 바꾸고 댓글을 달지 않았으면 아직 답하지 않은 것이다). 이슈 응답률과 평균 해결 시간은 직접 계산하지 않고 `IssueStatsService.forSeller(sellerId)`(`issue/service`)를 부른다.
```

**문서 수정 8** · `docs/team/README.md` · 공통 안내서 테스트 절

찾을 문장:

```text
(자체 READ COMMITTED 트랜잭션이 필요해 `IllegalStateException`이 난다).
```

바꿀 문장:

```text
(자체 READ COMMITTED 트랜잭션이 필요해 `IllegalStateException`이 난다). 결제를 마친 회원만 있으면 되면 `testIssues.buyer(product, "buyer@example.com", "김민준")` 한 줄로 만든다(주문 id가 필요하면 `testIssues.pay(product, user)`).
```


- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*DevDataLoaderTest'`

Expected: `BUILD SUCCESSFUL`, 7개 통과

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 462개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket docs
git commit -m "chore: 샘플 이슈 보강, 스펙과 팀원 안내서에 이슈 규칙 반영"
```
