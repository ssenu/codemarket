# Codemarket 과제 구현 설계 (Spec)

- 작성일: 2026-11-07
- 제출일: 2026-12-01
- 상태: 확정 (Sonnet 5.5, Docker 실행, 조기 진행 반영)
- 제품 배경과 장기 로드맵: [2026-11-04-codemarket-design.md](2026-11-04-codemarket-design.md). 두 문서가 다르면 **이 문서가 우선**한다.
- 화면 자료: `docs/screen-flow.html`, `design/*.html`

---

## 1. 목표와 범위

웹 프로그래밍 수업 기말 과제로 Codemarket을 구현한다. 제출 뒤에도 기능을 더 붙여 실제로 쓸 계획이므로, 과제에서만 통하는 지름길은 피한다.

**성공 기준**
- 핵심 흐름 4개가 실제 DB로 끝까지 동작한다: 기성품 구매, 제작자 지정 외주, AI 견적에서 외주까지, 판매자 상품 등록과 정산.
- 금액 계산, 상태 변경, 권한 테스트가 모두 통과한다.
- 12월 1일 이전에 `docker compose up`으로 실행해 시연할 수 있다.

| 구분 | 내용 |
|---|---|
| 실제 동작 | 가입·로그인, 비밀번호 찾기·변경, 탈퇴, 프로필, 상품 등록·심사·목록·상세, 구매, 라이선스, 다운로드, 환불(구매 확정 전), 리뷰, 이슈·댓글, AI 견적·추천, 외주 요청·제안, 채팅, 견적, 계약, 마일스톤, 사이트 내 알림, 판매자 대시보드, 관리자 |
| 모의 처리 | 결제(돈이 움직이지 않음), 에스크로(DB 상태와 계산값), 정산 지급(계산값 표시) |
| 설정으로 나중에 켬 | 가입 이메일 인증과 실제 메일 발송 (사이트 이름 확정 뒤) |
| 제외 | 소셜 로그인, 본인인증, 정산 계좌, 이메일 알림, 신고, 분쟁, 진행 중 계약 해지, 구매 확정 후 환불, 이슈 공감·라벨·이미지 첨부, 기기 사용 수, 라이선스 증서 PDF, 외주 상호 리뷰, 외주 요청 첨부파일, 업로드 파일 악성코드 검사, 배포 |

제외 항목 중 실제 공개 전에 꼭 필요한 것은 15장에 따로 적는다.

---

## 2. 기술 스택

수업 실습 코드(`JinYongHwa/web_programming_2026_02`의 `blog02`)를 기준으로 맞춘다.

| 영역 | 선택 | 수업 코드와의 관계 |
|---|---|---|
| 언어·빌드 | Java 21, Gradle 9.7.1 | 동일 |
| 프레임워크 | Spring Boot 4.1.1, Web MVC, Thymeleaf, Data JPA | 동일 |
| DB | MySQL 8.0, `mysql-connector-j` | 동일 |
| 화면 | 서버 렌더링 HTML + `fetch` | 동일 |
| CSS | 기존 `design/assets/style.css`, Pretendard | 수업은 Bootstrap. `.btn`, `.card`, `.badge`, `.table` 이름이 충돌하므로 쓰지 않는다 |
| 보안 | Spring Security | 추가. 템플릿은 `currentUser` 모델 값을 쓰므로 Thymeleaf 보안 확장은 넣지 않는다 |
| 입력 검증 | `spring-boot-starter-validation` | 추가 |
| 마크다운 | `org.commonmark:commonmark` (구현 시점의 최신 안정판) | 추가 |
| AI | 공식 Java SDK `com.anthropic:anthropic-java` | 추가 |
| 실행 환경 | Docker Compose (앱 컨테이너 + MySQL 8.0 컨테이너) | 추가. 수업은 로컬 MySQL |

**start.spring.io 설정**: Gradle - Groovy, Java, Boot 4.1.2(목록에 4.1.1이 없음), Group `kr.ac.mjc`, Artifact `codemarket`, Jar, YAML, Java 21. Dependencies는 Spring Web, Spring Data JPA, Thymeleaf, MySQL Driver, Spring Security, Validation. 생성 후 `build.gradle`의 Boot 버전을 4.1.1로, Gradle Wrapper를 9.7.1로 바꾼다.

**수업 코드에서 따르지 않는 것**

| 수업 코드 | 이 프로젝트 | 이유 |
|---|---|---|
| 비밀번호 평문 저장·조회 | BCrypt 해시 | 유출 시 피해 |
| 로그인 응답에 `User` 전체 포함 | 응답 DTO, 비밀번호 필드 제외 | 비밀번호 노출 |
| 로그인 상태를 저장하지 않음 | Spring Security 세션 | 권한 처리 필요 |
| 이메일이 기본키 | 숫자 `id` | 이메일 변경, 탈퇴 익명화 |
| 실패해도 HTTP 200 | 상태 코드 구분 | 공통 오류 처리 |
| 비밀번호를 `application.yaml`에 기록 | Git 제외 `.env`와 환경변수 | 저장소 노출 |
| 엔티티를 JSON으로 직접 응답 | 응답 DTO | 연관관계 순환 참조, 지연 로딩 오류 |

코드 구조(`controller/service/repository/model/dto`)와 응답의 `success`, `message`는 수업과 같게 유지한다.

---

## 3. 프로젝트 구조

```
webStudyProject/            ← Git 저장소 루트
├─ .github/workflows/ci.yml
├─ .gitignore               ← .superpowers/, .env, 빌드 산출물 제외
├─ .env.example             ← 환경변수 예시. 복사해서 .env로 쓴다
├─ CLAUDE.md                ← 프로젝트 요약, 협업 규칙, 폴더 구조, 팀원 역할
├─ docker-compose.yml       ← 앱과 MySQL 실행
├─ docker/mysql/init/       ← 테스트 DB 생성 SQL
├─ design/                  ← HTML 시안 (참고 자료로 보존)
├─ docs/                    ← 스펙, 화면 설계, 계획, 팀원 작업 안내서(docs/team/)
└─ codemarket/              ← Spring Boot 프로젝트
   ├─ Dockerfile
   └─ src/main/
      ├─ java/kr/ac/mjc/codemarket/
      │  ├─ common/         보안, 공통 응답, 예외, 파일, 메일, 마크다운
      │  ├─ user/           계정, 프로필, 판매자 등록, 탈퇴
      │  ├─ market/         상품, 라이선스 등급, 버전
      │  ├─ order/          주문, 결제, 라이선스, 다운로드
      │  ├─ issue/          이슈, 댓글
      │  ├─ ai/             AI 견적, 추천
      │  ├─ outsourcing/    요청, 제안, 채팅, 견적, 계약, 마일스톤
      │  ├─ notification/   알림
      │  ├─ review/         리뷰 (팀원 1)
      │  ├─ policy/         정책 안내, 오류 페이지 (팀원 1)
      │  ├─ seller/         판매자 대시보드, 정산 (팀원 2)
      │  ├─ admin/          관리자 (팀원 3)
      │  └─ creator/        제작자 목록 (팀원 3)
      └─ resources/
         ├─ application.yaml
         ├─ templates/      layout/, 기능별 폴더
         └─ static/         css/style.css, js/app.js, js/api.js, js/review.js
```

각 기능 폴더 안은 수업과 같은 `controller/service/repository/model/dto`로 나눈다.

### 3.1 설정값

Git에 올라가는 `application.yaml`에는 비밀값을 넣지 않고 환경변수를 읽는다. Docker Compose는 Git에서 제외되는 `.env`를 읽어 컨테이너에 넘긴다. 저장소에는 예시 파일 `.env.example`을 둔다. 개발용 DB 비밀번호처럼 공개되어도 되는 기본값만 `application.yaml`에 둔다.

**실행 방법**
- 전체 실행: `docker compose up --build` (앱 8080, DB 3307)
- 개발 중 빠른 실행: `docker compose up -d db` 후 `./gradlew bootRun`
- DB의 호스트 포트를 3307로 두는 이유: 이 PC의 MySQL80 서비스가 3306을 쓰고 있다.

| 키 | 기본값 | 의미 |
|---|---|---|
| `app.name` | `Codemarket` | 서비스 이름. 화면과 메일이 이 값을 쓴다 |
| `app.base-url` | `http://localhost:8080` | 메일 링크의 주소 |
| `app.auth.email-verification-required` | `false` | 가입 시 이메일 인증 |
| `app.product.auto-approve` | `false` (`dev`는 `true`) | 심사 없이 공개 |
| `app.fee.market` | `0.15` | 마켓 수수료율 |
| `app.fee.outsourcing` | `0.10` | 외주 수수료율 |
| `app.fee.withholding` | `0.033` | 개인 판매자 원천징수율 |
| `app.fee.min-payout` | `10000` | 최소 지급액 |
| `app.payment.gateway` | `mock` | 결제 구현 선택 |
| `app.mail.gateway` | `log` | `log` 또는 `ssenu` |
| `app.mail.api-url`, `app.mail.api-key`, `app.mail.from-name` | 없음 | 실제 메일 발송 설정 |
| `app.google.client-id`, `app.google.client-secret` | 없음 | 환경변수 `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`으로만 넣는다. 둘 다 있을 때만 구글 로그인을 켠다(6.6) |
| `app.ai.api-key` | 없음 | 환경변수 `APP_AI_API_KEY`로만 넣는다. 비어 있으면 샘플 결과를 보여 준다 |
| `app.ai.model` | `claude-sonnet-5-5` | 사용할 모델 |
| `app.ai.hours.trivial`, `.low`, `.medium`, `.high` | `2`, `4`, `8`, `24` | 난이도별 작업 시간(시간) |
| `app.ai.hourly-rate.beginner`, `.intermediate`, `.expert` | `12000`, `25000`, `45000` | 개발자 수준별 시급(원): 대학생·초급, 중급, 전문 |
| `app.ai.daily-limit.guest`, `.member` | `3`, `20` | 하루 사용 횟수 |
| `app.ai.daily-limit.total` | `300` | 사이트 전체의 하루 AI 호출 수(성공과 보낸 뒤의 실패). 0보다 커야 한다 |
| `app.ai.max-concurrent` | `4` | 동시에 진행하는 AI 호출 수. 0보다 커야 한다 |
| `app.security.hash-salt` | 개발용 값 | IP 해시용 값. 실제 공개 때는 환경변수로 바꾼다 |
| `app.storage.root` | `${user.home}/codemarket-storage` | 업로드 파일 위치. 프로젝트 밖. 컨테이너에서는 볼륨 `/data/storage` |

시간대는 `Asia/Seoul`로 통일한다.

---

## 4. 역할 분담

| 담당 | 맡는 부분 | 화면 |
|---|---|---|
| 본인 (약 70%) | 프로젝트 기반, 계정, 상품, 구매, 이슈, AI, 외주, 알림 | S01, S02, 비밀번호 찾기, M01~M04, A01, O01~O04, 공개 요청 상세, U01, 내 상품 목록, P02 |
| 팀원 1 (약 10%) | 리뷰·별점·판매자 답글, 정책 안내, 404/500 페이지 | M02·O01의 리뷰 탭, `/policies/*`, 오류 페이지 |
| 팀원 2 (약 10%) | 판매자 대시보드, 정산 조회 | P01, P03 |
| 팀원 3 (약 10%) | 상품 승인·반려, 회원 목록, 운영 요약, 제작자 목록 | X01, `/creators` |

팀원 2의 집계 쿼리가 가장 어려우므로 SQL이 가장 편한 사람에게 맡긴다.

### 4.1 경계 규칙

1. 핵심 코드는 팀원 코드에 의존하지 않는다. 팀원 폴더를 통째로 지워도 구매, 외주, 이슈 흐름이 동작해야 한다.
2. 팀원에게 결제, 상태 변경 규칙, 권한 처리를 맡기지 않는다.
3. 팀원 1만 자기 테이블(`review`)을 만든다. 팀원 2와 3은 테이블을 만들지 않는다.
4. 핵심 데이터 조회는 자기 Repository의 읽기 전용 쿼리로 할 수 있다. 저장·변경은 제공된 메서드로만 한다.
5. 공통 파일은 고치지 않고 본인에게 요청한다: `SecurityConfig`, `templates/layout/`, `style.css`, `api.js`, `build.gradle`, 핵심 엔티티.

### 4.2 11월 12일까지 제공할 것

| 제공물 | 사용자 |
|---|---|
| `OrderQueryService.hasPurchased(userId, productId)` | 팀원 1 |
| `ProductService.updateRating(productId, avg, count)` | 팀원 1 |
| `ProductService.approve(productId)`, `reject(productId, reason)` | 팀원 3 |
| `@AuthenticationPrincipal UserPrincipal` (id, nickname, role) | 전원 |
| `ApiResponse`, `BusinessException`, `api.js`, 공통 레이아웃 | 전원 |
| 핵심 엔티티 23개 중 22개와 샘플 데이터 | 전원 |
| 팀원별 작업 안내서(`docs/team/`): 화면, 테이블, 쓸 수 있는 메서드, 완료 기준 | 해당 팀원 |

---

## 5. 데이터 모델

### 5.1 공통 규칙

- 모든 테이블에 `id BIGINT AUTO_INCREMENT`, `created_at`이 있다. 값이 바뀌는 테이블에는 `updated_at`도 있다.
- 금액은 `BIGINT` 원 단위. 수수료와 원천징수의 원 미만은 버린다. 요율 계산은 `BigDecimal`로 한다.
- 수수료율은 결제 시점의 값을 `orders`, `contract`에 저장한다.
- 엔티티에 공개 setter를 두지 않고 `milestone.approve()` 같은 메서드로만 상태를 바꾼다. 잘못된 순서면 `BusinessException`(409)을 던진다.
- `product`, `orders`, `contract`, `milestone`에 `@Version`을 둔다.
- JSON 컬럼(`quote.milestones`, `ai_estimate.result`)은 엔티티에서 `String`으로 두고 서비스에서 변환한다.
- `order`는 SQL 예약어라 `orders`, `user`도 맞춰서 `users`로 한다.

### 5.2 테이블 23개

**계정·공통**

| 테이블 | 컬럼 | 제약·비고 |
|---|---|---|
| `users` | email, password_hash, nickname, bio, avatar_file_id, role(`USER`,`ADMIN`), status(`ACTIVE`,`WITHDRAWN`), email_verified_at, terms_agreed_at, marketing_agreed, failed_login_count, locked_until, withdrawn_at | email unique, email과 password_hash는 탈퇴 시 null |
| `seller_profile` | user_id, seller_type(`INDIVIDUAL`,`BUSINESS`), headline, bio, portfolio_url, outsourcing_available, price_min, price_max | user_id unique. 행이 있으면 판매자. 보조 테이블 `seller_tech_stack` |
| `email_token` | email, purpose(`SIGNUP`,`PASSWORD_RESET`), token_hash, attempt_count, request_ip_hash, expires_at, verified_at, used_at | index (email, purpose, created_at) |
| `stored_file` | owner_id, original_name, storage_key, size_bytes, content_type, is_public | storage_key unique |
| `notification` | user_id, type, message, link, read_at | index (user_id, read_at) |

**마켓**

| 테이블 | 컬럼 | 제약·비고 |
|---|---|---|
| `product` | seller_id, type(`EXECUTABLE`,`SOURCE`), category, title(60), summary(120), description(MEDIUMTEXT), demo_url, status, reject_reason, min_price, rating_avg, rating_count, sales_count, published_at, version | index (status, category). 보조 테이블 `product_screenshot`, `product_os`, `product_tech_stack` |
| `license_tier` | product_id, tier(`PERSONAL`,`COMMERCIAL`,`EXTENDED`,`KEY`), price, device_limit, is_active | 실행파일은 `KEY`만, 소스코드는 나머지 셋만. 판매된 등급은 비활성화만 가능 |
| `product_version` | product_id, version, changelog, file_id, approved_at | unique (product_id, version) |
| `orders` | buyer_id, product_id, license_tier_id, amount, fee_rate, fee_amount, status, refund_policy_agreed_at, paid_at, confirmed_at, refunded_at, version | index (buyer_id, status), (product_id, status) |
| `license` | order_id, license_key, device_limit, revoked_at | order_id unique, license_key unique |
| `payment` | order_id, contract_id, payer_id, amount, method, gateway, gateway_tx_id, status(`PAID`,`REFUNDED`), paid_at, refunded_at | order_id와 contract_id 중 하나만 값이 있음. gateway_tx_id unique |
| `review` (팀원 1) | product_id, author_id, rating(1~5), body, seller_reply, seller_replied_at | unique (product_id, author_id) |

**이슈**

| 테이블 | 컬럼 | 제약·비고 |
|---|---|---|
| `issue` | product_id, author_id, type(`BUG`,`ENHANCEMENT`,`QUESTION`), title, body, environment, status, is_private, affected_version_id, resolved_version_id, reject_reason, reopened, first_seller_reply_at, resolved_at | index (product_id, status) |
| `issue_comment` | issue_id, author_id, kind(`COMMENT`,`STATUS_CHANGE`), body | 상태 변경 기록도 여기에 남긴다 |

**AI**

| 테이블 | 컬럼 | 제약·비고 |
|---|---|---|
| `ai_estimate` | user_id, ip_hash, input, platform, result(JSON), min_price, max_price, min_weeks, max_weeks | index (user_id, created_at), (ip_hash, created_at). user_id는 비회원이면 null. platform은 `Platform` 이름이고 "잘 모르겠어요"면 null. result는 기능(이름·설명·난이도), 변동 요인, 카테고리, 태그 |

**외주**

| 테이블 | 컬럼 | 제약·비고 |
|---|---|---|
| `outsourcing_request` | client_id, target_seller_id, title, body, platform(`WEB`,`MOBILE`,`PC`,`OTHER`), budget_min, budget_max, due_date, status(`OPEN`,`MATCHED`,`CLOSED`), ai_estimate_id | target_seller_id가 null이면 공개 요청 |
| `proposal` | request_id, seller_id, price, message, status(`SUBMITTED`,`SELECTED`) | unique (request_id, seller_id) |
| `chat_room` | client_id, seller_id, request_id, client_last_read_id, seller_last_read_id, last_message_at | 같은 의뢰인·제작자·요청이면 기존 방을 재사용 |
| `message` | room_id, sender_id, type(`TEXT`,`FILE`,`QUOTE`,`CONTRACT`,`DELIVERY`,`SYSTEM`), body, file_id, quote_id, contract_id, delivery_id, masked | index (room_id, id). 수정·삭제 API 없음 |
| `quote` | room_id, seller_id, total, milestones(JSON), revision_limit, deliverables, status(`SENT`,`ACCEPTED`,`DECLINED`,`SUPERSEDED`) | 새 견적을 보내면 이전 `SENT`는 `SUPERSEDED` |
| `contract` | quote_id, client_id, seller_id, room_id, request_id, title, total, fee_rate, status, terms_snapshot, revision_limit, client_agreed_at, seller_agreed_at, client_signature_type, client_signature, seller_signature_type, seller_signature, paid_at, completed_at, version | quote_id unique |
| `milestone` | contract_id, seq, title, description, amount, due_date, status, delivered_at, approved_at, auto_approved, version | unique (contract_id, seq) |
| `delivery` | milestone_id, note, link, file_id, revision_reason | note, link, file 중 하나는 필수 |

### 5.3 상태 흐름

```
product    DRAFT → IN_REVIEW → PUBLISHED ⇄ HIDDEN
           IN_REVIEW → REJECTED → DRAFT
           PUBLISHED, HIDDEN → IN_REVIEW (수정 후 재심사)
orders     PENDING_PAYMENT → PAID → CONFIRMED
           PAID → REFUNDED
contract   DRAFT → PENDING_PAYMENT → IN_PROGRESS → COMPLETED
           DRAFT, PENDING_PAYMENT → CANCELLED
milestone  PENDING → IN_PROGRESS → DELIVERED → APPROVED
           DELIVERED → REVISION_REQUESTED → IN_PROGRESS
issue      OPEN → ACKNOWLEDGED → IN_PROGRESS → RESOLVED
           OPEN, ACKNOWLEDGED, IN_PROGRESS → REJECTED
           RESOLVED, REJECTED → OPEN (작성자 재오픈, 1회)
```

---

## 6. 계정

### 6.1 로그인과 세션

- 로그인과 로그아웃은 Spring Security의 일반 폼(`POST /login`, `POST /logout`)을 쓴다.
- 비밀번호는 BCrypt로 저장한다. 8자 이상 72바이트 이하, 영문과 숫자를 포함해야 한다.
- 5회 연속 실패하면 10분 잠근다.
- 세션은 30분 유지, 쿠키는 HttpOnly와 SameSite=Lax. 실제 공개 때 Secure를 켠다.
- `SessionRegistry`로 비밀번호 변경·탈퇴 시 해당 회원의 다른 세션을 끊는다.
- `dev`와 운영의 첫 관리자 계정은 샘플 데이터 또는 DB에서 직접 `role`을 바꿔 만든다.

### 6.2 가입 인증

인증이 켜져 있을 때의 흐름이다. 시안의 안내 문구도 이 흐름에 맞게 바꾼다.

1. `POST /api/auth/email-code`: 6자리 코드를 `SecureRandom`으로 만들어 해시로 저장하고 메일을 보낸다. 이미 가입된 이메일이면 코드 대신 안내 메일을 보내되 응답은 같다.
2. `POST /api/auth/email-code/verify`: 맞으면 세션에 인증된 이메일을 30분간 저장한다. 코드는 10분 유효, 5회 틀리면 폐기한다.
3. `POST /api/auth/join`: 세션의 인증 이메일과 같아야 계정을 만든다. 인증 전에는 `users` 행을 만들지 않는다.

인증이 꺼져 있으면 3단계만 실행한다. 이때 중복 이메일은 409로 응답한다. 이용약관, 개인정보, 만 14세 이상 동의는 필수이며 `terms_agreed_at`에 기록한다.

### 6.3 비밀번호

- **찾기:** 해시로 저장하므로 기존 값을 보여 줄 수 없다. 찾기는 곧 재설정이다.
  1. `POST /api/auth/password/forgot`: 가입 여부와 관계없이 같은 응답과 같은 발송 제한을 적용한다. 32바이트 랜덤 토큰을 만들어 해시로 저장하고, 가입된 이메일이면 링크 메일을 보낸다.
  2. `/password/reset?token=`에서 새 비밀번호를 입력하고 `POST /api/auth/password/reset`을 호출한다. 토큰은 30분 유효, 1회용이다. 성공하면 그 회원의 다른 재설정 링크를 모두 무효로 하고, 모든 세션을 끊는다.
- **변경:** U01 설정에서 현재 비밀번호와 새 비밀번호를 입력한다(`PATCH /api/me/password`). 현재 세션 외에는 로그아웃되고, 남아 있는 재설정 링크도 무효가 된다.
- **이메일 비교:** 앞뒤 공백을 지우고 소문자로 바꿔 저장한다. ASCII 주소만 받고, 이메일 컬럼은 `utf8mb4_bin`으로 비교한다. MySQL 기본 정렬은 `í`와 `i`를 같게 보므로, 그대로 두면 비슷한 글자의 주소로 남의 계정 재설정 메일을 받을 수 있다.

### 6.4 탈퇴

- `DELETE /api/me`에 비밀번호를 함께 보낸다. 비밀번호 없는 구글 계정은 확인 문구를 보낸다(6.6).
- 다음 중 하나라도 있으면 409로 거절하고 이유를 알려 준다: 의뢰인이나 제작자로 맺은 `IN_PROGRESS` 계약, `PAID` 상태의 판매 주문.
- 행을 지우지 않고 익명화한다: email, password_hash, avatar, bio를 지우고 nickname을 "탈퇴한 회원"으로, status를 `WITHDRAWN`으로 바꾼다. 같은 이메일로 다시 가입할 수 있다.
- 판매 상품은 심사 중인 것까지 `HIDDEN`으로 바꾼다. 이미 산 사람의 다운로드는 유지한다. 제작자 목록과 AI 추천에서 제외한다.
- `DRAFT`, `PENDING_PAYMENT` 계약은 `CANCELLED`로, 열린 외주 요청(내가 올린 것과 나를 지정한 것)은 `CLOSED`로 바꾼다. 탈퇴한 상대에게는 메시지와 견적을 보낼 수 없고, 탈퇴한 판매자의 제안은 고를 수 없다.
- 거래·계약·채팅 기록은 남긴다(기존 스펙 9.4). 본인의 구매 내역에는 더 이상 접근할 수 없으므로 탈퇴 확인 창에서 알린다.

### 6.5 판매자 등록

본인인증과 정산 계좌를 뺐으므로 U01 설정 탭에서 유형, 소개, 기술 스택을 입력하면 바로 판매자가 된다. 등록 즉시 세션의 권한을 갱신한다. 판매자 프로필 수정도 같은 탭에서 한다. 포트폴리오 주소는 비우거나 `http://`·`https://` 주소만 저장한다(O01이 그 주소만 링크로 그린다. 다른 값은 400).

---

### 6.6 구글 로그인 (2026-11-11 추가)

- 키가 있을 때만 켠다. 없으면 앱은 그대로 뜨고 로그인·가입 화면에 "Google로 계속하기"가 없다. scope는 `openid email profile`, 콜백은 `{baseUrl}/login/oauth2/code/google`.
- `/oauth2/authorization/google?next=`: next는 `ReturnPath`로 검사해 세션에 둔다. 성공하면 폼 로그인과 같은 세션(UserPrincipal, 세션 ID 교체, SessionRegistry, 로그인 시도 초기화)을 만들고 next, 저장된 요청, `/home` 순으로 보낸다.
- 계정 연결(`users.google_sub`, nullable unique): sub로 찾으면 그 계정. 없으면 구글이 확인한 이메일(`email_verified`)일 때만 같은 이메일 계정에 연결한다. 확인되지 않은 이메일은 연결도 가입도 하지 않고 로그인 화면에서 안내한다. 다른 구글 계정과 이미 연결된 계정은 바꾸지 않는다. 탈퇴하면 `google_sub`도 지운다.
- 같은 이메일 계정이라도 그 계정의 이메일 확인(`email_verified_at`)이 없으면 연결하지 않는다(이메일 인증이 꺼져 있을 때 남의 이메일로 먼저 가입해 둔 계정을 막는다). 로그인 화면에서 비밀번호 찾기로 이메일을 확인한 뒤 다시 오라고 안내하고, 새 계정도 만들지 않는다. 비밀번호 재설정 메일의 토큰을 쓰면 이메일 확인으로 친다.
- 콜백 뒤 로그인을 마치지 못하면(그사이 탈퇴 등) 세션을 버리고 `/login?google=failed`로 보낸다. 구글 액세스 토큰은 저장하지 않는다.
- 처음 온 사람(확인된 이메일, 계정 없음): 세션에 가입 대기(10분)만 두고 `/join/google`에서 닉네임과 필수 동의를 받는다(구글 이름은 초기값으로 쓰지 않는다). `POST /api/auth/join/google`이 비밀번호 없는 계정을 만들고 로그인시킨다. 대기가 없거나 지나면 400, 이미 로그인했거나 그새 같은 이메일·구글 계정이 가입했으면 409. 닉네임은 일반 가입과 같은 규칙이라 중복을 허용한다.
- 비밀번호 없는 계정: 폼 로그인은 일반 실패. 비밀번호는 비밀번호 찾기(메일)로 만든다. 설정의 비밀번호 변경은 그 안내를 보여 주고, 탈퇴는 비밀번호 대신 확인 문구 "탈퇴합니다"를 받는다.

## 7. 기능 규칙

### 7.1 상품

- 판매자는 임시 저장(`DRAFT`) 후 `POST /api/products/{id}/submit`으로 심사를 요청한다. `app.product.auto-approve`가 켜져 있으면 바로 `PUBLISHED`가 된다.
- `REJECTED` 상품을 수정하면 `DRAFT`로 돌아간다. `IN_REVIEW` 상품은 수정할 수 없다(409).
- `PUBLISHED`나 `HIDDEN` 상품을 수정하거나 새 버전을 올리면 저장과 동시에 `IN_REVIEW`가 되어 목록에서 빠진다. 기존 구매자의 다운로드는 유지한다. 새 버전은 상품이 승인될 때 함께 승인되고, 그 전까지 구매자는 마지막으로 승인된 버전을 받는다. 판매자와 관리자는 승인 전 버전도 받는다.
- 파일 제한: 스크린샷 이미지(PNG, JPEG, WebP) 5MB, 1~10장. 상품 파일 500MB(S3 전환 때 기존 스펙의 2GB로 복원). 채팅·납품 파일 100MB.
- 가격은 등급마다 0원(무료)이거나 1,000원 이상이다(1~999원과 음수는 400). 0원 등급은 "무료"로 표시한다. `product.min_price`는 활성 등급의 최저가로 저장 시 갱신한다.
- 목록 검색은 제목과 요약의 `LIKE`, 필터는 카테고리·유형·가격·OS·기술 스택, 정렬은 최신·인기·평점·가격, 페이지당 20개.

### 7.2 구매

1. `POST /api/orders`: `PENDING_PAYMENT` 주문을 만든다. 같은 등급의 결제 전 주문이 있으면 재사용한다. 이미 `PAID`나 `CONFIRMED`면 409, 본인 상품이면 403.
2. `/checkout/{orderId}`에서 환불 제한 고지에 동의하고 `POST /api/orders/{id}/pay`를 호출한다. 동의 시각을 저장하고 `PaymentGateway`로 결제한 뒤 `PAID`로 바꾼다. 수수료율 저장, 라이선스 발급, `sales_count` 증가도 같은 트랜잭션에서 한다.
3. **구매 확정(`CONFIRMED`):** 첫 다운로드, 라이선스 키 보기, 결제 후 7일 경과 중 가장 빠른 때. U01은 키를 가려서 보여 주고, "키 보기"(`POST /api/orders/{id}/license/reveal`)를 누르면 확정된다.
4. **환불:** `PAID` 상태에서만 가능하다(`POST /api/orders/{id}/refund`). 라이선스를 폐기하고 `sales_count`를 줄인 뒤 `REFUNDED`로 바꾼다.
5. **무료 받기:** 가격이 0원인 등급은 "무료로 받기"(`POST /api/orders/free`)로 결제 화면 없이 받는다. 0원 주문을 만들어 바로 `CONFIRMED`로 바꾸고 라이선스를 발급하며 `sales_count`를 올린다. 결제 기록, 환불 동의, 수수료는 없고 환불할 수 없다. **0원이 아닌 등급이면 400**(결제 없이 유료를 받는 우회 차단)이고, 같은 상품을 이미 가졌으면 409, 본인 상품이면 403이다. 0원 등급은 `POST /api/orders`와 `/pay`로 처리하지 않는다(400). 마켓 필터 "무료만"(`/market?free=true`)은 `min_price`가 0인 상품만 보인다.

라이선스 키는 실행파일과 소스코드 모두 발급한다. 소스코드에서는 라이선스 번호로 표시한다. 형식은 `XXXX-XXXX-XXXX-XXXX`, `SecureRandom`으로 만든다.

### 7.3 이슈

- 작성은 `PAID` 또는 `CONFIRMED` 주문이 있는 구매자만 한다. 공개 상품의 이슈는 누구나 본다.
- 비공개 이슈는 작성자, 판매자, 관리자만 본다. 다른 사람에게는 목록과 이슈 수에서도 빠진다(판매자 전체의 응답률과 평균 해결 시간, 그 답한 이슈/대상 수에는 비공개 이슈도 들어간다). 비공개 전환은 판매자가 한다.
- 댓글은 구매자, 판매자, 관리자가 쓴다. 판매자의 첫 댓글 시각을 `first_seller_reply_at`에 저장한다.
- `RESOLVED`는 해결 버전, `REJECTED`는 사유가 필수다. 상태가 바뀌면 `issue_comment`에 `STATUS_CHANGE`로 남긴다.
- 이슈 응답률 = 등록 후 72시간 안에 판매자가 답한 이슈 수 ÷ (판매자가 답했거나 등록 후 72시간이 지난 이슈 수).
- 공개되지 않은(숨김·재심사 중) 상품의 이슈는 그 상품의 구매자, 판매자, 관리자만 보고 쓴다. 구매자는 다운로드와 함께 이슈도 계속 쓴다(7.1).
- 상태 변경과 비공개 전환은 판매자만 한다. 열림 → 확인됨 → 진행 중 → 해결됨 순서이고, 닫히기 전이면 언제든 반려할 수 있다. 발생 버전과 해결 버전은 구매자에게 열린(승인된) 버전에서만 고른다.
- "답했다"는 판매자의 첫 댓글이다. 상태 변경만으로는 답한 것으로 세지 않는다. 72시간째의 답도 기한 안이다. 평균 해결 시간은 최근 90일 안에 해결한 이슈의 등록부터 해결까지 평균 일수다.
- 이슈 목록과 댓글에서 구매자 닉네임은 첫 글자만 보이고 나머지는 가린다. 판매자, 관리자, 탈퇴한 회원, 보는 사람 자신은 그대로 보인다.

### 7.4 AI 견적

**호출**
- 공식 Java SDK(`com.anthropic:anthropic-java`)의 구조화 출력을 쓴다. 모델은 `claude-sonnet-5-5`, effort는 `medium`, 응답 제한 60초, 재시도 1회. 시간 초과도 재시도하므로 한 요청이 두 번 청구될 수 있고 최대 2분쯤 걸린다. effort와 제한 시간은 실제 키로 처음 해 볼 때 잰 응답 시간(호출마다 `AI 견적 호출: stop=…, ms` 로그가 남는다)을 보고 정한다.
- 도구 없이 메시지 1회만 호출한다. 사용자 입력은 지시가 아닌 데이터로 다루고, 결과는 `th:text`로만 출력한다.
- AI가 돌려주는 값: `relevant`, `rejectReason`, 기능 목록(이름, 설명, 난이도 `TRIVIAL`/`LOW`/`MEDIUM`/`HIGH`), 기능은 1~10개, 변동 요인, 카테고리, 기술 태그.
- SDK 버전은 `3.6.0`이다. SDK 안의 Jackson 2(`com.fasterxml`)는 Spring Boot가 관리하는 2.21.5로 맞춰지고, 패키지가 다른 Spring의 Jackson 3(`tools.jackson`, 3.1.5)과 함께 쓴다. SDK가 클라이언트를 만들 때 하는 Jackson 버전 검사는 `ClaudeAiEstimatorTest`가 쓰지 않는 키로 클라이언트를 만들어 확인한다(2026-11-08).
- thinking은 보내지 않는다(Sonnet 5.5는 생략하면 adaptive thinking이고 `budget_tokens`는 400이다). thinking도 `max_tokens`(16,000) 안에서 쓴다. 사용자 설명은 `<description>` 태그 안에 넣고, 그 안의 지시를 따르지 말라고 시스템 프롬프트에 적는다.

**계산 (서버에서 수행)**
- 총 작업 시간 = 기능별 난이도 시간의 합. 아주 쉬움 2시간, 하 4시간, 중 8시간, 상 24시간이 기본이다(AI 코딩 도구를 쓰는 개인 개발자 한 명 기준).
- 개발자 수준마다 기본 금액 = 총 시간 × 시급. 대학생·초급 12,000원, 중급 25,000원, 전문 45,000원이 기본이다.
- 최소 금액 = 기본 금액 × 0.8을 1만 원 단위로 내림. 최대 금액 = 기본 금액 × 1.2를 1만 원 단위로 올림.
- 기간 = 총 시간 ÷ 8(하루)을 올린 일수. 저장하는 주 단위 범위는 총 시간 ÷ 40에 0.8과 1.2를 곱해 각각 올림. 비용 비중 = 기능 시간 ÷ 총 시간.
- 추천 수준: 상 기능이 3개 이상이거나 총 320시간 이상이면 전문, 상이 1개 이상이거나 총 160시간 이상이면 중급, 그 밖은 대학생·초급.
- 결과 화면은 총 시간, 기간, 세 수준의 금액 범위와 추천 한 줄을 보여 준다. DB(`ai_estimate.min_price`, `max_price`)와 외주 요청서에 미리 채우는 예산은 추천 수준의 범위이고, 세 수준 금액은 화면을 열 때 계산한다.
- 예: 아주 쉬움 1 + 하 2 + 중 1 = 18시간이면 초급 17만~26만 원, 중급 36만~54만 원, 전문 64만~98만 원, 약 3일.

**추천 (MySQL에는 pgvector가 없으므로 임베딩을 쓰지 않음)**
- 상품: `PUBLISHED` 중 카테고리가 같거나 기술 태그가 겹치는 것을 평점순으로 3개.
- 제작자: 외주 가능한 판매자 중 기술 태그가 겹치는 사람을 평점순으로 3명. 없으면 같은 카테고리 상품의 판매자로 채운다.

**제한과 실패**
- 입력은 2,000자까지. 횟수는 `ai_estimate`의 오늘 저장 건수로 센다(비회원은 IP 해시 기준, 하루 3회. 회원은 20회).
- `relevant`가 false이거나 응답이 `refusal`이면 견적 없이 안내 문구를 보여 주고 저장하지 않는다. `stop_reason`이 `refusal`이면 내용을 읽지 않는다. 거절된 요청을 다른 모델로 다시 보내는 서버 측 폴백(`fallbacks`)은 켜지 않는다.
- 하루 횟수로 막지 못하는 호출은 서버 메모리(`AiCallGuard`)로 막는다. 한 사람(회원 또는 IP 해시)의 호출은 한 번에 하나만 받고(429), 저장되지 않았지만 요금이 나갔을 수 있는 호출(관련 없음, 거절, 보낸 뒤의 실패)은 하루 횟수만큼만 받는다. 키가 없어 보내지 않은 호출은 세지 않는다. 사이트 전체에도 한도를 둔다: 동시에 진행하는 호출은 `app.ai.max-concurrent`(기본 4)개까지이고 넘으면 429 "지금 견적 요청이 많습니다. 잠시 뒤 다시 시도해 주세요."를, 하루에 AI를 실제로 부른 시도(성공과 보낸 뒤의 실패)가 `app.ai.daily-limit.total`(기본 300)번이 되면 429 "오늘 준비된 AI 견적을 모두 썼습니다. 내일 다시 시도해 주세요."를 돌려준다. 두 값은 0보다 커야 앱이 시작한다. IPv6 주소는 앞 64비트가 같으면 한 사람으로 센다.
- 키가 없거나 호출이 실패하면 고정 샘플 결과를 "AI 연결에 실패해 예시를 보여 드립니다"라는 안내와 함께 보여 준다. 샘플은 저장하지 않고 횟수에도 넣지 않는다.
- 응답을 기다리는 동안 로딩 표시를 한다. 결과에는 항상 "참고용 예상치" 문구를 넣는다.
- 결과는 서버가 그린다. 저장되면 회원은 `/ai/estimate/{id}`, 비회원은 `/ai/estimate?result={id}`(현재 세션에서만)로 옮겨 가고, 고정 예시는 `/ai/estimate?sample`이다. 관련 없음과 거절은 입력 폼 아래에 안내만 보인다.

**외주 연결**
- 결과에서 외주 요청으로 넘어가면 입력 내용과 금액 범위를 요청서에 미리 채운다(`/outsourcing/new?estimateId=`, 추천 제작자의 "외주 요청"은 `sellerId=`도 붙는다). 본인 것이거나 현재 세션에서 만든 견적만 읽을 수 있다(현재 세션 규칙은 비회원으로 저장한 견적에만 적용된다). "현재 세션"은 세션에 남긴 견적 id 목록(최근 20개, `AiSessionEstimates`)으로 판단하고, 로그인해도 세션 속성이 옮겨져 남는다. 요청서는 `AiEstimateQueryService.prefill`로 읽는다. 고정 예시에는 `estimateId`를 붙이지 않는다.
- 저장된 결과 재열람(`/ai/estimate/{id}`)은 회원 본인만 할 수 있다.

### 7.5 외주

**요청**
- 지정 요청: 프로필의 "외주 요청"에서 요청서를 쓰면 요청과 채팅방을 만들고 제작자에게 알린다. 외주 받기를 켠 활동 중인 판매자만 받는다(판매자가 아니거나 탈퇴했으면 404, 외주를 받지 않으면 409).
- 공개 요청: 게시판에 올리면 판매자가 금액과 메시지로 제안한다. 제안 내용은 의뢰인과 해당 판매자만 보고, 다른 사람에게는 개수만 보인다. 의뢰인이 제안을 고르면 채팅방이 열린다. 여러 제안을 고를 수 있고, 같은 제안을 다시 고르면 같은 방이 열린다. 제안은 외주 받기를 켠 판매자가 요청마다 하나씩 보낸다. 지정 요청은 게시판에 보이지 않고, 요청 상세도 의뢰인과 그 제작자만 본다.
- 계약 결제가 끝나면 요청은 `MATCHED`가 된다. 의뢰인은 언제든 요청을 `CLOSED`로 마감할 수 있다.
- 상품 상세와 프로필의 "문의하기"는 요청 없이 채팅방만 연다. 같은 의뢰인과 판매자 사이의 문의 방은 하나만 두고 다시 쓴다. `request_id`가 null이라 유일 키로 막을 수 없으므로 의뢰인의 회원 행을 잠가 동시에 눌러도 하나만 만든다.
- AI 견적에서 넘어온 요청은 견적을 함께 저장한다(`ai_estimate_id`). 그 견적을 읽을 수 있을 때만 붙인다(7.4 외주 연결). 요청 상세에서 붙인 견적의 예상 금액과 "견적 다시 보기" 링크는 의뢰인에게만 보인다(다른 방문자와 받는 제작자는 의뢰인이 적은 예산만 본다).

**채팅**
- 3초마다 `GET /api/chat/rooms/{id}/messages?after={lastId}`로 새 메시지를 가져온다. 방을 처음 열 때는 최근 300개를 보인다. 안 읽은 표시는 `chat_room`의 마지막 읽은 메시지로 계산하고, 자기가 보낸 메시지와 자기가 한 일의 시스템 메시지는 읽은 것으로 남긴다. 읽은 위치와 마지막 메시지 시각은 서로 덮어쓰지 않게 칸마다 UPDATE 한 줄로 바꾼다.
- 메시지는 2,000자까지. 수정과 삭제는 없다.
- 결제가 끝난 계약이 없는 방에서는 저장 전에 전화번호, 이메일, 계좌번호, 외부 메신저 ID를 `***`로 바꾸고 `masked`를 표시한다. 원문은 저장하지 않는다. 패턴은 `ContactMasker` 한곳에 둔다. 요청의 제목과 본문, 제안 메시지, 견적의 글도 계약 전에 오가는 글이라 같은 규칙으로 가린다. 되돌릴 수 없으므로 날짜, 금액, 짧은 번호는 가리지 않고, 메신저 이름 뒤의 낱말은 숫자나 기호가 있거나 "아이디"·":"가 붙었을 때만 ID로 본다. 영어 낱말로 흔한 signal·tg 뒤의 ":"는 이름표로 보지 않고, line 뒤의 ":"는 영문자가 든 낱말만 ID로 본다(줄 번호는 둔다). 띄어 쓴 `@`는 잘 알려진 메일 도메인 앞에서만 이메일로 본다.
- 파일은 `POST /api/files`(채팅은 `CHAT`, 납품은 `DELIVERY`)로 먼저 올리고, 본인이 올린 비공개 파일만 보낸다. 받는 쪽은 `GET /api/files/{id}/download`로 내려받는다(올린 사람, 그 파일이 오간 방의 당사자, 그 납품을 받은 계약의 당사자만).
- 탈퇴한 상대에게는 메시지와 견적을 보낼 수 없다(6.4).

**견적과 계약**
- 제작자가 견적을 보낸다. 마일스톤은 1~10개이고 금액 합이 총액과 같아야 한다.
- 의뢰인이 수락하면 `quote`가 `ACCEPTED`가 되고, 표준 약관(`resources/contract/terms.md`)을 채운 `contract`(`DRAFT`)가 생긴다. 계약명은 요청 제목이고, 요청 없는 문의 방이면 "{제작자}님과의 외주"다. 견적의 제작자가 그 방의 제작자인지, 견적이 검토 중(`SENT`)인지는 서비스가 확인한다.
- 한 방에는 끝나지 않은 계약(`DRAFT`, `PENDING_PAYMENT`, `IN_PROGRESS`)을 하나만 둔다. 그동안은 새 견적을 보내거나 수락할 수 없다. 견적 보내기, 수락, 거절은 방 행을, 계약과 마일스톤 처리는 계약 행을 잠그고 READ COMMITTED로 실행한다.
- 잠금 순서는 계약 → 요청 → 채팅방 → 회원 행이다(회원 행은 대개 메시지·알림 INSERT의 외래 키 검사가 잡는 공유 잠금). 방을 잠근 뒤에는 계약이나 요청을 잠그지 않는다. 계약을 잠근 쪽은 방을 따로 잠그지 않고 메시지를 남길 때(`ChatLog.post`의 UPDATE)만 잡는다. 공개 요청 제안(`propose`)은 요청 행을 먼저 잠근다. 문의 방은 두 회원 행을 id가 작은 쪽부터 잠가, 서로에게 처음 문의하는 두 판매자가 교착하지 않게 한다. 예외는 탈퇴(회원 → 상품 → 계약 → 요청 순)로, 의뢰인의 탈퇴가 그 요청의 제안과 겹치면 드물게 교착해 한쪽이 409를 받는다(결과는 안전하다).
- 양측이 O04에서 서명하면(손으로 쓰거나 이름을 입력, `2026-12-03-contract-signature-design.md`) `PENDING_PAYMENT`, 의뢰인이 O04의 확인 창에서 결제하면 `IN_PROGRESS`가 되고 첫 마일스톤이 시작된다.
- 결제 전에는 어느 쪽이든 `CANCELLED`로 취소할 수 있다.
- 계약 결제는 상품 결제(7.2)와 같은 규칙을 따른다: 바깥 트랜잭션에 합류하지 않고, 계약 행을 잠그고, 승인 뒤 DB가 롤백되면 승인을 취소한다(`PaymentCompensation`). 결제 기록의 `contract_id`가 유일 키라 두 번 결제되지 않는다. 판매자 탈퇴와 겹치면 둘 중 하나만 성공한다(탈퇴는 결제 전 계약을 취소한다).

**마일스톤**
- 제작자가 납품하면 `DELIVERED`. 의뢰인은 승인하거나 사유와 함께 수정을 요청한다. 수정 요청을 받은 제작자가 "수정 시작"을 누르면 `IN_PROGRESS`로 돌아간다.
- 승인하면 다음 마일스톤이 시작된다. 마지막까지 승인되면 계약이 `COMPLETED`가 된다.
- 수정 횟수는 계약서에 표시만 하고 강제하지 않는다.
- 보관 금액은 저장하지 않는다: 보관 중 = 예치 총액 − 승인된 마일스톤 합.

### 7.6 자동 처리

`@Scheduled`로 1시간마다 실행한다. 행 단위 트랜잭션으로 처리해 한 건의 실패가 나머지에 영향을 주지 않게 한다.
- 결제 후 7일이 지난 `PAID` 주문을 `CONFIRMED`로 바꾼다.
- 납품 후 7일이 지난 `DELIVERED` 마일스톤을 `auto_approved = true`로 승인한다. 승인 시각은 납품 후 7일째로 한다(정산 주가 어긋나지 않게). 수정 요청 중에는 세지 않고, 다시 납품하면 7일을 새로 센다. 수동 승인과 겹쳐도 계약 행을 잠가 한 번만 승인된다. 작업이 돌기 전에 납품 후 7일이 지난 `DELIVERED` 마일스톤에 수동 승인이나 수정 요청이 오면, 그 자리에서 납품 후 7일째 자동 승인(`auto_approved = true`)으로 기록한다. 수동 승인은 그대로 성공하고, 수정 요청은 409로 거절한다.

### 7.7 알림

사이트 내 알림만 구현한다. 페이지를 열 때 개수를 보여 주며, 폴링하지 않는다. `NotificationService.notify()`는 기반 단계에 만들어 각 기능이 호출하고, 🔔 목록 화면(`/notifications`, 최근 50개)은 외주 단계에 만든다. 화면을 빼더라도 호출 코드에는 영향이 없다. 상단 메뉴는 화면을 그릴 때만 안 읽은 알림 수와 💬(안 읽은 대화가 있는 방) 표시를 조회한다.

대상 이벤트: 판매자의 새 주문, 지정 요청 수신, 제안 수신과 선택, 견적 수신과 수락, 계약 동의와 결제와 취소, 납품, 승인(자동 승인은 양쪽에), 수정 요청, 새 이슈(판매자에게), 새 댓글(작성자와 판매자 가운데 쓴 사람이 아닌 쪽에), 이슈 상태 변경과 공개 여부 변경(작성자에게), 다시 열기(판매자에게), 상품 승인과 반려. 일반 채팅 메시지는 알림을 만들지 않고 💬 표시로만 알린다.

### 7.8 정산 계산 (팀원 2)

테이블 없이 계산한다. `SettlementCalculator`는 DB에 의존하지 않는 순수 함수로 만든다.

- **집계 대상:** `CONFIRMED` 주문(`confirmed_at` 기준), `APPROVED` 마일스톤(`approved_at` 기준). 월요일부터 일요일까지 한 주로 묶는다.
- **수수료:** 주문은 `fee_amount`, 마일스톤은 `금액 × contract.fee_rate`를 버림.
- **원천징수:** 개인 판매자만 `(매출 − 수수료) × 3.3%`를 버림. 사업자는 0원.
- **지급액:** 매출 − 수수료 − 원천징수.
- **이월:** 지급액이 1만 원 미만이면 그 주의 매출과 수수료를 다음 주에 더해 다시 계산한다.
- **상태:** 해당 주가 끝난 뒤 첫 수요일이 오늘이거나 이미 지났으면 "지급(모의)", 아니면 "예정".

### 7.9 판매자 대시보드 (팀원 2)

P01은 조회 전용이다.
- 요약: 이번 달 매출(`PAID`·`CONFIRMED` 주문의 `paid_at` 기준 + 승인 마일스톤), 정산 예정액, 진행 중 외주 수, 미응답 이슈 수.
- 최근 6개월 매출 막대그래프, 받은 외주 요청, 이슈함, 최근 주문, 상품 상태.
- 링크로 O03, M03, P02에 연결한다.

### 7.10 관리자 (팀원 3)

- 요약 숫자: 심사 대기 상품, 전체 회원, 이번 주 주문.
- 상품 심사 대기열: 상품 보기, 승인, 사유 입력 후 반려.
- 회원 목록: 조회 전용, 이메일 일부 가림.

### 7.11 리뷰 (팀원 1)

- 작성은 `PAID` 또는 `CONFIRMED` 주문이 있는 구매자만, 상품당 1개. 수정과 삭제 가능.
- 판매자는 리뷰마다 답글 1개를 쓴다.
- 변경 후 평균과 개수를 계산해 `ProductService.updateRating`을 호출한다. 핵심 코드는 `review` 테이블을 읽지 않는다.
- M02와 O01의 리뷰 탭은 본인이 자리만 만들고, 내용은 `static/js/review.js`가 `fetch`로 채운다. 파일이나 API가 없어도 페이지는 깨지지 않는다.

### 7.12 마크다운

상품 설명, 이슈 본문, 판매자 소개에 쓴다. `MarkdownRenderer` 한곳에서 원본 HTML을 이스케이프하고 위험한 URL을 제거한다. `th:utext`는 이 렌더러의 결과에만 쓴다. 링크는 `http`, `https`, `mailto`만 남기고, 이미지는 `http(s)`와 업로드 파일 `/files/{id}`만 남긴다. 상대 주소의 `/api/...` 이미지를 읽는 것만으로 다운로드가 일어나 구매가 확정되는 일을 막는다.

한국어는 조사를 붙여 쓰므로 `**40%**에서`처럼 닫는 `*`가 문장 부호 뒤에 있고 바로 한글이 이어져도 강조로 그린다. CommonMark 규칙으로는 강조가 되지 않으므로, 파싱 전에 문장 부호와 한글·한자·가나 사이에 놓인 `*` 묶음 옆에만 폭 없는 공백(U+200B)을 넣고, 그린 HTML에서 U+200B를 모두 지운다. 넣는 글자는 그것 하나라 이스케이프와 주소 검사는 그대로다. 백슬래시로 이스케이프한 `\*`와 코드 안은 원문 그대로 보인다.

---

## 8. URL과 권한

### 8.1 페이지

| 화면 | URL | 권한 | 담당 |
|---|---|---|---|
| S00 랜딩 (신규) | `/` | 공개. 로그인하면 `/home`으로 | 본인 |
| S01 홈 | `/home` | 공개 | 본인 |
| S02 로그인·가입 | `/login`, `/join`, `/join/google`(구글 가입 닉네임, 6.6) | 공개 | 본인 |
| 비밀번호 찾기 (신규) | `/password/forgot`, `/password/reset?token=` | 공개 | 본인 |
| M01 마켓 | `/market` | 공개 | 본인 |
| M02 상품 상세 | `/products/{id}` | 공개, 미공개 상품은 판매자·관리자 | 본인 |
| M03 이슈 | `/products/{id}/issues`, `/products/{id}/issues/{issueId}` | 열람 공개(공개되지 않은 상품은 구매자·판매자·관리자), 비공개 이슈는 작성자·판매자·관리자 | 본인 |
| M04 결제 | `/checkout/{orderId}` | 주문자 | 본인 |
| A01 AI 견적 | `/ai/estimate` | 공개. `?result={id}`는 본인 또는 현재 세션의 견적 | 본인 |
| A01 저장 결과 | `/ai/estimate/{id}` | 회원 본인 | 본인 |
| 제작자 목록 (신규) | `/creators` | 공개 | 팀원 3 |
| O01 제작자 프로필 | `/creators/{userId}` | 공개, 판매자가 아니거나 탈퇴한 회원은 404 | 본인 |
| O02 외주 게시판 | `/outsourcing` | 공개 | 본인 |
| O02 요청 작성 | `/outsourcing/new` | 회원 | 본인 |
| 공개 요청 상세 (신규) | `/outsourcing/{id}` | 공개, 제안 내용은 의뢰인과 해당 판매자 | 본인 |
| O03 채팅 | `/chat`, `/chat/{roomId}` | 대화 당사자 | 본인 |
| O04 계약 | `/contracts/{id}` | 계약 당사자 | 본인 |
| U01 내 정보 | `/me` | 회원 | 본인 |
| 알림 (신규) | `/notifications` | 회원 본인 | 본인 |
| P01 대시보드 | `/seller` | 판매자 | 팀원 2 |
| 내 상품 목록 (신규) | `/seller/products` | 판매자 | 본인 |
| P02 상품 등록·수정 | `/seller/products/new`, `/seller/products/{id}/edit` | 본인 상품 | 본인 |
| P03 정산 | `/seller/settlements` | 판매자 | 팀원 2 |
| X01 관리자 | `/admin` | 관리자 | 팀원 3 |
| 정책 안내 | `/policies/{terms,privacy,refund,safe-trade}` | 공개 | 팀원 1 |

랜딩 설계는 docs/superpowers/specs/2026-11-08-landing-page-design.md.

### 8.2 API

| 영역 | 경로 | 권한 |
|---|---|---|
| 인증 | `POST /api/auth/email-code`, `/email-code/verify`, `/join`, `/join/google`, `/password/forgot`, `/password/reset` | 공개 |
| 내 정보 | `PATCH /api/me/profile`, `PATCH /api/me/password`, `POST·PATCH /api/me/seller-profile`, `DELETE /api/me` | 회원 |
| 파일 | `POST /api/files`, `GET /files/{id}`(공개 이미지), `GET /api/files/{id}/download`(채팅·납품 파일) | 업로드는 회원, 공개 이미지는 공개, 다운로드는 대화 당사자 |
| 상품 | `POST /api/products`, `PATCH /api/products/{id}`, `POST /api/products/{id}/submit`, `/hide`, `/publish`, `/versions` | 판매자 본인 |
| 다운로드 | `GET /api/products/{id}/versions/{versionId}/download` | 구매자, 판매자, 관리자. `Sec-Fetch-Site`가 있고 `same-origin`도 `none`도 아니면 403, `Sec-Fetch-Mode`가 있고 `navigate`가 아니면 403(다른 사이트의 링크와 설명 속 이미지로 구매가 확정되는 것을 막는다) |
| 주문 | `POST /api/orders`, `POST /api/orders/{id}/pay`, `/refund`, `/license/reveal` | 주문자 |
| 이슈 | `POST /api/products/{id}/issues`, `PATCH /api/issues/{id}/status`, `POST /api/issues/{id}/comments`, `/reopen`, `/private` | 7.3 규칙 |
| AI | `POST /api/ai/estimates` | 공개 |
| 외주 요청 | `POST /api/outsourcing/requests`, `POST /api/outsourcing/requests/{id}/close`, `/proposals`, `POST /api/proposals/{id}/select` | 회원, 제안은 판매자 |
| 채팅 | `POST /api/chat/rooms`, `GET·POST /api/chat/rooms/{id}/messages`, `POST /api/chat/rooms/{id}/read`, `/quotes` | 대화 당사자, 견적은 제작자 |
| 견적 | `POST /api/quotes/{id}/accept`, `/decline` | 의뢰인 |
| 계약 | `POST /api/contracts/{id}/agree`(본문은 서명), `/pay`, `/cancel` | 계약 당사자, 결제는 의뢰인 |
| 마일스톤 | `POST /api/milestones/{id}/deliver`, `/start-revision`, `/approve`, `/request-revision` | 납품은 제작자, 승인은 의뢰인 |
| 알림 | `POST /api/notifications/{id}/read`, `/read-all` | 회원 본인 |
| 리뷰 (팀원 1) | `GET·POST /api/products/{id}/reviews`, `GET /api/sellers/{id}/reviews`, `PATCH·DELETE /api/reviews/{id}`, `POST /api/reviews/{id}/reply` | 조회 공개, 작성은 구매자, 답글은 판매자 |
| 관리자 (팀원 3) | `POST /api/admin/products/{id}/approve`, `/reject` | 관리자 |

### 8.3 권한 구조

1. **URL 규칙(`SecurityConfig`):** 아래 공개 목록만 열어 두고 나머지는 로그인을 요구한다. `/seller/**`와 `/api/seller/**`는 판매자, `/admin/**`와 `/api/admin/**`는 관리자만 접근한다. 팀원이 새 URL을 만들어도 로그인 없이는 열리지 않는다.
   - 공개 페이지(GET, HEAD): `/`, `/home`, `/market`, `/products/**`, `/ai/estimate`, `/creators`, `/creators/{id}`, `/outsourcing`, `/outsourcing/{숫자}`, `/policies/**`, `/login`, `/join`, `/join/google`, `/oauth2/**`, `/login/oauth2/**`, `/password/**`, `/files/{id}`, `/css/**`, `/js/**`, `/images/**`, `/favicon.ico`, `/error/**`
   - 공개 API: `POST /api/auth/**`, `POST /api/ai/estimates`, `GET /api/products/{id}/reviews`, `GET /api/sellers/{id}/reviews`
2. **당사자 확인(서비스):** `contractService.getForParty(id, me)`처럼 조회 단계에서 확인한다. 남의 비공개 자원은 존재 여부를 숨기도록 404로 응답한다.

### 8.4 요청과 응답

- 페이지는 Thymeleaf로 렌더링하고, 쓰기는 `fetch`로 `/api/**`를 호출한다. 수업과 같은 방식이다. 예외는 채팅 폴링과 리뷰 탭이다.
- 응답 형식은 `{ "success": true, "message": null, "data": {...} }`이다. 실패에도 같은 형식을 쓴다.
- 상태 변경은 `POST /api/milestones/{id}/approve`처럼 동작을 주소에 드러낸다.
- 로그인 만료: 페이지는 `/login`을 거쳐 원래 화면으로 돌아온다. API는 401을 보내고 `api.js`가 로그인 화면으로 보낸다. 다운로드 주소(상품 파일, 채팅·납품 파일)는 링크로 여는 `/api/` 주소라, 브라우저가 연 요청(Accept에 `text/html`)이면 페이지처럼 `/login`(비밀번호 변경·탈퇴 등으로 서버가 세션을 끝냈으면 `/login?expired`, 30분 무활동으로 끝난 세션은 그냥 `/login`)으로 보낸다. 로그인한 뒤에는 저장된 `/api/` 주소로 돌아가지 않고 홈으로 간다.
- `api.js`는 CSRF 토큰을 자동으로 붙이고 실패 메시지를 화면에 표시한다. 공통 레이아웃은 `currentUser`와 `appName`을 `@ControllerAdvice`에서 받는다.

---

## 9. 외부 연동

외부 서비스는 인터페이스 뒤에 두고 설정으로 구현을 고른다. 테스트와 개발은 가짜 구현을 쓴다.

| 인터페이스 | 지금 쓰는 구현 | 나중에 추가 |
|---|---|---|
| `PaymentGateway`: `confirm(요청)`, `refund(거래번호, 금액)` | `MockPaymentGateway`: 항상 성공, `mock-` 거래번호 | 토스페이먼츠 |
| `MailGateway`: `send(받는 사람, 제목, 본문, 멱등 키)` | `LogMailGateway`: 콘솔 출력 | `SsenuMailGateway` |
| `AiEstimator`: `analyze(입력, 플랫폼)` | `ClaudeAiEstimator`, 테스트는 `FakeAiEstimator` | |
| `FileStorage`: `save`, `open`, `delete` | `LocalFileStorage`: `app.storage.root` | S3 |

모의 결제 화면에는 "테스트 결제입니다. 실제로 결제되지 않습니다."를 표시한다.

### 9.1 메일 API

사용자의 메일 API(`POST https://send.ssenu.cloud/v1/send`, `Authorization: Bearer`, `Idempotency-Key`, 본문 `to`·`subject`·`text`)를 쓴다.

- **Spring의 `MailSender`와 이름이 겹치지 않도록** 인터페이스 이름은 `MailGateway`로 한다.
- **멱등 키:** 토큰마다 `signup-{tokenId}`, `reset-{tokenId}`로 만든다. 네트워크 재시도에는 같은 키를 쓰고, 재전송 버튼은 새 토큰과 새 키를 쓴다.
- **발송 시점:** DB 커밋 후 비동기(`@TransactionalEventListener(AFTER_COMMIT)` + `@Async`), 타임아웃 5초, 재시도 1회. 실패는 로그에 남기고 사용자는 재전송할 수 있다.
- **발송 제한:** 재전송 60초 간격, 같은 이메일 시간당 5회, 같은 IP 시간당 20회. `email_token`에서 센다.
- **본문:** 일반 텍스트로 시작한다. 서비스 이름, 유효 시간, "요청하지 않았다면 무시하세요" 문구를 넣는다.

2026-11-07 공개 DNS 확인 결과: SPF와 DKIM(`brevo1`, `brevo2`)은 있고, DMARC는 `p=none`이다. API의 `/`, `/docs`, `/v1`은 404라 응답 형식은 아직 확인하지 못했다. 실제 연동 전에 성공·실패 응답, 에러 코드, `from`과 `html` 지원 여부, 일일 발송 한도를 확인하고 Gmail과 네이버로 수신 테스트를 한다.

---

## 10. 오류 처리와 보안

| 상태 코드 | 상황 |
|---|---|
| 400 | 입력 검증 실패 |
| 401 | 로그인 필요 |
| 403 | 로그인했지만 역할 또는 조건 미달 (예: 본인 상품 구매) |
| 404 | 없음, 또는 남의 비공개 자원 |
| 409 | 상태가 맞지 않음, 중복 |
| 429 | 횟수 제한 초과 |
| 500 | 서버 오류. 사용자에게 내부 정보를 보여 주지 않고 로그에 남긴다 |

- `@RestControllerAdvice`가 API 오류를 공통 형식으로 바꾼다. 페이지 오류는 `templates/error/404.html`, `500.html`(팀원 1)을 쓴다.
- CSRF는 켜 둔다. `th:utext`는 `MarkdownRenderer` 결과에만 쓴다.
- 업로드 파일은 랜덤 키로 프로젝트 밖에 저장한다. 스크린샷과 프로필 이미지만 `is_public`이고, 상품·채팅·납품 파일은 비공개다.
- 비공개 파일은 권한 확인 후 `Content-Disposition: attachment`로 내려보낸다. 상품 파일은 상품 다운로드 API로, 채팅·납품 파일은 `GET /api/files/{id}/download`로 받는다. 두 주소는 링크로 여는 주소라, 브라우저가 연 요청(Accept에 `text/html`)이 실패하면 JSON 대신 이유와 돌아갈 곳(구매 내역, 채팅)을 적은 화면을 같은 상태 코드로 보인다. 다른 요청은 공통 JSON이다.
- 횟수 제한: 로그인(6.1), AI 견적(7.4), 메일 발송(9.1). 별도 서버 없이 DB로 센다. AI 견적의 동시 호출과 저장되지 않는 호출만 서버 메모리로 막는다(7.4).

---

## 11. 화면 이전

`design/`은 참고 자료로 남기고, 다음과 같이 옮긴다.
- `design/*.html` → `templates/` 기능별 폴더, 샘플 값은 Thymeleaf 표현식으로 교체.
- `assets/style.css` → `static/css/style.css`.
- `assets/app.js` → `static/js/app.js`. 상단 메뉴와 푸터를 그리는 코드는 지우고 `templates/layout/` fragment로 옮긴다. 탭, 모달, 테마 전환은 유지한다.
- 코드 안의 `SERVICE` 상수는 없애고 `app.name`을 쓴다.

**화면 완료 기준:** 시안과 같은 레이아웃, 빈 목록과 실패 문구, 권한 테스트, 390px 폭 확인.

**시안에서 고치거나 빼는 것**

| 화면 | 변경 |
|---|---|
| S02 | 소셜 로그인 버튼 제거, 인증 안내 문구 변경 |
| M01, M02 | 파일 검사 표시 제거 |
| M03 | 공감 수, 공감순 정렬, 라벨, 이미지 첨부 제거 |
| M04 | 결제 수단을 모의 결제로, 테스트 안내 추가 |
| A01 | 추천 근거를 카테고리와 태그 일치로 표시. 생각한 예산·희망 기간 입력, 가장 많이 체결되는 구간, 단계별 기간, "견적 저장" 버튼(저장은 자동), 평균 제안 수, 유사도·매칭률, 인증 배지 제거. 플랫폼은 하나만 고르고 "기타"를 더했다 |
| O01 | 본인인증 배지, 평균 응답 시간, 재의뢰율, 해결률, 선호 기간, 신고 링크 제거. 외주 이력은 의뢰인의 프로젝트 이름 없이 분야·기간·금액대·완료 시기만 보인다. 판매 상품은 판매량 순 20개, 외주 이력은 최근 20건까지 보이고(넘치면 그렇다고 알린다), 탭의 수와 평균 별점은 전체로 센다 |
| O02 | 게시판 행을 공개 요청 상세로 연결, 첨부 제거. 요청 작성은 탭 대신 `/outsourcing/new`이고 지정·공개는 주소의 `sellerId`로 정한다. 임시 저장, 직거래 금지 동의 체크박스(저장할 곳이 없어 연락처 가림 안내로 대신), "잘 모르겠어요" 플랫폼, "제안 적은순" 정렬 제거 |
| O03 | 분쟁 카드, 인증 배지, 평균 응답 시간, 대화 검색, 공유된 파일 목록 제거. 견적 카드의 "수정 요청" 대신 거절, 납품 카드의 승인·수정 요청은 계약 화면으로 연결. 좁은 화면에서는 `/chat`이 목록, `/chat/{id}`가 방이다 |
| O04 | 분쟁 신청 버튼, "해지 시 환불 가능", 계약 해지 요청, 활동 기록, 계약서 PDF 제거. 결제 전에는 동의·결제·취소 칸을, 계약서는 요약과 전문(펼치기)을 보인다 |
| U01 | 소셜 계정 연결, 기기 사용 수, 라이선스 증서 제거. 비밀번호 변경·탈퇴 창 구현, 판매자 등록과 프로필 수정 추가 |
| P01 | "상품 관리"를 내 상품 목록으로, "프로필 관리"를 U01 설정으로 연결 |
| P02 | 악성코드 검사 안내 제거 |
| P03 | 분쟁 보류 타일, 정산 계좌 제거. 시안의 금액(매출 ₩906,000, 원천징수 ₩26,403, 지급액 ₩773,697)은 그 입력으로는 맞다. 화면 샘플과 테스트는 12장의 값(매출 900,000원, 수수료 100,000원이면 원천징수 26,400원, 지급액 773,600원)을 쓴다 |
| X01 | 분쟁, 신고, 정산, 설정 탭 제거 |
| 공통 | 상단 "제작자"와 홈의 "제작자 찾기"를 `/creators`로 연결 |

스펙이 확정되면 `docs/screen-flow.html`에 신규 화면과 위 변경을 반영한다.

---

## 12. 테스트

| 종류 | 대상 | 필수 사례 |
|---|---|---|
| 단위 | `SettlementCalculator` | 매출 900,000원·수수료 100,000원이면 원천징수 26,400원, 지급액 773,600원. 매출 420,000원·15%면 345,219원. 매출 10,000원·15%면 지급액 8,220원이라 이월. 사업자는 원천징수 0원 |
| 단위 | 수수료, AI 금액 계산 | 원 미만 버림. 18시간이면 초급 17만~26만 원, 중급 36만~54만 원, 전문 64만~98만 원 |
| 단위 | 상태 변경 | `DELIVERED`가 아니면 `approve()` 실패, `PAID`가 아니면 환불 실패, 마지막 승인 시 계약 `COMPLETED` |
| 단위 | 견적, 토큰, 가림 처리 | 마일스톤 합 불일치 거부, 코드 5회 실패·만료·재사용 거부, 전화번호와 이메일 가림 |
| 권한 | URL 규칙, 당사자 확인 | 비회원의 `/admin`·`/seller` 차단, 일반 회원의 `/admin` 403, 남의 계약 404, 미구매자의 다운로드·이슈 작성 차단, 등록하지 않은 URL 차단 |
| 흐름 | 핵심 흐름 4개 | 기성품 구매, 제작자 지정 외주, AI 견적에서 외주까지, 상품 등록과 정산 |
| 계정 | 탈퇴, 재설정 | 진행 중 계약이 있으면 탈퇴 거절, 익명화 후 재가입 가능, 가입 여부와 관계없이 같은 응답 |
| 브라우저 | 제출 전 점검 | 4개 흐름, 390px 폭, 다크 모드. 순서는 `docs/demo-guide.md` |

- **DB:** 테스트도 MySQL(`codemarket_test`)을 쓴다. JSON 컬럼과 예약어가 운영과 똑같이 동작해야 하므로 H2를 쓰지 않는다. `docker compose up -d db`로 띄운 컨테이너의 3307 포트에 연결한다.
- **외부 연동:** 결제, 메일, AI는 가짜 구현으로 바꿔 실제로 호출하지 않는다.
- **CI:** GitHub Actions가 PR마다 MySQL 8.0 서비스와 함께 `./gradlew test`를 실행한다.
- **PR 통과 조건:** 전체 테스트 통과와 본인 승인. `main`에 직접 올리지 않는다. 저장소 요금제 때문에 보호 규칙을 쓸 수 없으면 팀 규칙으로 지킨다.
- **팀원 테스트:** 자기 부분에 정상 동작 1개, 권한 1개 이상을 쓴다.

---

## 13. 일정

아래 날짜는 **늦어도 끝내야 하는 기한**이다. 단계가 일찍 끝나면 기다리지 않고 바로 다음 단계로 넘어가며, 팀원 합류도 기반 단계가 끝나는 즉시 앞당긴다. 계획은 단계별로 나누어 앞 단계가 끝날 때 다음 단계의 실제 코드를 기준으로 작성한다.

| 기간 | 단계 | 본인 | 팀원 |
|---|---|---|---|
| 11/7 | 준비 | 스펙과 구현 계획 확정 | |
| 11/8~12 | 기반 | Git·CI, 보안, 공통 레이아웃, 계정 기능, 엔티티, 샘플 데이터, 제공 메서드, 작업 안내서 | |
| 11/13~16 | 마켓·구매 | S01, M01, M02, M04, P02, 내 상품 목록, U01, 모의 결제, 라이선스, 다운로드 | 11/13 합류. 테이블 구조 동결 |
| 11/17~18 | 이슈·프로필 | M03, O01 | 구현 |
| 11/19~20 | AI 견적 | A01, 추천 | 11/19 1차 PR |
| 11/21~26 | 외주 | O02, 공개 요청 상세, O03, O04, 알림, 자동 처리 | 11/24 최종 PR |
| 11/27~30 | 마무리 | 기능 동결, 팀원 코드 수정, 전체 테스트, 브라우저 점검, 시연 리허설 | 버그 수정 |
| 12/1 | 제출 | | |

### 13.1 범위를 줄이는 기준

| 점검일 | 이 상태라면 | 조치 |
|---|---|---|
| 11/21 | 마켓이나 이슈가 끝나지 않음 | 공개 요청과 제안을 빼고 제작자 지정 외주만 구현 |
| 11/24 | 채팅·견적·계약이 연결되지 않음 | 알림과 채팅 파일 첨부 제외 |
| 11/27 | 외주 흐름이 끝까지 동작하지 않음 | 외주 메뉴를 숨기고 외주 없는 범위로 제출 |

줄이지 않는 것: 로그인·권한, 구매, 이슈, AI 견적, 테스트와 리허설. 팀원 PR이 늦으면 11월 27일까지 본인이 마무리하거나, 해당 메뉴를 숨기고 제출한다.

### 13.2 본인이 준비할 것

| 시점 | 할 일 |
|---|---|
| 실행 전 | Docker Desktop 켜기 |
| 기반 단계 중 | GitHub 저장소 만들기, 팀원 3명의 이름과 GitHub 계정 받기, 담당 정하기, 브랜치 만들기. 그 뒤 `CLAUDE.md` 갱신 |
| 11/19 전 | Claude API 키 발급 (소액 결제 필요) |
| 사이트 이름 확정 후 | 실제 메일 API 키와 응답 형식 전달 |

---

## 14. 시연

- **샘플 데이터:** `dev` 프로필에서만 `DevDataLoader`가 넣는다. 시안의 값을 그대로 쓴다: 구매자 김민준, 판매자 박지훈(ExcelBot Pro v2.3.1, 1대 ₩29,000, 3대 ₩59,000), 판매자 이서연(미용실 예약 관리 앱 계약 ₩3,800,000, 마일스톤 4개: 60만 원 승인, 160만 원 승인 대기, 110만 원 대기, 50만 원 대기), 관리자 1명.
- **AI 실패:** 샘플 결과를 안내와 함께 보여 준다.
- **메일 장애:** 가입 인증을 설정으로 끄고 시연한다. 비밀번호 찾기 메일은 콘솔 출력으로 보여 준다.
- **실행:** `docker compose up --build`로 앱과 DB를 함께 띄운다. 업로드 파일과 DB는 볼륨에 남는다.
- **순서:** 샘플 계정, 준비, 클릭 순서(마켓 → 구매 → 이슈 → AI 견적 → 외주 → 계약 → 마일스톤 → 알림)는 `docs/demo-guide.md`에 적었다.
- **배포:** 일정에 넣지 않았다. 제출에 배포 주소가 필요하면 일정을 다시 잡는다. Docker 이미지가 있으므로 서버 이전은 쉬워진다.

---

## 15. 실제 공개 전 필수 항목

제출 범위는 아니지만, 사이트를 공개하기 전에 반드시 처리한다.

- [ ] **PG 연동.** 모의 결제를 켜 둔 채 공개하면 누구나 유료 파일을 무료로 받을 수 있다.
- [ ] 가입 이메일 인증과 실제 메일 발송 켜기
- [ ] 진행 중 계약 해지와 분쟁 처리 추가. 없으면 제작자가 잠적했을 때 환불할 방법이 없다
- [ ] `settlement` 테이블과 실제 지급, 정산 계좌, 미지급 정산이 있으면 탈퇴 차단
- [ ] 본인인증과 사업자 정보, 민감정보 암호화
- [ ] 업로드 파일 악성코드 검사, S3 전환. 관리자가 심사용으로 내려받는 승인 전 버전도 검사 대상에 넣는다
- [ ] `ddl-auto: update`를 Flyway로 전환 (실제 데이터가 쌓이기 전에)
- [ ] 세션 저장소 검토 (서버를 늘리거나 재시작해도 로그인이 유지되도록)
- [ ] HTTPS, 세션 쿠키 Secure, `dev` 프로필과 샘플 데이터 제거, 자동 승인 끄기
- [ ] 프록시 뒤에 둘 때 `server.forward-headers-strategy` 설정. 없으면 모든 요청이 프록시 IP로 보여 IP별 발송 제한이 사이트 전체 제한이 된다. `native`를 쓰고 `server.tomcat.remoteip.internal-proxies`를 그 프록시로만 좁힌다. `framework`는 요청자가 보낸 `X-Forwarded-For`의 첫 값을 그대로 믿어, 비회원이 요청마다 IP를 바꿔 IP별 한도를 피할 수 있다
- [ ] 기존 스펙 10장의 법률 검토, 탈퇴 후 개인정보 보관 범위 확인(비회원과 회원이 AI 견적에 쓴 설명은 보관 기한 없이 저장되고 탈퇴한 뒤에도 남는다)
- [ ] 메일 도메인 DMARC 강화
- [ ] 로그인 제한 보강. 지금은 같은 계정에 동시에 보낸 요청이 잠금 전에 모두 비밀번호 검사를 받아 5회 제한을 넘을 수 있고, 잠금 안내가 계정 존재 여부를 드러낸다. 계정 단위 직렬화나 프록시 요청 제한을 넣는다
- [ ] `app.security.hash-salt` 기본값 제거. 환경변수가 없으면 앱이 뜨지 않게 한다
- [ ] **실 PG 결제 흐름.** 토스페이먼츠는 결제창에서 받은 `paymentKey`로 서버가 승인하는 방식이라 `PaymentGateway.confirm(orderKey, amount)`를 `paymentKey`를 받는 형태로 바꾼다. PG 주문번호는 시도마다 유일해야 하므로 `order-{id}` 대신 시도 번호를 붙이거나 저장한다. 승인 호출은 상품 행 잠금(판매 수 UPDATE) 밖으로 뺀다. 지금은 잠금을 쥔 채 호출해 같은 상품의 결제와 판매자 수정이 PG 응답 시간만큼 줄을 선다. 환불도 같은 이유로 PG 호출 동안 상품 행을 잡지 않게 한다.
- [ ] **PG 오류 처리.** 승인 거절과 환불 실패는 `BusinessException`으로 감싸 알맞은 메시지(예: 502 "환불 처리에 실패했습니다")를 준다. 지금은 일반 500이다. 환불은 멱등 키로 보내고, "이미 취소된 결제" 응답은 성공으로 처리한다. 그렇지 않으면 PG는 환불했는데 DB는 `PAID`로 남아 7일 뒤 자동 확정되고 판매자에게 정산된다. 승인 응답이 끊기면 PG 조회 API로 결과를 확인한다. DB 커밋 결과를 알 수 없는 결제(COMMIT 실패)는 보상 로직이 이미 커밋된 결제를 환불할 수 있으므로, 실제 PG에는 결제 내역과 DB를 맞춰 보는 대사 절차가 필요하다.
- [ ] **대사와 웹훅.** "결과 불명"(STATUS_UNKNOWN)과 "롤백 후 승인 취소 실패" 로그를 사람이 찾는 대신, PG 거래 목록과 `payment`를 매일 맞추는 작업과 알림을 둔다. PG 쪽 취소는 웹훅으로 받는다.
- [ ] **`app.payment.gateway` 기본값 `mock` 제거.** `hash-salt`와 같이 운영에서 값이 없으면 앱이 뜨지 않게 한다. 지금은 설정을 빠뜨리면 모의 결제로 공개된다.
- [ ] **MySQL `binlog_format`.** `STATEMENT`면 `pay`의 READ COMMITTED 쓰기가 오류 1665로 실패한다. `ROW`(8.0 기본) 또는 `MIXED`를 유지한다. 관리형 DB의 파라미터 그룹도 확인한다.
- [ ] **판매자 탈퇴와 결제의 교착.** 같은 판매자의 상품 결제와 탈퇴가 같은 순간 겹치면 드물게 교착이 나서 한쪽이 409를 받는다. 결제 쪽이면 승인 취소로 보상된다. 외주 계약의 결제·동의·취소도 같다: 탈퇴는 자기 회원 행 → 계약 순으로 잠그고, 상대의 결제·동의·취소는 계약 행 → 알림 INSERT의 외래 키(탈퇴하는 회원 행) 순으로 잠근다. 결과는 안전하다(한쪽만 409, 결제 쪽이면 승인 취소로 보상). 빈도를 보고 필요하면 탈퇴의 잠금 순서를 상품·계약 먼저로 맞춘다.
- [ ] **지정 요청과 판매자 탈퇴의 경합.** 요청 만들기(`OutsourcingRequestService.create`)는 잠금 없이 실행해, 판매자 탈퇴와 같은 순간에 겹치면 탈퇴한 판매자를 지정한 열린 요청과 채팅방이 남을 수 있다(그 판매자에게는 메시지와 견적을 보낼 수 없고, 의뢰인이 마감할 수 있다). 고치려면 `create`에서 두 회원 행을 잠그고 READ COMMITTED로 실행하고, 탈퇴(`WithdrawalService`)도 READ COMMITTED에서 자기 회원 행을 먼저 잠근다(REPEATABLE READ면 탈퇴의 스냅숏이 요청 커밋보다 앞서 여전히 놓친다).
- [ ] **외주 수수료율 변경.** 계약서 본문은 견적을 수락할 때의 수수료율(`app.fee.outsourcing`)을 적고, 결제는 결제하는 순간의 설정값을 계약에 저장해 정산에 쓴다. 그 사이에 값을 바꾸면 계약서와 정산이 달라지므로, 결제를 기다리는 계약(`DRAFT`, `PENDING_PAYMENT`)이 없을 때만 바꾼다.
- [ ] **구매 확정 증빙.** 청약철회 제한(전자상거래법 제17조 제2항)을 주장하려면 사용 사실을 보여야 한다. 확정 사유(다운로드, 키 보기, 자동), 시각, 버전, IP를 남기는 기록을 둔다.
- [ ] **다운로드 티켓.** 다운로드 확정을 `Sec-Fetch-*` 헤더에 기대지 않는다. "다운로드" 버튼이 CSRF가 붙은 POST로 짧게 유효한 회원 전용 토큰을 받고, 그 토큰이 있는 GET만 확정한다. 오래된 브라우저(헤더 없음), 외부 앱에서 연 링크(`none`), 속임 마크다운 링크로 인한 확정을 막고 이어받기도 유지한다.
- [ ] **마크다운 외부 이미지.** 추적 픽셀과 혼합 콘텐츠를 막도록 CSP `img-src`를 제한하거나 업로드 이미지만 허용한다.
- [ ] **고아 업로드 정리와 회원별 업로드 한도.** P02는 상품 저장 전에 파일(최대 500MB)을 올리므로 버려진 파일이 쌓인다. 누구나 바로 판매자가 될 수 있어 디스크를 채우기 쉽다.
- [ ] **자동 처리 작업.** 서버를 여러 대로 늘리면 매시 작업이 중복 실행된다. 행 잠금으로 결과는 안전하지만 ShedLock 등을 둔다. `orders(status, paid_at)` 인덱스를 Flyway 전환 때 추가한다.
- [ ] **외주 채팅 보완.** 방을 처음 열 때 최근 300개만 보이므로 이전 메시지 불러오기를 둔다. 연락처 가림은 파일 이름과 내용, 이미지 속 연락처, 숫자를 한 자씩 띄운 번호를 막지 못하고, 한글로 쓴 숫자는 휴대전화("공일공 …")만 가릴 뿐 계좌번호·대표번호·지역번호는 막지 못한다. 닉네임(2~12자라 "01012345678"도 쓸 수 있다), 판매자 소개, 상품 글은 가리지 않은 채 채팅과 게시판에 보인다. 그러므로 신고와 운영자 확인을 둔다. `milestone(status, delivered_at)` 인덱스를 Flyway 전환 때 추가한다.
- [ ] **외주 회원별 요청 제한.** 채팅 보내기, 문의 방 열기, 채팅·납품 업로드(건당 100MB)에 회원별 횟수·용량 제한이 없어 스팸과 디스크 채우기를 막지 못한다. 실제 사용자를 받기 전에 회원별 제한을 둔다.
- [ ] **AI 호출 비용.** 실제 키를 넣기 전에 Anthropic 콘솔에서 월 지출 한도와 알림을 건다. 하루 횟수는 IP 해시 기준이라 IP를 바꾸면 더 쓸 수 있고, 보조 제한(`AiCallGuard`)은 서버 메모리라 재시작하면 지워지며 서버를 늘리면 공유 저장소로 옮겨야 한다. 프록시 뒤에서는 위의 `forward-headers-strategy`가 있어야 IP별 제한이 동작한다. 가입에는 횟수 제한이 없고 메일 인증도 꺼져 있어(`email-verification-required: false`) 계정을 여러 개 만들어 회원 한도를 피할 수 있으므로, 이 경우는 사이트 전체의 하루 호출 수(`app.ai.daily-limit.total`)와 동시 호출 수(`app.ai.max-concurrent`)로만 막힌다. 콘솔의 월 지출 한도도 반드시 건다. 기본값이면 하루 최악의 지출은 300번 × 호출당 최대 2번 시도로, 현재 단가로 하루 약 100달러까지 갈 수 있으니 콘솔의 지출 한도는 감당할 금액보다 낮게 건다. 한도를 다 쓰면 모두에게 고정 예시가 보인다.
