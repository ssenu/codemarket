# 팀원 2: 판매자 대시보드, 정산 조회

담당 `kim-juha`, 브랜치 `feat/seller`. 이 브랜치에서 작업하고 `main`으로 PR을 보낸다.

폴더는 `seller/`, 템플릿은 `templates/seller/`를 쓴다. 먼저 `docs/team/README.md`를 읽는다. 스펙 7.8장, 7.9장이 기준이다. 시안은 `design/seller-dashboard.html`, `design/seller-settlement.html`이다. **조회 전용이다. 저장이나 변경 코드를 쓰지 않고, 테이블도 만들지 않는다.**

왼쪽 메뉴는 `layout/fragments :: sellerNav('dashboard')`, `sellerNav('settlements')`를 쓴다. `/seller/**`는 이미 판매자만 들어올 수 있고, 본인 데이터만 보이도록 모든 쿼리에 `principal.getId()`를 조건으로 넣는다.

## 1. 정산 계산

DB에 의존하지 않는 순수 클래스 `seller/service/SettlementCalculator`로 만든다.

    public record SettlementItem(LocalDateTime settledAt, long amount, long fee) {}
    public record SettlementWeek(LocalDate weekStart, LocalDate weekEnd, LocalDate payDate,
            long gross, long fee, long withholding, long net, String status) {}
    public List<SettlementWeek> calculate(List<SettlementItem> items, SellerType type, LocalDate today, AppProperties.Fee rules)

규칙:

- 월요일부터 일요일까지 한 주로 묶는다.
- 원천징수는 개인 판매자만 `(매출 - 수수료) × 원천징수율`을 원 미만 버림으로 계산한다. 율은 숫자를 직접 쓰지 않고 `rules.withholding()`(0.033)에서 읽는다. `Money.floor`를 쓴다. 사업자는 0원이다.
- 지급액은 매출 - 수수료 - 원천징수다.
- 지급액이 `rules.minPayout()` 미만이면 상태를 "이월"로 하고, 그 주의 매출과 수수료를 다음 주에 더해 다시 계산한다.
- 지급일은 그 주가 끝난 뒤 첫 수요일이다. 오늘이거나 지났으면 "지급(모의)", 아니면 "예정"이다.

입력 데이터는 자기 Repository에서 읽는다.

- 주문: `Order`의 `status = CONFIRMED`, `product.seller.id = 본인`. `confirmedAt`, `amount`, `feeAmount`를 쓴다.
- 마일스톤: `Milestone`의 `status = APPROVED`, `contract.seller.id = 본인`. `approvedAt`, `amount`를 쓰고 수수료는 `Money.floor(amount, contract.feeRate)`다.

반드시 통과해야 하는 값:

| 입력 | 결과 |
|---|---|
| 개인, 매출 900,000, 수수료 100,000 | 원천징수 26,400, 지급액 773,600 |
| 개인, 매출 420,000, 수수료 63,000 | 원천징수 11,781, 지급액 345,219 |
| 개인, 매출 10,000, 수수료 1,500 | 지급액 8,220, 이월 |
| 사업자, 매출 900,000, 수수료 100,000 | 원천징수 0, 지급액 800,000 |

시안의 금액(매출 ₩906,000, 수수료 ₩105,900, 원천징수 ₩26,403, 지급액 ₩773,697)도 그 입력으로는 맞다. 테스트는 위 표의 값을 쓴다.

## 2. 정산 화면 (`GET /seller/settlements`, P03)

요약(정산 예정, 이번 달 지급, 누적 지급), 규칙 안내, 주별 표. 시안의 분쟁 보류 타일과 정산 계좌는 뺀다.

## 3. 대시보드 (`GET /seller`, P01)

- 요약: 이번 달 매출(`PAID`, `CONFIRMED` 주문의 `paidAt` 기준 + 승인 마일스톤), 정산 예정액, 진행 중 외주 수, 미응답 이슈 수(`firstSellerReplyAt`이 null이고 상태가 `OPEN`, `ACKNOWLEDGED`, `IN_PROGRESS`인 이슈. 상태만 바꾸고 댓글을 달지 않았으면 아직 답하지 않은 것이다). 이슈 응답률과 평균 해결 시간은 직접 계산하지 않고 `IssueStatsService.forSeller(sellerId)`(`issue/service`)를 부른다. 그 결과의 `openCount`는 공개된 상품의 공개 이슈만 센 값(누구나 보는 O01용)이라 대시보드의 미응답 수로 쓰지 않는다.
- 최근 6개월 매출 막대그래프. `style.css`의 `.bar-chart`를 쓴다.
- 받은 외주 요청(`#requests`, 링크 `/chat/{roomId}`), 이슈함(`#issues`, 링크 `/products/{id}/issues/{issueId}`), 최근 주문, 상품 상태(링크 `/seller/products/{id}/edit`).
- 집계는 GROUP BY 쿼리로 한다. 목록을 모두 읽어 자바에서 더하지 않는다.

## 테스트

- 위 표의 값을 `SettlementCalculatorTest`로 시험한다.
- 일반 회원의 `/seller`는 403이다.
- 판매자 A의 화면에 판매자 B의 주문이 나오지 않는다.
- 승인된 마일스톤과 진행 중 계약은 `docs/team/README.md`의 테스트 절에 적은 `TestOutsourcing`과 `MilestoneService`로 만든다.
