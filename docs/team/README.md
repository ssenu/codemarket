# 팀원 공통 안내

전체 규칙은 저장소 루트의 `CLAUDE.md`, 기능 규칙은 `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md`를 따른다. 화면은 `docs/screen-flow.html`과 `design/*.html`을 본다.

## 준비

1. Docker Desktop과 JDK 21을 설치한다. IntelliJ를 쓰면 프로젝트 JDK를 21로 고른다.
2. 저장소를 받고 자기 브랜치로 이동한다: 팀원 1 `feat/review`, 팀원 2 `feat/seller`, 팀원 3 `feat/admin`. 예: `git switch feat/review`. 작업 전에 `git pull`로 최신을 받는다.
3. `docker compose up -d db`로 DB를 띄운다.
   이전에 만든 DB 볼륨이 있어 `codemarket_test`가 없다는 오류가 나면 `docker compose down -v`로 볼륨을 지우고 다시 띄운다. 로컬 DB 데이터가 모두 지워진다.
4. 프로젝트 리드가 엔티티를 바꾸면 `docker compose down -v`를 한 번 실행한다. `ddl-auto: update`는 데이터가 있는 테이블의 이름 변경과 새 제약을 반영하지 않는다. `docker compose up`과 `bootRun`은 파일 저장 위치가 달라서, 바꿔 쓰면 샘플 파일이 없을 수 있다. 이때도 `down -v`로 새로 시작한다.
5. `codemarket` 폴더에서 `./gradlew bootRun --args='--spring.profiles.active=dev'`로 실행하고 http://localhost:8080 을 연다.

샘플 계정의 비밀번호는 모두 `password12`다.

| 이메일 | 역할 |
|---|---|
| minjun@example.com | 구매자 |
| jihun@example.com | 판매자 (ExcelBot Pro, 심사 중인 POS) |
| seoyeon@example.com | 판매자 (진행 중인 계약) |
| haeun@example.com | 판매자 |
| admin@example.com | 관리자 |

## 지켜야 할 것

- 자기 폴더와 자기 템플릿만 고친다. `SecurityConfig`, `templates/layout/`, `style.css`, `api.js`, `build.gradle`, `application.yaml`, 핵심 엔티티는 고치지 않는다. 필요하면 프로젝트 리드에게 요청한다.
- 핵심 테이블은 읽기만 한다. 핵심 엔티티의 Repository는 `JpaRepository`를 상속하지 않는다. `save`와 `delete`가 열리기 때문이다. `org.springframework.data.repository.Repository<Entity, Long>`을 상속하고 `@Query`로 SELECT 메서드만 만든다. 이 Repository를 쓰는 서비스에는 `@Transactional(readOnly = true)`를 붙인다.
- 상태 변경은 프로젝트 리드가 제공한 메서드로만 한다.
- 엔티티를 템플릿이나 API에 직접 넘기지 않고 record DTO로 바꾼다. `open-in-view`가 꺼져 있어 트랜잭션 밖에서 연관 엔티티를 읽으면 오류가 난다.
- 비밀번호, 키, 토큰을 코드에 쓰지 않는다.
- `main`에 직접 푸시하지 않는다. 자기 브랜치에 푸시하고 `main`으로 PR을 만든다. 테스트가 자동으로 돌고, **머지는 프로젝트 리드만 한다.** 자기 PR도 직접 머지하지 않는다.

## 코드 틀

페이지는 `@Controller`가 템플릿 이름을 돌려준다. 쓰기는 `@RestController`가 `ApiResponse`를 돌려준다. 수업 코드의 `controller/service/repository/model/dto` 구조와 같다.

    @RestController
    public class SampleApiController {
        @PostMapping("/api/samples")
        public ApiResponse<SampleResponse> create(@Valid @RequestBody SampleRequest request,
                @AuthenticationPrincipal UserPrincipal principal) {
            return ApiResponse.ok(service.create(request, principal.getId()));
        }
    }

실패는 `throw BusinessException.badRequest("이유")`처럼 던진다. `forbidden`, `notFound`, `conflict`, `tooManyRequests`도 있다. 남의 비공개 자원은 `notFound`로 응답한다.

템플릿의 뼈대는 다음과 같다.

    <head th:replace="~{layout/fragments :: head('제목', null)}"></head>
    <header th:replace="~{layout/fragments :: gnb('home')}"></header>
    <main class="container page">본문</main>
    <footer th:replace="~{layout/fragments :: footer}"></footer>

본문은 화면마다 하나인 `<main class="container page">`로 감싼다. 화면 읽기 프로그램이 본문으로 바로 건너간다. `.container`가 최대 폭과 좌우 여백을, `.page`가 위아래 여백을 맡으므로 두 클래스를 함께 쓴다. `gnb(...)`에 쓸 수 있는 값은 `home`, `market`, `outsourcing`, `creators`, `ai`다. 강조할 메뉴가 없는 화면은 `home`을 쓴다.

브라우저에서는 `api.js`를 쓴다. CSRF 토큰과 오류 표시를 자동으로 처리한다.

    const data = await api.post("/api/samples", { name: "이름" });

버튼에 연결할 때는 `api.busy`로 감싼다. 요청 중에 버튼을 막아 중복 전송을 막고, 실패 메시지는 `api.js`가 표시하므로 뒤의 동작은 성공했을 때만 실행된다. 성공 뒤에 할 일을 같은 함수 안에 쓴다.

    button.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
      await api.post("/api/samples", { name: "이름" });
      location.reload();
    }));

## 아이콘

화면에 이모지(🔔 같은)나 기호(→, ★, ✓ 같은)를 아이콘으로 쓰지 않는다. 그림은 모두 `static/images/icons.svg`의 SVG 아이콘이고, 이름은 그 파일의 `id`(`i-bell`이면 `bell`)다. 템플릿에서는 `<th:block th:replace="~{layout/icons :: icon('bell')}"></th:block>`, 크기나 클래스를 더할 때는 `~{layout/icons :: iconc('arrow-right', 'icon-sm')}`로 그린다(`th:each`와 `th:replace`를 한 요소에 같이 쓰지 않는다). 스크립트에서는 `icon("bell")`을 `window.icon("bell")`로 불러 `appendChild`로 붙인다. 아이콘은 글자색을 따르고 장식이므로(`aria-hidden`), 아이콘만 있는 버튼과 링크에는 `aria-label`을 붙인다. 필요한 그림이 목록에 없으면 직접 그리지 말고 리드에게 요청한다.

## 테스트

`IntegrationTestBase`를 상속하면 실제 MySQL과 보안 필터로 시험한다. 테스트마다 DB를 비운다. 자기 부분에 정상 동작 1개, 권한 1개 이상을 쓴다. 공개 상품은 `testProducts.published(seller, "제목", 29_000)`로 만들고(승인된 버전과 등급 하나가 딸려 온다) 등급은 `testProducts.firstTier(product)`로 얻는다. 결제 완료 주문은 `orderService.create(buyerId, tierId)` 뒤에 `orderService.pay(orderId, buyerId, true)`로 만든다(결제는 가짜 `FakePaymentGateway`가 받는다). 이때 `@Autowired OrderService orderService`를 직접 주입해야 하고(`IntegrationTestBase`에는 없다), `pay`는 `@Transactional` 테스트 메서드나 `TransactionTemplate` 안에서 부르면 안 된다(자체 READ COMMITTED 트랜잭션이 필요해 `IllegalStateException`이 난다). 결제를 마친 회원만 있으면 되면 `testIssues.buyer(product, "buyer@example.com", "김민준")` 한 줄로 만든다(주문 id가 필요하면 `testIssues.pay(product, user)`). 외주 계약이 필요하면 `@Autowired TestOutsourcing testOutsourcing`을 주입하고 `testOutsourcing.startedContract(testOutsourcing.requestRoom(client, seller, "제목"))`로 결제까지 끝난 진행 중 계약(설계 600,000원, 개발 400,000원 두 단계, 첫 단계 진행 중)을 만든다. 단계를 승인하려면 `@Autowired MilestoneService milestoneService`로 `milestoneService.deliver(milestoneId, sellerId, new DeliverRequest("납품 설명", null, null))` 뒤에 `milestoneService.approve(milestoneId, clientId)`를 부른다. 단계 id는 `TransactionTemplate` 안에서 `contractRepository.findById(contractId).orElseThrow().getMilestones()`로 읽는다. `startedContract`, `deliver`, `approve`도 `pay`처럼 `@Transactional` 테스트 메서드나 `TransactionTemplate` 안에서 부르지 않는다.

    class SampleTest extends IntegrationTestBase {
        @Test
        void sellerCanOpen() throws Exception {
            User seller = testUsers.createSeller("seller@example.com", "판매자");
            mvc.perform(get("/seller").with(user(testUsers.principal(seller)))).andExpect(status().isOk());
        }
    }

POST에는 `.with(csrf())`를 붙인다. 실행은 `./gradlew test`다.

## 완료 기준

시안과 같은 레이아웃, 빈 목록과 실패 문구, 정상과 권한 테스트, 390px 폭에서 가로 스크롤 없음.
