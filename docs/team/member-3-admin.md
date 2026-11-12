# 팀원 3: 관리자, 제작자 목록

담당 `kiimth236`, 브랜치 `feat/admin`. 이 브랜치에서 작업하고 `main`으로 PR을 보낸다.

폴더는 `admin/`, `creator/`, 템플릿은 `templates/admin/`, `templates/creator/`를 쓴다. 먼저 `docs/team/README.md`를 읽는다. 스펙 7.10장이 기준이다. 시안은 `design/admin.html`과 `design/index.html`의 제작자 카드다. 테이블을 만들지 않는다.

`/admin/**`와 `/api/admin/**`는 이미 관리자만 들어올 수 있다. 시험은 admin@example.com으로 한다.

## 1. 관리자 (`GET /admin`, X01)

시안의 분쟁, 신고, 정산, 설정 탭은 뺀다. 요약, 상품 심사, 회원 탭만 만든다.

- **요약:** 심사 대기 상품 수, 전체 회원 수, 이번 주 주문 수(`PAID`와 `CONFIRMED` 주문을 `paidAt` 기준으로 센다).
- **상품 심사:** `status = IN_REVIEW` 상품 목록(상품, 판매자, 유형, 요청 시각은 `Product.updatedAt`). 상품 보기 링크는 `/products/{id}`다.
  - `POST /api/admin/products/{id}/approve`: `ProductService.approve(id)`를 호출한다.
  - `POST /api/admin/products/{id}/reject`: 본문 `{ "reason": "사유" }`로 `ProductService.reject(id, reason)`을 호출한다.
  - 승인과 반려 규칙, 판매자 알림은 이 메서드가 처리한다. 상태를 직접 바꾸지 않는다.
  - 새 버전으로 재심사에 들어온 상품은 M02에서 '심사 대기' 버전을 내려받아 확인한 뒤 승인한다. 승인하면 그 버전이 기존 구매자에게 열린다.
- **회원:** 닉네임, 이메일, 역할, 상태, 가입일. 조회 전용이다. 이메일은 `k***@example.com`처럼 앞 글자만 보이게 가린다. 탈퇴 회원은 이메일이 null이니 빈칸으로 둔다. 페이지당 20개로 나눈다.

## 2. 제작자 목록 (`GET /creators`, O05)

누구나 볼 수 있다. 판매자 카드(닉네임, headline, 기술 스택, 외주 가능 여부)를 보여 주고, 카드를 누르면 `/creators/{userId}`로 간다. 프로필 페이지는 프로젝트 리드가 만든다.

- `SellerProfile`과 `User`를 조인하고, `User.status = ACTIVE`만 보여 준다.
- 파라미터: `q`(닉네임, headline 검색), `tech`(기술 스택), `available=true`(외주 가능만). 페이지당 12개다.
- 결과가 없으면 "조건에 맞는 제작자가 없습니다"를 보여 준다.
- 평점은 `PUBLISHED` 상품만 대상으로, 판매자 상품의 `ratingAvg`, `ratingCount`로 가중 평균해 보여 준다. `review` 테이블을 읽지 않는다.

## 테스트

- 관리자가 승인하면 상품이 `PUBLISHED`가 되고, 반려 사유가 비면 400이다.
- 일반 회원의 `/admin`은 403, `/api/admin/products/1/approve`는 403이다.
- 회원 목록에 전체 이메일이 나오지 않는다.
- `/creators`는 비회원도 열 수 있고, 탈퇴한 판매자는 나오지 않는다.
