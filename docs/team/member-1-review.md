# 팀원 1: 리뷰, 정책 안내, 오류 페이지

담당 `joohajung05-cmyk`, 브랜치 `feat/review`. 이 브랜치에서 작업하고 `main`으로 PR을 보낸다.

폴더는 `review/`, `policy/`, 템플릿은 `templates/policy/`, `templates/error/`, 스크립트는 `static/js/review.js`를 쓴다. 먼저 `docs/team/README.md`를 읽는다. 스펙 7.11장이 기준이다.

## 1. 리뷰

테이블 `review`를 직접 만든다. 이 프로젝트에서 팀원이 만드는 유일한 테이블이다.

| 컬럼 | 설명 |
|---|---|
| product_id, author_id | `Product`, `User`와 `@ManyToOne`. 둘의 조합이 unique |
| rating | 1~5 |
| body | TEXT |
| seller_reply, seller_replied_at | 판매자 답글 1개 |

`BaseEntity`를 상속하면 id와 시각 컬럼이 생긴다. setter 대신 `update`, `reply` 같은 메서드를 둔다.

| API | 권한 |
|---|---|
| `GET /api/products/{id}/reviews` | 공개 |
| `GET /api/sellers/{id}/reviews` | 공개. `{id}`는 판매자의 사용자 id(`users.id`)이며 `/creators/{userId}`와 같은 id다 |
| `POST /api/products/{id}/reviews` | 구매자, 상품당 1개 |
| `PATCH /api/reviews/{id}`, `DELETE /api/reviews/{id}` | 작성자 |
| `POST /api/reviews/{id}/reply` | 해당 상품의 판매자, 1개 |

쓸 수 있는 메서드:

- `OrderQueryService.hasPurchased(userId, productId)`: 구매자 확인. false면 `forbidden`.
- `ProductService.updateRating(productId, average, count)`: 리뷰를 쓰거나 고치거나 지운 뒤 평균과 개수를 계산해 호출한다. 시그니처는 `(long productId, BigDecimal average, int count)`이고 average는 0~5, count는 0 이상이어야 한다(벗어나면 400).
- `Product.isOwnedBy(userId)`: 판매자 확인.

화면은 `static/js/review.js`가 채운다. 프로젝트 리드가 M02와 O01에 `<div id="reviews" data-product-id="1"></div>` 또는 `data-seller-id="1"`(판매자의 사용자 id, `users.id`. `/creators/{userId}`와 같은 id)과 스크립트 태그를 넣는다. 파일이 없어도 페이지는 깨지지 않아야 한다. 시안은 `design/product.html`의 리뷰 탭이다. 사용자 입력은 `textContent`로 넣는다. `innerHTML`에 그대로 넣지 않는다.

샘플 리뷰가 필요하면 `dev` 프로필에서만 도는 자기 `ApplicationRunner`를 `review/` 안에 만든다. 샘플 상품에는 지어낸 평점이 없다(모두 0점, 0개). 샘플 리뷰를 넣은 상품은 `updateRating`으로 평점을 리뷰 기준으로 맞춘다(`review/dev/DevReviewLoader`).

## 2. 정책 안내

`GET /policies/{name}`에서 `terms`, `privacy`, `refund`, `safe-trade` 네 페이지를 보여 준다. 다른 이름은 `notFound`다. 내용은 스펙 6.2(약관·개인정보 동의), 6.4(탈퇴), 7.2(환불), 7.5(외주)을 바탕으로 쓰고 맨 위에 "수업 과제용 초안입니다"를 표시한다.

## 3. 오류 페이지

`templates/error/403.html`, `404.html`, `500.html`을 만든다. 무엇이 잘못됐는지와 어디로 갈 수 있는지만 쓰고, 내부 정보는 보여 주지 않는다. 그 밖의 상태 코드를 위한 대체 페이지로 `error/4xx.html`과 `error/5xx.html`도 만든다. 공통 레이아웃의 `head`, `gnb`, `footer`를 쓴다.

## 테스트

- 구매자는 리뷰를 쓸 수 있고 평점이 갱신된다.
- 구매하지 않은 회원은 403, 같은 상품에 두 번 쓰면 409, 비회원의 쓰기는 401이다.
- 다른 사람의 리뷰를 고치면 403, 판매자가 아니면 답글을 쓸 수 없다.
- `/policies/terms`는 200, `/policies/unknown`은 404다.
- 테스트에서 구매 완료 주문을 만들려면 `testProducts.published(seller, "제목", 29_000)`로 공개 상품을 만들고(승인된 버전과 등급 하나가 딸려 온다) `testProducts.firstTier(product)`로 등급을 얻은 뒤, `orderService.create(buyer.getId(), tier.getId())`와 `orderService.pay(orderId, buyer.getId(), true)`를 부른다. 결제는 `FakePaymentGateway`가 받는다. 이때 `@Autowired OrderService orderService`를 직접 주입해야 하고(`IntegrationTestBase`에는 없다), `pay`는 `@Transactional` 테스트 메서드나 `TransactionTemplate` 안에서 부르면 안 된다(자체 READ COMMITTED 트랜잭션이 필요해 `IllegalStateException`이 난다).
