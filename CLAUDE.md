# Codemarket

소프트웨어를 사고팔고 외주를 맡기는 웹 서비스다. 웹 프로그래밍 수업 기말 과제(제출 2026-12-01)이자, 제출 뒤에도 기능을 더 붙여 실제로 쓸 사이트다.

- **날짜는 늦어도 끝내야 하는 기한이다.** 단계가 일찍 끝나면 바로 다음 단계로 넘어간다.
- 서비스 이름은 아직 미정이다. 코드에 이름을 쓰지 말고 `app.name` 설정값을 쓴다.

## 문서

| 문서 | 내용 |
|---|---|
| `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` | **구현 기준 스펙.** 범위, 테이블, URL, 권한, 규칙, 일정 |
| `docs/superpowers/specs/2026-11-04-codemarket-design.md` | 실서비스 기준 제품 배경과 장기 로드맵. 구현 스펙과 다르면 구현 스펙이 우선 |
| `docs/superpowers/plans/` | 단계별 구현 계획 |
| `docs/team/` | 팀원별 작업 안내서 |
| `docs/demo-guide.md` | 시연 준비와 클릭 순서(스펙 14장) |
| `docs/screen-flow.html`, `design/*.html` | 화면 연결도, 화면 명세, HTML 시안 |

## 기술 스택

Java 21, Gradle 9.7.1, Spring Boot 4.1.1(Web MVC, Thymeleaf, Data JPA, Security, Validation), MySQL 8.0, Docker Compose. AI 견적은 공식 Java SDK와 `claude-sonnet-5-5`를 쓴다. 수업 실습 코드(`JinYongHwa/web_programming_2026_02`의 `blog02`)와 스택을 맞췄다. Bootstrap은 `style.css`와 클래스 이름이 충돌하므로 쓰지 않는다.

## 실행

Docker Desktop을 먼저 켠다.

```bash
docker compose up --build        # 앱(8080)과 DB(3307) 전체 실행
docker compose up -d db          # DB만 실행 (개발, 테스트)
cd codemarket && ./gradlew bootRun --args='--spring.profiles.active=dev'
cd codemarket && ./gradlew test  # 테스트. DB 컨테이너가 떠 있어야 한다
docker compose logs -f app       # 로그. 개발 중 메일 내용도 여기 찍힌다
```

- Git Bash에서 Gradle을 쓸 때는 JDK 21을 지정한다. 이 PC는 `export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1"`이다.
- DB 호스트 포트가 3307인 이유: 이 PC의 MySQL80 서비스가 3306을 쓴다.
- `dev` 프로필은 샘플 계정과 데이터를 넣고, 심사 없이 상품을 공개한다. 샘플 계정은 `minjun@`(구매자), `jihun@`, `seoyeon@`, `haeun@`(판매자), `admin@`(관리자)이고, 도메인은 `example.com`, 비밀번호는 모두 `password12`다.
- 환경변수는 `.env.example`을 `.env`로 복사해 쓴다. `.env`는 Git에 올리지 않는다.

## 폴더 구조

```
.
├─ CLAUDE.md
├─ docker-compose.yml, .env.example, docker/mysql/init/
├─ .github/workflows/ci.yml
├─ design/                       HTML 시안 (참고용, 고치지 않는다)
├─ docs/                         스펙, 계획, 화면 설계, 팀원 안내서
└─ codemarket/                   Spring Boot 프로젝트
   └─ src/main/
      ├─ java/kr/ac/mjc/codemarket/
      │  ├─ common/              보안, 공통 응답, 예외, 설정, 파일, 메일
      │  ├─ user/                계정, 프로필, 판매자 등록, 탈퇴
      │  ├─ market/              상품, 라이선스 등급, 버전
      │  ├─ order/               주문, 결제, 라이선스, 다운로드
      │  ├─ issue/               이슈, 댓글
      │  ├─ ai/                  AI 견적, 추천
      │  ├─ outsourcing/         요청, 제안, 채팅, 견적, 계약, 마일스톤
      │  ├─ notification/        알림
      │  ├─ review/              리뷰 (팀원 1)
      │  ├─ policy/              정책 안내, 오류 페이지 (팀원 1)
      │  ├─ seller/              판매자 대시보드, 정산 (팀원 2)
      │  ├─ admin/               관리자 (팀원 3)
      │  └─ creator/             제작자 목록 (팀원 3)
      └─ resources/
         ├─ application.yaml
         ├─ templates/           layout/ 와 기능별 폴더
         └─ static/              css/, js/
```

각 기능 폴더 안은 수업과 같은 `controller/service/repository/model/dto`로 나눈다.

## 팀 역할

> 이름 칸은 GitHub 아이디다. 실명은 정해지면 덧붙인다.

| 담당 | 이름 | 브랜치 | 맡는 부분 | 화면 |
|---|---|---|---|---|
| 본인 (약 70%) | `ssenu` | `main`, `feat/*` | 프로젝트 기반, 계정, 상품, 구매, 이슈, AI, 외주, 알림 | S00(랜딩), S01~S03, M01~M04, A01, O01~O04, O06, U01, P02, P04 |
| 팀원 1 (약 10%) | `joohajung05-cmyk` | `feat/review` | 리뷰·별점·판매자 답글, 정책 안내, 404/500 페이지 | M02·O01의 리뷰 탭, `/policies/*`, 오류 페이지 |
| 팀원 2 (약 10%) | `kim-juha` | `feat/seller` | 판매자 대시보드, 정산 조회 | P01, P03 |
| 팀원 3 (약 10%) | `kiimth236` | `feat/admin` | 상품 승인·반려, 회원 목록, 운영 요약, 제작자 목록 | X01, O05 |

## 협업 규칙

- **`main`에는 누구도 직접 푸시하지 않는다.** 프로젝트 리드 본인과 Claude도 마찬가지다.
  - 모든 작업은 자기 브랜치(팀원은 위 표의 브랜치, 리드는 `feat/*`·`fix/*`·`docs/*`)에서 하고, `main`으로 PR을 올린다.
  - **PR 머지는 프로젝트 리드(`ssenu`)만 한다.** 팀원은 자기 PR이나 남의 PR을 머지하지 않는다. Claude도 PR을 만들기까지만 하고 머지는 리드에게 맡긴다.
  - `main`이 바뀌면 각자 자기 브랜치에 `main`을 받아 합친다(`git pull origin main`). 강제 푸시(`--force`)는 하지 않는다.
  - `main`에 머지되면 운영 사이트(codemarket.ssenu.cloud)에 5분 안에 자동 배포된다.
- PR은 GitHub Actions의 `./gradlew test`를 통과해야 한다. 팀원은 자기 부분에 정상 동작 1개, 권한 1개 이상의 테스트를 쓴다.
- 커밋 메시지는 `type: 설명` 형식이다. 예: `feat: 리뷰 작성 API 추가`. type은 feat, fix, refactor, test, docs, chore를 쓴다.
- **팀원 코드의 경계**
  - 핵심 코드는 팀원 코드에 의존하지 않는다. 팀원 폴더를 지워도 구매, 외주, 이슈 흐름이 동작해야 한다.
  - 자기 폴더와 자기 템플릿만 고친다. 테이블은 팀원 1의 `review`만 새로 만든다.
  - 핵심 데이터는 자기 Repository의 읽기 전용 쿼리로만 조회하고, 저장·변경은 제공된 메서드로만 한다.
- **수정 금지 파일.** 필요하면 본인에게 요청한다: `SecurityConfig`, `templates/layout/`, `style.css`, `api.js`, `build.gradle`, `application.yaml`, 핵심 엔티티.

## 코드 규칙

- API 응답은 `ApiResponse`(`success`, `message`, `data`)이고, 실패는 `BusinessException`으로 던진다. 400, 401, 403, 404(남의 비공개 자원 포함), 409, 429를 구분한다.
- 페이지는 Thymeleaf로 그리고, 쓰기는 `api.js`로 `/api/**`를 호출한다. `api.js`가 CSRF 토큰과 오류 표시를 처리한다.
- 엔티티에 공개 setter를 두지 않는다. 상태는 `milestone.approve()` 같은 도메인 메서드로만 바꾼다.
- 엔티티를 API나 템플릿에 직접 넘기지 않고 DTO로 바꾼다. `open-in-view`는 꺼져 있다.
- 금액은 `long` 원 단위이고 원 미만은 버린다. 현재 시각은 `Clock` 빈에서 얻는다.
- 권한은 `SecurityConfig`의 URL 규칙과 서비스의 당사자 확인, 두 단계로 처리한다. 새 URL은 기본적으로 로그인이 필요하다.
- `th:utext`는 `MarkdownRenderer` 결과에만 쓴다.
- 비밀번호, API 키, 토큰을 코드, 로그, 응답, Git에 남기지 않는다. 키는 환경변수로만 받는다.
- 결제, 메일, AI, 파일 저장은 인터페이스(`PaymentGateway`, `MailGateway`, `AiEstimator`, `FileStorage`) 뒤에 둔다. 테스트에서는 가짜 구현을 쓰고, 테스트 DB는 H2가 아니라 MySQL 컨테이너다.
- 지금은 모의 결제다. 실제 공개 전 필수 항목은 스펙 15장에 있다.
