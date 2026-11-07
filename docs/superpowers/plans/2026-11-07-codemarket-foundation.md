# Codemarket 기반 단계 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Docker로 실행되는 프로젝트 뼈대, 보안, 공통 레이아웃, 계정 기능, 엔티티 23개 중 22개, 샘플 데이터, 팀원용 제공 메서드와 작업 안내서를 완성해 팀원이 합류할 수 있게 한다.

**Architecture:** Spring Boot 4.1.1 단일 서버가 Thymeleaf 페이지와 `/api/**` JSON을 함께 제공한다. 기능별 폴더 안에 수업과 같은 `controller/service/repository/model/dto` 계층을 둔다. 메일, 파일, 결제, AI는 인터페이스 뒤에 두고 설정으로 구현을 고른다.

**Tech Stack:** Java 21, Gradle 9.7.1, Spring Boot 4.1.1(Web MVC, Thymeleaf, Data JPA, Security, Validation), Hibernate 7, Jackson 3, JUnit 6, MySQL 8.0, Docker Compose

**Spec:** `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md`

**검증:** 이 계획의 코드는 2026-11-07에 임시 폴더에서 그대로 실행해 확인했다. MySQL 8.0 컨테이너에서 테스트 192개 통과, `docker compose up --build`로 앱 실행, 브라우저에서 가입·로그인·프로필 수정·판매자 등록·파일 업로드까지 동작한다. GitHub Actions만 아직 실행해 보지 않았다.

## 전체 로드맵

스펙이 크기 때문에 단계마다 계획을 나눈다. 앞 단계가 끝나면 **날짜를 기다리지 않고 바로** 다음 계획을 실제 코드 기준으로 작성한다. 날짜는 늦어도 끝내야 하는 기한이다.

| 순서 | 계획 | 내용 | 기한 |
|---|---|---|---|
| 1 | **이 문서** | 기반 | 11/12 |
| 2 | 마켓·구매 | S01, M01, M02, M04, P02, 내 상품 목록, U01, 모의 결제, 라이선스, 다운로드, 마크다운 | 11/16 |
| 3 | 이슈·프로필 | M03, O01 | 11/18 |
| 4 | AI 견적 | A01, 추천, `claude-sonnet-5-5` 연동 | 11/20 |
| 5 | 외주 | O02, O06, O03, O04, 알림 화면, 자동 처리 | 11/26 |
| 6 | 마무리 | 팀원 코드 정리, 전체 테스트, 브라우저 점검, 시연 리허설 | 11/30 |

팀원 작업은 이 계획의 Task 11에서 만드는 `docs/team/*.md` 안내서를 따른다.

## Global Constraints

- Java 21, Spring Boot `4.1.1`, Gradle `9.7.1`, MySQL `8.0`. 버전을 올리지 않는다.
- 루트 패키지 `kr.ac.mjc.codemarket`. 기능 폴더 안은 `controller/service/repository/model/dto`.
- API 응답은 항상 `{ "success", "message", "data" }`. 실패도 같은 형식이고 HTTP 상태 코드를 구분한다.
- 엔티티에 공개 setter를 두지 않는다. 상태는 도메인 메서드로만 바꾸고, 잘못된 순서면 `BusinessException.conflict`를 던진다.
- 금액은 `long` 원 단위. 요율 계산은 `BigDecimal`이고 원 미만은 버린다.
- 현재 시각은 `Clock` 빈에서 얻는다. 시간대는 `Asia/Seoul`이다.
- 비밀값을 Git에 올리지 않는다. 비밀번호와 토큰은 로그와 API 응답에 넣지 않는다. 예외는 개발용 `LogMailGateway`의 메일 본문 출력뿐이다.
- enum 컬럼은 `columnDefinition = "varchar(30)"`으로 둔다. Hibernate 기본값인 MySQL `ENUM`은 값을 추가할 때 `ddl-auto: update`로 바뀌지 않기 때문이다.
- `spring.jpa.open-in-view`는 `false`다. 템플릿과 API에는 엔티티가 아니라 DTO를 넘긴다.
- 테스트는 `docker compose up -d db`로 띄운 MySQL(3307)을 쓴다. H2를 쓰지 않는다.
- Git Bash에서 Gradle을 실행할 때는 먼저 `export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1"`을 실행한다. IntelliJ에서는 JDK 21을 고른다.
- 작업 시작 전에 Docker Desktop을 켠다. 커밋 메시지는 `type: 설명` 형식으로 쓴다.

---

### Task 1: 저장소, 프로젝트, Docker, CI 뼈대

**Files:**
- Create: `.gitignore`, `.env.example`, `docker-compose.yml`, `docker/mysql/init/01-test-db.sql`, `.github/workflows/ci.yml`
- Create: `codemarket/` (start.spring.io 생성물), `codemarket/Dockerfile`, `codemarket/.dockerignore`
- Modify: `codemarket/build.gradle`, `codemarket/gradle/wrapper/gradle-wrapper.properties`
- Create: `codemarket/src/main/resources/application.yaml`, `codemarket/src/test/resources/application-test.yaml`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/CodemarketApplicationTests.java`

**Interfaces:**
- Produces: 프로필 `test`로 뜨는 Spring 컨텍스트, 3307 포트의 MySQL, `codemarket_test` DB, `app.*` 설정 키

- [ ] **Step 1: Git 저장소와 Spring 프로젝트를 만든다**

사용자가 이미 `codemarket/`을 만들었다면 `curl`과 `unzip`은 건너뛴다.

```bash
cd /c/MyCode/webStudyProject
git init -b main
curl -s -o codemarket.zip "https://start.spring.io/starter.zip?type=gradle-project&language=java&bootVersion=4.1.2&groupId=kr.ac.mjc&artifactId=codemarket&name=codemarket&packageName=kr.ac.mjc.codemarket&packaging=jar&javaVersion=21&configurationFileFormat=yaml&dependencies=web,data-jpa,thymeleaf,mysql,security,validation&baseDir=codemarket"
unzip -q codemarket.zip && rm codemarket.zip
rm -f codemarket/HELP.md
sed -i 's#gradle-[0-9.]*-bin.zip#gradle-9.7.1-bin.zip#' codemarket/gradle/wrapper/gradle-wrapper.properties
```

- [ ] **Step 2: 설정 파일을 작성한다**

**`.gitignore`**

```gitignore
.env
.superpowers/
.playwright-mcp/
.idea/
.vscode/
*.iml
.DS_Store
```

**`.env.example`**

```dotenv
# cp .env.example .env 로 복사해서 쓴다. .env는 Git에 올리지 않는다.
MYSQL_ROOT_PASSWORD=root
DB_PASSWORD=codemarket
SPRING_PROFILES_ACTIVE=dev
APP_NAME=Codemarket
APP_BASE_URL=http://localhost:8080
APP_AUTH_EMAIL_VERIFICATION_REQUIRED=false
APP_MAIL_GATEWAY=log
APP_AI_API_KEY=
APP_SECURITY_HASH_SALT=dev-only-salt
```

**`docker-compose.yml`**

```yaml
name: codemarket

services:
  db:
    image: mysql:8.0
    environment:
      MYSQL_ROOT_PASSWORD: ${MYSQL_ROOT_PASSWORD:-root}
      MYSQL_DATABASE: codemarket
      MYSQL_USER: codemarket
      MYSQL_PASSWORD: ${DB_PASSWORD:-codemarket}
      TZ: Asia/Seoul
    command:
      - --character-set-server=utf8mb4
      - --collation-server=utf8mb4_0900_ai_ci
    ports:
      - "3307:3306"
    volumes:
      - db-data:/var/lib/mysql
      - ./docker/mysql/init:/docker-entrypoint-initdb.d:ro
    healthcheck:
      test: ["CMD-SHELL", "mysqladmin ping -h 127.0.0.1 -uroot -p$$MYSQL_ROOT_PASSWORD --silent"]
      interval: 5s
      timeout: 5s
      retries: 30

  app:
    build: ./codemarket
    depends_on:
      db:
        condition: service_healthy
    environment:
      SPRING_PROFILES_ACTIVE: ${SPRING_PROFILES_ACTIVE:-dev}
      DB_URL: jdbc:mysql://db:3306/codemarket?sslMode=DISABLED&allowPublicKeyRetrieval=true&characterEncoding=UTF-8
      DB_USERNAME: codemarket
      DB_PASSWORD: ${DB_PASSWORD:-codemarket}
      APP_NAME: ${APP_NAME:-Codemarket}
      APP_BASE_URL: ${APP_BASE_URL:-http://localhost:8080}
      APP_AUTH_EMAIL_VERIFICATION_REQUIRED: ${APP_AUTH_EMAIL_VERIFICATION_REQUIRED:-false}
      APP_MAIL_GATEWAY: ${APP_MAIL_GATEWAY:-log}
      APP_AI_API_KEY: ${APP_AI_API_KEY:-}
      APP_SECURITY_HASH_SALT: ${APP_SECURITY_HASH_SALT:-dev-only-salt}
      APP_STORAGE_ROOT: /data/storage
      TZ: Asia/Seoul
    ports:
      - "8080:8080"
    volumes:
      - storage-data:/data/storage

volumes:
  db-data:
  storage-data:
```

**`docker/mysql/init/01-test-db.sql`**

```sql
CREATE DATABASE IF NOT EXISTS codemarket_test;
GRANT ALL PRIVILEGES ON codemarket_test.* TO 'codemarket'@'%';
FLUSH PRIVILEGES;
```

**`codemarket/Dockerfile`**

```dockerfile
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew && ./gradlew --no-daemon dependencies > /dev/null
COPY src src
RUN ./gradlew --no-daemon bootJar -x test

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 1001 codemarket && mkdir -p /data/storage && chown -R codemarket /data
COPY --from=build /workspace/build/libs/*.jar app.jar
USER codemarket
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
```

**`codemarket/.dockerignore`**

```gitignore
.gradle
build
.idea
*.iml
```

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

dependencies {
	implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
	implementation 'org.springframework.boot:spring-boot-starter-security'
	implementation 'org.springframework.boot:spring-boot-starter-thymeleaf'
	implementation 'org.springframework.boot:spring-boot-starter-validation'
	implementation 'org.springframework.boot:spring-boot-starter-webmvc'
	runtimeOnly 'com.mysql:mysql-connector-j'
	testImplementation 'org.springframework.boot:spring-boot-starter-data-jpa-test'
	testImplementation 'org.springframework.boot:spring-boot-starter-security-test'
	testImplementation 'org.springframework.boot:spring-boot-starter-thymeleaf-test'
	testImplementation 'org.springframework.boot:spring-boot-starter-validation-test'
	testImplementation 'org.springframework.boot:spring-boot-starter-webmvc-test'
	testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
}

// plain jar를 만들지 않아 Dockerfile이 jar 하나만 복사하게 한다.
tasks.named('jar') {
	enabled = false
}

tasks.named('test') {
	useJUnitPlatform()
}
```

**`codemarket/src/main/resources/application.yaml`**

```yaml
spring:
  application:
    name: codemarket
  datasource:
    url: ${DB_URL:jdbc:mysql://localhost:3307/codemarket?sslMode=DISABLED&allowPublicKeyRetrieval=true&characterEncoding=UTF-8}
    username: ${DB_USERNAME:codemarket}
    password: ${DB_PASSWORD:codemarket}
  jpa:
    open-in-view: false
    hibernate:
      ddl-auto: update
  servlet:
    multipart:
      max-file-size: 500MB
      max-request-size: 510MB

server:
  servlet:
    session:
      timeout: 30m
      cookie:
        http-only: true
        same-site: lax

app:
  name: Codemarket
  base-url: http://localhost:8080
  auth:
    email-verification-required: false
  product:
    auto-approve: false
  fee:
    market: 0.15
    outsourcing: 0.10
    withholding: 0.033
    min-payout: 10000
  payment:
    gateway: mock
  mail:
    gateway: log
    api-url: ""
    api-key: ""
    from-name: ""
  ai:
    api-key: ""
    model: claude-sonnet-5-5
    day-rate: 300000
    days:
      low: 2
      medium: 5
      high: 10
    daily-limit:
      guest: 3
      member: 20
  security:
    hash-salt: dev-only-salt
  storage:
    root: ${user.home}/codemarket-storage

---
spring:
  config:
    activate:
      on-profile: dev
app:
  product:
    auto-approve: true
```

**`codemarket/src/test/resources/application-test.yaml`**

```yaml
spring:
  datasource:
    url: jdbc:mysql://${TEST_DB_HOST:localhost}:${TEST_DB_PORT:3307}/codemarket_test?sslMode=DISABLED&allowPublicKeyRetrieval=true&characterEncoding=UTF-8
    username: codemarket
    password: codemarket
  jpa:
    hibernate:
      ddl-auto: create

app:
  security:
    hash-salt: test-salt
  storage:
    root: ${java.io.tmpdir}/codemarket-test-storage
```

**`.github/workflows/ci.yml`**

```yaml
name: CI

on:
  pull_request:
  push:
    branches: [main]

jobs:
  test:
    runs-on: ubuntu-latest
    services:
      mysql:
        image: mysql:8.0
        env:
          MYSQL_ROOT_PASSWORD: root
          MYSQL_DATABASE: codemarket_test
          MYSQL_USER: codemarket
          MYSQL_PASSWORD: codemarket
        ports:
          - 3307:3306
        options: >-
          --health-cmd="mysqladmin ping -h 127.0.0.1 -uroot -proot --silent"
          --health-interval=5s
          --health-timeout=5s
          --health-retries=30
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '21'
      - uses: gradle/actions/setup-gradle@v4
      - name: Test
        working-directory: codemarket
        run: ./gradlew test
```

- [ ] **Step 3: 테스트가 test 프로필을 쓰게 한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/CodemarketApplicationTests.java`**

```java
package kr.ac.mjc.codemarket;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class CodemarketApplicationTests {

    @Test
    void contextLoads() {
    }
}
```

- [ ] **Step 4: DB를 띄우고 테스트를 실행한다**

```bash
docker compose up -d db
until [ "$(docker inspect -f '{{.State.Health.Status}}' codemarket-db-1)" = "healthy" ]; do sleep 2; done
cd codemarket && export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1" && ./gradlew test && cd ..
```

Expected: `BUILD SUCCESSFUL`. Docker Desktop이 꺼져 있으면 첫 명령이 실패한다. 켜고 다시 실행한다.

- [ ] **Step 5: 앱 이미지가 빌드되는지 확인한다**

```bash
docker compose build app
```

Expected: `codemarket-app  Built`

- [ ] **Step 6: 커밋한다**

```bash
git add .gitignore .env.example docker-compose.yml docker .github codemarket CLAUDE.md design docs
git commit -m "chore: 프로젝트 뼈대, Docker, CI 구성"
```

Expected: `git status --short`에 `.env`와 `.superpowers/`가 나오지 않는다.

---

### Task 2: 공통 응답, 예외, 설정, 시간, 기본 엔티티

**Files:**
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/api/ApiResponse.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/error/BusinessException.java`, `ApiExceptionHandler.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/config/AppProperties.java`, `TimeConfig.java`, `JpaConfig.java`, `AsyncConfig.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/model/BaseEntity.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/money/Money.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/CodemarketApplication.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/common/error/ApiExceptionHandlerTest.java`, `common/money/MoneyTest.java`

**Interfaces:**
- Produces: `ApiResponse.ok(T)`, `ApiResponse.ok()`, `ApiResponse.fail(String)`
- Produces: `BusinessException.badRequest|forbidden|notFound|conflict|tooManyRequests(String)`
- Produces: `AppProperties`, `Clock` 빈, `BaseEntity`(`getId()`, `getCreatedAt()`, `getUpdatedAt()`), `Money.floor(long, BigDecimal)`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/common/error/ApiExceptionHandlerTest.java`**

```java
package kr.ac.mjc.codemarket.common.error;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

class ApiExceptionHandlerTest {

    @RestController
    static class SampleController {
        record Body(@NotBlank(message = "이름을 입력해 주세요.") String name) {}

        @GetMapping("/conflict")
        void conflict() {
            throw BusinessException.conflict("이미 승인되었습니다.");
        }

        @GetMapping("/not-found")
        void notFound() {
            throw BusinessException.notFound("찾을 수 없습니다.");
        }

        @GetMapping("/boom")
        void boom() {
            throw new IllegalStateException("db password is secret");
        }

        @PostMapping("/valid")
        void valid(@Valid @RequestBody Body body) {
        }
    }

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new SampleController())
            .setControllerAdvice(new ApiExceptionHandler())
            .build();

    @Test
    void businessExceptionKeepsStatusAndMessage() throws Exception {
        mvc.perform(get("/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("이미 승인되었습니다."));
        mvc.perform(get("/not-found")).andExpect(status().isNotFound());
    }

    @Test
    void validationFailureReturnsFirstMessage() throws Exception {
        mvc.perform(post("/valid").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("이름을 입력해 주세요."));
    }

    @Test
    void malformedJsonIsBadRequest() throws Exception {
        mvc.perform(post("/valid").contentType(MediaType.APPLICATION_JSON).content("{oops"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void unexpectedErrorHidesDetails() throws Exception {
        mvc.perform(get("/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("서버 오류가 발생했습니다. 잠시 후 다시 시도해 주세요."));
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/common/money/MoneyTest.java`**

```java
package kr.ac.mjc.codemarket.common.money;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    void floorsBelowOneWon() {
        assertThat(Money.floor(29_000, new BigDecimal("0.15"))).isEqualTo(4_350);
        assertThat(Money.floor(8_500, new BigDecimal("0.033"))).isEqualTo(280);
        assertThat(Money.floor(800_000, new BigDecimal("0.033"))).isEqualTo(26_400);
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*ApiExceptionHandlerTest' --tests '*MoneyTest'`
Expected: FAIL. `BusinessException`, `Money`를 찾을 수 없다는 컴파일 오류.

- [ ] **Step 3: 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/CodemarketApplication.java`**

```java
package kr.ac.mjc.codemarket;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class CodemarketApplication {

    public static void main(String[] args) {
        SpringApplication.run(CodemarketApplication.class, args);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/api/ApiResponse.java`**

```java
package kr.ac.mjc.codemarket.common.api;

public record ApiResponse<T>(boolean success, String message, T data) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, null, data);
    }

    public static ApiResponse<Void> ok() {
        return new ApiResponse<>(true, null, null);
    }

    public static ApiResponse<Void> fail(String message) {
        return new ApiResponse<>(false, message, null);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/error/BusinessException.java`**

```java
package kr.ac.mjc.codemarket.common.error;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** API에서는 공통 형식으로, 페이지에서는 상태 코드의 오류 페이지로 바뀐다. */
public class BusinessException extends ResponseStatusException {

    private BusinessException(HttpStatus status, String message) {
        super(status, message);
    }

    public static BusinessException badRequest(String message) {
        return new BusinessException(HttpStatus.BAD_REQUEST, message);
    }

    public static BusinessException forbidden(String message) {
        return new BusinessException(HttpStatus.FORBIDDEN, message);
    }

    public static BusinessException notFound(String message) {
        return new BusinessException(HttpStatus.NOT_FOUND, message);
    }

    public static BusinessException conflict(String message) {
        return new BusinessException(HttpStatus.CONFLICT, message);
    }

    public static BusinessException tooManyRequests(String message) {
        return new BusinessException(HttpStatus.TOO_MANY_REQUESTS, message);
    }

    @Override
    public String getMessage() {
        return getReason();
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/error/ApiExceptionHandler.java`**

```java
package kr.ac.mjc.codemarket.common.error;

import kr.ac.mjc.codemarket.common.api.ApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice(annotations = RestController.class)
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> business(BusinessException e) {
        return ResponseEntity.status(e.getStatusCode()).body(ApiResponse.fail(e.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> invalid(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getAllErrors().stream()
                .findFirst()
                .map(error -> error.getDefaultMessage())
                .orElse("입력값을 확인해 주세요.");
        return ResponseEntity.badRequest().body(ApiResponse.fail(message));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiResponse<Void>> unreadable(Exception e) {
        return ResponseEntity.badRequest().body(ApiResponse.fail("입력값을 확인해 주세요."));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Void>> tooLarge(MaxUploadSizeExceededException e) {
        return ResponseEntity.badRequest().body(ApiResponse.fail("파일이 너무 큽니다."));
    }

    @ExceptionHandler({ObjectOptimisticLockingFailureException.class, DataIntegrityViolationException.class})
    public ResponseEntity<ApiResponse<Void>> collision(Exception e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiResponse.fail("다른 요청과 겹쳤습니다. 다시 시도해 주세요."));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> unexpected(Exception e) {
        log.error("Unhandled API error", e);
        return ResponseEntity.internalServerError().body(ApiResponse.fail("서버 오류가 발생했습니다. 잠시 후 다시 시도해 주세요."));
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/config/AppProperties.java`**

```java
package kr.ac.mjc.codemarket.common.config;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app")
public record AppProperties(
        String name,
        String baseUrl,
        Auth auth,
        Product product,
        Fee fee,
        Payment payment,
        Mail mail,
        Ai ai,
        Security security,
        Storage storage) {

    public record Auth(boolean emailVerificationRequired) {}

    public record Product(boolean autoApprove) {}

    public record Fee(BigDecimal market, BigDecimal outsourcing, BigDecimal withholding, long minPayout) {}

    public record Payment(String gateway) {}

    public record Mail(String gateway, String apiUrl, String apiKey, String fromName) {}

    public record Ai(String apiKey, String model, long dayRate, Days days, DailyLimit dailyLimit) {
        public record Days(int low, int medium, int high) {}

        public record DailyLimit(int guest, int member) {}
    }

    public record Security(String hashSalt) {}

    public record Storage(String root) {}
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/config/TimeConfig.java`**

```java
package kr.ac.mjc.codemarket.common.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TimeConfig {

    public static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

    @Bean
    public Clock clock() {
        return Clock.system(ZONE);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/config/JpaConfig.java`**

```java
package kr.ac.mjc.codemarket.common.config;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@Configuration
@EnableJpaAuditing(dateTimeProviderRef = "auditingDateTimeProvider")
public class JpaConfig {

    @Bean
    public DateTimeProvider auditingDateTimeProvider(Clock clock) {
        return () -> Optional.of(LocalDateTime.now(clock));
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/config/AsyncConfig.java`**

```java
package kr.ac.mjc.codemarket.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

@Configuration
@EnableAsync
public class AsyncConfig {
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/model/BaseEntity.java`**

```java
package kr.ac.mjc.codemarket.common.model;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import java.time.LocalDateTime;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public Long getId() {
        return id;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/money/Money.java`**

```java
package kr.ac.mjc.codemarket.common.money;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Money {

    private Money() {
    }

    /** 금액에 요율을 곱하고 원 미만을 버린다. */
    public static long floor(long amount, BigDecimal rate) {
        return BigDecimal.valueOf(amount).multiply(rate).setScale(0, RoundingMode.FLOOR).longValueExact();
    }
}
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*ApiExceptionHandlerTest' --tests '*MoneyTest'`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 5: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 공통 응답, 예외 처리, 설정, 기본 엔티티 추가"
```

---

### Task 3: 계정 엔티티와 Spring Security

**Files:**
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/file/model/StoredFile.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/model/User.java`, `Role.java`, `UserStatus.java`, `SellerProfile.java`, `SellerType.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/repository/UserRepository.java`, `SellerProfileRepository.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/security/UserPrincipal.java`, `AppUserDetailsService.java`, `LoginAttemptService.java`, `LoginSuccessHandler.java`, `LoginFailureHandler.java`, `ApiSecurityResponses.java`, `SecurityConfig.java`, `SessionTerminator.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/support/*`, `common/security/SecurityRulesTest.java`, `LoginFlowTest.java`

**Interfaces:**
- Consumes: `BaseEntity`, `Clock`
- Produces: `User.register(email, passwordHash, nickname, termsAgreedAt, marketingAgreed, emailVerifiedAt)`, `User.grantAdmin()`, `User.recordLoginFailure(now)`, `User.recordLoginSuccess()`, `User.isLocked(now)`, `User.isActive()`, `User.changePassword(hash)`, `User.updateProfile(nickname, bio)`, `User.changeAvatar(file)`, `User.withdraw(now)`
- Produces: `UserRepository.findByEmail(String)`, `SellerProfileRepository.existsByUserId(Long)`, `findByUserId(Long)`
- Produces: `UserPrincipal`(`getId()`, `getNickname()`, `isSeller()`, `isAdmin()`), `UserPrincipal.of(User, boolean seller, boolean locked)`, `SessionTerminator.expireSessions(long userId, String exceptSessionId)`
- Produces (테스트): `IntegrationTestBase`, `MutableClock.advance(Duration)`, `TestUsers.create|createSeller|createAdmin|principal`

- [ ] **Step 1: 테스트 지원 코드를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/support/MutableClock.java`**

```java
package kr.ac.mjc.codemarket.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import kr.ac.mjc.codemarket.common.config.TimeConfig;

/** 시간을 직접 움직이는 테스트용 시계. 시작 시각은 2026-11-16(월) 10:00 KST다. */
public class MutableClock extends Clock {

    private static final Instant START = Instant.parse("2026-11-16T01:00:00Z");

    private Instant now = START;

    public void advance(Duration duration) {
        now = now.plus(duration);
    }

    public void reset() {
        now = START;
    }

    @Override
    public ZoneId getZone() {
        return TimeConfig.ZONE;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }

    @Override
    public Instant instant() {
        return now;
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/support/DatabaseCleaner.java`**

```java
package kr.ac.mjc.codemarket.support;

import java.sql.Statement;
import java.util.List;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;

public class DatabaseCleaner {

    private final JdbcTemplate jdbc;

    public DatabaseCleaner(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void clean() {
        List<String> tables = jdbc.queryForList("SHOW TABLES", String.class);
        jdbc.execute((ConnectionCallback<Void>) connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute("SET FOREIGN_KEY_CHECKS = 0");
                for (String table : tables) {
                    statement.execute("DELETE FROM `" + table + "`");
                }
                statement.execute("SET FOREIGN_KEY_CHECKS = 1");
            }
            return null;
        });
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/support/TestUsers.java`**

```java
package kr.ac.mjc.codemarket.support;

import java.time.Clock;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.SellerType;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;

public class TestUsers {

    public static final String PASSWORD = "password12";

    private final UserRepository users;
    private final SellerProfileRepository sellers;
    private final PasswordEncoder encoder;
    private final Clock clock;

    public TestUsers(UserRepository users, SellerProfileRepository sellers, PasswordEncoder encoder, Clock clock) {
        this.users = users;
        this.sellers = sellers;
        this.encoder = encoder;
        this.clock = clock;
    }

    public User create(String email, String nickname) {
        LocalDateTime now = LocalDateTime.now(clock);
        return users.save(User.register(email, encoder.encode(PASSWORD), nickname, now, false, now));
    }

    public User createSeller(String email, String nickname) {
        User user = create(email, nickname);
        sellers.save(new SellerProfile(user, SellerType.INDIVIDUAL, "소개", "자세한 소개"));
        return user;
    }

    public User createAdmin(String email, String nickname) {
        User user = create(email, nickname);
        user.grantAdmin();
        return users.save(user);
    }

    public UserPrincipal principal(User user) {
        return UserPrincipal.of(user, sellers.existsByUserId(user.getId()), false);
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/support/TestSupportConfig.java`**

```java
package kr.ac.mjc.codemarket.support;

import java.time.Clock;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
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
    public DatabaseCleaner databaseCleaner(JdbcTemplate jdbc) {
        return new DatabaseCleaner(jdbc);
    }

    @Bean
    public TestUsers testUsers(UserRepository users, SellerProfileRepository sellers, PasswordEncoder encoder, Clock clock) {
        return new TestUsers(users, sellers, encoder, clock);
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/support/IntegrationTestBase.java`**

```java
package kr.ac.mjc.codemarket.support;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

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
    private DatabaseCleaner databaseCleaner;

    @BeforeEach
    void resetState() {
        databaseCleaner.clean();
        clock.reset();
    }
}
```

- [ ] **Step 2: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/common/security/SecurityRulesTest.java`**

```java
package kr.ac.mjc.codemarket.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SecurityRulesTest extends IntegrationTestBase {

    @ParameterizedTest
    @ValueSource(strings = {"/", "/market", "/products/1", "/products/1/issues", "/products/1/issues/2",
            "/ai/estimate", "/creators", "/creators/1", "/outsourcing", "/outsourcing/12", "/policies/terms",
            "/login", "/join", "/password/forgot", "/password/reset", "/files/1", "/css/style.css"})
    void anonymousCanOpenPublicPages(String path) throws Exception {
        int status = mvc.perform(get(path)).andReturn().getResponse().getStatus();
        assertThat(status).isNotIn(301, 302, 401, 403);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/me", "/chat", "/chat/1", "/checkout/1", "/contracts/1", "/seller", "/seller/products",
            "/admin", "/outsourcing/new", "/outsourcing/abc", "/ai/estimate/1", "/some-new-page"})
    void anonymousPageGoesToLogin(String path) throws Exception {
        mvc.perform(get(path))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/me", "/api/admin/products", "/api/seller/stats", "/api/some-new-api"})
    void anonymousApiGets401Json(String path) throws Exception {
        mvc.perform(get(path))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("로그인이 필요합니다."));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/admin", "/seller", "/seller/settlements", "/api/admin/products", "/api/seller/stats"})
    void normalUserCannotOpenRoleAreas(String path) throws Exception {
        User user = testUsers.create("user@example.com", "회원");
        mvc.perform(get(path).with(user(testUsers.principal(user)))).andExpect(status().isForbidden());
    }

    @Test
    void forbiddenPageIsNotJson() throws Exception {
        User user = testUsers.create("user@example.com", "회원");
        String body = mvc.perform(get("/admin").with(user(testUsers.principal(user))))
                .andExpect(status().isForbidden())
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("success");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/seller", "/seller/settlements", "/api/seller/stats"})
    void sellerCanOpenSellerArea(String path) throws Exception {
        User seller = testUsers.createSeller("seller@example.com", "판매자");
        int status = mvc.perform(get(path).with(user(testUsers.principal(seller)))).andReturn().getResponse().getStatus();
        assertThat(status).isNotIn(302, 401, 403);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/admin", "/api/admin/products"})
    void adminCanOpenAdminAreaButSellerCannot(String path) throws Exception {
        User admin = testUsers.createAdmin("admin@example.com", "관리자");
        int status = mvc.perform(get(path).with(user(testUsers.principal(admin)))).andReturn().getResponse().getStatus();
        assertThat(status).isNotIn(302, 401, 403);

        User seller = testUsers.createSeller("seller@example.com", "판매자");
        mvc.perform(get(path).with(user(testUsers.principal(seller)))).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/auth/join", "/api/ai/estimates"})
    void postWithoutCsrfTokenIsRejected(String path) throws Exception {
        mvc.perform(post(path)).andExpect(status().isForbidden());
        int withToken = mvc.perform(post(path).with(csrf())).andReturn().getResponse().getStatus();
        assertThat(withToken).isNotIn(401, 403);
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/common/security/LoginFlowTest.java`**

```java
package kr.ac.mjc.codemarket.common.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import java.time.Duration;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestUsers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

class LoginFlowTest extends IntegrationTestBase {

    private static final String EMAIL = "minjun@example.com";

    @BeforeEach
    void createUser() {
        testUsers.create(EMAIL, "김민준");
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/login").param("email", email).param("password", password).with(csrf()));
    }

    @Test
    void correctPasswordLogsIn() throws Exception {
        login(EMAIL, TestUsers.PASSWORD)
                .andExpect(redirectedUrl("/"))
                .andExpect(authenticated().withUsername(EMAIL));
    }

    @Test
    void emailIsCaseInsensitive() throws Exception {
        login("MinJun@Example.com", TestUsers.PASSWORD).andExpect(authenticated().withUsername(EMAIL));
    }

    @Test
    void wrongPasswordFails() throws Exception {
        login(EMAIL, "wrong-password1").andExpect(redirectedUrl("/login?error")).andExpect(unauthenticated());
    }

    @Test
    void unknownEmailLooksLikeWrongPassword() throws Exception {
        login("nobody@example.com", "wrong-password1").andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void fiveFailuresLockForTenMinutes() throws Exception {
        for (int i = 0; i < 5; i++) {
            login(EMAIL, "wrong-password1").andExpect(redirectedUrl("/login?error"));
        }
        login(EMAIL, TestUsers.PASSWORD).andExpect(redirectedUrl("/login?locked")).andExpect(unauthenticated());

        clock.advance(Duration.ofMinutes(10).plusSeconds(1));

        login(EMAIL, TestUsers.PASSWORD).andExpect(authenticated());
    }

    @Test
    void successResetsFailureCount() throws Exception {
        for (int i = 0; i < 4; i++) {
            login(EMAIL, "wrong-password1");
        }
        login(EMAIL, TestUsers.PASSWORD).andExpect(authenticated());
        for (int i = 0; i < 4; i++) {
            login(EMAIL, "wrong-password1");
        }
        login(EMAIL, TestUsers.PASSWORD).andExpect(authenticated());
    }
}
```

- [ ] **Step 3: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*SecurityRulesTest' --tests '*LoginFlowTest'`
Expected: FAIL. `User`, `UserPrincipal`을 찾을 수 없다는 컴파일 오류.

- [ ] **Step 4: 엔티티를 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/file/model/StoredFile.java`**

```java
package kr.ac.mjc.codemarket.common.file.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.user.model.User;

@Entity
@Table(name = "stored_file")
public class StoredFile extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(nullable = false)
    private String originalName;

    @Column(nullable = false, unique = true)
    private String storageKey;

    @Column(nullable = false)
    private long sizeBytes;

    @Column(nullable = false, length = 100)
    private String contentType;

    @Column(name = "is_public", nullable = false)
    private boolean publicFile;

    protected StoredFile() {
    }

    public StoredFile(User owner, String originalName, String storageKey, long sizeBytes, String contentType, boolean publicFile) {
        this.owner = owner;
        this.originalName = originalName;
        this.storageKey = storageKey;
        this.sizeBytes = sizeBytes;
        this.contentType = contentType;
        this.publicFile = publicFile;
    }

    public User getOwner() {
        return owner;
    }

    public String getOriginalName() {
        return originalName;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public String getContentType() {
        return contentType;
    }

    public boolean isPublicFile() {
        return publicFile;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/model/Role.java`**

```java
package kr.ac.mjc.codemarket.user.model;

public enum Role {
    USER, ADMIN
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/model/UserStatus.java`**

```java
package kr.ac.mjc.codemarket.user.model;

public enum UserStatus {
    ACTIVE, WITHDRAWN
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/model/SellerType.java`**

```java
package kr.ac.mjc.codemarket.user.model;

public enum SellerType {
    INDIVIDUAL, BUSINESS
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/model/User.java`**

```java
package kr.ac.mjc.codemarket.user.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.model.BaseEntity;

@Entity
@Table(name = "users")
public class User extends BaseEntity {

    public static final String WITHDRAWN_NICKNAME = "탈퇴한 회원";
    private static final int MAX_LOGIN_FAILURES = 5;
    private static final int LOCK_MINUTES = 10;

    @Column(unique = true)
    private String email;

    @Column(length = 100)
    private String passwordHash;

    @Column(nullable = false, length = 30)
    private String nickname;

    @Column(length = 120)
    private String bio;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "avatar_file_id")
    private StoredFile avatarFile;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private Role role = Role.USER;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private UserStatus status = UserStatus.ACTIVE;

    private LocalDateTime emailVerifiedAt;

    @Column(nullable = false)
    private LocalDateTime termsAgreedAt;

    @Column(nullable = false)
    private boolean marketingAgreed;

    @Column(nullable = false)
    private int failedLoginCount;

    private LocalDateTime lockedUntil;

    private LocalDateTime withdrawnAt;

    protected User() {
    }

    public static User register(String email, String passwordHash, String nickname, LocalDateTime termsAgreedAt,
            boolean marketingAgreed, LocalDateTime emailVerifiedAt) {
        User user = new User();
        user.email = email;
        user.passwordHash = passwordHash;
        user.nickname = nickname;
        user.termsAgreedAt = termsAgreedAt;
        user.marketingAgreed = marketingAgreed;
        user.emailVerifiedAt = emailVerifiedAt;
        return user;
    }

    public void grantAdmin() {
        this.role = Role.ADMIN;
    }

    public void recordLoginFailure(LocalDateTime now) {
        failedLoginCount++;
        if (failedLoginCount >= MAX_LOGIN_FAILURES) {
            lockedUntil = now.plusMinutes(LOCK_MINUTES);
            failedLoginCount = 0;
        }
    }

    public void recordLoginSuccess() {
        failedLoginCount = 0;
        lockedUntil = null;
    }

    public boolean isLocked(LocalDateTime now) {
        return lockedUntil != null && lockedUntil.isAfter(now);
    }

    public boolean isActive() {
        return status == UserStatus.ACTIVE;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    public void changePassword(String newPasswordHash) {
        this.passwordHash = newPasswordHash;
        recordLoginSuccess();
    }

    public void updateProfile(String nickname, String bio) {
        this.nickname = nickname;
        this.bio = bio;
    }

    public void changeAvatar(StoredFile avatarFile) {
        this.avatarFile = avatarFile;
    }

    /** 행을 지우지 않고 개인정보만 지운다. 같은 이메일로 다시 가입할 수 있다. */
    public void withdraw(LocalDateTime now) {
        email = null;
        passwordHash = null;
        nickname = WITHDRAWN_NICKNAME;
        bio = null;
        avatarFile = null;
        marketingAgreed = false;
        status = UserStatus.WITHDRAWN;
        withdrawnAt = now;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getNickname() {
        return nickname;
    }

    public String getBio() {
        return bio;
    }

    public StoredFile getAvatarFile() {
        return avatarFile;
    }

    public Role getRole() {
        return role;
    }

    public UserStatus getStatus() {
        return status;
    }

    public LocalDateTime getEmailVerifiedAt() {
        return emailVerifiedAt;
    }

    public LocalDateTime getWithdrawnAt() {
        return withdrawnAt;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/model/SellerProfile.java`**

```java
package kr.ac.mjc.codemarket.user.model;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import kr.ac.mjc.codemarket.common.model.BaseEntity;

@Entity
@Table(name = "seller_profile")
public class SellerProfile extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private SellerType sellerType;

    @Column(nullable = false, length = 60)
    private String headline;

    @Column(columnDefinition = "TEXT")
    private String bio;

    @Column(length = 500)
    private String portfolioUrl;

    @Column(nullable = false)
    private boolean outsourcingAvailable = true;

    private Long priceMin;

    private Long priceMax;

    @ElementCollection
    @CollectionTable(name = "seller_tech_stack", joinColumns = @JoinColumn(name = "seller_profile_id"))
    @Column(name = "tech", nullable = false, length = 50)
    private List<String> techStack = new ArrayList<>();

    protected SellerProfile() {
    }

    public SellerProfile(User user, SellerType sellerType, String headline, String bio) {
        this.user = user;
        this.sellerType = sellerType;
        this.headline = headline;
        this.bio = bio;
    }

    public void update(SellerType sellerType, String headline, String bio, String portfolioUrl,
            boolean outsourcingAvailable, Long priceMin, Long priceMax, List<String> techStack) {
        this.sellerType = sellerType;
        this.headline = headline;
        this.bio = bio;
        this.portfolioUrl = portfolioUrl;
        this.outsourcingAvailable = outsourcingAvailable;
        this.priceMin = priceMin;
        this.priceMax = priceMax;
        this.techStack.clear();
        this.techStack.addAll(techStack);
    }

    public void stopOutsourcing() {
        this.outsourcingAvailable = false;
    }

    public User getUser() {
        return user;
    }

    public SellerType getSellerType() {
        return sellerType;
    }

    public String getHeadline() {
        return headline;
    }

    public String getBio() {
        return bio;
    }

    public String getPortfolioUrl() {
        return portfolioUrl;
    }

    public boolean isOutsourcingAvailable() {
        return outsourcingAvailable;
    }

    public Long getPriceMin() {
        return priceMin;
    }

    public Long getPriceMax() {
        return priceMax;
    }

    public List<String> getTechStack() {
        return techStack;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/repository/UserRepository.java`**

```java
package kr.ac.mjc.codemarket.user.repository;

import java.util.Optional;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/repository/SellerProfileRepository.java`**

```java
package kr.ac.mjc.codemarket.user.repository;

import java.util.Optional;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SellerProfileRepository extends JpaRepository<SellerProfile, Long> {

    boolean existsByUserId(Long userId);

    Optional<SellerProfile> findByUserId(Long userId);
}
```

- [ ] **Step 5: 보안을 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/security/UserPrincipal.java`**

```java
package kr.ac.mjc.codemarket.common.security;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** 세션에 저장되는 로그인 사용자. 컨트롤러에서 @AuthenticationPrincipal로 받는다. */
public class UserPrincipal implements UserDetails, CredentialsContainer {

    private final long id;
    private final String email;
    private String passwordHash;
    private final String nickname;
    private final boolean seller;
    private final boolean admin;
    private final boolean locked;

    private UserPrincipal(long id, String email, String passwordHash, String nickname, boolean seller, boolean admin, boolean locked) {
        this.id = id;
        this.email = email;
        this.passwordHash = passwordHash;
        this.nickname = nickname;
        this.seller = seller;
        this.admin = admin;
        this.locked = locked;
    }

    public static UserPrincipal of(User user, boolean seller, boolean locked) {
        return new UserPrincipal(user.getId(), user.getEmail(), user.getPasswordHash(), user.getNickname(), seller, user.isAdmin(), locked);
    }

    public long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getNickname() {
        return nickname;
    }

    public boolean isSeller() {
        return seller;
    }

    public boolean isAdmin() {
        return admin;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_USER"));
        if (seller) {
            authorities.add(new SimpleGrantedAuthority("ROLE_SELLER"));
        }
        if (admin) {
            authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
        }
        return authorities;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonLocked() {
        return !locked;
    }

    @Override
    public void eraseCredentials() {
        passwordHash = null;
    }

    /** SessionRegistry가 회원별로 세션을 찾을 때 쓴다. */
    @Override
    public boolean equals(Object other) {
        return other instanceof UserPrincipal that && that.id == id;
    }

    @Override
    public int hashCode() {
        return Long.hashCode(id);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/security/AppUserDetailsService.java`**

```java
package kr.ac.mjc.codemarket.common.security;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class AppUserDetailsService implements UserDetailsService {

    private final UserRepository users;
    private final SellerProfileRepository sellers;
    private final Clock clock;

    public AppUserDetailsService(UserRepository users, SellerProfileRepository sellers, Clock clock) {
        this.users = users;
        this.sellers = sellers;
        this.clock = clock;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        User user = users.findByEmail(email.trim().toLowerCase(Locale.ROOT))
                .filter(User::isActive)
                .orElseThrow(() -> new UsernameNotFoundException("user not found"));
        boolean seller = sellers.existsByUserId(user.getId());
        return UserPrincipal.of(user, seller, user.isLocked(LocalDateTime.now(clock)));
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/security/LoginAttemptService.java`**

```java
package kr.ac.mjc.codemarket.common.security;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoginAttemptService {

    private final UserRepository users;
    private final Clock clock;

    public LoginAttemptService(UserRepository users, Clock clock) {
        this.users = users;
        this.clock = clock;
    }

    @Transactional
    public void recordFailure(String email) {
        if (email == null) {
            return;
        }
        users.findByEmail(email.trim().toLowerCase(Locale.ROOT))
                .ifPresent(user -> user.recordLoginFailure(LocalDateTime.now(clock)));
    }

    @Transactional
    public void recordSuccess(long userId) {
        users.findById(userId).ifPresent(User::recordLoginSuccess);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/security/LoginSuccessHandler.java`**

```java
package kr.ac.mjc.codemarket.common.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

@Component
public class LoginSuccessHandler extends SavedRequestAwareAuthenticationSuccessHandler {

    private final LoginAttemptService loginAttempts;

    public LoginSuccessHandler(LoginAttemptService loginAttempts) {
        this.loginAttempts = loginAttempts;
        setDefaultTargetUrl("/");
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws ServletException, IOException {
        if (authentication.getPrincipal() instanceof UserPrincipal principal) {
            loginAttempts.recordSuccess(principal.getId());
        }
        super.onAuthenticationSuccess(request, response, authentication);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/security/LoginFailureHandler.java`**

```java
package kr.ac.mjc.codemarket.common.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

@Component
public class LoginFailureHandler implements AuthenticationFailureHandler {

    private final LoginAttemptService loginAttempts;

    public LoginFailureHandler(LoginAttemptService loginAttempts) {
        this.loginAttempts = loginAttempts;
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
            throws IOException {
        if (exception instanceof LockedException) {
            response.sendRedirect("/login?locked");
            return;
        }
        loginAttempts.recordFailure(request.getParameter("email"));
        response.sendRedirect("/login?error");
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/security/ApiSecurityResponses.java`**

```java
package kr.ac.mjc.codemarket.common.security;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.MediaType;

/** Security 필터 단계에서 API에 공통 형식의 오류를 돌려준다. */
final class ApiSecurityResponses {

    private ApiSecurityResponses() {
    }

    static void write(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"success\":false,\"message\":\"" + message + "\",\"data\":null}");
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/security/SessionTerminator.java`**

```java
package kr.ac.mjc.codemarket.common.security;

import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.stereotype.Component;

@Component
public class SessionTerminator {

    private final SessionRegistry registry;

    public SessionTerminator(SessionRegistry registry) {
        this.registry = registry;
    }

    /** 회원의 세션을 끊는다. exceptSessionId가 null이면 전부 끊는다. */
    public void expireSessions(long userId, String exceptSessionId) {
        for (Object principal : registry.getAllPrincipals()) {
            if (principal instanceof UserPrincipal user && user.getId() == userId) {
                for (SessionInformation session : registry.getAllSessions(principal, false)) {
                    if (!session.getSessionId().equals(exceptSessionId)) {
                        session.expireNow();
                    }
                }
            }
        }
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/security/SecurityConfig.java`**

```java
package kr.ac.mjc.codemarket.common.security;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.session.HttpSessionEventPublisher;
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
        AuthenticationEntryPoint loginPage = new LoginUrlAuthenticationEntryPoint("/login");
        AccessDeniedHandler errorPage = new AccessDeniedHandlerImpl();

        // Accept 헤더와 관계없이 경로로만 나눈다. API는 JSON, 페이지는 로그인 화면이나 오류 페이지로 보낸다.
        AuthenticationEntryPoint unauthorized = (request, response, e) -> {
            if (api.matches(request)) {
                ApiSecurityResponses.write(response, HttpServletResponse.SC_UNAUTHORIZED, "로그인이 필요합니다.");
            } else {
                loginPage.commence(request, response, e);
            }
        };
        AccessDeniedHandler forbidden = (request, response, e) -> {
            if (api.matches(request)) {
                ApiSecurityResponses.write(response, HttpServletResponse.SC_FORBIDDEN, "권한이 없습니다.");
            } else {
                errorPage.handle(request, response, e);
            }
        };

        http
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_PAGES).permitAll()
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
                        .expiredUrl("/login?expired"))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden));
        return http.build();
    }
}
```

- [ ] **Step 6: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*SecurityRulesTest' --tests '*LoginFlowTest'`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 7: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 계정 엔티티와 Spring Security 구성"
```

---

### Task 4: 공통 레이아웃과 인증 페이지

**Files:**
- Create: `codemarket/src/main/resources/static/css/style.css` (시안 복사), `static/css/auth.css`, `static/js/app.js`, `static/js/api.js`, `static/js/auth.js`
- Create: `codemarket/src/main/resources/templates/layout/fragments.html`, `templates/home/index.html`, `templates/auth/login.html`, `join.html`, `password-forgot.html`, `password-reset.html`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/web/GlobalModelAdvice.java`, `HomeController.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/controller/AuthPageController.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/user/controller/AuthPagesTest.java`

**Interfaces:**
- Consumes: `AppProperties`, `UserPrincipal`
- Produces: 모든 템플릿에서 쓰는 모델 값 `appName`, `currentUser`
- Produces: fragment `layout/fragments :: head(title, css)`, `gnb(active)`, `footer`, `sellerNav(active)`. `gnb`의 `active`는 `home|market|outsourcing|creators|ai`
- Produces: 브라우저 전역 `api.get(url)`, `api.post(url, body)`, `api.patch(url, body)`, `api.delete(url, body)`, `api.upload(url, formData)`, `api.showError(message)`. 성공하면 `data`를 돌려주고, 실패하면 메시지를 표시한 뒤 `Error`를 던진다.

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/user/controller/AuthPagesTest.java`**

```java
package kr.ac.mjc.codemarket.user.controller;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;

class AuthPagesTest extends IntegrationTestBase {

    @Test
    void loginPageHasFormWithCsrfAndNoSocialLogin() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("action=\"/login\""),
                        containsString("name=\"_csrf\""),
                        containsString("name=\"email\""),
                        containsString("href=\"/password/forgot\""),
                        not(containsString("카카오")))));
    }

    @Test
    void loginPageExplainsFailures() throws Exception {
        mvc.perform(get("/login").param("error", "")).andExpect(content().string(containsString("이메일 또는 비밀번호가 올바르지 않습니다.")));
        mvc.perform(get("/login").param("locked", "")).andExpect(content().string(containsString("10분 뒤에 다시 시도해 주세요.")));
        mvc.perform(get("/login").param("expired", "")).andExpect(content().string(containsString("다시 로그인해 주세요.")));
    }

    @Test
    void joinPageKnowsWhetherVerificationIsRequired() throws Exception {
        mvc.perform(get("/join"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("data-verification=\"false\""),
                        containsString("id=\"join-form\""),
                        containsString("/js/auth.js"))));
    }

    @Test
    void passwordPagesRender() throws Exception {
        mvc.perform(get("/password/forgot")).andExpect(status().isOk()).andExpect(content().string(containsString("id=\"forgot-form\"")));
        mvc.perform(get("/password/reset").param("token", "abc123"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"abc123\"")));
        mvc.perform(get("/password/reset")).andExpect(status().isOk()).andExpect(content().string(containsString("링크가 올바르지 않습니다.")));
    }

    @Test
    void homeShowsLoginLinksToAnonymous() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("name=\"_csrf\""),
                        containsString("Codemarket"),
                        containsString("href=\"/login\""),
                        containsString("href=\"/join\""),
                        not(containsString("action=\"/logout\"")))));
    }

    @Test
    void headerFollowsRoles() throws Exception {
        User buyer = testUsers.create("buyer@example.com", "구매회원");
        mvc.perform(get("/").with(user(testUsers.principal(buyer))))
                .andExpect(content().string(allOf(
                        containsString("구매회원"),
                        containsString("action=\"/logout\""),
                        not(containsString("<b>판매자 센터</b>")),
                        not(containsString("href=\"/admin\"")))));

        User seller = testUsers.createSeller("seller@example.com", "판매회원");
        mvc.perform(get("/").with(user(testUsers.principal(seller)))).andExpect(content().string(containsString("<b>판매자 센터</b>")));

        User admin = testUsers.createAdmin("admin@example.com", "운영자");
        mvc.perform(get("/").with(user(testUsers.principal(admin)))).andExpect(content().string(containsString("href=\"/admin\"")));
    }

    @Test
    void loggedInUserSkipsLoginAndJoin() throws Exception {
        User user = testUsers.create("user@example.com", "회원");
        mvc.perform(get("/login").with(user(testUsers.principal(user)))).andExpect(redirectedUrl("/"));
        mvc.perform(get("/join").with(user(testUsers.principal(user)))).andExpect(redirectedUrl("/"));
    }

    @Test
    void staticFilesAreServed() throws Exception {
        mvc.perform(get("/css/style.css")).andExpect(status().isOk());
        mvc.perform(get("/js/api.js")).andExpect(status().isOk());
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*AuthPagesTest'`
Expected: FAIL. 페이지가 없어 404.

- [ ] **Step 3: 시안의 CSS를 복사하고 JS를 작성한다**

```bash
mkdir -p codemarket/src/main/resources/static/css codemarket/src/main/resources/static/js
cp design/assets/style.css codemarket/src/main/resources/static/css/style.css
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
      if (hash && root.querySelector(`.tab[data-tab="${hash}"]`)) activate(hash);
    });

    document.addEventListener("click", (e) => {
      const t = e.target;
      if (t.closest("[data-theme-toggle]")) {
        const cur = document.documentElement.getAttribute("data-theme") === "dark" ? "light" : "dark";
        document.documentElement.setAttribute("data-theme", cur);
        localStorage.setItem("cm-theme", cur);
      }
      if (t.closest("[data-menu-toggle]")) document.getElementById("gnb")?.classList.toggle("menu-open");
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

**`codemarket/src/main/resources/static/js/api.js`**

```javascript
/* 모든 /api 호출은 이 파일을 거친다. CSRF 토큰, 로그인 만료, 오류 표시를 한곳에서 처리한다.
   사용 예: const data = await api.post("/api/orders", { licenseTierId: 1 });
   실패하면 화면에 메시지를 표시하고 Error를 던진다. */
window.api = (function () {
  function meta(name) {
    return document.querySelector(`meta[name="${name}"]`)?.content;
  }

  function showError(message) {
    let box = document.getElementById("api-error");
    if (!box) {
      box = document.createElement("div");
      box.id = "api-error";
      box.className = "alert alert-danger";
      box.setAttribute("role", "alert");
      box.style.cssText = "position:fixed;left:50%;bottom:24px;transform:translateX(-50%);z-index:2000;max-width:90vw;";
      document.body.appendChild(box);
    }
    box.textContent = message;
    box.hidden = false;
    clearTimeout(box.dataset.timer);
    box.dataset.timer = setTimeout(() => { box.hidden = true; }, 5000);
  }

  async function send(method, url, options = {}) {
    const headers = { Accept: "application/json", ...options.headers };
    const token = meta("_csrf");
    if (token && method !== "GET") headers[meta("_csrf_header")] = token;

    let response;
    try {
      response = await fetch(url, { method, headers, body: options.body });
    } catch (e) {
      showError("서버에 연결할 수 없습니다. 네트워크를 확인해 주세요.");
      throw e;
    }

    const isJson = (response.headers.get("content-type") || "").includes("application/json");
    if (response.status === 401 || !isJson) {
      location.href = "/login";
      throw new Error("로그인이 필요합니다.");
    }
    const json = await response.json();
    if (!json.success) {
      showError(json.message);
      throw new Error(json.message);
    }
    return json.data;
  }

  function withJson(method, url, body) {
    return send(method, url, {
      headers: { "Content-Type": "application/json" },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  }

  return {
    get: (url) => send("GET", url),
    post: (url, body) => withJson("POST", url, body),
    patch: (url, body) => withJson("PATCH", url, body),
    delete: (url, body) => withJson("DELETE", url, body),
    upload: (url, formData) => send("POST", url, { body: formData }),
    showError,
  };
})();
```

**`codemarket/src/main/resources/static/js/auth.js`**

```javascript
/* 가입, 비밀번호 찾기, 비밀번호 재설정 화면 */
document.addEventListener("DOMContentLoaded", () => {
  const $ = (id) => document.getElementById(id);
  const notice = (message) => {
    const box = $("auth-notice");
    box.textContent = message;
    box.hidden = false;
  };

  const join = $("join-form");
  if (join) {
    const needsCode = join.dataset.verification === "true";
    const boxes = join.querySelectorAll('.terms input[type="checkbox"]:not([data-all])');

    join.querySelector("[data-all]").addEventListener("change", (e) => {
      boxes.forEach((b) => { b.checked = e.target.checked; });
    });

    if (needsCode) {
      $("send-code").addEventListener("click", async () => {
        await api.post("/api/auth/email-code", { email: $("email").value });
        notice("메일을 보냈습니다. 받은 코드를 입력해 주세요. 코드는 10분간 유효합니다.");
      });
      $("verify-code").addEventListener("click", async () => {
        await api.post("/api/auth/email-code/verify", { email: $("email").value, code: $("code").value });
        notice("이메일을 인증했습니다. 나머지 내용을 입력해 주세요.");
      });
    }

    join.addEventListener("submit", async (e) => {
      e.preventDefault();
      if ($("password").value !== $("password2").value) {
        api.showError("비밀번호가 서로 다릅니다.");
        return;
      }
      await api.post("/api/auth/join", {
        email: $("email").value,
        nickname: $("nickname").value,
        password: $("password").value,
        termsAgreed: $("terms").checked,
        privacyAgreed: $("privacy").checked,
        ageConfirmed: $("age").checked,
        marketingAgreed: $("marketing").checked,
      });
      location.href = "/login?joined";
    });
  }

  const forgot = $("forgot-form");
  if (forgot) {
    forgot.addEventListener("submit", async (e) => {
      e.preventDefault();
      await api.post("/api/auth/password/forgot", { email: $("email").value });
      notice("가입된 이메일이면 재설정 링크를 보냈습니다. 링크는 30분간 유효합니다.");
    });
  }

  const reset = $("reset-form");
  if (reset) {
    reset.addEventListener("submit", async (e) => {
      e.preventDefault();
      if ($("password").value !== $("password2").value) {
        api.showError("비밀번호가 서로 다릅니다.");
        return;
      }
      await api.post("/api/auth/password/reset", { token: $("token").value, newPassword: $("password").value });
      location.href = "/login?reset";
    });
  }
});
```

**`codemarket/src/main/resources/static/css/auth.css`**

```css
.auth-wrap { min-height: 100vh; display: grid; place-items: center; padding: 40px 16px; background: linear-gradient(180deg, var(--primary-50), var(--bg)); }
.auth-card { width: 100%; max-width: 440px; }
.terms { border: 1px solid var(--border); border-radius: var(--radius); padding: 14px; display: flex; flex-direction: column; gap: 10px; }
.terms .all { padding-bottom: 10px; border-bottom: 1px solid var(--border); font-weight: 700; }
```

- [ ] **Step 4: 레이아웃과 페이지를 작성한다**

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
  <link rel="icon" href="data:,">
  <link rel="stylesheet" th:href="@{/css/style.css}">
  <link th:if="${css != null}" rel="stylesheet" th:href="@{${css}}">
  <script th:src="@{/js/app.js}"></script>
  <script th:src="@{/js/api.js}"></script>
</head>
<body>

<header th:fragment="gnb(active)" id="gnb" class="gnb">
  <div class="container gnb-inner">
    <button class="icon-btn menu-toggle" aria-label="메뉴 열기" data-menu-toggle>☰</button>
    <a th:href="@{/}" class="logo"><span class="logo-mark">&lt;/&gt;</span><span th:text="${appName}">Codemarket</span></a>
    <nav class="gnb-menu" aria-label="주 메뉴">
      <a th:href="@{/market}" th:classappend="${active == 'market'} ? 'active'">마켓</a>
      <a th:href="@{/outsourcing}" th:classappend="${active == 'outsourcing'} ? 'active'">외주</a>
      <a th:href="@{/creators}" th:classappend="${active == 'creators'} ? 'active'">제작자</a>
      <a th:href="@{/ai/estimate}" class="ai" th:classappend="${active == 'ai'} ? 'active'">✦ AI 견적</a>
    </nav>
    <form class="gnb-search" role="search" th:action="@{/market}" method="get">
      <input type="search" name="q" placeholder="소프트웨어 검색" aria-label="검색">
    </form>
    <div class="gnb-actions">
      <button class="icon-btn" aria-label="다크 모드 전환" data-theme-toggle>◐</button>
      <th:block th:if="${currentUser == null}">
        <a th:href="@{/login}" class="btn btn-ghost btn-sm">로그인</a>
        <a th:href="@{/join}" class="btn btn-primary btn-sm">회원가입</a>
      </th:block>
      <th:block th:if="${currentUser != null}">
        <a th:href="@{/chat}" class="icon-btn" aria-label="채팅">💬</a>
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
      <h1>필요한 소프트웨어,<br>사거나 맡기거나.</h1>
      <p>검증된 개발자의 프로그램을 바로 구매하고, 없으면 안전하게 외주를 맡기세요.</p>
    </div>
  </section>
</main>
<footer th:replace="~{layout/fragments :: footer}"></footer>
</body>
</html>
```

**`codemarket/src/main/resources/templates/auth/login.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head('로그인', '/css/auth.css')}"></head>
<body>
<main class="auth-wrap">
  <div class="auth-card">
    <div style="text-align:center" class="mb-24">
      <a th:href="@{/}" class="logo" style="justify-content:center"><span class="logo-mark">&lt;/&gt;</span><span th:text="${appName}">Codemarket</span></a>
      <p class="muted small mt-8">소프트웨어를 사고, 팔고, 맡기는 가장 안전한 방법</p>
    </div>
    <div class="card card-pad">
      <div class="tabs" style="margin-bottom:20px">
        <a class="tab active" th:href="@{/login}" style="flex:1;text-align:center">로그인</a>
        <a class="tab" th:href="@{/join}" style="flex:1;text-align:center">회원가입</a>
      </div>
      <div th:if="${param.error != null}" class="alert alert-danger mb-16" role="alert">이메일 또는 비밀번호가 올바르지 않습니다.</div>
      <div th:if="${param.locked != null}" class="alert alert-danger mb-16" role="alert">로그인에 5번 실패했습니다. 10분 뒤에 다시 시도해 주세요.</div>
      <div th:if="${param.expired != null}" class="alert alert-warning mb-16" role="alert">로그인이 만료되었습니다. 다시 로그인해 주세요.</div>
      <div th:if="${param.joined != null}" class="alert alert-success mb-16" role="status">가입을 완료했습니다. 로그인해 주세요.</div>
      <div th:if="${param.reset != null}" class="alert alert-success mb-16" role="status">비밀번호를 바꿨습니다. 새 비밀번호로 로그인해 주세요.</div>
      <form th:action="@{/login}" method="post">
        <div class="field">
          <label class="label" for="email">이메일</label>
          <input class="input" id="email" name="email" type="email" autocomplete="username" required>
        </div>
        <div class="field">
          <label class="label" for="password">비밀번호</label>
          <input class="input" id="password" name="password" type="password" autocomplete="current-password" required>
        </div>
        <div class="row-between mb-16">
          <span></span>
          <a th:href="@{/password/forgot}" class="small muted">비밀번호 찾기</a>
        </div>
        <button class="btn btn-primary btn-lg btn-block">로그인</button>
      </form>
    </div>
  </div>
</main>
</body>
</html>
```

**`codemarket/src/main/resources/templates/auth/join.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head('회원가입', '/css/auth.css')}"></head>
<body>
<main class="auth-wrap">
  <div class="auth-card">
    <div style="text-align:center" class="mb-24">
      <a th:href="@{/}" class="logo" style="justify-content:center"><span class="logo-mark">&lt;/&gt;</span><span th:text="${appName}">Codemarket</span></a>
    </div>
    <div class="card card-pad">
      <div class="tabs" style="margin-bottom:20px">
        <a class="tab" th:href="@{/login}" style="flex:1;text-align:center">로그인</a>
        <a class="tab active" th:href="@{/join}" style="flex:1;text-align:center">회원가입</a>
      </div>
      <div id="auth-notice" class="alert alert-info mb-16" role="status" hidden></div>
      <form id="join-form" th:attr="data-verification=${emailVerificationRequired}">
        <div class="field">
          <label class="label" for="email">이메일<span class="req">*</span></label>
          <div class="input-group">
            <input class="input" id="email" type="email" placeholder="you@example.com" autocomplete="email" required>
            <button th:if="${emailVerificationRequired}" type="button" class="btn btn-outline" id="send-code">코드 받기</button>
          </div>
        </div>
        <div class="field" th:if="${emailVerificationRequired}">
          <label class="label" for="code">인증 코드<span class="req">*</span></label>
          <div class="input-group">
            <input class="input" id="code" inputmode="numeric" maxlength="6" autocomplete="one-time-code">
            <button type="button" class="btn btn-outline" id="verify-code">확인</button>
          </div>
          <span class="hint">메일로 받은 6자리 코드를 입력해 주세요.</span>
        </div>
        <div class="field">
          <label class="label" for="nickname">닉네임<span class="req">*</span></label>
          <input class="input" id="nickname" placeholder="2~12자" maxlength="12" required>
        </div>
        <div class="field">
          <label class="label" for="password">비밀번호<span class="req">*</span></label>
          <input class="input" id="password" type="password" autocomplete="new-password" required>
          <span class="hint">영문과 숫자를 포함해 8자 이상</span>
        </div>
        <div class="field">
          <label class="label" for="password2">비밀번호 확인<span class="req">*</span></label>
          <input class="input" id="password2" type="password" autocomplete="new-password" required>
        </div>
        <div class="terms mb-16">
          <label class="checkbox all"><input type="checkbox" data-all> 전체 동의합니다</label>
          <label class="checkbox"><input type="checkbox" id="terms"> <span>[필수] 이용약관 동의 <a th:href="@{/policies/terms}" target="_blank" class="subtle small">보기</a></span></label>
          <label class="checkbox"><input type="checkbox" id="privacy"> <span>[필수] 개인정보 수집·이용 동의 <a th:href="@{/policies/privacy}" target="_blank" class="subtle small">보기</a></span></label>
          <label class="checkbox"><input type="checkbox" id="age"> [필수] 만 14세 이상입니다</label>
          <label class="checkbox"><input type="checkbox" id="marketing"> <span class="muted">[선택] 마케팅 정보 수신 동의</span></label>
        </div>
        <button class="btn btn-primary btn-lg btn-block">가입하기</button>
        <p class="xs subtle mt-16" style="text-align:center">판매를 원하시면 가입 후 <b>내 정보 설정</b>에서 판매자로 등록하세요.</p>
      </form>
    </div>
  </div>
</main>
<script th:src="@{/js/auth.js}"></script>
</body>
</html>
```

**`codemarket/src/main/resources/templates/auth/password-forgot.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head('비밀번호 찾기', '/css/auth.css')}"></head>
<body>
<main class="auth-wrap">
  <div class="auth-card">
    <div class="card card-pad">
      <h1 class="page-title">비밀번호 찾기</h1>
      <p class="small muted mb-16">비밀번호는 암호화되어 있어 알려 드릴 수 없습니다. 가입한 이메일로 재설정 링크를 보내 드립니다. 링크는 30분간 유효합니다.</p>
      <div id="auth-notice" class="alert alert-info mb-16" role="status" hidden></div>
      <form id="forgot-form">
        <div class="field">
          <label class="label" for="email">이메일</label>
          <input class="input" id="email" type="email" autocomplete="email" required>
        </div>
        <button class="btn btn-primary btn-lg btn-block">링크 보내기</button>
      </form>
      <p class="small mt-16" style="text-align:center"><a th:href="@{/login}" class="muted">로그인으로 돌아가기</a></p>
    </div>
  </div>
</main>
<script th:src="@{/js/auth.js}"></script>
</body>
</html>
```

**`codemarket/src/main/resources/templates/auth/password-reset.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head('비밀번호 재설정', '/css/auth.css')}"></head>
<body>
<main class="auth-wrap">
  <div class="auth-card">
    <div class="card card-pad">
      <h1 class="page-title">비밀번호 재설정</h1>
      <div th:if="${token == null}" class="alert alert-danger mb-16" role="alert">링크가 올바르지 않습니다. 비밀번호 찾기를 다시 진행해 주세요.</div>
      <form th:if="${token != null}" id="reset-form">
        <input type="hidden" id="token" th:value="${token}">
        <div class="field">
          <label class="label" for="password">새 비밀번호</label>
          <input class="input" id="password" type="password" autocomplete="new-password" required>
          <span class="hint">영문과 숫자를 포함해 8자 이상</span>
        </div>
        <div class="field">
          <label class="label" for="password2">새 비밀번호 확인</label>
          <input class="input" id="password2" type="password" autocomplete="new-password" required>
        </div>
        <button class="btn btn-primary btn-lg btn-block">비밀번호 바꾸기</button>
      </form>
      <p class="small mt-16" style="text-align:center"><a th:href="@{/password/forgot}" class="muted">비밀번호 찾기로 돌아가기</a></p>
    </div>
  </div>
</main>
<script th:src="@{/js/auth.js}"></script>
</body>
</html>
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/web/GlobalModelAdvice.java`**

```java
package kr.ac.mjc.codemarket.common.web;

import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** 모든 템플릿에서 쓰는 값. 공통 레이아웃이 읽는다. */
@ControllerAdvice
public class GlobalModelAdvice {

    private final AppProperties properties;

    public GlobalModelAdvice(AppProperties properties) {
        this.properties = properties;
    }

    @ModelAttribute("appName")
    public String appName() {
        return properties.name();
    }

    @ModelAttribute("currentUser")
    public UserPrincipal currentUser(@AuthenticationPrincipal UserPrincipal principal) {
        return principal;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/web/HomeController.java`**

```java
package kr.ac.mjc.codemarket.common.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** 다음 단계(마켓·구매)에서 인기 상품과 제작자를 채운다. */
@Controller
public class HomeController {

    @GetMapping("/")
    public String home() {
        return "home/index";
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/controller/AuthPageController.java`**

```java
package kr.ac.mjc.codemarket.user.controller;

import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class AuthPageController {

    private final AppProperties properties;

    public AuthPageController(AppProperties properties) {
        this.properties = properties;
    }

    @GetMapping("/login")
    public String login(@AuthenticationPrincipal UserPrincipal principal) {
        return principal != null ? "redirect:/" : "auth/login";
    }

    @GetMapping("/join")
    public String join(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        if (principal != null) {
            return "redirect:/";
        }
        model.addAttribute("emailVerificationRequired", properties.auth().emailVerificationRequired());
        return "auth/join";
    }

    @GetMapping("/password/forgot")
    public String passwordForgot() {
        return "auth/password-forgot";
    }

    @GetMapping("/password/reset")
    public String passwordReset(@RequestParam(required = false) String token, Model model) {
        model.addAttribute("token", token);
        return "auth/password-reset";
    }
}
```

- [ ] **Step 5: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*AuthPagesTest' --tests '*SecurityRulesTest'`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 공통 레이아웃과 인증 페이지 추가"
```

---

### Task 5: 메일, 가입 인증, 비밀번호 찾기

**Files:**
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/mail/MailMessage.java`, `MailGateway.java`, `LogMailGateway.java`, `MailRequested.java`, `MailDispatcher.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/security/Hashes.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/model/EmailToken.java`, `EmailTokenPurpose.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/repository/EmailTokenRepository.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/service/EmailTokenService.java`, `AuthMails.java`, `PasswordPolicy.java`, `AccountService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/dto/AuthRequests.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/controller/AuthApiController.java`
- Modify (테스트): `support/TestSupportConfig.java`, `support/IntegrationTestBase.java`; Create: `support/FakeMailGateway.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/user/JoinWithoutVerificationTest.java`, `JoinWithVerificationTest.java`, `PasswordResetTest.java`

**Interfaces:**
- Consumes: `User`, `UserRepository`, `SessionTerminator`, `AppProperties`, `Clock`
- Produces: `MailGateway.send(MailMessage)`, `MailMessage(to, subject, text, idempotencyKey)`
- Produces: `AccountService.join(JoinRequest, String verifiedEmail)`, `AccountService.resetPassword(String token, String newPassword)`
- Produces: `PasswordPolicy.validate(String)`, `Hashes.sha256Hex(String)`
- Produces (테스트): `FakeMailGateway.lastTo(String)`, `FakeMailGateway.sentCount()`, `IntegrationTestBase.mail`, `IntegrationTestBase.json(Object)`, `IntegrationTestBase.loginSession(email, password)`

- [ ] **Step 1: 테스트 지원 코드를 고친다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/support/FakeMailGateway.java`**

```java
package kr.ac.mjc.codemarket.support;

import java.util.ArrayList;
import java.util.List;
import kr.ac.mjc.codemarket.common.mail.MailGateway;
import kr.ac.mjc.codemarket.common.mail.MailMessage;

public class FakeMailGateway implements MailGateway {

    private final List<MailMessage> sent = new ArrayList<>();

    @Override
    public void send(MailMessage message) {
        sent.add(message);
    }

    public int sentCount() {
        return sent.size();
    }

    public MailMessage lastTo(String email) {
        for (int i = sent.size() - 1; i >= 0; i--) {
            if (sent.get(i).to().equals(email)) {
                return sent.get(i);
            }
        }
        throw new AssertionError("no mail to " + email);
    }

    public void clear() {
        sent.clear();
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/support/TestSupportConfig.java`**

```java
package kr.ac.mjc.codemarket.support;

import java.time.Clock;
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
    protected FakeMailGateway mail;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @BeforeEach
    void resetState() {
        databaseCleaner.clean();
        clock.reset();
        mail.clear();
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

- [ ] **Step 2: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/user/JoinWithoutVerificationTest.java`**

```java
package kr.ac.mjc.codemarket.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.Map;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class JoinWithoutVerificationTest extends IntegrationTestBase {

    @Autowired
    private UserRepository users;

    private Map<String, Object> request() {
        Map<String, Object> body = new HashMap<>();
        body.put("email", "New.User@Example.com");
        body.put("nickname", "새회원");
        body.put("password", "password12");
        body.put("termsAgreed", true);
        body.put("privacyAgreed", true);
        body.put("ageConfirmed", true);
        body.put("marketingAgreed", false);
        return body;
    }

    private ResultActions join(Map<String, Object> body) throws Exception {
        return mvc.perform(post("/api/auth/join").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    @Test
    void joinCreatesUserWhoCanLogIn() throws Exception {
        join(request())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").value(nullValue()));

        User user = users.findByEmail("new.user@example.com").orElseThrow();
        assertThat(user.getPasswordHash()).startsWith("$2").doesNotContain("password12");
        assertThat(user.getEmailVerifiedAt()).isNull();

        mvc.perform(post("/login").param("email", "new.user@example.com").param("password", "password12").with(csrf()))
                .andExpect(authenticated());
    }

    @Test
    void duplicateEmailIsConflict() throws Exception {
        join(request()).andExpect(status().isOk());
        join(request()).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("이미 가입된 이메일입니다."));
    }

    @Test
    void weakPasswordsAreRejected() throws Exception {
        for (String weak : new String[] {"short1", "onlyletters", "1234567890", "a1" + "x".repeat(71)}) {
            Map<String, Object> body = request();
            body.put("password", weak);
            join(body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.success").value(false));
        }
        assertThat(users.count()).isZero();
    }

    @Test
    void requiredConsentsAreEnforced() throws Exception {
        for (String consent : new String[] {"termsAgreed", "privacyAgreed", "ageConfirmed"}) {
            Map<String, Object> body = request();
            body.put(consent, false);
            join(body).andExpect(status().isBadRequest());
        }
    }

    @Test
    void invalidEmailAndNicknameAreRejected() throws Exception {
        Map<String, Object> badEmail = request();
        badEmail.put("email", "not-an-email");
        join(badEmail).andExpect(status().isBadRequest());

        Map<String, Object> badNickname = request();
        badNickname.put("nickname", "가");
        join(badNickname).andExpect(status().isBadRequest());
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/user/JoinWithVerificationTest.java`**

```java
package kr.ac.mjc.codemarket.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kr.ac.mjc.codemarket.common.mail.MailMessage;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;

@TestPropertySource(properties = "app.auth.email-verification-required=true")
class JoinWithVerificationTest extends IntegrationTestBase {

    private static final String EMAIL = "minjun@example.com";

    @Autowired
    private UserRepository users;

    private final MockHttpSession session = new MockHttpSession();

    private ResultActions post_(String url, Object body) throws Exception {
        return mvc.perform(post(url).session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private ResultActions requestCode(String email) throws Exception {
        return post_("/api/auth/email-code", Map.of("email", email));
    }

    private ResultActions verify(String email, String code) throws Exception {
        return post_("/api/auth/email-code/verify", Map.of("email", email, "code", code));
    }

    private ResultActions join(String email) throws Exception {
        return post_("/api/auth/join", Map.of("email", email, "nickname", "김민준", "password", "password12",
                "termsAgreed", true, "privacyAgreed", true, "ageConfirmed", true, "marketingAgreed", false));
    }

    private String codeFrom(MailMessage message) {
        Matcher matcher = Pattern.compile("\\b(\\d{6})\\b").matcher(message.text());
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    private String wrongCode(String code) {
        return code.equals("000000") ? "000001" : "000000";
    }

    @Test
    void joinNeedsVerifiedEmail() throws Exception {
        join(EMAIL).andExpect(status().isForbidden());
        assertThat(users.count()).isZero();
    }

    @Test
    void codeFlowCreatesVerifiedUser() throws Exception {
        requestCode(EMAIL).andExpect(status().isOk());
        MailMessage message = mail.lastTo(EMAIL);
        assertThat(message.subject()).contains("Codemarket");
        assertThat(message.idempotencyKey()).startsWith("signup-");
        verify(EMAIL, codeFrom(message)).andExpect(status().isOk());

        join(EMAIL).andExpect(status().isOk());

        assertThat(users.findByEmail(EMAIL).orElseThrow().getEmailVerifiedAt()).isNotNull();
    }

    @Test
    void verificationIsTiedToTheSameEmail() throws Exception {
        requestCode(EMAIL);
        verify(EMAIL, codeFrom(mail.lastTo(EMAIL)));
        join("other@example.com").andExpect(status().isForbidden());
    }

    @Test
    void verificationIsUsedOnce() throws Exception {
        requestCode(EMAIL);
        verify(EMAIL, codeFrom(mail.lastTo(EMAIL)));
        join(EMAIL).andExpect(status().isOk());
        users.deleteAll();
        join(EMAIL).andExpect(status().isForbidden());
    }

    @Test
    void verificationExpiresAfterThirtyMinutes() throws Exception {
        requestCode(EMAIL);
        verify(EMAIL, codeFrom(mail.lastTo(EMAIL)));
        clock.advance(Duration.ofMinutes(31));
        join(EMAIL).andExpect(status().isForbidden());
    }

    @Test
    void codeExpiresAfterTenMinutes() throws Exception {
        requestCode(EMAIL);
        String code = codeFrom(mail.lastTo(EMAIL));
        clock.advance(Duration.ofMinutes(10).plusSeconds(1));
        verify(EMAIL, code).andExpect(status().isBadRequest());
    }

    @Test
    void fiveWrongCodesDiscardTheCode() throws Exception {
        requestCode(EMAIL);
        String code = codeFrom(mail.lastTo(EMAIL));
        for (int i = 0; i < 5; i++) {
            verify(EMAIL, wrongCode(code)).andExpect(status().isBadRequest());
        }
        verify(EMAIL, code).andExpect(status().isBadRequest());
    }

    @Test
    void registeredEmailGetsNoticeInsteadOfCodeWithSameResponse() throws Exception {
        testUsers.create(EMAIL, "기존회원");
        requestCode(EMAIL).andExpect(status().isOk());
        MailMessage message = mail.lastTo(EMAIL);
        assertThat(message.text()).contains("가입되어 있습니다").doesNotContainPattern("\\b\\d{6}\\b");
    }

    @Test
    void resendWaitsSixtySeconds() throws Exception {
        requestCode(EMAIL).andExpect(status().isOk());
        requestCode(EMAIL).andExpect(status().isTooManyRequests());
        clock.advance(Duration.ofSeconds(61));
        requestCode(EMAIL).andExpect(status().isOk());
        assertThat(mail.sentCount()).isEqualTo(2);
    }

    @Test
    void sameEmailIsLimitedToFivePerHour() throws Exception {
        for (int i = 0; i < 5; i++) {
            requestCode(EMAIL).andExpect(status().isOk());
            clock.advance(Duration.ofSeconds(61));
        }
        requestCode(EMAIL).andExpect(status().isTooManyRequests());
        clock.advance(Duration.ofHours(1));
        requestCode(EMAIL).andExpect(status().isOk());
    }

    @Test
    void sameIpIsLimitedToTwentyPerHour() throws Exception {
        for (int i = 0; i < 20; i++) {
            requestCode("user" + i + "@example.com").andExpect(status().isOk());
        }
        requestCode("user20@example.com").andExpect(status().isTooManyRequests());
    }

    @Test
    void eachRequestUsesNewIdempotencyKey() throws Exception {
        requestCode(EMAIL);
        String first = mail.lastTo(EMAIL).idempotencyKey();
        clock.advance(Duration.ofSeconds(61));
        requestCode(EMAIL);
        assertThat(mail.lastTo(EMAIL).idempotencyKey()).isNotEqualTo(first);
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/user/PasswordResetTest.java`**

```java
package kr.ac.mjc.codemarket.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestUsers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

class PasswordResetTest extends IntegrationTestBase {

    private static final String EMAIL = "minjun@example.com";
    private static final String NEW_PASSWORD = "newpassword34";

    @BeforeEach
    void createUser() {
        testUsers.create(EMAIL, "김민준");
    }

    private ResultActions forgot(String email) throws Exception {
        return mvc.perform(post("/api/auth/password/forgot").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", email))));
    }

    private ResultActions reset(String token, String password) throws Exception {
        return mvc.perform(post("/api/auth/password/reset").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("token", token, "newPassword", password))));
    }

    private ResultActions login(String password) throws Exception {
        return mvc.perform(post("/login").param("email", EMAIL).param("password", password).with(csrf()));
    }

    private String tokenFromMail() {
        Matcher matcher = Pattern.compile("/password/reset\\?token=([\\w-]+)").matcher(mail.lastTo(EMAIL).text());
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    @Test
    void responseIsSameForKnownAndUnknownEmail() throws Exception {
        String known = forgot(EMAIL).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String unknown = forgot("nobody@example.com").andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(known).isEqualTo(unknown);
        assertThat(mail.sentCount()).isEqualTo(1);
    }

    @Test
    void resetChangesPassword() throws Exception {
        forgot(EMAIL);
        assertThat(mail.lastTo(EMAIL).idempotencyKey()).startsWith("reset-");
        reset(tokenFromMail(), NEW_PASSWORD).andExpect(status().isOk());

        login(TestUsers.PASSWORD).andExpect(unauthenticated());
        login(NEW_PASSWORD).andExpect(authenticated());
    }

    @Test
    void tokenWorksOnce() throws Exception {
        forgot(EMAIL);
        String token = tokenFromMail();
        reset(token, NEW_PASSWORD).andExpect(status().isOk());
        reset(token, "another1234").andExpect(status().isBadRequest());
    }

    @Test
    void tokenExpiresAfterThirtyMinutes() throws Exception {
        forgot(EMAIL);
        String token = tokenFromMail();
        clock.advance(Duration.ofMinutes(30).plusSeconds(1));
        reset(token, NEW_PASSWORD).andExpect(status().isBadRequest());
    }

    @Test
    void weakPasswordDoesNotUseUpToken() throws Exception {
        forgot(EMAIL);
        String token = tokenFromMail();
        reset(token, "weak").andExpect(status().isBadRequest());
        reset(token, NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void unknownTokenIsRejected() throws Exception {
        reset("not-a-real-token", NEW_PASSWORD).andExpect(status().isBadRequest());
    }

    @Test
    void resetEndsExistingSessions() throws Exception {
        MockHttpSession session = (MockHttpSession) login(TestUsers.PASSWORD).andReturn().getRequest().getSession(false);
        int before = mvc.perform(get("/me").session(session)).andReturn().getResponse().getStatus();
        assertThat(before).isNotEqualTo(302);

        forgot(EMAIL);
        reset(tokenFromMail(), NEW_PASSWORD).andExpect(status().isOk());

        mvc.perform(get("/me").session(session)).andExpect(redirectedUrl("/login?expired"));
    }
}
```

- [ ] **Step 3: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*JoinWithoutVerificationTest' --tests '*JoinWithVerificationTest' --tests '*PasswordResetTest'`
Expected: FAIL. `MailGateway`를 찾을 수 없다는 컴파일 오류.

- [ ] **Step 4: 메일과 토큰을 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/mail/MailMessage.java`**

```java
package kr.ac.mjc.codemarket.common.mail;

public record MailMessage(String to, String subject, String text, String idempotencyKey) {
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/mail/MailGateway.java`**

```java
package kr.ac.mjc.codemarket.common.mail;

/**
 * 메일 발송. 구현은 app.mail.gateway 설정으로 고른다. Spring의 MailSender와 다른 인터페이스다.
 * 사이트 이름이 정해지면 send.ssenu.cloud를 호출하는 구현을 추가한다.
 */
public interface MailGateway {

    void send(MailMessage message);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/mail/LogMailGateway.java`**

```java
package kr.ac.mjc.codemarket.common.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** 개발용. 보내는 대신 로그에 남긴다. 인증 코드는 docker compose logs app에서 확인한다. */
@Component
@ConditionalOnProperty(name = "app.mail.gateway", havingValue = "log", matchIfMissing = true)
public class LogMailGateway implements MailGateway {

    private static final Logger log = LoggerFactory.getLogger(LogMailGateway.class);

    @Override
    public void send(MailMessage message) {
        log.info("[개발용 메일] to={} subject={}\n{}", message.to(), message.subject(), message.text());
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/mail/MailRequested.java`**

```java
package kr.ac.mjc.codemarket.common.mail;

public record MailRequested(MailMessage message) {
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/mail/MailDispatcher.java`**

```java
package kr.ac.mjc.codemarket.common.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * DB 저장이 끝난 뒤 비동기로 보낸다. 메일 서버가 느려도 요청이 멈추지 않고,
 * 응답 시간으로 가입 여부를 알아낼 수 없다. 실패하면 사용자가 다시 요청할 수 있다.
 */
@Component
public class MailDispatcher {

    private static final Logger log = LoggerFactory.getLogger(MailDispatcher.class);

    private final MailGateway gateway;

    public MailDispatcher(MailGateway gateway) {
        this.gateway = gateway;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(MailRequested event) {
        try {
            gateway.send(event.message());
        } catch (RuntimeException e) {
            log.error("Mail send failed: key={}", event.message().idempotencyKey(), e);
        }
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/security/Hashes.java`**

```java
package kr.ac.mjc.codemarket.common.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public final class Hashes {

    private Hashes() {
    }

    public static String sha256Hex(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static boolean sameHash(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/model/EmailTokenPurpose.java`**

```java
package kr.ac.mjc.codemarket.user.model;

public enum EmailTokenPurpose {
    SIGNUP, PASSWORD_RESET
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/model/EmailToken.java`**

```java
package kr.ac.mjc.codemarket.user.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.model.BaseEntity;

@Entity
@Table(name = "email_token", indexes = {
        @Index(columnList = "email, purpose, createdAt"),
        @Index(columnList = "requestIpHash, createdAt"),
        @Index(columnList = "tokenHash")
})
public class EmailToken extends BaseEntity {

    private static final int MAX_ATTEMPTS = 5;

    @Column(nullable = false)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private EmailTokenPurpose purpose;

    @Column(nullable = false, length = 64)
    private String tokenHash;

    @Column(nullable = false)
    private int attemptCount;

    @Column(nullable = false, length = 64)
    private String requestIpHash;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    private LocalDateTime verifiedAt;

    private LocalDateTime usedAt;

    protected EmailToken() {
    }

    public EmailToken(String email, EmailTokenPurpose purpose, String tokenHash, String requestIpHash, LocalDateTime expiresAt) {
        this.email = email;
        this.purpose = purpose;
        this.tokenHash = tokenHash;
        this.requestIpHash = requestIpHash;
        this.expiresAt = expiresAt;
    }

    public boolean isUsable(LocalDateTime now) {
        return usedAt == null && attemptCount < MAX_ATTEMPTS && expiresAt.isAfter(now);
    }

    public void recordFailedAttempt() {
        attemptCount++;
    }

    public void markVerified(LocalDateTime now) {
        verifiedAt = now;
        usedAt = now;
    }

    public void markUsed(LocalDateTime now) {
        usedAt = now;
    }

    public String getEmail() {
        return email;
    }

    public String getTokenHash() {
        return tokenHash;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/repository/EmailTokenRepository.java`**

```java
package kr.ac.mjc.codemarket.user.repository;

import java.time.LocalDateTime;
import java.util.Optional;
import kr.ac.mjc.codemarket.user.model.EmailToken;
import kr.ac.mjc.codemarket.user.model.EmailTokenPurpose;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailTokenRepository extends JpaRepository<EmailToken, Long> {

    long countByEmailAndCreatedAtAfter(String email, LocalDateTime after);

    long countByRequestIpHashAndCreatedAtAfter(String requestIpHash, LocalDateTime after);

    Optional<EmailToken> findFirstByEmailAndPurposeOrderByIdDesc(String email, EmailTokenPurpose purpose);

    Optional<EmailToken> findByTokenHashAndPurpose(String tokenHash, EmailTokenPurpose purpose);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/service/AuthMails.java`**

```java
package kr.ac.mjc.codemarket.user.service;

import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.mail.MailMessage;
import org.springframework.stereotype.Component;

@Component
public class AuthMails {

    private final AppProperties properties;

    public AuthMails(AppProperties properties) {
        this.properties = properties;
    }

    public MailMessage signupCode(String email, String code, long tokenId) {
        String text = """
                %s 가입 인증 코드입니다.

                코드: %s

                10분 안에 입력해 주세요. 요청하지 않았다면 이 메일을 무시하세요.
                """.formatted(properties.name(), code);
        return new MailMessage(email, "[%s] 가입 인증 코드".formatted(properties.name()), text, "signup-" + tokenId);
    }

    public MailMessage alreadyRegistered(String email, long tokenId) {
        String text = """
                이 이메일은 이미 %s에 가입되어 있습니다.

                비밀번호를 잊었다면 비밀번호 찾기를 이용해 주세요: %s/password/forgot

                요청하지 않았다면 이 메일을 무시하세요.
                """.formatted(properties.name(), properties.baseUrl());
        return new MailMessage(email, "[%s] 이미 가입된 이메일입니다".formatted(properties.name()), text, "signup-" + tokenId);
    }

    public MailMessage passwordReset(String email, String token, long tokenId) {
        String text = """
                %s 비밀번호 재설정 링크입니다.

                %s/password/reset?token=%s

                30분 동안 한 번만 쓸 수 있습니다. 요청하지 않았다면 이 메일을 무시하세요.
                """.formatted(properties.name(), properties.baseUrl(), token);
        return new MailMessage(email, "[%s] 비밀번호 재설정".formatted(properties.name()), text, "reset-" + tokenId);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/service/EmailTokenService.java`**

```java
package kr.ac.mjc.codemarket.user.service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.mail.MailRequested;
import kr.ac.mjc.codemarket.common.security.Hashes;
import kr.ac.mjc.codemarket.user.model.EmailToken;
import kr.ac.mjc.codemarket.user.model.EmailTokenPurpose;
import kr.ac.mjc.codemarket.user.repository.EmailTokenRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmailTokenService {

    private static final int CODE_MINUTES = 10;
    private static final int RESET_MINUTES = 30;
    private static final int RESEND_SECONDS = 60;
    private static final int MAX_PER_EMAIL_HOUR = 5;
    private static final int MAX_PER_IP_HOUR = 20;

    private final EmailTokenRepository tokens;
    private final UserRepository users;
    private final AuthMails mails;
    private final ApplicationEventPublisher events;
    private final AppProperties properties;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public EmailTokenService(EmailTokenRepository tokens, UserRepository users, AuthMails mails,
            ApplicationEventPublisher events, AppProperties properties, Clock clock) {
        this.tokens = tokens;
        this.users = users;
        this.mails = mails;
        this.events = events;
        this.properties = properties;
        this.clock = clock;
    }

    /** 가입 여부와 관계없이 같은 응답과 같은 기록을 남기고, 메일 내용만 다르다. */
    @Transactional
    public void issueSignupCode(String email, String ip) {
        LocalDateTime now = LocalDateTime.now(clock);
        String ipHash = ipHash(ip);
        checkLimits(email, ipHash, now);

        String code = "%06d".formatted(random.nextInt(1_000_000));
        EmailToken token = tokens.save(new EmailToken(email, EmailTokenPurpose.SIGNUP, Hashes.sha256Hex(code), ipHash, now.plusMinutes(CODE_MINUTES)));

        boolean registered = users.existsByEmail(email);
        events.publishEvent(new MailRequested(registered
                ? mails.alreadyRegistered(email, token.getId())
                : mails.signupCode(email, code, token.getId())));
    }

    /** 틀린 횟수는 저장해야 하므로 실패해도 트랜잭션을 되돌리지 않는다. */
    @Transactional(noRollbackFor = BusinessException.class)
    public void verifySignupCode(String email, String code) {
        LocalDateTime now = LocalDateTime.now(clock);
        EmailToken token = tokens.findFirstByEmailAndPurposeOrderByIdDesc(email, EmailTokenPurpose.SIGNUP)
                .filter(found -> found.isUsable(now))
                .orElseThrow(EmailTokenService::invalidCode);
        if (!Hashes.sameHash(token.getTokenHash(), Hashes.sha256Hex(code))) {
            token.recordFailedAttempt();
            throw invalidCode();
        }
        token.markVerified(now);
    }

    @Transactional
    public void issuePasswordReset(String email, String ip) {
        LocalDateTime now = LocalDateTime.now(clock);
        String ipHash = ipHash(ip);
        checkLimits(email, ipHash, now);

        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        EmailToken token = tokens.save(new EmailToken(email, EmailTokenPurpose.PASSWORD_RESET, Hashes.sha256Hex(rawToken), ipHash, now.plusMinutes(RESET_MINUTES)));

        if (users.existsByEmail(email)) {
            events.publishEvent(new MailRequested(mails.passwordReset(email, rawToken, token.getId())));
        }
    }

    /** 유효한 토큰이면 사용 처리하고 이메일을 돌려준다. */
    @Transactional
    public String consumePasswordReset(String rawToken) {
        LocalDateTime now = LocalDateTime.now(clock);
        EmailToken token = tokens.findByTokenHashAndPurpose(Hashes.sha256Hex(rawToken), EmailTokenPurpose.PASSWORD_RESET)
                .filter(found -> found.isUsable(now))
                .orElseThrow(() -> BusinessException.badRequest("링크가 만료되었거나 올바르지 않습니다. 비밀번호 찾기를 다시 진행해 주세요."));
        token.markUsed(now);
        return token.getEmail();
    }

    private void checkLimits(String email, String ipHash, LocalDateTime now) {
        if (tokens.countByEmailAndCreatedAtAfter(email, now.minusSeconds(RESEND_SECONDS)) > 0) {
            throw BusinessException.tooManyRequests("메일은 60초에 한 번만 보낼 수 있습니다. 잠시 후 다시 시도해 주세요.");
        }
        if (tokens.countByEmailAndCreatedAtAfter(email, now.minusHours(1)) >= MAX_PER_EMAIL_HOUR
                || tokens.countByRequestIpHashAndCreatedAtAfter(ipHash, now.minusHours(1)) >= MAX_PER_IP_HOUR) {
            throw BusinessException.tooManyRequests("요청이 너무 많습니다. 1시간 뒤에 다시 시도해 주세요.");
        }
    }

    private String ipHash(String ip) {
        return Hashes.sha256Hex(properties.security().hashSalt() + ip);
    }

    private static BusinessException invalidCode() {
        return BusinessException.badRequest("인증 코드가 올바르지 않거나 만료되었습니다.");
    }
}
```

- [ ] **Step 5: 가입과 재설정을 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/service/PasswordPolicy.java`**

```java
package kr.ac.mjc.codemarket.user.service;

import java.nio.charset.StandardCharsets;
import kr.ac.mjc.codemarket.common.error.BusinessException;

public final class PasswordPolicy {

    /** BCrypt는 72바이트까지만 쓴다. */
    private static final int MAX_BYTES = 72;
    private static final int MIN_LENGTH = 8;

    private PasswordPolicy() {
    }

    public static void validate(String password) {
        boolean ok = password != null
                && password.length() >= MIN_LENGTH
                && password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES
                && password.chars().anyMatch(c -> Character.isLetter(c) && c < 128)
                && password.chars().anyMatch(Character::isDigit);
        if (!ok) {
            throw BusinessException.badRequest("비밀번호는 영문과 숫자를 포함해 8자 이상, 72바이트 이하여야 합니다.");
        }
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/service/AccountService.java`**

```java
package kr.ac.mjc.codemarket.user.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.security.SessionTerminator;
import kr.ac.mjc.codemarket.user.dto.AuthRequests.JoinRequest;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final UserRepository users;
    private final EmailTokenService emailTokens;
    private final SessionTerminator sessions;
    private final PasswordEncoder encoder;
    private final AppProperties properties;
    private final Clock clock;

    public AccountService(UserRepository users, EmailTokenService emailTokens, SessionTerminator sessions,
            PasswordEncoder encoder, AppProperties properties, Clock clock) {
        this.users = users;
        this.emailTokens = emailTokens;
        this.sessions = sessions;
        this.encoder = encoder;
        this.properties = properties;
        this.clock = clock;
    }

    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    /** verifiedEmail은 세션에 저장된 인증 완료 이메일이다. 인증을 쓰지 않거나 없으면 null이다. */
    @Transactional
    public void join(JoinRequest request, String verifiedEmail) {
        String email = normalizeEmail(request.email());
        boolean verified = email.equals(verifiedEmail);
        if (properties.auth().emailVerificationRequired() && !verified) {
            throw BusinessException.forbidden("이메일 인증을 먼저 완료해 주세요.");
        }
        PasswordPolicy.validate(request.password());
        if (users.existsByEmail(email)) {
            throw BusinessException.conflict("이미 가입된 이메일입니다.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        users.save(User.register(email, encoder.encode(request.password()), request.nickname().trim(), now,
                request.marketingAgreed(), verified ? now : null));
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        PasswordPolicy.validate(newPassword);
        String email = emailTokens.consumePasswordReset(token);
        User user = users.findByEmail(email)
                .orElseThrow(() -> BusinessException.badRequest("링크가 만료되었거나 올바르지 않습니다. 비밀번호 찾기를 다시 진행해 주세요."));
        user.changePassword(encoder.encode(newPassword));
        sessions.expireSessions(user.getId(), null);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/dto/AuthRequests.java`**

```java
package kr.ac.mjc.codemarket.user.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthRequests {

    private AuthRequests() {
    }

    public record EmailRequest(
            @NotBlank(message = "이메일을 입력해 주세요.") @Email(message = "이메일 형식을 확인해 주세요.") String email) {
    }

    public record VerifyCodeRequest(
            @NotBlank(message = "이메일을 입력해 주세요.") @Email(message = "이메일 형식을 확인해 주세요.") String email,
            @Pattern(regexp = "\\d{6}", message = "6자리 코드를 입력해 주세요.") String code) {
    }

    public record JoinRequest(
            @NotBlank(message = "이메일을 입력해 주세요.") @Email(message = "이메일 형식을 확인해 주세요.") String email,
            @NotBlank(message = "닉네임을 입력해 주세요.") @Size(min = 2, max = 12, message = "닉네임은 2~12자로 입력해 주세요.") String nickname,
            @NotBlank(message = "비밀번호를 입력해 주세요.") String password,
            @AssertTrue(message = "이용약관에 동의해 주세요.") boolean termsAgreed,
            @AssertTrue(message = "개인정보 수집·이용에 동의해 주세요.") boolean privacyAgreed,
            @AssertTrue(message = "만 14세 이상만 가입할 수 있습니다.") boolean ageConfirmed,
            boolean marketingAgreed) {
    }

    public record ResetPasswordRequest(
            @NotBlank(message = "링크가 올바르지 않습니다.") String token,
            @NotBlank(message = "새 비밀번호를 입력해 주세요.") String newPassword) {
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/controller/AuthApiController.java`**

```java
package kr.ac.mjc.codemarket.user.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.io.Serializable;
import java.time.Clock;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.user.dto.AuthRequests.EmailRequest;
import kr.ac.mjc.codemarket.user.dto.AuthRequests.JoinRequest;
import kr.ac.mjc.codemarket.user.dto.AuthRequests.ResetPasswordRequest;
import kr.ac.mjc.codemarket.user.dto.AuthRequests.VerifyCodeRequest;
import kr.ac.mjc.codemarket.user.service.AccountService;
import kr.ac.mjc.codemarket.user.service.EmailTokenService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthApiController {

    private static final String VERIFIED_EMAIL = "verifiedEmail";
    private static final int VERIFIED_MINUTES = 30;

    private record VerifiedEmail(String email, LocalDateTime expiresAt) implements Serializable {
    }

    private final AccountService accounts;
    private final EmailTokenService emailTokens;
    private final Clock clock;

    public AuthApiController(AccountService accounts, EmailTokenService emailTokens, Clock clock) {
        this.accounts = accounts;
        this.emailTokens = emailTokens;
        this.clock = clock;
    }

    @PostMapping("/email-code")
    public ApiResponse<Void> sendCode(@Valid @RequestBody EmailRequest request, HttpServletRequest http) {
        emailTokens.issueSignupCode(AccountService.normalizeEmail(request.email()), http.getRemoteAddr());
        return ApiResponse.ok();
    }

    @PostMapping("/email-code/verify")
    public ApiResponse<Void> verifyCode(@Valid @RequestBody VerifyCodeRequest request, HttpSession session) {
        String email = AccountService.normalizeEmail(request.email());
        emailTokens.verifySignupCode(email, request.code());
        session.setAttribute(VERIFIED_EMAIL, new VerifiedEmail(email, LocalDateTime.now(clock).plusMinutes(VERIFIED_MINUTES)));
        return ApiResponse.ok();
    }

    @PostMapping("/join")
    public ApiResponse<Void> join(@Valid @RequestBody JoinRequest request, HttpSession session) {
        accounts.join(request, verifiedEmail(session));
        session.removeAttribute(VERIFIED_EMAIL);
        return ApiResponse.ok();
    }

    @PostMapping("/password/forgot")
    public ApiResponse<Void> forgotPassword(@Valid @RequestBody EmailRequest request, HttpServletRequest http) {
        emailTokens.issuePasswordReset(AccountService.normalizeEmail(request.email()), http.getRemoteAddr());
        return ApiResponse.ok();
    }

    @PostMapping("/password/reset")
    public ApiResponse<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        accounts.resetPassword(request.token(), request.newPassword());
        return ApiResponse.ok();
    }

    private String verifiedEmail(HttpSession session) {
        if (session.getAttribute(VERIFIED_EMAIL) instanceof VerifiedEmail verified
                && verified.expiresAt().isAfter(LocalDateTime.now(clock))) {
            return verified.email();
        }
        return null;
    }
}
```

- [ ] **Step 6: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*JoinWithoutVerificationTest' --tests '*JoinWithVerificationTest' --tests '*PasswordResetTest'`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 7: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 메일 인터페이스, 가입 인증, 비밀번호 찾기 추가"
```

---

### Task 6: 파일 저장

**Files:**
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/file/FileStorage.java`, `LocalFileStorage.java`, `FilePurpose.java`, `FileService.java`, `FileController.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/file/repository/StoredFileRepository.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/common/file/FileApiTest.java`

**Interfaces:**
- Consumes: `StoredFile`, `User`, `UserRepository`, `SellerProfileRepository`, `UserPrincipal`
- Produces: `FileService.store(MultipartFile, FilePurpose, long ownerId) → StoredFile`
- Produces: `FileStorage.save(InputStream) → String key`, `open(String key) → Resource`, `delete(String key)`
- Produces: `POST /api/files`(파라미터 `file`, `purpose`) → `{ id, originalName, url }`, `GET /files/{id}`(공개 이미지만). 비공개 파일의 다운로드는 해당 기능의 단계에서 권한 확인과 함께 추가한다.

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/common/file/FileApiTest.java`**

```java
package kr.ac.mjc.codemarket.common.file;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Arrays;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

class FileApiTest extends IntegrationTestBase {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4};

    @Autowired
    private StoredFileRepository files;

    private ResultActions upload(User owner, String purpose, String name, String type, byte[] bytes) throws Exception {
        return mvc.perform(multipart("/api/files")
                .file(new MockMultipartFile("file", name, type, bytes))
                .param("purpose", purpose)
                .with(user(testUsers.principal(owner)))
                .with(csrf()));
    }

    @Test
    void anonymousCannotUpload() throws Exception {
        mvc.perform(multipart("/api/files").file(new MockMultipartFile("file", "a.png", "image/png", PNG)).param("purpose", "AVATAR").with(csrf()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void publicImageCanBeReadByAnyone() throws Exception {
        User owner = testUsers.create("owner@example.com", "회원");
        upload(owner, "AVATAR", "me.png", "image/png", PNG)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.originalName").value("me.png"))
                .andExpect(jsonPath("$.data.url", startsWith("/files/")));

        StoredFile stored = files.findAll().getFirst();
        assertThat(stored.isPublicFile()).isTrue();
        assertThat(stored.getStorageKey()).doesNotContain("me");

        mvc.perform(get("/files/" + stored.getId()))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().bytes(PNG));
    }

    @Test
    void contentTypeComesFromFileNotClient() throws Exception {
        User owner = testUsers.create("owner@example.com", "회원");
        upload(owner, "AVATAR", "page.html", "text/html", "<script>alert(1)</script>".getBytes()).andExpect(status().isBadRequest());
        upload(owner, "AVATAR", "fake.png", "image/png", "not an image".getBytes()).andExpect(status().isBadRequest());
        upload(owner, "AVATAR", "real.txt", "text/plain", PNG).andExpect(status().isOk());
        assertThat(files.findAll().getFirst().getContentType()).isEqualTo("image/png");
    }

    @Test
    void imagesOverFiveMegabytesAreRejected() throws Exception {
        User owner = testUsers.create("owner@example.com", "회원");
        byte[] big = Arrays.copyOf(PNG, 5 * 1024 * 1024 + 1);
        upload(owner, "SCREENSHOT", "big.png", "image/png", big)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("파일이 너무 큽니다. 최대 5MB까지 올릴 수 있습니다."));
    }

    @Test
    void privateFileIsNotServedPublicly() throws Exception {
        User owner = testUsers.create("owner@example.com", "회원");
        upload(owner, "CHAT", "notes.txt", "text/plain", "hello".getBytes())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.url").doesNotExist());

        StoredFile stored = files.findAll().getFirst();
        assertThat(stored.isPublicFile()).isFalse();
        mvc.perform(get("/files/" + stored.getId())).andExpect(status().isNotFound());
    }

    @Test
    void productFilesAreForSellersOnly() throws Exception {
        User buyer = testUsers.create("buyer@example.com", "구매자");
        upload(buyer, "PRODUCT", "app.zip", "application/zip", "zip".getBytes()).andExpect(status().isForbidden());

        User seller = testUsers.createSeller("seller@example.com", "판매자");
        upload(seller, "PRODUCT", "app.zip", "application/zip", "zip".getBytes()).andExpect(status().isOk());
    }

    @Test
    void missingFileIsNotFound() throws Exception {
        mvc.perform(get("/files/999")).andExpect(status().isNotFound());
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*FileApiTest'`
Expected: FAIL. `StoredFileRepository`를 찾을 수 없다는 컴파일 오류.

- [ ] **Step 3: 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/file/FileStorage.java`**

```java
package kr.ac.mjc.codemarket.common.file;

import java.io.InputStream;
import org.springframework.core.io.Resource;

/** 파일 저장소. 지금은 로컬 디스크이고, 나중에 S3 구현으로 바꿀 수 있다. */
public interface FileStorage {

    /** 내용을 저장하고 랜덤 키를 돌려준다. */
    String save(InputStream content);

    Resource open(String key);

    void delete(String key);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/file/LocalFileStorage.java`**

```java
package kr.ac.mjc.codemarket.common.file;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

@Component
public class LocalFileStorage implements FileStorage {

    private final Path root;

    public LocalFileStorage(AppProperties properties) {
        this.root = Path.of(properties.storage().root()).toAbsolutePath().normalize();
    }

    @Override
    public String save(InputStream content) {
        String key = UUID.randomUUID().toString();
        try {
            Files.createDirectories(root);
            Files.copy(content, resolve(key));
            return key;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public Resource open(String key) {
        return new FileSystemResource(resolve(key));
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Path resolve(String key) {
        Path path = root.resolve(key).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("Invalid storage key");
        }
        return path;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/file/FilePurpose.java`**

```java
package kr.ac.mjc.codemarket.common.file;

public enum FilePurpose {
    SCREENSHOT(true, true, false, 5),
    AVATAR(true, true, false, 5),
    PRODUCT(false, false, true, 500),
    CHAT(false, false, false, 100),
    DELIVERY(false, false, false, 100);

    private final boolean publicFile;
    private final boolean imageOnly;
    private final boolean sellerOnly;
    private final int maxMegabytes;

    FilePurpose(boolean publicFile, boolean imageOnly, boolean sellerOnly, int maxMegabytes) {
        this.publicFile = publicFile;
        this.imageOnly = imageOnly;
        this.sellerOnly = sellerOnly;
        this.maxMegabytes = maxMegabytes;
    }

    public boolean isPublicFile() {
        return publicFile;
    }

    public boolean isImageOnly() {
        return imageOnly;
    }

    public boolean isSellerOnly() {
        return sellerOnly;
    }

    public int getMaxMegabytes() {
        return maxMegabytes;
    }

    public long getMaxBytes() {
        return maxMegabytes * 1024L * 1024L;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/file/repository/StoredFileRepository.java`**

```java
package kr.ac.mjc.codemarket.common.file.repository;

import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoredFileRepository extends JpaRepository<StoredFile, Long> {
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/file/FileService.java`**

```java
package kr.ac.mjc.codemarket.common.file;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class FileService {

    private static final String BINARY = "application/octet-stream";

    private final FileStorage storage;
    private final StoredFileRepository files;
    private final UserRepository users;
    private final SellerProfileRepository sellers;

    public FileService(FileStorage storage, StoredFileRepository files, UserRepository users, SellerProfileRepository sellers) {
        this.storage = storage;
        this.files = files;
        this.users = users;
        this.sellers = sellers;
    }

    @Transactional
    public StoredFile store(MultipartFile file, FilePurpose purpose, long ownerId) {
        if (file.isEmpty()) {
            throw BusinessException.badRequest("파일을 선택해 주세요.");
        }
        if (file.getSize() > purpose.getMaxBytes()) {
            throw BusinessException.badRequest("파일이 너무 큽니다. 최대 %dMB까지 올릴 수 있습니다.".formatted(purpose.getMaxMegabytes()));
        }
        if (purpose.isSellerOnly() && !sellers.existsByUserId(ownerId)) {
            throw BusinessException.forbidden("판매자만 올릴 수 있습니다.");
        }

        String contentType = BINARY;
        if (purpose.isImageOnly()) {
            contentType = detectImageType(file).orElseThrow(() -> BusinessException.badRequest("PNG, JPEG, WebP 이미지만 올릴 수 있습니다."));
        }

        User owner = users.getReferenceById(ownerId);
        String name = displayName(file.getOriginalFilename());
        try (InputStream content = file.getInputStream()) {
            String key = storage.save(content);
            return files.save(new StoredFile(owner, name, key, file.getSize(), contentType, purpose.isPublicFile()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Transactional(readOnly = true)
    public StoredFile getPublic(long id) {
        return files.findById(id)
                .filter(StoredFile::isPublicFile)
                .orElseThrow(() -> BusinessException.notFound("파일을 찾을 수 없습니다."));
    }

    /** 사용자가 보낸 Content-Type을 믿지 않고 파일 앞부분으로 판단한다. SVG는 스크립트를 담을 수 있어 받지 않는다. */
    private Optional<String> detectImageType(MultipartFile file) {
        byte[] head = new byte[12];
        int read;
        try (InputStream in = file.getInputStream()) {
            read = in.readNBytes(head, 0, head.length);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (read >= 8 && Arrays.equals(Arrays.copyOf(head, 8), new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A})) {
            return Optional.of("image/png");
        }
        if (read >= 3 && head[0] == (byte) 0xFF && head[1] == (byte) 0xD8 && head[2] == (byte) 0xFF) {
            return Optional.of("image/jpeg");
        }
        if (read >= 12 && new String(head, 0, 4, StandardCharsets.US_ASCII).equals("RIFF")
                && new String(head, 8, 4, StandardCharsets.US_ASCII).equals("WEBP")) {
            return Optional.of("image/webp");
        }
        return Optional.empty();
    }

    private String displayName(String original) {
        if (original == null || original.isBlank()) {
            return "file";
        }
        String name = original.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1);
        return name.length() > 255 ? name.substring(name.length() - 255) : name;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/file/FileController.java`**

```java
package kr.ac.mjc.codemarket.common.file;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Duration;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class FileController {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record FileResponse(long id, String originalName, String url) {
    }

    private final FileService fileService;
    private final FileStorage storage;

    public FileController(FileService fileService, FileStorage storage) {
        this.fileService = fileService;
        this.storage = storage;
    }

    @PostMapping("/api/files")
    public ApiResponse<FileResponse> upload(@RequestParam("file") MultipartFile file, @RequestParam("purpose") FilePurpose purpose,
            @AuthenticationPrincipal UserPrincipal principal) {
        StoredFile stored = fileService.store(file, purpose, principal.getId());
        String url = stored.isPublicFile() ? "/files/" + stored.getId() : null;
        return ApiResponse.ok(new FileResponse(stored.getId(), stored.getOriginalName(), url));
    }

    @GetMapping("/files/{id}")
    public ResponseEntity<Resource> publicFile(@PathVariable long id) {
        StoredFile stored = fileService.getPublic(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(stored.getContentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePublic())
                .body(storage.open(stored.getStorageKey()));
    }
}
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*FileApiTest'`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 5: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 파일 업로드와 공개 이미지 제공 추가"
```

---

### Task 7: 알림과 마켓 엔티티, 팀원용 제공 메서드

**Files:**
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/notification/model/Notification.java`, `NotificationType.java`; `notification/repository/NotificationRepository.java`; `notification/service/NotificationService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/model/Product.java`, `ProductType.java`, `ProductCategory.java`, `ProductStatus.java`, `LicenseTier.java`, `LicenseTierType.java`, `ProductVersion.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/market/repository/ProductRepository.java`, `LicenseTierRepository.java`, `ProductVersionRepository.java`; `market/service/ProductService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/model/Order.java`, `OrderStatus.java`, `License.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/repository/OrderRepository.java`, `LicenseRepository.java`; `order/service/OrderQueryService.java`, `LicenseKeyGenerator.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/support/Entities.java`, `market/model/ProductTest.java`, `market/model/LicenseTierTest.java`, `order/model/OrderTest.java`, `order/service/LicenseKeyGeneratorTest.java`, `market/service/ProvidedMethodsTest.java`

**Interfaces:**
- Consumes: `User`, `StoredFile`, `BaseEntity`, `BusinessException`, `Money`, `Clock`, `AppProperties`
- Produces: `NotificationService.notify(long userId, NotificationType type, String message, String link)`, `unreadCount(long userId)`
- Produces: `new Product(seller, type, category, title, summary, description)`, `submit(boolean autoApprove, now)`, `approve(now)`, `reject(reason)`, `hide()`, `publish()`, `hideForWithdrawal()`, `markEdited(boolean autoApprove, now)`, `updateRating(avg, count)`, `increaseSales()`, `decreaseSales()`, `updateMinPrice(long)`, `isOwnedBy(long)`
- Produces: `new LicenseTier(product, tierType, price, deviceLimit)`, `new ProductVersion(product, version, changelog, file)`
- Produces: `new Order(buyer, product, tier)`, `pay(feeRate, now)`, `confirm(now)`, `refund(now)`; `new License(order, key)`, `revoke(now)`
- Produces (팀원용): `ProductService.approve(long)`, `reject(long, String)`, `updateRating(long, BigDecimal, int)`, `OrderQueryService.hasPurchased(long userId, long productId)`
- Produces (테스트): `Entities.withId(entity, id)`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/support/Entities.java`**

```java
package kr.ac.mjc.codemarket.support;

import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.test.util.ReflectionTestUtils;

/** DB 없이 도메인 규칙을 시험할 때 쓰는 도우미. */
public final class Entities {

    public static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 16, 10, 0);

    private Entities() {
    }

    public static <T extends BaseEntity> T withId(T entity, long id) {
        ReflectionTestUtils.setField(entity, BaseEntity.class, "id", id, Long.class);
        return entity;
    }

    public static User user(long id) {
        return withId(User.register("user" + id + "@example.com", "hash", "회원" + id, NOW, false, NOW), id);
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/market/model/ProductTest.java`**

```java
package kr.ac.mjc.codemarket.market.model;

import static kr.ac.mjc.codemarket.support.Entities.NOW;
import static kr.ac.mjc.codemarket.support.Entities.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import org.junit.jupiter.api.Test;

class ProductTest {

    private Product draft() {
        return new Product(user(1), ProductType.EXECUTABLE, ProductCategory.AUTOMATION, "제목", "요약", "설명");
    }

    private Product inReview() {
        Product product = draft();
        product.submit(false, NOW);
        return product;
    }

    private Product published() {
        Product product = inReview();
        product.approve(NOW);
        return product;
    }

    @Test
    void newProductIsDraft() {
        assertThat(draft().getStatus()).isEqualTo(ProductStatus.DRAFT);
    }

    @Test
    void submitGoesToReview() {
        assertThat(inReview().getStatus()).isEqualTo(ProductStatus.IN_REVIEW);
    }

    @Test
    void autoApproveSkipsReview() {
        Product product = draft();
        product.submit(true, NOW);
        assertThat(product.getStatus()).isEqualTo(ProductStatus.PUBLISHED);
        assertThat(product.getPublishedAt()).isEqualTo(NOW);
    }

    @Test
    void onlyDraftCanBeSubmitted() {
        assertThatThrownBy(() -> published().submit(false, NOW)).isInstanceOf(BusinessException.class);
    }

    @Test
    void onlyInReviewCanBeApproved() {
        assertThatThrownBy(() -> draft().approve(NOW)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> published().approve(NOW)).isInstanceOf(BusinessException.class);
    }

    @Test
    void rejectNeedsReasonAndEditReturnsToDraft() {
        Product product = inReview();
        assertThatThrownBy(() -> product.reject(" ")).isInstanceOf(BusinessException.class);

        product.reject("설명이 부족합니다.");
        assertThat(product.getStatus()).isEqualTo(ProductStatus.REJECTED);
        assertThat(product.getRejectReason()).isEqualTo("설명이 부족합니다.");

        product.markEdited(false, NOW);
        assertThat(product.getStatus()).isEqualTo(ProductStatus.DRAFT);
        assertThat(product.getRejectReason()).isNull();
    }

    @Test
    void editingPublishedProductGoesBackToReview() {
        Product product = published();
        product.markEdited(false, NOW);
        assertThat(product.getStatus()).isEqualTo(ProductStatus.IN_REVIEW);

        Product autoApproved = published();
        autoApproved.markEdited(true, NOW);
        assertThat(autoApproved.getStatus()).isEqualTo(ProductStatus.PUBLISHED);
    }

    @Test
    void productInReviewCannotBeEdited() {
        assertThatThrownBy(() -> inReview().markEdited(false, NOW)).isInstanceOf(BusinessException.class);
    }

    @Test
    void hideAndPublishSwitch() {
        Product product = published();
        product.hide();
        assertThat(product.getStatus()).isEqualTo(ProductStatus.HIDDEN);
        product.publish();
        assertThat(product.getStatus()).isEqualTo(ProductStatus.PUBLISHED);
        assertThatThrownBy(() -> draft().hide()).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> draft().publish()).isInstanceOf(BusinessException.class);
    }

    @Test
    void withdrawalHidesPublishedAndInReviewOnly() {
        Product published = published();
        published.hideForWithdrawal();
        assertThat(published.getStatus()).isEqualTo(ProductStatus.HIDDEN);

        Product inReview = inReview();
        inReview.hideForWithdrawal();
        assertThat(inReview.getStatus()).isEqualTo(ProductStatus.HIDDEN);

        Product draft = draft();
        draft.hideForWithdrawal();
        assertThat(draft.getStatus()).isEqualTo(ProductStatus.DRAFT);
    }

    @Test
    void salesCountNeverGoesNegative() {
        Product product = published();
        product.increaseSales();
        product.decreaseSales();
        product.decreaseSales();
        assertThat(product.getSalesCount()).isZero();
    }

    @Test
    void ratingIsStored() {
        Product product = published();
        product.updateRating(new BigDecimal("4.8"), 312);
        assertThat(product.getRatingAvg()).isEqualByComparingTo("4.8");
        assertThat(product.getRatingCount()).isEqualTo(312);
    }

    @Test
    void ownerIsChecked() {
        assertThat(draft().isOwnedBy(1)).isTrue();
        assertThat(draft().isOwnedBy(2)).isFalse();
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/market/model/LicenseTierTest.java`**

```java
package kr.ac.mjc.codemarket.market.model;

import static kr.ac.mjc.codemarket.support.Entities.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import org.junit.jupiter.api.Test;

class LicenseTierTest {

    private final Product executable = new Product(user(1), ProductType.EXECUTABLE, ProductCategory.UTILITY, "t", "s", "d");
    private final Product source = new Product(user(1), ProductType.SOURCE, ProductCategory.WEB_TEMPLATE, "t", "s", "d");

    @Test
    void executableUsesKeyTierOnly() {
        assertThat(new LicenseTier(executable, LicenseTierType.KEY, 29_000, 1).getDeviceLimit()).isEqualTo(1);
        assertThatThrownBy(() -> new LicenseTier(executable, LicenseTierType.PERSONAL, 29_000, null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void sourceUsesLicenseTiersOnly() {
        assertThat(new LicenseTier(source, LicenseTierType.COMMERCIAL, 89_000, null).getTier()).isEqualTo(LicenseTierType.COMMERCIAL);
        assertThatThrownBy(() -> new LicenseTier(source, LicenseTierType.KEY, 89_000, 1)).isInstanceOf(BusinessException.class);
    }

    @Test
    void priceIsAtLeastOneThousandWon() {
        assertThatThrownBy(() -> new LicenseTier(source, LicenseTierType.PERSONAL, 999, null)).isInstanceOf(BusinessException.class);
        LicenseTier tier = new LicenseTier(source, LicenseTierType.PERSONAL, 1_000, null);
        assertThatThrownBy(() -> tier.changePrice(0)).isInstanceOf(BusinessException.class);
        tier.changePrice(2_000);
        assertThat(tier.getPrice()).isEqualTo(2_000);
    }

    @Test
    void soldTierIsDeactivatedNotDeleted() {
        LicenseTier tier = new LicenseTier(source, LicenseTierType.PERSONAL, 1_000, null);
        assertThat(tier.isActive()).isTrue();
        tier.deactivate();
        assertThat(tier.isActive()).isFalse();
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/order/model/OrderTest.java`**

```java
package kr.ac.mjc.codemarket.order.model;

import static kr.ac.mjc.codemarket.support.Entities.NOW;
import static kr.ac.mjc.codemarket.support.Entities.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import org.junit.jupiter.api.Test;

class OrderTest {

    private static final BigDecimal FEE = new BigDecimal("0.15");

    private final Product product = new Product(user(1), ProductType.EXECUTABLE, ProductCategory.AUTOMATION, "t", "s", "d");
    private final LicenseTier tier = new LicenseTier(product, LicenseTierType.KEY, 29_000, 1);

    private Order order() {
        return new Order(user(2), product, tier);
    }

    private Order paid() {
        Order order = order();
        order.pay(FEE, NOW);
        return order;
    }

    @Test
    void newOrderTakesTierPrice() {
        Order order = order();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(order.getAmount()).isEqualTo(29_000);
    }

    @Test
    void sellerCannotBuyOwnProduct() {
        assertThatThrownBy(() -> new Order(user(1), product, tier)).isInstanceOf(BusinessException.class);
    }

    @Test
    void payStoresFeeAndConsent() {
        Order order = paid();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(order.getFeeRate()).isEqualByComparingTo("0.15");
        assertThat(order.getFeeAmount()).isEqualTo(4_350);
        assertThat(order.getRefundPolicyAgreedAt()).isEqualTo(NOW);
        assertThat(order.getPaidAt()).isEqualTo(NOW);
    }

    @Test
    void cannotPayTwice() {
        assertThatThrownBy(() -> paid().pay(FEE, NOW)).isInstanceOf(BusinessException.class);
    }

    @Test
    void confirmIsSafeToRepeat() {
        Order order = paid();
        order.confirm(NOW);
        order.confirm(NOW.plusDays(1));
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(order.getConfirmedAt()).isEqualTo(NOW);
    }

    @Test
    void unpaidOrderCannotBeConfirmed() {
        assertThatThrownBy(() -> order().confirm(NOW)).isInstanceOf(BusinessException.class);
    }

    @Test
    void refundOnlyBeforeConfirmation() {
        Order order = paid();
        order.refund(NOW);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.REFUNDED);
        assertThat(order.getRefundedAt()).isEqualTo(NOW);

        Order confirmed = paid();
        confirmed.confirm(NOW);
        assertThatThrownBy(() -> confirmed.refund(NOW)).isInstanceOf(BusinessException.class);
    }

    @Test
    void refundedOrderCannotBeConfirmed() {
        Order order = paid();
        order.refund(NOW);
        assertThatThrownBy(() -> order.confirm(NOW)).isInstanceOf(BusinessException.class);
    }

    @Test
    void licenseCanBeRevoked() {
        License license = new License(paid(), "ABCD-EFGH-JKLM-NPQR");
        assertThat(license.getDeviceLimit()).isEqualTo(1);
        assertThat(license.isRevoked()).isFalse();
        license.revoke(NOW);
        assertThat(license.isRevoked()).isTrue();
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/order/service/LicenseKeyGeneratorTest.java`**

```java
package kr.ac.mjc.codemarket.order.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LicenseKeyGeneratorTest {

    private final LicenseKeyGenerator generator = new LicenseKeyGenerator();

    @Test
    void keyHasFourGroupsWithoutConfusingCharacters() {
        assertThat(generator.generate()).matches("[A-HJ-NP-Z2-9]{4}(-[A-HJ-NP-Z2-9]{4}){3}");
    }

    @Test
    void keysDoNotRepeat() {
        Set<String> keys = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            keys.add(generator.generate());
        }
        assertThat(keys).hasSize(1000);
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/market/service/ProvidedMethodsTest.java`**

```java
package kr.ac.mjc.codemarket.market.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.order.service.OrderQueryService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 팀원이 호출하는 메서드가 약속대로 동작하는지 확인한다. */
class ProvidedMethodsTest extends IntegrationTestBase {

    @Autowired
    private ProductService productService;
    @Autowired
    private OrderQueryService orderQueries;
    @Autowired
    private NotificationService notifications;
    @Autowired
    private ProductRepository products;
    @Autowired
    private LicenseTierRepository tiers;
    @Autowired
    private OrderRepository orders;

    private User seller;
    private User buyer;
    private Product product;
    private LicenseTier tier;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "판매자");
        buyer = testUsers.create("buyer@example.com", "구매자");
        Product draft = new Product(seller, ProductType.EXECUTABLE, ProductCategory.AUTOMATION, "ExcelBot Pro", "요약", "설명");
        draft.submit(false, LocalDateTime.now(clock));
        product = products.save(draft);
        tier = tiers.save(new LicenseTier(product, LicenseTierType.KEY, 29_000, 1));
    }

    private Product reload() {
        return products.findById(product.getId()).orElseThrow();
    }

    @Test
    void approvePublishesAndNotifiesSeller() {
        productService.approve(product.getId());
        assertThat(reload().getStatus()).isEqualTo(ProductStatus.PUBLISHED);
        assertThat(notifications.unreadCount(seller.getId())).isEqualTo(1);
    }

    @Test
    void rejectStoresReasonAndNotifiesSeller() {
        productService.reject(product.getId(), "설명이 부족합니다.");
        assertThat(reload().getStatus()).isEqualTo(ProductStatus.REJECTED);
        assertThat(reload().getRejectReason()).isEqualTo("설명이 부족합니다.");
        assertThat(notifications.unreadCount(seller.getId())).isEqualTo(1);
    }

    @Test
    void unknownProductIsNotFound() {
        assertThatThrownBy(() -> productService.approve(999L)).isInstanceOf(BusinessException.class);
    }

    @Test
    void updateRatingRoundsToOneDecimal() {
        productService.updateRating(product.getId(), new BigDecimal("4.567").setScale(3, RoundingMode.HALF_UP), 3);
        assertThat(reload().getRatingAvg()).isEqualByComparingTo("4.6");
        assertThat(reload().getRatingCount()).isEqualTo(3);
    }

    @Test
    void hasPurchasedIsTrueOnlyForPaidOrConfirmed() {
        LocalDateTime now = LocalDateTime.now(clock);
        assertThat(orderQueries.hasPurchased(buyer.getId(), product.getId())).isFalse();

        Order order = orders.save(new Order(buyer, product, tier));
        assertThat(orderQueries.hasPurchased(buyer.getId(), product.getId())).isFalse();

        order.pay(new BigDecimal("0.15"), now);
        order = orders.save(order);
        assertThat(orderQueries.hasPurchased(buyer.getId(), product.getId())).isTrue();

        order.refund(now);
        orders.save(order);
        assertThat(orderQueries.hasPurchased(buyer.getId(), product.getId())).isFalse();
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*ProductTest' --tests '*LicenseTierTest' --tests '*OrderTest' --tests '*LicenseKeyGeneratorTest' --tests '*ProvidedMethodsTest'`
Expected: FAIL. `Product`를 찾을 수 없다는 컴파일 오류.

- [ ] **Step 3: 알림을 구현한다**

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
    ISSUE_STATUS_CHANGED,
    ISSUE_COMMENTED,
    PRODUCT_APPROVED,
    PRODUCT_REJECTED
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/notification/model/Notification.java`**

```java
package kr.ac.mjc.codemarket.notification.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.user.model.User;

@Entity
@Table(name = "notification", indexes = @Index(columnList = "user_id, readAt"))
public class Notification extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private NotificationType type;

    @Column(nullable = false)
    private String message;

    @Column(nullable = false)
    private String link;

    private LocalDateTime readAt;

    protected Notification() {
    }

    public Notification(User user, NotificationType type, String message, String link) {
        this.user = user;
        this.type = type;
        this.message = message;
        this.link = link;
    }

    public void markRead(LocalDateTime now) {
        if (readAt == null) {
            readAt = now;
        }
    }

    public User getUser() {
        return user;
    }

    public NotificationType getType() {
        return type;
    }

    public String getMessage() {
        return message;
    }

    public String getLink() {
        return link;
    }

    public LocalDateTime getReadAt() {
        return readAt;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/notification/repository/NotificationRepository.java`**

```java
package kr.ac.mjc.codemarket.notification.repository;

import kr.ac.mjc.codemarket.notification.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    long countByUserIdAndReadAtIsNull(Long userId);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/notification/service/NotificationService.java`**

```java
package kr.ac.mjc.codemarket.notification.service;

import kr.ac.mjc.codemarket.notification.model.Notification;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.repository.NotificationRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private final NotificationRepository notifications;
    private final UserRepository users;

    public NotificationService(NotificationRepository notifications, UserRepository users) {
        this.notifications = notifications;
        this.users = users;
    }

    @Transactional
    public void notify(long userId, NotificationType type, String message, String link) {
        notifications.save(new Notification(users.getReferenceById(userId), type, message, link));
    }

    @Transactional(readOnly = true)
    public long unreadCount(long userId) {
        return notifications.countByUserIdAndReadAtIsNull(userId);
    }
}
```

- [ ] **Step 4: 마켓 엔티티를 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/model/ProductType.java`**

```java
package kr.ac.mjc.codemarket.market.model;

public enum ProductType {
    EXECUTABLE, SOURCE
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/model/ProductStatus.java`**

```java
package kr.ac.mjc.codemarket.market.model;

public enum ProductStatus {
    DRAFT, IN_REVIEW, PUBLISHED, HIDDEN, REJECTED
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/model/ProductCategory.java`**

```java
package kr.ac.mjc.codemarket.market.model;

public enum ProductCategory {
    AUTOMATION("업무 자동화"),
    WEB_TEMPLATE("웹 템플릿"),
    GAME("게임"),
    UTILITY("유틸리티"),
    PLUGIN("플러그인"),
    MOBILE("모바일"),
    AI_DATA("AI · 데이터"),
    ETC("기타");

    private final String label;

    ProductCategory(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/model/LicenseTierType.java`**

```java
package kr.ac.mjc.codemarket.market.model;

public enum LicenseTierType {
    PERSONAL, COMMERCIAL, EXTENDED, KEY
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/model/Product.java`**

```java
package kr.ac.mjc.codemarket.market.model;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.user.model.User;

@Entity
@Table(name = "product", indexes = @Index(columnList = "status, category"))
public class Product extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seller_id", nullable = false)
    private User seller;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private ProductType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private ProductCategory category;

    @Column(nullable = false, length = 60)
    private String title;

    @Column(nullable = false, length = 120)
    private String summary;

    @Column(nullable = false, columnDefinition = "MEDIUMTEXT")
    private String description;

    @Column(length = 500)
    private String demoUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private ProductStatus status = ProductStatus.DRAFT;

    @Column(length = 500)
    private String rejectReason;

    @Column(nullable = false)
    private long minPrice;

    @Column(nullable = false, precision = 2, scale = 1)
    private BigDecimal ratingAvg = BigDecimal.ZERO;

    @Column(nullable = false)
    private int ratingCount;

    @Column(nullable = false)
    private int salesCount;

    private LocalDateTime publishedAt;

    @Version
    private long version;

    @ElementCollection
    @CollectionTable(name = "product_screenshot", joinColumns = @JoinColumn(name = "product_id"))
    @OrderColumn(name = "sort_order")
    @Column(name = "file_id", nullable = false)
    private List<Long> screenshotFileIds = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "product_os", joinColumns = @JoinColumn(name = "product_id"))
    @Column(name = "os", nullable = false, length = 50)
    private List<String> operatingSystems = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "product_tech_stack", joinColumns = @JoinColumn(name = "product_id"))
    @Column(name = "tech", nullable = false, length = 50)
    private List<String> techStack = new ArrayList<>();

    protected Product() {
    }

    public Product(User seller, ProductType type, ProductCategory category, String title, String summary, String description) {
        this.seller = seller;
        this.type = type;
        this.category = category;
        this.title = title;
        this.summary = summary;
        this.description = description;
    }

    public void updateDetails(ProductCategory category, String title, String summary, String description, String demoUrl,
            List<Long> screenshotFileIds, List<String> operatingSystems, List<String> techStack) {
        this.category = category;
        this.title = title;
        this.summary = summary;
        this.description = description;
        this.demoUrl = demoUrl;
        replace(this.screenshotFileIds, screenshotFileIds);
        replace(this.operatingSystems, operatingSystems);
        replace(this.techStack, techStack);
    }

    private static <T> void replace(List<T> target, List<T> values) {
        target.clear();
        target.addAll(values);
    }

    public void submit(boolean autoApprove, LocalDateTime now) {
        if (status != ProductStatus.DRAFT) {
            throw BusinessException.conflict("임시 저장 상태에서만 심사를 요청할 수 있습니다.");
        }
        status = ProductStatus.IN_REVIEW;
        if (autoApprove) {
            approve(now);
        }
    }

    public void approve(LocalDateTime now) {
        if (status != ProductStatus.IN_REVIEW) {
            throw BusinessException.conflict("심사 중인 상품만 승인할 수 있습니다.");
        }
        status = ProductStatus.PUBLISHED;
        rejectReason = null;
        if (publishedAt == null) {
            publishedAt = now;
        }
    }

    public void reject(String reason) {
        if (status != ProductStatus.IN_REVIEW) {
            throw BusinessException.conflict("심사 중인 상품만 반려할 수 있습니다.");
        }
        if (reason == null || reason.isBlank()) {
            throw BusinessException.badRequest("반려 사유를 입력해 주세요.");
        }
        status = ProductStatus.REJECTED;
        rejectReason = reason;
    }

    public void hide() {
        if (status != ProductStatus.PUBLISHED) {
            throw BusinessException.conflict("공개 중인 상품만 숨길 수 있습니다.");
        }
        status = ProductStatus.HIDDEN;
    }

    public void publish() {
        if (status != ProductStatus.HIDDEN) {
            throw BusinessException.conflict("숨긴 상품만 다시 공개할 수 있습니다.");
        }
        status = ProductStatus.PUBLISHED;
    }

    /** 탈퇴한 판매자의 상품이 심사를 통과해 공개되지 않도록 심사 중인 상품도 숨긴다. */
    public void hideForWithdrawal() {
        if (status == ProductStatus.PUBLISHED || status == ProductStatus.IN_REVIEW) {
            status = ProductStatus.HIDDEN;
        }
    }

    /** 내용이나 버전을 고친 뒤 호출한다. 공개 상품은 재심사로 돌아간다. */
    public void markEdited(boolean autoApprove, LocalDateTime now) {
        switch (status) {
            case IN_REVIEW -> throw BusinessException.conflict("심사 중인 상품은 수정할 수 없습니다.");
            case REJECTED -> {
                status = ProductStatus.DRAFT;
                rejectReason = null;
            }
            case PUBLISHED, HIDDEN -> {
                status = ProductStatus.IN_REVIEW;
                if (autoApprove) {
                    approve(now);
                }
            }
            case DRAFT -> {
            }
        }
    }

    public void updateRating(BigDecimal avg, int count) {
        this.ratingAvg = avg;
        this.ratingCount = count;
    }

    public void updateMinPrice(long minPrice) {
        this.minPrice = minPrice;
    }

    public void increaseSales() {
        salesCount++;
    }

    public void decreaseSales() {
        salesCount = Math.max(0, salesCount - 1);
    }

    public boolean isOwnedBy(long userId) {
        return seller.getId() == userId;
    }

    public User getSeller() {
        return seller;
    }

    public ProductType getType() {
        return type;
    }

    public ProductCategory getCategory() {
        return category;
    }

    public String getTitle() {
        return title;
    }

    public String getSummary() {
        return summary;
    }

    public String getDescription() {
        return description;
    }

    public String getDemoUrl() {
        return demoUrl;
    }

    public ProductStatus getStatus() {
        return status;
    }

    public String getRejectReason() {
        return rejectReason;
    }

    public long getMinPrice() {
        return minPrice;
    }

    public BigDecimal getRatingAvg() {
        return ratingAvg;
    }

    public int getRatingCount() {
        return ratingCount;
    }

    public int getSalesCount() {
        return salesCount;
    }

    public LocalDateTime getPublishedAt() {
        return publishedAt;
    }

    public List<Long> getScreenshotFileIds() {
        return screenshotFileIds;
    }

    public List<String> getOperatingSystems() {
        return operatingSystems;
    }

    public List<String> getTechStack() {
        return techStack;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/model/LicenseTier.java`**

```java
package kr.ac.mjc.codemarket.market.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.model.BaseEntity;

@Entity
@Table(name = "license_tier")
public class LicenseTier extends BaseEntity {

    private static final long MIN_PRICE = 1_000;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private LicenseTierType tier;

    @Column(nullable = false)
    private long price;

    /** KEY 등급의 기기 수. null이면 무제한이다. */
    private Integer deviceLimit;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    protected LicenseTier() {
    }

    public LicenseTier(Product product, LicenseTierType tier, long price, Integer deviceLimit) {
        boolean keyProduct = product.getType() == ProductType.EXECUTABLE;
        if (keyProduct != (tier == LicenseTierType.KEY)) {
            throw BusinessException.badRequest("실행파일은 라이선스 키, 소스코드는 개인용·상업용·확장 등급만 쓸 수 있습니다.");
        }
        validatePrice(price);
        this.product = product;
        this.tier = tier;
        this.price = price;
        this.deviceLimit = deviceLimit;
    }

    public void changePrice(long price) {
        validatePrice(price);
        this.price = price;
    }

    public void deactivate() {
        this.active = false;
    }

    private static void validatePrice(long price) {
        if (price < MIN_PRICE) {
            throw BusinessException.badRequest("가격은 1,000원 이상이어야 합니다.");
        }
    }

    public Product getProduct() {
        return product;
    }

    public LicenseTierType getTier() {
        return tier;
    }

    public long getPrice() {
        return price;
    }

    public Integer getDeviceLimit() {
        return deviceLimit;
    }

    public boolean isActive() {
        return active;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/model/ProductVersion.java`**

```java
package kr.ac.mjc.codemarket.market.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.model.BaseEntity;

@Entity
@Table(name = "product_version", uniqueConstraints = @UniqueConstraint(columnNames = {"product_id", "version"}))
public class ProductVersion extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false, length = 30)
    private String version;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String changelog;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "file_id", nullable = false)
    private StoredFile file;

    protected ProductVersion() {
    }

    public ProductVersion(Product product, String version, String changelog, StoredFile file) {
        this.product = product;
        this.version = version;
        this.changelog = changelog;
        this.file = file;
    }

    public Product getProduct() {
        return product;
    }

    public String getVersion() {
        return version;
    }

    public String getChangelog() {
        return changelog;
    }

    public StoredFile getFile() {
        return file;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/repository/ProductRepository.java`**

```java
package kr.ac.mjc.codemarket.market.repository;

import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {

    List<Product> findBySellerIdAndStatusIn(Long sellerId, Collection<ProductStatus> statuses);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/repository/LicenseTierRepository.java`**

```java
package kr.ac.mjc.codemarket.market.repository;

import java.util.List;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LicenseTierRepository extends JpaRepository<LicenseTier, Long> {

    List<LicenseTier> findByProductId(Long productId);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/repository/ProductVersionRepository.java`**

```java
package kr.ac.mjc.codemarket.market.repository;

import java.util.List;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductVersionRepository extends JpaRepository<ProductVersion, Long> {

    List<ProductVersion> findByProductIdOrderByIdDesc(Long productId);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/market/service/ProductService.java`**

```java
package kr.ac.mjc.codemarket.market.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 상품 상태를 바꾸는 유일한 창구. 등록과 수정은 다음 단계(마켓·구매)에서 추가한다. */
@Service
public class ProductService {

    private final ProductRepository products;
    private final NotificationService notifications;
    private final Clock clock;

    public ProductService(ProductRepository products, NotificationService notifications, Clock clock) {
        this.products = products;
        this.notifications = notifications;
        this.clock = clock;
    }

    /** 관리자 승인. 팀원 3이 호출한다. */
    @Transactional
    public void approve(long productId) {
        Product product = get(productId);
        product.approve(LocalDateTime.now(clock));
        notifications.notify(product.getSeller().getId(), NotificationType.PRODUCT_APPROVED,
                "'%s' 상품이 승인되어 공개되었습니다.".formatted(product.getTitle()), "/products/" + productId);
    }

    /** 관리자 반려. 팀원 3이 호출한다. */
    @Transactional
    public void reject(long productId, String reason) {
        Product product = get(productId);
        product.reject(reason);
        notifications.notify(product.getSeller().getId(), NotificationType.PRODUCT_REJECTED,
                "'%s' 상품이 반려되었습니다. 사유를 확인해 주세요.".formatted(product.getTitle()), "/seller/products/" + productId + "/edit");
    }

    /** 리뷰가 바뀌면 호출한다. 평균은 소수 첫째 자리로 반올림한다. 팀원 1이 호출한다. */
    @Transactional
    public void updateRating(long productId, BigDecimal average, int count) {
        get(productId).updateRating(average.setScale(1, RoundingMode.HALF_UP), count);
    }

    private Product get(long productId) {
        return products.findById(productId).orElseThrow(() -> BusinessException.notFound("상품을 찾을 수 없습니다."));
    }
}
```

- [ ] **Step 5: 주문을 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/model/OrderStatus.java`**

```java
package kr.ac.mjc.codemarket.order.model;

public enum OrderStatus {
    PENDING_PAYMENT, PAID, CONFIRMED, REFUNDED
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/model/Order.java`**

```java
package kr.ac.mjc.codemarket.order.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.common.money.Money;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.user.model.User;

@Entity
@Table(name = "orders", indexes = {
        @Index(columnList = "buyer_id, status"),
        @Index(columnList = "product_id, status")
})
public class Order extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "buyer_id", nullable = false)
    private User buyer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "license_tier_id", nullable = false)
    private LicenseTier licenseTier;

    @Column(nullable = false)
    private long amount;

    @Column(precision = 5, scale = 4)
    private BigDecimal feeRate;

    private Long feeAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private OrderStatus status = OrderStatus.PENDING_PAYMENT;

    private LocalDateTime refundPolicyAgreedAt;

    private LocalDateTime paidAt;

    private LocalDateTime confirmedAt;

    private LocalDateTime refundedAt;

    @Version
    private long version;

    protected Order() {
    }

    public Order(User buyer, Product product, LicenseTier licenseTier) {
        if (Objects.equals(buyer.getId(), product.getSeller().getId())) {
            throw BusinessException.forbidden("본인 상품은 구매할 수 없습니다.");
        }
        this.buyer = buyer;
        this.product = product;
        this.licenseTier = licenseTier;
        this.amount = licenseTier.getPrice();
    }

    /** 환불 제한 고지에 동의하고 결제했을 때 호출한다. 수수료율은 결제 시점의 값을 남긴다. */
    public void pay(BigDecimal feeRate, LocalDateTime now) {
        if (status != OrderStatus.PENDING_PAYMENT) {
            throw BusinessException.conflict("이미 결제했거나 취소된 주문입니다.");
        }
        this.feeRate = feeRate;
        this.feeAmount = Money.floor(amount, feeRate);
        this.refundPolicyAgreedAt = now;
        this.paidAt = now;
        this.status = OrderStatus.PAID;
    }

    /** 첫 다운로드, 키 보기, 결제 후 7일 경과 때 호출한다. 여러 번 호출해도 안전하다. */
    public void confirm(LocalDateTime now) {
        if (status == OrderStatus.CONFIRMED) {
            return;
        }
        if (status != OrderStatus.PAID) {
            throw BusinessException.conflict("결제가 끝난 주문만 구매 확정할 수 있습니다.");
        }
        this.status = OrderStatus.CONFIRMED;
        this.confirmedAt = now;
    }

    public void refund(LocalDateTime now) {
        if (status != OrderStatus.PAID) {
            throw BusinessException.conflict("다운로드나 라이선스 키 확인 전에만 환불할 수 있습니다.");
        }
        this.status = OrderStatus.REFUNDED;
        this.refundedAt = now;
    }

    public boolean isBoughtBy(long userId) {
        return buyer.getId() == userId;
    }

    public User getBuyer() {
        return buyer;
    }

    public Product getProduct() {
        return product;
    }

    public LicenseTier getLicenseTier() {
        return licenseTier;
    }

    public long getAmount() {
        return amount;
    }

    public BigDecimal getFeeRate() {
        return feeRate;
    }

    public Long getFeeAmount() {
        return feeAmount;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public LocalDateTime getRefundPolicyAgreedAt() {
        return refundPolicyAgreedAt;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }

    public LocalDateTime getConfirmedAt() {
        return confirmedAt;
    }

    public LocalDateTime getRefundedAt() {
        return refundedAt;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/model/License.java`**

```java
package kr.ac.mjc.codemarket.order.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.model.BaseEntity;

@Entity
@Table(name = "license")
public class License extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, unique = true)
    private Order order;

    @Column(nullable = false, unique = true, length = 19)
    private String licenseKey;

    private Integer deviceLimit;

    private LocalDateTime revokedAt;

    protected License() {
    }

    public License(Order order, String licenseKey) {
        this.order = order;
        this.licenseKey = licenseKey;
        this.deviceLimit = order.getLicenseTier().getDeviceLimit();
    }

    public void revoke(LocalDateTime now) {
        this.revokedAt = now;
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public Order getOrder() {
        return order;
    }

    public String getLicenseKey() {
        return licenseKey;
    }

    public Integer getDeviceLimit() {
        return deviceLimit;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/repository/OrderRepository.java`**

```java
package kr.ac.mjc.codemarket.order.repository;

import java.util.Collection;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, Long> {

    boolean existsByBuyerIdAndProductIdAndStatusIn(Long buyerId, Long productId, Collection<OrderStatus> statuses);

    boolean existsByProduct_Seller_IdAndStatus(Long sellerId, OrderStatus status);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/repository/LicenseRepository.java`**

```java
package kr.ac.mjc.codemarket.order.repository;

import java.util.Optional;
import kr.ac.mjc.codemarket.order.model.License;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LicenseRepository extends JpaRepository<License, Long> {

    Optional<License> findByOrderId(Long orderId);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/service/OrderQueryService.java`**

```java
package kr.ac.mjc.codemarket.order.service;

import java.util.List;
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
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/service/LicenseKeyGenerator.java`**

```java
package kr.ac.mjc.codemarket.order.service;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

@Component
public class LicenseKeyGenerator {

    /** 헷갈리는 I, O, 0, 1은 뺀다. */
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int GROUPS = 4;
    private static final int GROUP_LENGTH = 4;

    private final SecureRandom random = new SecureRandom();

    public String generate() {
        StringBuilder key = new StringBuilder();
        for (int group = 0; group < GROUPS; group++) {
            if (group > 0) {
                key.append('-');
            }
            for (int i = 0; i < GROUP_LENGTH; i++) {
                key.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
            }
        }
        return key.toString();
    }
}
```

- [ ] **Step 6: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*ProductTest' --tests '*LicenseTierTest' --tests '*OrderTest' --tests '*LicenseKeyGeneratorTest' --tests '*ProvidedMethodsTest'`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 7: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 알림, 상품, 주문, 라이선스 엔티티와 제공 메서드 추가"
```

---

### Task 8: 이슈, AI, 외주, 결제 엔티티

**Files:**
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/model/Issue.java`, `IssueType.java`, `IssueStatus.java`, `IssueComment.java`, `IssueCommentKind.java`; `issue/repository/IssueRepository.java`, `IssueCommentRepository.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/ai/model/AiEstimate.java`; `ai/repository/AiEstimateRepository.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/OutsourcingRequest.java`, `RequestStatus.java`, `Platform.java`, `Proposal.java`, `ProposalStatus.java`, `ChatRoom.java`, `Message.java`, `MessageType.java`, `Quote.java`, `QuoteStatus.java`, `QuoteMilestone.java`, `Contract.java`, `ContractStatus.java`, `Milestone.java`, `MilestoneStatus.java`, `Delivery.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/OutsourcingRequestRepository.java`, `ProposalRepository.java`, `ChatRoomRepository.java`, `MessageRepository.java`, `QuoteRepository.java`, `ContractRepository.java`, `MilestoneRepository.java`, `DeliveryRepository.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/model/Payment.java`, `PaymentStatus.java`; `order/repository/PaymentRepository.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/issue/model/IssueTest.java`, `outsourcing/model/ContractTest.java`, `outsourcing/model/QuoteTest.java`, `outsourcing/model/OutsourcingModelTest.java`, `order/model/PaymentTest.java`, `common/SchemaTest.java`

**Interfaces:**
- Consumes: `User`, `Product`, `ProductVersion`, `Order`, `StoredFile`, `BaseEntity`, `BusinessException`, `Money`
- Produces: `new Issue(product, author, type, title, body, environment, affectedVersion)`, `acknowledge()`, `startProgress()`, `resolve(version, now)`, `reject(reason)`, `reopen(userId)`, `recordSellerReply(now)`, `changePrivacy(boolean)`, `canView(userId, admin)`
- Produces: `new OutsourcingRequest(client, targetSeller, title, body, platform, budgetMin, budgetMax, dueDate, aiEstimate)`, `close()`, `markMatched()`; `new Proposal(request, seller, price, message)`, `select()`
- Produces: `new ChatRoom(client, seller, request)`, `isMember(userId)`, `markRead(userId, messageId)`, `touch(now)`; `Message.text|system|file|quote|contract|delivery(...)`
- Produces: `QuoteMilestone(title, description, amount, dueDate)`, `QuoteMilestone.validate(list, total)`, `new Quote(room, seller, total, milestonesJson, revisionLimit, deliverables)`, `accept()`, `decline()`, `supersede()`
- Produces: `Contract.fromQuote(quote, room, title, terms, items)`, `agree(userId, now)`, `markPaid(feeRate, now)`, `cancel()`, `approveMilestone(milestone, auto, now)`, `heldAmount()`, `paidOutAmount()`, `isParty(userId)`
- Produces: `Milestone.deliver(now)`, `requestRevision()`, `startRevision()`; `new Delivery(milestone, note, link, file)`, `recordRevisionReason(reason)`
- Produces: `Payment.forOrder(order, method, gateway, txId, now)`, `Payment.forContract(contract, method, gateway, txId, now)`, `markRefunded(now)`
- Produces: `ContractRepository.existsByStatusForUser(status, userId)`, `findByStatusInForUser(statuses, userId)`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/issue/model/IssueTest.java`**

```java
package kr.ac.mjc.codemarket.issue.model;

import static kr.ac.mjc.codemarket.support.Entities.NOW;
import static kr.ac.mjc.codemarket.support.Entities.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import org.junit.jupiter.api.Test;

class IssueTest {

    private static final long SELLER = 1;
    private static final long AUTHOR = 2;

    private final Product product = new Product(user(SELLER), ProductType.EXECUTABLE, ProductCategory.AUTOMATION, "t", "s", "d");
    private final ProductVersion version = new ProductVersion(product, "2.3.1", "변경", null);

    private Issue issue() {
        return new Issue(product, user(AUTHOR), IssueType.BUG, "제목", "본문", "Windows 11", null);
    }

    private Issue inProgress() {
        Issue issue = issue();
        issue.acknowledge();
        issue.startProgress();
        return issue;
    }

    private Issue resolved() {
        Issue issue = inProgress();
        issue.resolve(version, NOW);
        return issue;
    }

    @Test
    void movesThroughStatusesInOrder() {
        Issue issue = issue();
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.OPEN);
        issue.acknowledge();
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.ACKNOWLEDGED);
        issue.startProgress();
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.IN_PROGRESS);
        issue.resolve(version, NOW);
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.RESOLVED);
        assertThat(issue.getResolvedAt()).isEqualTo(NOW);
        assertThat(issue.getResolvedVersion()).isSameAs(version);
    }

    @Test
    void statusesCannotBeSkipped() {
        assertThatThrownBy(() -> issue().startProgress()).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> issue().resolve(version, NOW)).isInstanceOf(BusinessException.class);
    }

    @Test
    void resolveNeedsVersion() {
        assertThatThrownBy(() -> inProgress().resolve(null, NOW)).isInstanceOf(BusinessException.class);
    }

    @Test
    void rejectNeedsReasonAndOpenStatus() {
        assertThatThrownBy(() -> issue().reject(" ")).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> resolved().reject("사유")).isInstanceOf(BusinessException.class);

        Issue issue = issue();
        issue.reject("재현되지 않습니다.");
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.REJECTED);
        assertThat(issue.getRejectReason()).isEqualTo("재현되지 않습니다.");
    }

    @Test
    void authorCanReopenOnce() {
        Issue issue = resolved();
        issue.reopen(AUTHOR);
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.OPEN);
        assertThat(issue.getResolvedAt()).isNull();

        issue.acknowledge();
        issue.startProgress();
        issue.resolve(version, NOW);
        assertThatThrownBy(() -> issue.reopen(AUTHOR)).isInstanceOf(BusinessException.class);
    }

    @Test
    void onlyAuthorCanReopenAndOnlyClosedIssues() {
        assertThatThrownBy(() -> resolved().reopen(SELLER)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> issue().reopen(AUTHOR)).isInstanceOf(BusinessException.class);
    }

    @Test
    void firstSellerReplyTimeIsKept() {
        Issue issue = issue();
        issue.recordSellerReply(NOW);
        issue.recordSellerReply(NOW.plusDays(1));
        assertThat(issue.getFirstSellerReplyAt()).isEqualTo(NOW);
    }

    @Test
    void privateIssueIsVisibleToAuthorSellerAndAdminOnly() {
        Issue issue = issue();
        assertThat(issue.canView(99, false)).isTrue();

        issue.changePrivacy(true);
        assertThat(issue.canView(AUTHOR, false)).isTrue();
        assertThat(issue.canView(SELLER, false)).isTrue();
        assertThat(issue.canView(99, true)).isTrue();
        assertThat(issue.canView(99, false)).isFalse();
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/model/QuoteTest.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.model;

import static kr.ac.mjc.codemarket.support.Entities.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import org.junit.jupiter.api.Test;

class QuoteTest {

    private static final LocalDate DUE = LocalDate.of(2026, 12, 1);

    private QuoteMilestone item(long amount) {
        return new QuoteMilestone("단계", "설명", amount, DUE);
    }

    @Test
    void milestoneSumMustEqualTotal() {
        assertThatCode(() -> QuoteMilestone.validate(List.of(item(600_000), item(400_000)), 1_000_000)).doesNotThrowAnyException();
        assertThatThrownBy(() -> QuoteMilestone.validate(List.of(item(600_000)), 1_000_000)).isInstanceOf(BusinessException.class);
    }

    @Test
    void milestoneCountIsOneToTen() {
        assertThatThrownBy(() -> QuoteMilestone.validate(List.of(), 0)).isInstanceOf(BusinessException.class);

        List<QuoteMilestone> eleven = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            eleven.add(item(1_000));
        }
        assertThatThrownBy(() -> QuoteMilestone.validate(eleven, 11_000)).isInstanceOf(BusinessException.class);
    }

    @Test
    void amountsMustBePositive() {
        assertThatThrownBy(() -> QuoteMilestone.validate(List.of(item(1_000), item(0)), 1_000)).isInstanceOf(BusinessException.class);
    }

    @Test
    void sentQuoteCanBeAcceptedDeclinedOrSupersededOnce() {
        ChatRoom room = new ChatRoom(user(1), user(2), null);
        Quote quote = new Quote(room, user(2), 1_000, "[]", 2, "납품물");
        assertThat(quote.getStatus()).isEqualTo(QuoteStatus.SENT);
        quote.accept();
        assertThat(quote.getStatus()).isEqualTo(QuoteStatus.ACCEPTED);
        assertThatThrownBy(quote::decline).isInstanceOf(BusinessException.class);

        Quote old = new Quote(room, user(2), 1_000, "[]", 2, "납품물");
        old.supersede();
        assertThat(old.getStatus()).isEqualTo(QuoteStatus.SUPERSEDED);
        assertThatThrownBy(old::accept).isInstanceOf(BusinessException.class);
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/model/ContractTest.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.model;

import static kr.ac.mjc.codemarket.support.Entities.NOW;
import static kr.ac.mjc.codemarket.support.Entities.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import org.junit.jupiter.api.Test;

class ContractTest {

    private static final long CLIENT = 1;
    private static final long SELLER = 2;
    private static final BigDecimal FEE = new BigDecimal("0.10");
    private static final LocalDate DUE = LocalDate.of(2026, 12, 1);

    private Contract draft() {
        ChatRoom room = new ChatRoom(user(CLIENT), user(SELLER), null);
        Quote quote = new Quote(room, user(SELLER), 3_800_000, "[]", 2, "앱");
        List<QuoteMilestone> items = List.of(
                new QuoteMilestone("기획", "", 600_000, DUE),
                new QuoteMilestone("개발", "", 1_600_000, DUE),
                new QuoteMilestone("연동", "", 1_100_000, DUE),
                new QuoteMilestone("마무리", "", 500_000, DUE));
        return Contract.fromQuote(quote, room, "미용실 예약 관리 앱", "약관", items);
    }

    private Contract inProgress() {
        Contract contract = draft();
        contract.agree(CLIENT, NOW);
        contract.agree(SELLER, NOW);
        contract.markPaid(FEE, NOW);
        return contract;
    }

    private void deliverAndApprove(Contract contract, int index) {
        Milestone milestone = contract.getMilestones().get(index);
        milestone.deliver(NOW);
        contract.approveMilestone(milestone, false, NOW);
    }

    @Test
    void contractCopiesQuote() {
        Contract contract = draft();
        assertThat(contract.getStatus()).isEqualTo(ContractStatus.DRAFT);
        assertThat(contract.getTotal()).isEqualTo(3_800_000);
        assertThat(contract.getRevisionLimit()).isEqualTo(2);
        assertThat(contract.getMilestones()).hasSize(4);
        assertThat(contract.getMilestones().get(1).getSeq()).isEqualTo(2);
        assertThat(contract.getMilestones()).allMatch(m -> m.getStatus() == MilestoneStatus.PENDING);
    }

    @Test
    void bothPartiesMustAgreeBeforePayment() {
        Contract contract = draft();
        contract.agree(CLIENT, NOW);
        assertThat(contract.getStatus()).isEqualTo(ContractStatus.DRAFT);
        assertThatThrownBy(() -> contract.markPaid(FEE, NOW)).isInstanceOf(BusinessException.class);

        contract.agree(SELLER, NOW);
        assertThat(contract.getStatus()).isEqualTo(ContractStatus.PENDING_PAYMENT);
    }

    @Test
    void strangerCannotAgree() {
        assertThatThrownBy(() -> draft().agree(99, NOW)).isInstanceOf(BusinessException.class);
    }

    @Test
    void paymentStartsFirstMilestoneAndKeepsFeeRate() {
        Contract contract = inProgress();
        assertThat(contract.getStatus()).isEqualTo(ContractStatus.IN_PROGRESS);
        assertThat(contract.getFeeRate()).isEqualByComparingTo("0.10");
        assertThat(contract.getMilestones().get(0).getStatus()).isEqualTo(MilestoneStatus.IN_PROGRESS);
        assertThat(contract.getMilestones().get(1).getStatus()).isEqualTo(MilestoneStatus.PENDING);
    }

    @Test
    void cancelOnlyBeforePayment() {
        Contract contract = draft();
        contract.cancel();
        assertThat(contract.getStatus()).isEqualTo(ContractStatus.CANCELLED);
        assertThatThrownBy(() -> inProgress().cancel()).isInstanceOf(BusinessException.class);
    }

    @Test
    void approveMustFollowDelivery() {
        Contract contract = inProgress();
        Milestone first = contract.getMilestones().get(0);
        assertThatThrownBy(() -> contract.approveMilestone(first, false, NOW)).isInstanceOf(BusinessException.class);
    }

    @Test
    void approvalStartsNextMilestoneAndUpdatesAmounts() {
        Contract contract = inProgress();
        assertThat(contract.heldAmount()).isEqualTo(3_800_000);
        assertThat(contract.paidOutAmount()).isZero();

        deliverAndApprove(contract, 0);

        assertThat(contract.getMilestones().get(0).getStatus()).isEqualTo(MilestoneStatus.APPROVED);
        assertThat(contract.getMilestones().get(1).getStatus()).isEqualTo(MilestoneStatus.IN_PROGRESS);
        assertThat(contract.heldAmount()).isEqualTo(3_200_000);
        assertThat(contract.paidOutAmount()).isEqualTo(600_000);
    }

    @Test
    void unpaidContractHoldsNothing() {
        assertThat(draft().heldAmount()).isZero();
    }

    @Test
    void lastApprovalCompletesContract() {
        Contract contract = inProgress();
        for (int i = 0; i < 4; i++) {
            deliverAndApprove(contract, i);
        }
        assertThat(contract.getStatus()).isEqualTo(ContractStatus.COMPLETED);
        assertThat(contract.getCompletedAt()).isEqualTo(NOW);
        assertThat(contract.heldAmount()).isZero();
    }

    @Test
    void revisionGoesBackToWork() {
        Contract contract = inProgress();
        Milestone first = contract.getMilestones().get(0);
        first.deliver(NOW);
        first.requestRevision();
        assertThat(first.getStatus()).isEqualTo(MilestoneStatus.REVISION_REQUESTED);
        assertThatThrownBy(() -> first.deliver(NOW)).isInstanceOf(BusinessException.class);

        first.startRevision();
        assertThat(first.getStatus()).isEqualTo(MilestoneStatus.IN_PROGRESS);
        first.deliver(NOW.plusDays(1));
        assertThat(first.getDeliveredAt()).isEqualTo(NOW.plusDays(1));
    }

    @Test
    void autoApprovalIsMarked() {
        Contract contract = inProgress();
        Milestone first = contract.getMilestones().get(0);
        first.deliver(NOW);
        contract.approveMilestone(first, true, NOW.plusDays(7));
        assertThat(first.isAutoApproved()).isTrue();
        assertThat(first.getApprovedAt()).isEqualTo(NOW.plusDays(7));
    }

    @Test
    void partyCheck() {
        assertThat(draft().isParty(CLIENT)).isTrue();
        assertThat(draft().isParty(SELLER)).isTrue();
        assertThat(draft().isParty(99)).isFalse();
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/model/OutsourcingModelTest.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.model;

import static kr.ac.mjc.codemarket.support.Entities.NOW;
import static kr.ac.mjc.codemarket.support.Entities.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import org.junit.jupiter.api.Test;

class OutsourcingModelTest {

    private OutsourcingRequest request() {
        return new OutsourcingRequest(user(1), null, "제목", "본문", Platform.WEB, 100_000L, 200_000L, LocalDate.of(2026, 12, 1), null);
    }

    @Test
    void requestWithoutTargetIsPublic() {
        assertThat(request().isPublicRequest()).isTrue();
        OutsourcingRequest targeted = new OutsourcingRequest(user(1), user(2), "제목", "본문", Platform.WEB, null, null, null, null);
        assertThat(targeted.isPublicRequest()).isFalse();
    }

    @Test
    void budgetRangeIsChecked() {
        assertThatThrownBy(() -> new OutsourcingRequest(user(1), null, "제목", "본문", Platform.WEB, 200L, 100L, null, null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void openRequestCanBeClosedOrMatched() {
        OutsourcingRequest closed = request();
        closed.close();
        assertThat(closed.getStatus()).isEqualTo(RequestStatus.CLOSED);
        assertThatThrownBy(closed::markMatched).isInstanceOf(BusinessException.class);

        OutsourcingRequest matched = request();
        matched.markMatched();
        assertThat(matched.getStatus()).isEqualTo(RequestStatus.MATCHED);
        assertThatThrownBy(matched::close).isInstanceOf(BusinessException.class);
    }

    @Test
    void clientCannotProposeOnOwnRequest() {
        assertThatThrownBy(() -> new Proposal(request(), user(1), 100_000, "제안")).isInstanceOf(BusinessException.class);
    }

    @Test
    void proposalNeedsOpenPublicRequest() {
        OutsourcingRequest closed = request();
        closed.close();
        assertThatThrownBy(() -> new Proposal(closed, user(2), 100_000, "제안")).isInstanceOf(BusinessException.class);

        OutsourcingRequest targeted = new OutsourcingRequest(user(1), user(2), "제목", "본문", Platform.WEB, null, null, null, null);
        assertThatThrownBy(() -> new Proposal(targeted, user(2), 100_000, "제안")).isInstanceOf(BusinessException.class);
    }

    @Test
    void proposalIsSelected() {
        Proposal proposal = new Proposal(request(), user(2), 100_000, "제안");
        assertThat(proposal.getStatus()).isEqualTo(ProposalStatus.SUBMITTED);
        proposal.select();
        assertThat(proposal.getStatus()).isEqualTo(ProposalStatus.SELECTED);
    }

    @Test
    void roomTracksMembersAndReads() {
        ChatRoom room = new ChatRoom(user(1), user(2), null);
        assertThat(room.isMember(1)).isTrue();
        assertThat(room.isMember(3)).isFalse();

        room.markRead(1, 10L);
        room.markRead(2, 7L);
        assertThat(room.getClientLastReadId()).isEqualTo(10L);
        assertThat(room.getSellerLastReadId()).isEqualTo(7L);

        room.markRead(1, 5L);
        assertThat(room.getClientLastReadId()).isEqualTo(10L);

        room.touch(NOW);
        assertThat(room.getLastMessageAt()).isEqualTo(NOW);
    }

    @Test
    void messageFactoriesSetTypes() {
        ChatRoom room = new ChatRoom(user(1), user(2), null);
        assertThat(Message.text(room, user(1), "안녕하세요", false).getType()).isEqualTo(MessageType.TEXT);
        Message system = Message.system(room, "계약이 시작되었습니다.");
        assertThat(system.getType()).isEqualTo(MessageType.SYSTEM);
        assertThat(system.getSender()).isNull();
    }

    @Test
    void deliveryNeedsContent() {
        ChatRoom room = new ChatRoom(user(1), user(2), null);
        Quote quote = new Quote(room, user(2), 1_000, "[]", 1, "앱");
        Contract contract = Contract.fromQuote(quote, room, "제목", "약관", java.util.List.of(new QuoteMilestone("단계", "", 1_000, null)));
        Milestone milestone = contract.getMilestones().getFirst();

        assertThatThrownBy(() -> new Delivery(milestone, " ", null, null)).isInstanceOf(BusinessException.class);

        Delivery delivery = new Delivery(milestone, "1차 결과물입니다.", null, null);
        delivery.recordRevisionReason("색상을 바꿔 주세요.");
        assertThat(delivery.getRevisionReason()).isEqualTo("색상을 바꿔 주세요.");
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/order/model/PaymentTest.java`**

```java
package kr.ac.mjc.codemarket.order.model;

import static kr.ac.mjc.codemarket.support.Entities.NOW;
import static kr.ac.mjc.codemarket.support.Entities.user;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import org.junit.jupiter.api.Test;

class PaymentTest {

    @Test
    void paymentForOrderCopiesAmountAndCanBeRefunded() {
        Product product = new Product(user(1), ProductType.EXECUTABLE, ProductCategory.AUTOMATION, "t", "s", "d");
        Order order = new Order(user(2), product, new LicenseTier(product, LicenseTierType.KEY, 29_000, 1));
        order.pay(new BigDecimal("0.15"), NOW);

        Payment payment = Payment.forOrder(order, "MOCK", "mock", "mock-1", NOW);

        assertThat(payment.getAmount()).isEqualTo(29_000);
        assertThat(payment.getPayer()).isSameAs(order.getBuyer());
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(payment.getContract()).isNull();

        payment.markRefunded(NOW);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(payment.getRefundedAt()).isEqualTo(NOW);
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/common/SchemaTest.java`**

```java
package kr.ac.mjc.codemarket.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** 실제 MySQL에 만들어진 테이블을 확인한다. */
class SchemaTest extends IntegrationTestBase {

    @Autowired
    private JdbcTemplate jdbc;

    private String columnType(String table, String column) {
        return jdbc.queryForObject("""
                SELECT DATA_TYPE FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?
                """, String.class, table, column);
    }

    @Test
    void coreTablesExist() {
        List<String> tables = jdbc.queryForList("SHOW TABLES", String.class);
        assertThat(tables).contains(
                "users", "seller_profile", "email_token", "stored_file", "notification",
                "product", "license_tier", "product_version", "orders", "license", "payment",
                "issue", "issue_comment", "ai_estimate",
                "outsourcing_request", "proposal", "chat_room", "message", "quote", "contract", "milestone", "delivery",
                "seller_tech_stack", "product_screenshot", "product_os", "product_tech_stack");
    }

    @Test
    void enumColumnsAreVarcharSoNewValuesNeedNoMigration() {
        List<Map<String, Object>> enums = jdbc.queryForList("""
                SELECT TABLE_NAME, COLUMN_NAME FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND DATA_TYPE = 'enum'
                """);
        assertThat(enums).isEmpty();
    }

    @Test
    void jsonAndLongTextColumnsHaveTheRightType() {
        assertThat(columnType("quote", "milestones")).isEqualTo("json");
        assertThat(columnType("ai_estimate", "result")).isEqualTo("json");
        assertThat(columnType("product", "description")).isEqualTo("mediumtext");
        assertThat(columnType("issue", "body")).isEqualTo("text");
        assertThat(columnType("message", "body")).isEqualTo("text");
    }

    @Test
    void moneyColumnsAreBigint() {
        assertThat(columnType("orders", "amount")).isEqualTo("bigint");
        assertThat(columnType("contract", "total")).isEqualTo("bigint");
        assertThat(columnType("milestone", "amount")).isEqualTo("bigint");
    }

    @Test
    void lookupIndexesExist() {
        List<String> columns = jdbc.queryForList("""
                SELECT COLUMN_NAME FROM information_schema.STATISTICS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'message' AND SEQ_IN_INDEX = 2
                """, String.class);
        assertThat(columns).contains("id");
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*IssueTest' --tests '*ContractTest' --tests '*QuoteTest' --tests '*OutsourcingModelTest' --tests '*PaymentTest' --tests '*SchemaTest'`
Expected: FAIL. `Issue`를 찾을 수 없다는 컴파일 오류.

- [ ] **Step 3: 이슈와 AI를 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/model/IssueType.java`**

```java
package kr.ac.mjc.codemarket.issue.model;

public enum IssueType {
    BUG, ENHANCEMENT, QUESTION
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/model/IssueStatus.java`**

```java
package kr.ac.mjc.codemarket.issue.model;

public enum IssueStatus {
    OPEN, ACKNOWLEDGED, IN_PROGRESS, RESOLVED, REJECTED
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/model/IssueCommentKind.java`**

```java
package kr.ac.mjc.codemarket.issue.model;

public enum IssueCommentKind {
    COMMENT, STATUS_CHANGE
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/model/Issue.java`**

```java
package kr.ac.mjc.codemarket.issue.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.user.model.User;

@Entity
@Table(name = "issue", indexes = @Index(columnList = "product_id, status"))
public class Issue extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private IssueType type;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    @Column(length = 100)
    private String environment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private IssueStatus status = IssueStatus.OPEN;

    @Column(name = "is_private", nullable = false)
    private boolean privateIssue;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "affected_version_id")
    private ProductVersion affectedVersion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resolved_version_id")
    private ProductVersion resolvedVersion;

    @Column(length = 500)
    private String rejectReason;

    @Column(nullable = false)
    private boolean reopened;

    private LocalDateTime firstSellerReplyAt;

    private LocalDateTime resolvedAt;

    protected Issue() {
    }

    public Issue(Product product, User author, IssueType type, String title, String body, String environment, ProductVersion affectedVersion) {
        this.product = product;
        this.author = author;
        this.type = type;
        this.title = title;
        this.body = body;
        this.environment = environment;
        this.affectedVersion = affectedVersion;
    }

    public void acknowledge() {
        require(IssueStatus.OPEN);
        status = IssueStatus.ACKNOWLEDGED;
    }

    public void startProgress() {
        require(IssueStatus.ACKNOWLEDGED);
        status = IssueStatus.IN_PROGRESS;
    }

    public void resolve(ProductVersion version, LocalDateTime now) {
        require(IssueStatus.IN_PROGRESS);
        if (version == null) {
            throw BusinessException.badRequest("해결된 버전을 선택해 주세요.");
        }
        status = IssueStatus.RESOLVED;
        resolvedVersion = version;
        resolvedAt = now;
    }

    public void reject(String reason) {
        if (status == IssueStatus.RESOLVED || status == IssueStatus.REJECTED) {
            throw BusinessException.conflict("이미 닫힌 이슈입니다.");
        }
        if (reason == null || reason.isBlank()) {
            throw BusinessException.badRequest("반려 사유를 입력해 주세요.");
        }
        status = IssueStatus.REJECTED;
        rejectReason = reason;
    }

    public void reopen(long userId) {
        if (author.getId() != userId) {
            throw BusinessException.forbidden("작성자만 다시 열 수 있습니다.");
        }
        if (status != IssueStatus.RESOLVED && status != IssueStatus.REJECTED) {
            throw BusinessException.conflict("닫힌 이슈만 다시 열 수 있습니다.");
        }
        if (reopened) {
            throw BusinessException.conflict("이슈는 한 번만 다시 열 수 있습니다.");
        }
        reopened = true;
        status = IssueStatus.OPEN;
        resolvedVersion = null;
        resolvedAt = null;
        rejectReason = null;
    }

    public void recordSellerReply(LocalDateTime now) {
        if (firstSellerReplyAt == null) {
            firstSellerReplyAt = now;
        }
    }

    public void changePrivacy(boolean privateIssue) {
        this.privateIssue = privateIssue;
    }

    public boolean canView(long userId, boolean admin) {
        return !privateIssue || admin || author.getId() == userId || product.isOwnedBy(userId);
    }

    private void require(IssueStatus expected) {
        if (status != expected) {
            throw BusinessException.conflict("이슈 상태를 이 순서로 바꿀 수 없습니다.");
        }
    }

    public Product getProduct() {
        return product;
    }

    public User getAuthor() {
        return author;
    }

    public IssueType getType() {
        return type;
    }

    public String getTitle() {
        return title;
    }

    public String getBody() {
        return body;
    }

    public String getEnvironment() {
        return environment;
    }

    public IssueStatus getStatus() {
        return status;
    }

    public boolean isPrivateIssue() {
        return privateIssue;
    }

    public ProductVersion getAffectedVersion() {
        return affectedVersion;
    }

    public ProductVersion getResolvedVersion() {
        return resolvedVersion;
    }

    public String getRejectReason() {
        return rejectReason;
    }

    public boolean isReopened() {
        return reopened;
    }

    public LocalDateTime getFirstSellerReplyAt() {
        return firstSellerReplyAt;
    }

    public LocalDateTime getResolvedAt() {
        return resolvedAt;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/model/IssueComment.java`**

```java
package kr.ac.mjc.codemarket.issue.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.user.model.User;

@Entity
@Table(name = "issue_comment")
public class IssueComment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "issue_id", nullable = false)
    private Issue issue;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private IssueCommentKind kind;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    protected IssueComment() {
    }

    public IssueComment(Issue issue, User author, IssueCommentKind kind, String body) {
        this.issue = issue;
        this.author = author;
        this.kind = kind;
        this.body = body;
    }

    public Issue getIssue() {
        return issue;
    }

    public User getAuthor() {
        return author;
    }

    public IssueCommentKind getKind() {
        return kind;
    }

    public String getBody() {
        return body;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/repository/IssueRepository.java`**

```java
package kr.ac.mjc.codemarket.issue.repository;

import java.util.List;
import kr.ac.mjc.codemarket.issue.model.Issue;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IssueRepository extends JpaRepository<Issue, Long> {

    List<Issue> findByProductIdOrderByIdDesc(Long productId);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/issue/repository/IssueCommentRepository.java`**

```java
package kr.ac.mjc.codemarket.issue.repository;

import java.util.List;
import kr.ac.mjc.codemarket.issue.model.IssueComment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IssueCommentRepository extends JpaRepository<IssueComment, Long> {

    List<IssueComment> findByIssueIdOrderByIdAsc(Long issueId);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/ai/model/AiEstimate.java`**

```java
package kr.ac.mjc.codemarket.ai.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.user.model.User;

@Entity
@Table(name = "ai_estimate", indexes = {
        @Index(columnList = "user_id, createdAt"),
        @Index(columnList = "ipHash, createdAt")
})
public class AiEstimate extends BaseEntity {

    /** 비회원이면 null이다. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(nullable = false, length = 64)
    private String ipHash;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String input;

    @Column(length = 20)
    private String platform;

    /** 기능 목록, 변동 요인, 카테고리, 태그를 담은 JSON. 서비스에서 변환한다. */
    @Column(nullable = false, columnDefinition = "json")
    private String result;

    @Column(nullable = false)
    private long minPrice;

    @Column(nullable = false)
    private long maxPrice;

    @Column(nullable = false)
    private int minWeeks;

    @Column(nullable = false)
    private int maxWeeks;

    protected AiEstimate() {
    }

    public AiEstimate(User user, String ipHash, String input, String platform, String result,
            long minPrice, long maxPrice, int minWeeks, int maxWeeks) {
        this.user = user;
        this.ipHash = ipHash;
        this.input = input;
        this.platform = platform;
        this.result = result;
        this.minPrice = minPrice;
        this.maxPrice = maxPrice;
        this.minWeeks = minWeeks;
        this.maxWeeks = maxWeeks;
    }

    public User getUser() {
        return user;
    }

    public String getInput() {
        return input;
    }

    public String getPlatform() {
        return platform;
    }

    public String getResult() {
        return result;
    }

    public long getMinPrice() {
        return minPrice;
    }

    public long getMaxPrice() {
        return maxPrice;
    }

    public int getMinWeeks() {
        return minWeeks;
    }

    public int getMaxWeeks() {
        return maxWeeks;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/ai/repository/AiEstimateRepository.java`**

```java
package kr.ac.mjc.codemarket.ai.repository;

import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.ai.model.AiEstimate;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiEstimateRepository extends JpaRepository<AiEstimate, Long> {

    long countByUserIdAndCreatedAtAfter(Long userId, LocalDateTime after);

    long countByUserIsNullAndIpHashAndCreatedAtAfter(String ipHash, LocalDateTime after);
}
```

- [ ] **Step 4: 외주를 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/Platform.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.model;

public enum Platform {
    WEB, MOBILE, PC, OTHER
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/RequestStatus.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.model;

public enum RequestStatus {
    OPEN, MATCHED, CLOSED
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/ProposalStatus.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.model;

public enum ProposalStatus {
    SUBMITTED, SELECTED
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/MessageType.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.model;

public enum MessageType {
    TEXT, FILE, QUOTE, CONTRACT, DELIVERY, SYSTEM
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/QuoteStatus.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.model;

public enum QuoteStatus {
    SENT, ACCEPTED, DECLINED, SUPERSEDED
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/ContractStatus.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.model;

public enum ContractStatus {
    DRAFT, PENDING_PAYMENT, IN_PROGRESS, COMPLETED, CANCELLED
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/MilestoneStatus.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.model;

public enum MilestoneStatus {
    PENDING, IN_PROGRESS, DELIVERED, REVISION_REQUESTED, APPROVED
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/OutsourcingRequest.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import kr.ac.mjc.codemarket.ai.model.AiEstimate;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.user.model.User;

@Entity
@Table(name = "outsourcing_request")
public class OutsourcingRequest extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private User client;

    /** null이면 공개 요청이다. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_seller_id")
    private User targetSeller;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private Platform platform;

    private Long budgetMin;

    private Long budgetMax;

    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private RequestStatus status = RequestStatus.OPEN;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ai_estimate_id")
    private AiEstimate aiEstimate;

    protected OutsourcingRequest() {
    }

    public OutsourcingRequest(User client, User targetSeller, String title, String body, Platform platform,
            Long budgetMin, Long budgetMax, LocalDate dueDate, AiEstimate aiEstimate) {
        if (budgetMin != null && budgetMax != null && budgetMin > budgetMax) {
            throw BusinessException.badRequest("예산 최소 금액이 최대 금액보다 큽니다.");
        }
        this.client = client;
        this.targetSeller = targetSeller;
        this.title = title;
        this.body = body;
        this.platform = platform;
        this.budgetMin = budgetMin;
        this.budgetMax = budgetMax;
        this.dueDate = dueDate;
        this.aiEstimate = aiEstimate;
    }

    public boolean isPublicRequest() {
        return targetSeller == null;
    }

    public void close() {
        requireOpen();
        status = RequestStatus.CLOSED;
    }

    public void markMatched() {
        requireOpen();
        status = RequestStatus.MATCHED;
    }

    private void requireOpen() {
        if (status != RequestStatus.OPEN) {
            throw BusinessException.conflict("이미 마감된 요청입니다.");
        }
    }

    public User getClient() {
        return client;
    }

    public User getTargetSeller() {
        return targetSeller;
    }

    public String getTitle() {
        return title;
    }

    public String getBody() {
        return body;
    }

    public Platform getPlatform() {
        return platform;
    }

    public Long getBudgetMin() {
        return budgetMin;
    }

    public Long getBudgetMax() {
        return budgetMax;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public RequestStatus getStatus() {
        return status;
    }

    public AiEstimate getAiEstimate() {
        return aiEstimate;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/Proposal.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.Objects;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.user.model.User;

@Entity
@Table(name = "proposal", uniqueConstraints = @UniqueConstraint(columnNames = {"request_id", "seller_id"}))
public class Proposal extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "request_id", nullable = false)
    private OutsourcingRequest request;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seller_id", nullable = false)
    private User seller;

    @Column(nullable = false)
    private long price;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private ProposalStatus status = ProposalStatus.SUBMITTED;

    protected Proposal() {
    }

    public Proposal(OutsourcingRequest request, User seller, long price, String message) {
        if (Objects.equals(request.getClient().getId(), seller.getId())) {
            throw BusinessException.forbidden("본인 요청에는 제안할 수 없습니다.");
        }
        if (!request.isPublicRequest() || request.getStatus() != RequestStatus.OPEN) {
            throw BusinessException.conflict("모집 중인 공개 요청에만 제안할 수 있습니다.");
        }
        this.request = request;
        this.seller = seller;
        this.price = price;
        this.message = message;
    }

    public void select() {
        this.status = ProposalStatus.SELECTED;
    }

    public OutsourcingRequest getRequest() {
        return request;
    }

    public User getSeller() {
        return seller;
    }

    public long getPrice() {
        return price;
    }

    public String getMessage() {
        return message;
    }

    public ProposalStatus getStatus() {
        return status;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/ChatRoom.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.model;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.user.model.User;

@Entity
@Table(name = "chat_room")
public class ChatRoom extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private User client;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seller_id", nullable = false)
    private User seller;

    /** 요청 없이 문의만 하는 방이면 null이다. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "request_id")
    private OutsourcingRequest request;

    private Long clientLastReadId;

    private Long sellerLastReadId;

    private LocalDateTime lastMessageAt;

    protected ChatRoom() {
    }

    public ChatRoom(User client, User seller, OutsourcingRequest request) {
        this.client = client;
        this.seller = seller;
        this.request = request;
    }

    public boolean isMember(long userId) {
        return client.getId() == userId || seller.getId() == userId;
    }

    /** 읽은 위치는 앞으로만 움직인다. */
    public void markRead(long userId, long messageId) {
        if (client.getId() == userId && (clientLastReadId == null || clientLastReadId < messageId)) {
            clientLastReadId = messageId;
        }
        if (seller.getId() == userId && (sellerLastReadId == null || sellerLastReadId < messageId)) {
            sellerLastReadId = messageId;
        }
    }

    public void touch(LocalDateTime now) {
        lastMessageAt = now;
    }

    public User getClient() {
        return client;
    }

    public User getSeller() {
        return seller;
    }

    public OutsourcingRequest getRequest() {
        return request;
    }

    public Long getClientLastReadId() {
        return clientLastReadId;
    }

    public Long getSellerLastReadId() {
        return sellerLastReadId;
    }

    public LocalDateTime getLastMessageAt() {
        return lastMessageAt;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/QuoteMilestone.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.model;

import java.time.LocalDate;
import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;

/** 견적에 JSON으로 저장되는 마일스톤 한 줄. */
public record QuoteMilestone(String title, String description, long amount, LocalDate dueDate) {

    private static final int MAX_COUNT = 10;

    public static void validate(List<QuoteMilestone> items, long total) {
        if (items.isEmpty() || items.size() > MAX_COUNT) {
            throw BusinessException.badRequest("마일스톤은 1~10개여야 합니다.");
        }
        if (items.stream().anyMatch(item -> item.amount() <= 0)) {
            throw BusinessException.badRequest("마일스톤 금액은 0원보다 커야 합니다.");
        }
        if (items.stream().mapToLong(QuoteMilestone::amount).sum() != total) {
            throw BusinessException.badRequest("마일스톤 금액의 합이 총액과 다릅니다.");
        }
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/Quote.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.user.model.User;

@Entity
@Table(name = "quote")
public class Quote extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private ChatRoom room;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seller_id", nullable = false)
    private User seller;

    @Column(nullable = false)
    private long total;

    /** QuoteMilestone 목록의 JSON. 서비스에서 변환한다. */
    @Column(nullable = false, columnDefinition = "json")
    private String milestones;

    @Column(nullable = false)
    private int revisionLimit;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String deliverables;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private QuoteStatus status = QuoteStatus.SENT;

    protected Quote() {
    }

    public Quote(ChatRoom room, User seller, long total, String milestones, int revisionLimit, String deliverables) {
        this.room = room;
        this.seller = seller;
        this.total = total;
        this.milestones = milestones;
        this.revisionLimit = revisionLimit;
        this.deliverables = deliverables;
    }

    public void accept() {
        requireSent();
        status = QuoteStatus.ACCEPTED;
    }

    public void decline() {
        requireSent();
        status = QuoteStatus.DECLINED;
    }

    public void supersede() {
        requireSent();
        status = QuoteStatus.SUPERSEDED;
    }

    private void requireSent() {
        if (status != QuoteStatus.SENT) {
            throw BusinessException.conflict("이미 처리된 견적입니다.");
        }
    }

    public ChatRoom getRoom() {
        return room;
    }

    public User getSeller() {
        return seller;
    }

    public long getTotal() {
        return total;
    }

    public String getMilestones() {
        return milestones;
    }

    public int getRevisionLimit() {
        return revisionLimit;
    }

    public String getDeliverables() {
        return deliverables;
    }

    public QuoteStatus getStatus() {
        return status;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/Milestone.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.LocalDate;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.model.BaseEntity;

@Entity
@Table(name = "milestone", uniqueConstraints = @UniqueConstraint(columnNames = {"contract_id", "seq"}))
public class Milestone extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contract_id", nullable = false)
    private Contract contract;

    @Column(nullable = false)
    private int seq;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private long amount;

    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private MilestoneStatus status = MilestoneStatus.PENDING;

    private LocalDateTime deliveredAt;

    private LocalDateTime approvedAt;

    @Column(nullable = false)
    private boolean autoApproved;

    @Version
    private long version;

    protected Milestone() {
    }

    Milestone(Contract contract, int seq, QuoteMilestone item) {
        this.contract = contract;
        this.seq = seq;
        this.title = item.title();
        this.description = item.description();
        this.amount = item.amount();
        this.dueDate = item.dueDate();
    }

    void start() {
        require(MilestoneStatus.PENDING);
        status = MilestoneStatus.IN_PROGRESS;
    }

    public void deliver(LocalDateTime now) {
        require(MilestoneStatus.IN_PROGRESS);
        status = MilestoneStatus.DELIVERED;
        deliveredAt = now;
    }

    public void requestRevision() {
        require(MilestoneStatus.DELIVERED);
        status = MilestoneStatus.REVISION_REQUESTED;
    }

    public void startRevision() {
        require(MilestoneStatus.REVISION_REQUESTED);
        status = MilestoneStatus.IN_PROGRESS;
    }

    /** 다음 마일스톤 시작까지 함께 처리해야 하므로 Contract.approveMilestone으로만 호출한다. */
    void approve(boolean auto, LocalDateTime now) {
        require(MilestoneStatus.DELIVERED);
        status = MilestoneStatus.APPROVED;
        approvedAt = now;
        autoApproved = auto;
    }

    private void require(MilestoneStatus expected) {
        if (status != expected) {
            throw BusinessException.conflict("마일스톤 상태를 이 순서로 바꿀 수 없습니다.");
        }
    }

    public Contract getContract() {
        return contract;
    }

    public int getSeq() {
        return seq;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public long getAmount() {
        return amount;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public MilestoneStatus getStatus() {
        return status;
    }

    public LocalDateTime getDeliveredAt() {
        return deliveredAt;
    }

    public LocalDateTime getApprovedAt() {
        return approvedAt;
    }

    public boolean isAutoApproved() {
        return autoApproved;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/Contract.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.user.model.User;

@Entity
@Table(name = "contract")
public class Contract extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quote_id", nullable = false, unique = true)
    private Quote quote;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private User client;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seller_id", nullable = false)
    private User seller;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private ChatRoom room;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "request_id")
    private OutsourcingRequest request;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false)
    private long total;

    @Column(precision = 5, scale = 4)
    private BigDecimal feeRate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private ContractStatus status = ContractStatus.DRAFT;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String termsSnapshot;

    @Column(nullable = false)
    private int revisionLimit;

    private LocalDateTime clientAgreedAt;

    private LocalDateTime sellerAgreedAt;

    private LocalDateTime paidAt;

    private LocalDateTime completedAt;

    @Version
    private long version;

    @OneToMany(mappedBy = "contract", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("seq ASC")
    private List<Milestone> milestones = new ArrayList<>();

    protected Contract() {
    }

    public static Contract fromQuote(Quote quote, ChatRoom room, String title, String terms, List<QuoteMilestone> items) {
        QuoteMilestone.validate(items, quote.getTotal());
        Contract contract = new Contract();
        contract.quote = quote;
        contract.client = room.getClient();
        contract.seller = room.getSeller();
        contract.room = room;
        contract.request = room.getRequest();
        contract.title = title;
        contract.total = quote.getTotal();
        contract.termsSnapshot = terms;
        contract.revisionLimit = quote.getRevisionLimit();
        for (int i = 0; i < items.size(); i++) {
            contract.milestones.add(new Milestone(contract, i + 1, items.get(i)));
        }
        return contract;
    }

    public void agree(long userId, LocalDateTime now) {
        if (status != ContractStatus.DRAFT) {
            throw BusinessException.conflict("이미 동의가 끝난 계약입니다.");
        }
        if (client.getId() == userId) {
            clientAgreedAt = now;
        } else if (seller.getId() == userId) {
            sellerAgreedAt = now;
        } else {
            throw BusinessException.forbidden("계약 당사자만 동의할 수 있습니다.");
        }
        if (clientAgreedAt != null && sellerAgreedAt != null) {
            status = ContractStatus.PENDING_PAYMENT;
        }
    }

    public void markPaid(BigDecimal feeRate, LocalDateTime now) {
        if (status != ContractStatus.PENDING_PAYMENT) {
            throw BusinessException.conflict("양측이 동의한 계약만 결제할 수 있습니다.");
        }
        this.feeRate = feeRate;
        this.paidAt = now;
        this.status = ContractStatus.IN_PROGRESS;
        milestones.getFirst().start();
    }

    public void cancel() {
        if (status != ContractStatus.DRAFT && status != ContractStatus.PENDING_PAYMENT) {
            throw BusinessException.conflict("결제 전 계약만 취소할 수 있습니다.");
        }
        status = ContractStatus.CANCELLED;
    }

    /** 수동 승인과 자동 승인의 유일한 입구. 다음 마일스톤을 시작하거나 계약을 끝낸다. */
    public void approveMilestone(Milestone milestone, boolean auto, LocalDateTime now) {
        if (status != ContractStatus.IN_PROGRESS || !milestones.contains(milestone)) {
            throw BusinessException.conflict("진행 중인 계약의 마일스톤만 승인할 수 있습니다.");
        }
        milestone.approve(auto, now);
        milestones.stream()
                .filter(next -> next.getStatus() == MilestoneStatus.PENDING)
                .findFirst()
                .ifPresentOrElse(Milestone::start, () -> {
                    status = ContractStatus.COMPLETED;
                    completedAt = now;
                });
    }

    /** 승인된 마일스톤 금액의 합. */
    public long paidOutAmount() {
        return milestones.stream()
                .filter(milestone -> milestone.getStatus() == MilestoneStatus.APPROVED)
                .mapToLong(Milestone::getAmount)
                .sum();
    }

    /** 보관 중인 금액. 저장하지 않고 계산한다. */
    public long heldAmount() {
        return paidAt == null ? 0 : total - paidOutAmount();
    }

    public boolean isParty(long userId) {
        return client.getId() == userId || seller.getId() == userId;
    }

    public Quote getQuote() {
        return quote;
    }

    public User getClient() {
        return client;
    }

    public User getSeller() {
        return seller;
    }

    public ChatRoom getRoom() {
        return room;
    }

    public OutsourcingRequest getRequest() {
        return request;
    }

    public String getTitle() {
        return title;
    }

    public long getTotal() {
        return total;
    }

    public BigDecimal getFeeRate() {
        return feeRate;
    }

    public ContractStatus getStatus() {
        return status;
    }

    public String getTermsSnapshot() {
        return termsSnapshot;
    }

    public int getRevisionLimit() {
        return revisionLimit;
    }

    public LocalDateTime getClientAgreedAt() {
        return clientAgreedAt;
    }

    public LocalDateTime getSellerAgreedAt() {
        return sellerAgreedAt;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public List<Milestone> getMilestones() {
        return milestones;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/Delivery.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.model.BaseEntity;

@Entity
@Table(name = "delivery")
public class Delivery extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "milestone_id", nullable = false)
    private Milestone milestone;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(length = 500)
    private String link;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "file_id")
    private StoredFile file;

    @Column(columnDefinition = "TEXT")
    private String revisionReason;

    protected Delivery() {
    }

    public Delivery(Milestone milestone, String note, String link, StoredFile file) {
        boolean empty = (note == null || note.isBlank()) && (link == null || link.isBlank()) && file == null;
        if (empty) {
            throw BusinessException.badRequest("설명, 링크, 파일 중 하나는 있어야 합니다.");
        }
        this.milestone = milestone;
        this.note = note;
        this.link = link;
        this.file = file;
    }

    public void recordRevisionReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw BusinessException.badRequest("수정 요청 사유를 입력해 주세요.");
        }
        this.revisionReason = reason;
    }

    public Milestone getMilestone() {
        return milestone;
    }

    public String getNote() {
        return note;
    }

    public String getLink() {
        return link;
    }

    public StoredFile getFile() {
        return file;
    }

    public String getRevisionReason() {
        return revisionReason;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/Message.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.user.model.User;

/** 분쟁 증거가 되므로 수정·삭제 메서드를 두지 않는다. */
@Entity
@Table(name = "message", indexes = @Index(columnList = "room_id, id"))
public class Message extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private ChatRoom room;

    /** 시스템 메시지면 null이다. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_id")
    private User sender;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private MessageType type;

    @Column(columnDefinition = "TEXT")
    private String body;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "file_id")
    private StoredFile file;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quote_id")
    private Quote quote;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contract_id")
    private Contract contract;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "delivery_id")
    private Delivery delivery;

    @Column(nullable = false)
    private boolean masked;

    protected Message() {
    }

    private Message(ChatRoom room, User sender, MessageType type, String body) {
        this.room = room;
        this.sender = sender;
        this.type = type;
        this.body = body;
    }

    public static Message text(ChatRoom room, User sender, String body, boolean masked) {
        Message message = new Message(room, sender, MessageType.TEXT, body);
        message.masked = masked;
        return message;
    }

    public static Message system(ChatRoom room, String body) {
        return new Message(room, null, MessageType.SYSTEM, body);
    }

    public static Message file(ChatRoom room, User sender, StoredFile file) {
        Message message = new Message(room, sender, MessageType.FILE, file.getOriginalName());
        message.file = file;
        return message;
    }

    public static Message quote(ChatRoom room, User sender, Quote quote) {
        Message message = new Message(room, sender, MessageType.QUOTE, null);
        message.quote = quote;
        return message;
    }

    public static Message contract(ChatRoom room, Contract contract) {
        Message message = new Message(room, null, MessageType.CONTRACT, null);
        message.contract = contract;
        return message;
    }

    public static Message delivery(ChatRoom room, User sender, Delivery delivery) {
        Message message = new Message(room, sender, MessageType.DELIVERY, delivery.getNote());
        message.delivery = delivery;
        return message;
    }

    public ChatRoom getRoom() {
        return room;
    }

    public User getSender() {
        return sender;
    }

    public MessageType getType() {
        return type;
    }

    public String getBody() {
        return body;
    }

    public StoredFile getFile() {
        return file;
    }

    public Quote getQuote() {
        return quote;
    }

    public Contract getContract() {
        return contract;
    }

    public Delivery getDelivery() {
        return delivery;
    }

    public boolean isMasked() {
        return masked;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/OutsourcingRequestRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OutsourcingRequestRepository extends JpaRepository<OutsourcingRequest, Long> {

    List<OutsourcingRequest> findByClientIdAndStatus(Long clientId, RequestStatus status);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/ProposalRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.Proposal;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProposalRepository extends JpaRepository<Proposal, Long> {

    List<Proposal> findByRequestIdOrderByIdDesc(Long requestId);

    long countByRequestId(Long requestId);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/ChatRoomRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/MessageRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.Message;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageRepository extends JpaRepository<Message, Long> {

    List<Message> findByRoomIdAndIdGreaterThanOrderByIdAsc(Long roomId, Long afterId);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/QuoteRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import kr.ac.mjc.codemarket.outsourcing.model.Quote;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuoteRepository extends JpaRepository<Quote, Long> {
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
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/MilestoneRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MilestoneRepository extends JpaRepository<Milestone, Long> {
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/DeliveryRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.Delivery;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryRepository extends JpaRepository<Delivery, Long> {

    List<Delivery> findByMilestoneIdOrderByIdAsc(Long milestoneId);
}
```

- [ ] **Step 5: 결제를 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/model/PaymentStatus.java`**

```java
package kr.ac.mjc.codemarket.order.model;

public enum PaymentStatus {
    PAID, REFUNDED
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/model/Payment.java`**

```java
package kr.ac.mjc.codemarket.order.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.user.model.User;

/** order와 contract 중 하나만 값이 있다. PG를 붙이면 거래번호가 gatewayTxId에 들어간다. */
@Entity
@Table(name = "payment")
public class Payment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id")
    private Order order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contract_id")
    private Contract contract;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payer_id", nullable = false)
    private User payer;

    @Column(nullable = false)
    private long amount;

    @Column(nullable = false, length = 20)
    private String method;

    @Column(nullable = false, length = 20)
    private String gateway;

    @Column(nullable = false, unique = true, length = 100)
    private String gatewayTxId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private PaymentStatus status = PaymentStatus.PAID;

    @Column(nullable = false)
    private LocalDateTime paidAt;

    private LocalDateTime refundedAt;

    protected Payment() {
    }

    private Payment(User payer, long amount, String method, String gateway, String gatewayTxId, LocalDateTime now) {
        this.payer = payer;
        this.amount = amount;
        this.method = method;
        this.gateway = gateway;
        this.gatewayTxId = gatewayTxId;
        this.paidAt = now;
    }

    public static Payment forOrder(Order order, String method, String gateway, String gatewayTxId, LocalDateTime now) {
        Payment payment = new Payment(order.getBuyer(), order.getAmount(), method, gateway, gatewayTxId, now);
        payment.order = order;
        return payment;
    }

    public static Payment forContract(Contract contract, String method, String gateway, String gatewayTxId, LocalDateTime now) {
        Payment payment = new Payment(contract.getClient(), contract.getTotal(), method, gateway, gatewayTxId, now);
        payment.contract = contract;
        return payment;
    }

    public void markRefunded(LocalDateTime now) {
        this.status = PaymentStatus.REFUNDED;
        this.refundedAt = now;
    }

    public Order getOrder() {
        return order;
    }

    public Contract getContract() {
        return contract;
    }

    public User getPayer() {
        return payer;
    }

    public long getAmount() {
        return amount;
    }

    public String getMethod() {
        return method;
    }

    public String getGateway() {
        return gateway;
    }

    public String getGatewayTxId() {
        return gatewayTxId;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }

    public LocalDateTime getRefundedAt() {
        return refundedAt;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/repository/PaymentRepository.java`**

```java
package kr.ac.mjc.codemarket.order.repository;

import java.util.Optional;
import kr.ac.mjc.codemarket.order.model.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByOrderId(Long orderId);

    Optional<Payment> findByContractId(Long contractId);
}
```

- [ ] **Step 6: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*IssueTest' --tests '*ContractTest' --tests '*QuoteTest' --tests '*OutsourcingModelTest' --tests '*PaymentTest' --tests '*SchemaTest'`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 7: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 이슈, AI 견적, 외주, 결제 엔티티 추가"
```

---

### Task 9: 내 정보 API, 판매자 등록, 탈퇴

**Files:**
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/security/PrincipalRefresher.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/dto/MeRequests.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/service/ProfileService.java`, `WithdrawalService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/controller/MeApiController.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/service/AccountService.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/user/MeApiTest.java`, `WithdrawalTest.java`

**Interfaces:**
- Consumes: `User`, `SellerProfile`, `StoredFileRepository`, `SessionTerminator`, `AppUserDetailsService`, `ProductRepository`, `OrderRepository`, `ContractRepository`, `OutsourcingRequestRepository`, `SellerProfileRepository`
- Produces: `PATCH /api/me/profile`, `PATCH /api/me/password`, `POST·PATCH /api/me/seller-profile`, `DELETE /api/me`
- Produces: `PrincipalRefresher.refresh(HttpServletRequest, HttpServletResponse, String email)`, `AccountService.changePassword(userId, current, next, currentSessionId)`, `WithdrawalService.withdraw(userId, password)`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/user/MeApiTest.java`**

```java
package kr.ac.mjc.codemarket.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionTemplate;

class MeApiTest extends IntegrationTestBase {

    private static final String EMAIL = "minjun@example.com";
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4};

    @Autowired
    private SellerProfileRepository sellers;
    @Autowired
    private StoredFileRepository files;
    @Autowired
    private TransactionTemplate tx;

    private MockHttpSession session;

    @BeforeEach
    void logIn() throws Exception {
        testUsers.create(EMAIL, "김민준");
        session = loginSession(EMAIL, TestUsers.PASSWORD);
    }

    private Map<String, Object> sellerRequest() {
        Map<String, Object> body = new HashMap<>();
        body.put("sellerType", "INDIVIDUAL");
        body.put("headline", "업무 자동화 전문");
        body.put("bio", "데스크톱 앱을 만듭니다.");
        body.put("portfolioUrl", "https://github.com/example");
        body.put("outsourcingAvailable", true);
        body.put("priceMin", 500_000);
        body.put("priceMax", 3_000_000);
        body.put("techStack", List.of("Python", "C#"));
        return body;
    }

    @Test
    void anonymousIsRejected() throws Exception {
        mvc.perform(patch("/api/me/profile").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void profileUpdateShowsInHeaderOfSameSession() throws Exception {
        mvc.perform(patch("/api/me/profile").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nickname", "민준이", "bio", "안녕하세요"))))
                .andExpect(status().isOk());

        mvc.perform(get("/").session(session)).andExpect(content().string(containsString("민준이")));
    }

    @Test
    void nicknameIsValidated() throws Exception {
        mvc.perform(patch("/api/me/profile").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nickname", "가"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void avatarMustBeOwnPublicFile() throws Exception {
        testUsers.create("other@example.com", "다른회원");
        MockHttpSession other = loginSession("other@example.com", TestUsers.PASSWORD);
        mvc.perform(multipart("/api/files").file(new MockMultipartFile("file", "a.png", "image/png", PNG))
                .param("purpose", "AVATAR").session(other).with(csrf())).andExpect(status().isOk());
        long othersFile = files.findAll().getFirst().getId();

        mvc.perform(patch("/api/me/profile").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nickname", "민준이", "avatarFileId", othersFile))))
                .andExpect(status().isBadRequest());

        mvc.perform(patch("/api/me/profile").session(other).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nickname", "다른회원", "avatarFileId", othersFile))))
                .andExpect(status().isOk());
    }

    @Test
    void passwordChangeChecksCurrentAndPolicy() throws Exception {
        mvc.perform(patch("/api/me/password").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("currentPassword", "wrong-password1", "newPassword", "newpassword34"))))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/me/password").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("currentPassword", TestUsers.PASSWORD, "newPassword", "weak"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void passwordChangeEndsOtherSessionsOnly() throws Exception {
        MockHttpSession otherDevice = loginSession(EMAIL, TestUsers.PASSWORD);

        mvc.perform(patch("/api/me/password").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("currentPassword", TestUsers.PASSWORD, "newPassword", "newpassword34"))))
                .andExpect(status().isOk());

        mvc.perform(get("/me").session(otherDevice)).andExpect(redirectedUrl("/login?expired"));
        int current = mvc.perform(get("/me").session(session)).andReturn().getResponse().getStatus();
        assertThat(current).isNotEqualTo(302);

        mvc.perform(post("/login").param("email", EMAIL).param("password", "newpassword34").with(csrf()))
                .andExpect(authenticated());
    }

    @Test
    void sellerRegistrationOpensSellerAreaInSameSession() throws Exception {
        mvc.perform(get("/seller").session(session)).andExpect(status().isForbidden());

        mvc.perform(post("/api/me/seller-profile").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(sellerRequest())))
                .andExpect(status().isOk());

        int status = mvc.perform(get("/seller").session(session)).andReturn().getResponse().getStatus();
        assertThat(status).isNotEqualTo(403);
        tx.executeWithoutResult(t -> {
            SellerProfile profile = sellers.findAll().getFirst();
            assertThat(profile.getHeadline()).isEqualTo("업무 자동화 전문");
            assertThat(profile.getTechStack()).containsExactly("Python", "C#");
        });
    }

    @Test
    void sellerCannotRegisterTwice() throws Exception {
        mvc.perform(post("/api/me/seller-profile").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(sellerRequest()))).andExpect(status().isOk());
        mvc.perform(post("/api/me/seller-profile").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(sellerRequest()))).andExpect(status().isConflict());
    }

    @Test
    void sellerProfileCanBeUpdatedOnlyAfterRegistration() throws Exception {
        Map<String, Object> changed = sellerRequest();
        changed.put("headline", "웹 개발");
        changed.put("sellerType", "BUSINESS");

        mvc.perform(patch("/api/me/seller-profile").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(changed))).andExpect(status().isNotFound());

        mvc.perform(post("/api/me/seller-profile").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(sellerRequest()))).andExpect(status().isOk());
        mvc.perform(patch("/api/me/seller-profile").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(changed))).andExpect(status().isOk());

        assertThat(sellers.findAll().getFirst().getHeadline()).isEqualTo("웹 개발");
    }

    @Test
    void sellerPriceRangeIsChecked() throws Exception {
        Map<String, Object> bad = sellerRequest();
        bad.put("priceMin", 3_000_000);
        bad.put("priceMax", 500_000);
        mvc.perform(post("/api/me/seller-profile").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(bad))).andExpect(status().isBadRequest());
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/user/WithdrawalTest.java`**

```java
package kr.ac.mjc.codemarket.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.model.Quote;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteMilestone;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.QuoteRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.model.UserStatus;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

class WithdrawalTest extends IntegrationTestBase {

    private static final String EMAIL = "seller@example.com";

    @Autowired
    private UserRepository users;
    @Autowired
    private SellerProfileRepository sellers;
    @Autowired
    private ProductRepository products;
    @Autowired
    private LicenseTierRepository tiers;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private ChatRoomRepository rooms;
    @Autowired
    private QuoteRepository quotes;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private OutsourcingRequestRepository requests;

    private User seller;
    private User buyer;
    private MockHttpSession session;

    @BeforeEach
    void setUp() throws Exception {
        seller = testUsers.createSeller(EMAIL, "판매자");
        buyer = testUsers.create("buyer@example.com", "구매자");
        session = loginSession(EMAIL, TestUsers.PASSWORD);
    }

    private ResultActions withdraw(String password) throws Exception {
        return mvc.perform(delete("/api/me").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("password", password))));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    private Product publishedProduct() {
        Product product = new Product(seller, ProductType.EXECUTABLE, ProductCategory.UTILITY, "상품", "요약", "설명");
        product.submit(true, now());
        return products.save(product);
    }

    private Contract contract() {
        ChatRoom room = rooms.save(new ChatRoom(buyer, seller, null));
        Quote quote = quotes.save(new Quote(room, seller, 1_000_000, "[]", 1, "앱"));
        return contracts.save(Contract.fromQuote(quote, room, "계약", "약관",
                List.of(new QuoteMilestone("단계", "", 1_000_000, LocalDate.of(2026, 12, 1)))));
    }

    private void payContract(Contract contract) {
        contract.agree(buyer.getId(), now());
        contract.agree(seller.getId(), now());
        contract.markPaid(new BigDecimal("0.10"), now());
        contracts.save(contract);
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        withdraw("wrong-password1").andExpect(status().isBadRequest());
        assertThat(users.findById(seller.getId()).orElseThrow().isActive()).isTrue();
    }

    @Test
    void contractInProgressBlocksWithdrawal() throws Exception {
        payContract(contract());
        withdraw(TestUsers.PASSWORD)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("진행 중인 계약이 있어 탈퇴할 수 없습니다. 계약을 끝낸 뒤 다시 시도해 주세요."));
    }

    @Test
    void unconfirmedSaleBlocksWithdrawal() throws Exception {
        Product product = publishedProduct();
        LicenseTier tier = tiers.save(new LicenseTier(product, LicenseTierType.KEY, 29_000, 1));
        Order order = new Order(buyer, product, tier);
        order.pay(new BigDecimal("0.15"), now());
        orders.save(order);

        withdraw(TestUsers.PASSWORD)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("구매 확정 전인 판매 주문이 있어 탈퇴할 수 없습니다. 구매 확정 후 다시 시도해 주세요."));
    }

    @Test
    void withdrawalRemovesPersonalDataButKeepsTheRow() throws Exception {
        withdraw(TestUsers.PASSWORD).andExpect(status().isOk());

        User withdrawn = users.findById(seller.getId()).orElseThrow();
        assertThat(withdrawn.getStatus()).isEqualTo(UserStatus.WITHDRAWN);
        assertThat(withdrawn.getEmail()).isNull();
        assertThat(withdrawn.getPasswordHash()).isNull();
        assertThat(withdrawn.getNickname()).isEqualTo(User.WITHDRAWN_NICKNAME);
        assertThat(withdrawn.getWithdrawnAt()).isNotNull();
    }

    @Test
    void withdrawalEndsAllSessionsAndBlocksLogin() throws Exception {
        MockHttpSession otherDevice = loginSession(EMAIL, TestUsers.PASSWORD);

        withdraw(TestUsers.PASSWORD).andExpect(status().isOk());

        mvc.perform(get("/me").session(otherDevice)).andExpect(redirectedUrl("/login?expired"));
        mvc.perform(post("/login").param("email", EMAIL).param("password", TestUsers.PASSWORD).with(csrf()))
                .andExpect(unauthenticated());
    }

    @Test
    void sameEmailCanJoinAgain() throws Exception {
        withdraw(TestUsers.PASSWORD).andExpect(status().isOk());

        mvc.perform(post("/api/auth/join").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", EMAIL, "nickname", "새판매자", "password", "password12",
                                "termsAgreed", true, "privacyAgreed", true, "ageConfirmed", true, "marketingAgreed", false))))
                .andExpect(status().isOk());

        mvc.perform(post("/login").param("email", EMAIL).param("password", "password12").with(csrf()))
                .andExpect(authenticated());
    }

    @Test
    void withdrawalHidesProductsCancelsDraftsAndClosesRequests() throws Exception {
        Product published = publishedProduct();
        Product inReview = new Product(seller, ProductType.EXECUTABLE, ProductCategory.UTILITY, "심사 중", "요약", "설명");
        inReview.submit(false, now());
        products.save(inReview);
        Contract draft = contract();
        OutsourcingRequest open = requests.save(new OutsourcingRequest(seller, null, "요청", "본문", Platform.WEB, null, null, null, null));

        withdraw(TestUsers.PASSWORD).andExpect(status().isOk());

        assertThat(products.findById(published.getId()).orElseThrow().getStatus()).isEqualTo(ProductStatus.HIDDEN);
        assertThat(products.findById(inReview.getId()).orElseThrow().getStatus()).isEqualTo(ProductStatus.HIDDEN);
        assertThat(contracts.findById(draft.getId()).orElseThrow().getStatus()).isEqualTo(ContractStatus.CANCELLED);
        assertThat(requests.findById(open.getId()).orElseThrow().getStatus()).isEqualTo(RequestStatus.CLOSED);
        assertThat(sellers.findByUserId(seller.getId()).orElseThrow().isOutsourcingAvailable()).isFalse();
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*MeApiTest' --tests '*WithdrawalTest'`
Expected: FAIL. `/api/me` 경로가 없어 404.

- [ ] **Step 3: 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/security/PrincipalRefresher.java`**

```java
package kr.ac.mjc.codemarket.common.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

/** 닉네임이나 판매자 권한이 바뀌면 다시 로그인하지 않아도 세션에 반영한다. */
@Component
public class PrincipalRefresher {

    private final AppUserDetailsService userDetails;
    private final SecurityContextRepository contextRepository;

    public PrincipalRefresher(AppUserDetailsService userDetails, SecurityContextRepository contextRepository) {
        this.userDetails = userDetails;
        this.contextRepository = contextRepository;
    }

    public void refresh(HttpServletRequest request, HttpServletResponse response, String email) {
        UserPrincipal principal = (UserPrincipal) userDetails.loadUserByUsername(email);
        principal.eraseCredentials();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));
        SecurityContextHolder.setContext(context);
        contextRepository.saveContext(context, request, response);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/dto/MeRequests.java`**

```java
package kr.ac.mjc.codemarket.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
    }

    public record ChangePasswordRequest(
            @NotBlank(message = "현재 비밀번호를 입력해 주세요.") String currentPassword,
            @NotBlank(message = "새 비밀번호를 입력해 주세요.") String newPassword) {
    }

    public record SellerProfileRequest(
            @NotNull(message = "판매자 유형을 선택해 주세요.") SellerType sellerType,
            @NotBlank(message = "한 줄 소개를 입력해 주세요.") @Size(max = 60, message = "한 줄 소개는 60자까지 쓸 수 있습니다.") String headline,
            String bio,
            @Size(max = 500, message = "주소가 너무 깁니다.") String portfolioUrl,
            boolean outsourcingAvailable,
            Long priceMin,
            Long priceMax,
            @NotNull(message = "기술 스택을 입력해 주세요.") List<@NotBlank @Size(max = 50) String> techStack) {
    }

    public record WithdrawRequest(@NotBlank(message = "비밀번호를 입력해 주세요.") String password) {
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/service/ProfileService.java`**

```java
package kr.ac.mjc.codemarket.user.service;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.user.dto.MeRequests.ProfileRequest;
import kr.ac.mjc.codemarket.user.dto.MeRequests.SellerProfileRequest;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProfileService {

    private final UserRepository users;
    private final SellerProfileRepository sellers;
    private final StoredFileRepository files;

    public ProfileService(UserRepository users, SellerProfileRepository sellers, StoredFileRepository files) {
        this.users = users;
        this.sellers = sellers;
        this.files = files;
    }

    @Transactional
    public void updateProfile(long userId, ProfileRequest request) {
        User user = getUser(userId);
        user.updateProfile(request.nickname().trim(), request.bio());
        if (request.avatarFileId() != null) {
            user.changeAvatar(ownPublicFile(request.avatarFileId(), userId));
        }
    }

    @Transactional
    public void registerSeller(long userId, SellerProfileRequest request) {
        if (sellers.existsByUserId(userId)) {
            throw BusinessException.conflict("이미 판매자로 등록되어 있습니다.");
        }
        validatePriceRange(request);
        SellerProfile profile = new SellerProfile(getUser(userId), request.sellerType(), request.headline(), request.bio());
        apply(profile, request);
        sellers.save(profile);
    }

    @Transactional
    public void updateSeller(long userId, SellerProfileRequest request) {
        validatePriceRange(request);
        SellerProfile profile = sellers.findByUserId(userId)
                .orElseThrow(() -> BusinessException.notFound("판매자로 등록되어 있지 않습니다."));
        apply(profile, request);
    }

    private void apply(SellerProfile profile, SellerProfileRequest request) {
        profile.update(request.sellerType(), request.headline(), request.bio(), request.portfolioUrl(),
                request.outsourcingAvailable(), request.priceMin(), request.priceMax(), request.techStack());
    }

    private void validatePriceRange(SellerProfileRequest request) {
        if (request.priceMin() != null && request.priceMax() != null && request.priceMin() > request.priceMax()) {
            throw BusinessException.badRequest("희망 단가의 최소 금액이 최대 금액보다 큽니다.");
        }
    }

    private StoredFile ownPublicFile(long fileId, long userId) {
        return files.findById(fileId)
                .filter(StoredFile::isPublicFile)
                .filter(file -> file.getOwner().getId() == userId)
                .orElseThrow(() -> BusinessException.badRequest("프로필 이미지를 다시 올려 주세요."));
    }

    private User getUser(long userId) {
        return users.findById(userId).orElseThrow(() -> BusinessException.notFound("회원을 찾을 수 없습니다."));
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/service/WithdrawalService.java`**

```java
package kr.ac.mjc.codemarket.user.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 거래·계약·채팅 기록은 남기고 개인정보만 지운다. 실제 지급을 시작하면 미지급 정산 확인을 추가한다. */
@Service
public class WithdrawalService {

    private final UserRepository users;
    private final SellerProfileRepository sellers;
    private final ProductRepository products;
    private final OrderRepository orders;
    private final ContractRepository contracts;
    private final OutsourcingRequestRepository requests;
    private final PasswordEncoder encoder;
    private final Clock clock;

    public WithdrawalService(UserRepository users, SellerProfileRepository sellers, ProductRepository products,
            OrderRepository orders, ContractRepository contracts, OutsourcingRequestRepository requests,
            PasswordEncoder encoder, Clock clock) {
        this.users = users;
        this.sellers = sellers;
        this.products = products;
        this.orders = orders;
        this.contracts = contracts;
        this.requests = requests;
        this.encoder = encoder;
        this.clock = clock;
    }

    @Transactional
    public void withdraw(long userId, String password) {
        User user = users.findById(userId).orElseThrow(() -> BusinessException.notFound("회원을 찾을 수 없습니다."));
        if (!encoder.matches(password, user.getPasswordHash())) {
            throw BusinessException.badRequest("비밀번호가 올바르지 않습니다.");
        }
        if (contracts.existsByStatusForUser(ContractStatus.IN_PROGRESS, userId)) {
            throw BusinessException.conflict("진행 중인 계약이 있어 탈퇴할 수 없습니다. 계약을 끝낸 뒤 다시 시도해 주세요.");
        }
        if (orders.existsByProduct_Seller_IdAndStatus(userId, OrderStatus.PAID)) {
            throw BusinessException.conflict("구매 확정 전인 판매 주문이 있어 탈퇴할 수 없습니다. 구매 확정 후 다시 시도해 주세요.");
        }

        products.findBySellerIdAndStatusIn(userId, List.of(ProductStatus.PUBLISHED, ProductStatus.IN_REVIEW))
                .forEach(Product::hideForWithdrawal);
        contracts.findByStatusInForUser(List.of(ContractStatus.DRAFT, ContractStatus.PENDING_PAYMENT), userId)
                .forEach(Contract::cancel);
        requests.findByClientIdAndStatus(userId, RequestStatus.OPEN).forEach(OutsourcingRequest::close);
        sellers.findByUserId(userId).ifPresent(SellerProfile::stopOutsourcing);
        user.withdraw(LocalDateTime.now(clock));
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/service/AccountService.java`**

```java
package kr.ac.mjc.codemarket.user.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.security.SessionTerminator;
import kr.ac.mjc.codemarket.user.dto.AuthRequests.JoinRequest;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final UserRepository users;
    private final EmailTokenService emailTokens;
    private final SessionTerminator sessions;
    private final PasswordEncoder encoder;
    private final AppProperties properties;
    private final Clock clock;

    public AccountService(UserRepository users, EmailTokenService emailTokens, SessionTerminator sessions,
            PasswordEncoder encoder, AppProperties properties, Clock clock) {
        this.users = users;
        this.emailTokens = emailTokens;
        this.sessions = sessions;
        this.encoder = encoder;
        this.properties = properties;
        this.clock = clock;
    }

    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    /** verifiedEmail은 세션에 저장된 인증 완료 이메일이다. 인증을 쓰지 않거나 없으면 null이다. */
    @Transactional
    public void join(JoinRequest request, String verifiedEmail) {
        String email = normalizeEmail(request.email());
        boolean verified = email.equals(verifiedEmail);
        if (properties.auth().emailVerificationRequired() && !verified) {
            throw BusinessException.forbidden("이메일 인증을 먼저 완료해 주세요.");
        }
        PasswordPolicy.validate(request.password());
        if (users.existsByEmail(email)) {
            throw BusinessException.conflict("이미 가입된 이메일입니다.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        users.save(User.register(email, encoder.encode(request.password()), request.nickname().trim(), now,
                request.marketingAgreed(), verified ? now : null));
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        PasswordPolicy.validate(newPassword);
        String email = emailTokens.consumePasswordReset(token);
        User user = users.findByEmail(email)
                .orElseThrow(() -> BusinessException.badRequest("링크가 만료되었거나 올바르지 않습니다. 비밀번호 찾기를 다시 진행해 주세요."));
        user.changePassword(encoder.encode(newPassword));
        sessions.expireSessions(user.getId(), null);
    }

    /** 현재 세션은 유지하고 다른 기기의 세션을 끊는다. */
    @Transactional
    public void changePassword(long userId, String currentPassword, String newPassword, String currentSessionId) {
        User user = users.findById(userId).orElseThrow(() -> BusinessException.notFound("회원을 찾을 수 없습니다."));
        if (!encoder.matches(currentPassword, user.getPasswordHash())) {
            throw BusinessException.badRequest("현재 비밀번호가 올바르지 않습니다.");
        }
        PasswordPolicy.validate(newPassword);
        user.changePassword(encoder.encode(newPassword));
        sessions.expireSessions(userId, currentSessionId);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/controller/MeApiController.java`**

```java
package kr.ac.mjc.codemarket.user.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.PrincipalRefresher;
import kr.ac.mjc.codemarket.common.security.SessionTerminator;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.user.dto.MeRequests.ChangePasswordRequest;
import kr.ac.mjc.codemarket.user.dto.MeRequests.ProfileRequest;
import kr.ac.mjc.codemarket.user.dto.MeRequests.SellerProfileRequest;
import kr.ac.mjc.codemarket.user.dto.MeRequests.WithdrawRequest;
import kr.ac.mjc.codemarket.user.service.AccountService;
import kr.ac.mjc.codemarket.user.service.ProfileService;
import kr.ac.mjc.codemarket.user.service.WithdrawalService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
public class MeApiController {

    private final ProfileService profiles;
    private final AccountService accounts;
    private final WithdrawalService withdrawals;
    private final PrincipalRefresher principalRefresher;
    private final SessionTerminator sessions;

    public MeApiController(ProfileService profiles, AccountService accounts, WithdrawalService withdrawals,
            PrincipalRefresher principalRefresher, SessionTerminator sessions) {
        this.profiles = profiles;
        this.accounts = accounts;
        this.withdrawals = withdrawals;
        this.principalRefresher = principalRefresher;
        this.sessions = sessions;
    }

    @PatchMapping("/profile")
    public ApiResponse<Void> updateProfile(@Valid @RequestBody ProfileRequest request, @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest http, HttpServletResponse response) {
        profiles.updateProfile(principal.getId(), request);
        principalRefresher.refresh(http, response, principal.getEmail());
        return ApiResponse.ok();
    }

    @PatchMapping("/password")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request, @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest http) {
        accounts.changePassword(principal.getId(), request.currentPassword(), request.newPassword(), http.getSession().getId());
        return ApiResponse.ok();
    }

    @PostMapping("/seller-profile")
    public ApiResponse<Void> registerSeller(@Valid @RequestBody SellerProfileRequest request, @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest http, HttpServletResponse response) {
        profiles.registerSeller(principal.getId(), request);
        principalRefresher.refresh(http, response, principal.getEmail());
        return ApiResponse.ok();
    }

    @PatchMapping("/seller-profile")
    public ApiResponse<Void> updateSeller(@Valid @RequestBody SellerProfileRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        profiles.updateSeller(principal.getId(), request);
        return ApiResponse.ok();
    }

    @DeleteMapping
    public ApiResponse<Void> withdraw(@Valid @RequestBody WithdrawRequest request, @AuthenticationPrincipal UserPrincipal principal,
            Authentication authentication, HttpServletRequest http, HttpServletResponse response) {
        withdrawals.withdraw(principal.getId(), request.password());
        sessions.expireSessions(principal.getId(), null);
        new SecurityContextLogoutHandler().logout(http, response, authentication);
        return ApiResponse.ok();
    }
}
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*MeApiTest' --tests '*WithdrawalTest'`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 5: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 내 정보 API, 판매자 등록, 회원 탈퇴 추가"
```

---

### Task 10: 샘플 데이터와 Docker 전체 실행

**Files:**
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/dev/DevDataLoader.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/common/dev/DevDataLoaderTest.java`

**Interfaces:**
- Consumes: Task 3~8의 엔티티와 Repository, `FileStorage`, `LicenseKeyGenerator`, `PasswordEncoder`, `JsonMapper`, `Clock`
- Produces: `dev` 프로필의 샘플 데이터. 계정: `minjun@example.com`(구매자), `jihun@example.com`, `seoyeon@example.com`, `haeun@example.com`(판매자), `admin@example.com`(관리자). 비밀번호는 모두 `DevDataLoader.SAMPLE_PASSWORD` = `password12`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/common/dev/DevDataLoaderTest.java`**

```java
package kr.ac.mjc.codemarket.common.dev;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import kr.ac.mjc.codemarket.ai.repository.AiEstimateRepository;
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
    void otherSamplesExist() {
        assertThat(issues.count()).isEqualTo(2);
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
Expected: FAIL. `DevDataLoader`를 찾을 수 없다는 컴파일 오류.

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
        ProductVersion excelVersion = version(excelBot, jihun, "2.3.1", "매크로 실행 오류를 고쳤습니다.");

        Product shop = product(seoyeon, ProductType.SOURCE, ProductCategory.WEB_TEMPLATE, "Next.js 쇼핑몰 스타터",
                "결제 연동까지 끝낸 쇼핑몰 템플릿", "상품, 장바구니, 결제가 연결된 쇼핑몰 소스코드입니다.", List.of("Next.js", "TypeScript"), now);
        shop.updateRating(new BigDecimal("4.6"), 128);
        LicenseTier shopPersonal = tier(shop, LicenseTierType.PERSONAL, 89_000, null);
        tier(shop, LicenseTierType.COMMERCIAL, 190_000, null);
        tier(shop, LicenseTierType.EXTENDED, 390_000, null);
        shop.updateMinPrice(89_000);
        version(shop, seoyeon, "1.0.0", "첫 공개 버전입니다.");

        Product discordBot = product(haeun, ProductType.SOURCE, ProductCategory.AI_DATA, "디스코드 운영 봇",
                "Python으로 만든 서버 운영 봇", "입장 안내, 경고, 로그를 자동으로 처리합니다.", List.of("Python"), now);
        discordBot.updateRating(new BigDecimal("4.9"), 204);
        tier(discordBot, LicenseTierType.PERSONAL, 19_000, null);
        tier(discordBot, LicenseTierType.COMMERCIAL, 49_000, null);
        discordBot.updateMinPrice(19_000);
        version(discordBot, haeun, "0.9.2", "경고 명령을 추가했습니다.");

        Product pos = new Product(jihun, ProductType.EXECUTABLE, ProductCategory.UTILITY, "소상공인 POS",
                "재고까지 함께 관리하는 POS", "매출과 재고를 한 화면에서 관리합니다.");
        pos.updateMinPrice(49_000);
        pos.submit(false, now);
        products.save(pos);
        tier(pos, LicenseTierType.KEY, 49_000, 1);
        version(pos, jihun, "1.0.0", "심사 요청 버전입니다.");

        purchase(minjun, excelBot, excelOne, now, false);
        purchase(minjun, shop, shopPersonal, now, true);

        Issue bug = issues.save(new Issue(excelBot, minjun, IssueType.BUG, "암호가 걸린 파일에서 매크로가 멈춥니다",
                "암호가 걸린 xlsx 파일을 열면 진행률이 40%에서 멈춥니다.", "Windows 11", excelVersion));
        bug.acknowledge();
        bug.startProgress();
        bug.recordSellerReply(now);
        issueComments.save(new IssueComment(bug, jihun, IssueCommentKind.COMMENT, "재현했습니다. 다음 버전에서 고치겠습니다."));
        issueComments.save(new IssueComment(bug, jihun, IssueCommentKind.STATUS_CHANGE, "상태를 진행 중으로 바꿨습니다."));
        issues.save(new Issue(excelBot, minjun, IssueType.QUESTION, "맥에서도 쓸 수 있나요?", "맥 버전 계획이 있는지 궁금합니다.", null, null));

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

    private ProductVersion version(Product product, User seller, String version, String changelog) {
        byte[] content = "개발용 샘플 파일입니다.".getBytes(StandardCharsets.UTF_8);
        String key = storage.save(new ByteArrayInputStream(content));
        StoredFile file = files.save(new StoredFile(seller, product.getTitle() + "-" + version + ".zip", key, content.length,
                "application/octet-stream", false));
        return versions.save(new ProductVersion(product, version, changelog, file));
    }

    private void purchase(User buyer, Product product, LicenseTier tier, LocalDateTime now, boolean confirmed) {
        Order order = orders.save(new Order(buyer, product, tier));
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

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*DevDataLoaderTest'`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 5: 전체 테스트를 실행한다**

Run: `cd codemarket && ./gradlew test`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 6: Docker로 전체를 실행해 확인한다**

```bash
docker compose up --build -d
until curl -s -o /dev/null http://localhost:8080/login; do sleep 2; done
curl -s -o /dev/null -w "home %{http_code}\n" http://localhost:8080/
curl -s -o /dev/null -w "me %{http_code} -> %{redirect_url}\n" http://localhost:8080/me
curl -s -o /dev/null -w "api %{http_code}\n" http://localhost:8080/api/me

J=$(mktemp)
TOKEN=$(curl -s -c "$J" http://localhost:8080/login | grep -o 'name="_csrf" value="[^"]*"' | sed 's/.*value="//;s/"//')
curl -s -b "$J" -c "$J" -o /dev/null -w "login %{http_code} -> %{redirect_url}\n" \
  --data-urlencode "_csrf=$TOKEN" --data-urlencode "email=minjun@example.com" --data-urlencode "password=password12" \
  http://localhost:8080/login
curl -s -b "$J" http://localhost:8080/ | grep -c "김민준"
rm -f "$J"
docker compose logs app | grep -c "개발용 샘플 데이터"
```

Expected:

- `home 200`
- `me 302 -> http://localhost:8080/login`
- `api 401`
- `login 302 -> http://localhost:8080/`
- `김민준`이 찍힌 줄 수가 1 이상
- 샘플 데이터 로그 1

- [ ] **Step 7: 커밋한다**

```bash
git add codemarket
git commit -m "feat: dev 프로필 샘플 데이터 추가"
```

---

### Task 11: 팀원 작업 안내서와 기반 단계 마감

**Files:**
- Create: `docs/team/README.md`, `docs/team/member-1-review.md`, `docs/team/member-2-seller.md`, `docs/team/member-3-admin.md`
- Modify: `CLAUDE.md` (팀원 이름과 브랜치가 정해졌을 때만)

**Interfaces:**
- Consumes: Task 4의 fragment와 `api.js`, Task 7의 `ProductService`, `OrderQueryService`, Task 3과 5의 테스트 지원 코드, Task 10의 샘플 계정
- Produces: 팀원이 코드베이스를 몰라도 시작할 수 있는 안내서

- [ ] **Step 1: 안내서를 작성한다**

**`docs/team/README.md`**

```markdown
# 팀원 공통 안내

전체 규칙은 저장소 루트의 `CLAUDE.md`, 기능 규칙은 `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md`를 따른다. 화면은 `docs/screen-flow.html`과 `design/*.html`을 본다.

## 준비

1. Docker Desktop과 JDK 21을 설치한다. IntelliJ를 쓰면 프로젝트 JDK를 21로 고른다.
2. 저장소를 받고 프로젝트 리드가 알려 준 브랜치로 이동한다.
3. `docker compose up -d db`로 DB를 띄운다.
4. `codemarket` 폴더에서 `./gradlew bootRun --args='--spring.profiles.active=dev'`로 실행하고 http://localhost:8080 을 연다.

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
- 핵심 테이블은 읽기만 한다. Repository에 `@Query`로 SELECT만 쓰고, 서비스에 `@Transactional(readOnly = true)`를 붙인다.
- 상태 변경은 프로젝트 리드가 제공한 메서드로만 한다.
- 엔티티를 템플릿이나 API에 직접 넘기지 않고 record DTO로 바꾼다. `open-in-view`가 꺼져 있어 트랜잭션 밖에서 연관 엔티티를 읽으면 오류가 난다.
- 비밀번호, 키, 토큰을 코드에 쓰지 않는다.
- `main`에 직접 올리지 않는다. PR을 만들면 테스트가 자동으로 돌고, 프로젝트 리드가 승인한다.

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
    <footer th:replace="~{layout/fragments :: footer}"></footer>

브라우저에서는 `api.js`를 쓴다. CSRF 토큰과 오류 표시를 자동으로 처리한다.

    const data = await api.post("/api/samples", { name: "이름" });

## 테스트

`IntegrationTestBase`를 상속하면 실제 MySQL과 보안 필터로 시험한다. 테스트마다 DB를 비운다. 자기 부분에 정상 동작 1개, 권한 1개 이상을 쓴다.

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
```

**`docs/team/member-1-review.md`**

```markdown
# 팀원 1: 리뷰, 정책 안내, 오류 페이지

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
| `GET /api/sellers/{id}/reviews` | 공개 |
| `POST /api/products/{id}/reviews` | 구매자, 상품당 1개 |
| `PATCH /api/reviews/{id}`, `DELETE /api/reviews/{id}` | 작성자 |
| `POST /api/reviews/{id}/reply` | 해당 상품의 판매자, 1개 |

쓸 수 있는 메서드:

- `OrderQueryService.hasPurchased(userId, productId)`: 구매자 확인. false면 `forbidden`.
- `ProductService.updateRating(productId, average, count)`: 리뷰를 쓰거나 고치거나 지운 뒤 평균과 개수를 계산해 호출한다.
- `Product.isOwnedBy(userId)`: 판매자 확인.

화면은 `static/js/review.js`가 채운다. 프로젝트 리드가 M02와 O01에 `<div id="reviews" data-product-id="1"></div>` 또는 `data-seller-id="1"`과 스크립트 태그를 넣는다. 파일이 없어도 페이지는 깨지지 않아야 한다. 시안은 `design/product.html`의 리뷰 탭이다. 사용자 입력은 `textContent`로 넣는다. `innerHTML`에 그대로 넣지 않는다.

샘플 리뷰가 필요하면 `dev` 프로필에서만 도는 자기 `ApplicationRunner`를 `review/` 안에 만든다.

## 2. 정책 안내

`GET /policies/{name}`에서 `terms`, `privacy`, `refund`, `safe-trade` 네 페이지를 보여 준다. 다른 이름은 `notFound`다. 내용은 스펙 3장, 6장을 바탕으로 쓰고 맨 위에 "수업 과제용 초안입니다"를 표시한다.

## 3. 오류 페이지

`templates/error/403.html`, `404.html`, `500.html`을 만든다. 무엇이 잘못됐는지와 어디로 갈 수 있는지만 쓰고, 내부 정보는 보여 주지 않는다. 공통 레이아웃의 `head`, `gnb`, `footer`를 쓴다.

## 테스트

- 구매자는 리뷰를 쓸 수 있고 평점이 갱신된다.
- 구매하지 않은 회원은 403, 같은 상품에 두 번 쓰면 409, 비회원의 쓰기는 401이다.
- 다른 사람의 리뷰를 고치면 403, 판매자가 아니면 답글을 쓸 수 없다.
- `/policies/terms`는 200, `/policies/unknown`은 404다.
```

**`docs/team/member-2-seller.md`**

```markdown
# 팀원 2: 판매자 대시보드, 정산 조회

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
- 원천징수는 개인 판매자만 `(매출 - 수수료) × 3.3%`를 원 미만 버림으로 계산한다. `Money.floor`를 쓴다. 사업자는 0원이다.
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

시안의 ₩26,303과 ₩773,697은 계산이 어긋난 값이니 따라 하지 않는다.

## 2. 정산 화면 (`GET /seller/settlements`, P03)

요약(정산 예정, 이번 달 지급, 누적 지급), 규칙 안내, 주별 표. 시안의 분쟁 보류 타일과 정산 계좌는 뺀다.

## 3. 대시보드 (`GET /seller`, P01)

- 요약: 이번 달 매출(`PAID`, `CONFIRMED` 주문의 `paidAt` 기준 + 승인 마일스톤), 정산 예정액, 진행 중 외주 수, 미응답 이슈 수(`firstSellerReplyAt`이 null인 `OPEN` 이슈).
- 최근 6개월 매출 막대그래프. `style.css`의 `.bar-chart`를 쓴다.
- 받은 외주 요청(`#requests`, 링크 `/chat/{roomId}`), 이슈함(`#issues`, 링크 `/products/{id}/issues/{issueId}`), 최근 주문, 상품 상태(링크 `/seller/products/{id}/edit`).
- 집계는 GROUP BY 쿼리로 한다. 목록을 모두 읽어 자바에서 더하지 않는다.

## 테스트

- 위 표의 값을 `SettlementCalculatorTest`로 시험한다.
- 일반 회원의 `/seller`는 403이다.
- 판매자 A의 화면에 판매자 B의 주문이 나오지 않는다.
```

**`docs/team/member-3-admin.md`**

```markdown
# 팀원 3: 관리자, 제작자 목록

폴더는 `admin/`, `creator/`, 템플릿은 `templates/admin/`, `templates/creator/`를 쓴다. 먼저 `docs/team/README.md`를 읽는다. 스펙 7.10장이 기준이다. 시안은 `design/admin.html`과 `design/index.html`의 제작자 카드다. 테이블을 만들지 않는다.

`/admin/**`와 `/api/admin/**`는 이미 관리자만 들어올 수 있다. 시험은 admin@example.com으로 한다.

## 1. 관리자 (`GET /admin`, X01)

시안의 분쟁, 신고, 정산, 설정 탭은 뺀다. 요약, 상품 심사, 회원 탭만 만든다.

- **요약:** 심사 대기 상품 수, 전체 회원 수, 이번 주 주문 수.
- **상품 심사:** `status = IN_REVIEW` 상품 목록(상품, 판매자, 유형, 요청 시각). 상품 보기 링크는 `/products/{id}`다.
  - `POST /api/admin/products/{id}/approve`: `ProductService.approve(id)`를 호출한다.
  - `POST /api/admin/products/{id}/reject`: 본문 `{ "reason": "사유" }`로 `ProductService.reject(id, reason)`을 호출한다.
  - 승인과 반려 규칙, 판매자 알림은 이 메서드가 처리한다. 상태를 직접 바꾸지 않는다.
- **회원:** 닉네임, 이메일, 역할, 상태, 가입일. 조회 전용이다. 이메일은 `k***@example.com`처럼 앞 글자만 보이게 가린다. 탈퇴 회원은 이메일이 null이니 빈칸으로 둔다. 페이지당 20개로 나눈다.

## 2. 제작자 목록 (`GET /creators`, O05)

누구나 볼 수 있다. 판매자 카드(닉네임, headline, 기술 스택, 외주 가능 여부)를 보여 주고, 카드를 누르면 `/creators/{userId}`로 간다. 프로필 페이지는 프로젝트 리드가 만든다.

- `SellerProfile`과 `User`를 조인하고, `User.status = ACTIVE`만 보여 준다.
- 파라미터: `q`(닉네임, headline 검색), `tech`(기술 스택), `available=true`(외주 가능만). 페이지당 12개다.
- 결과가 없으면 "조건에 맞는 제작자가 없습니다"를 보여 준다.
- 평점은 판매자 상품의 `ratingAvg`, `ratingCount`로 가중 평균해 보여 준다. `review` 테이블을 읽지 않는다.

## 테스트

- 관리자가 승인하면 상품이 `PUBLISHED`가 되고, 반려 사유가 비면 400이다.
- 일반 회원의 `/admin`은 403, `/api/admin/products/1/approve`는 403이다.
- 회원 목록에 전체 이메일이 나오지 않는다.
- `/creators`는 비회원도 열 수 있고, 탈퇴한 판매자는 나오지 않는다.
```

- [ ] **Step 2: 안내서의 이름이 코드와 맞는지 확인한다**

```bash
cd /c/MyCode/webStudyProject
for name in "void approve(long" "void reject(long" "void updateRating(long" "boolean hasPurchased(long" "class IntegrationTestBase" "fragment=\"sellerNav" ; do
  grep -rq "$name" codemarket/src && echo "OK  $name" || echo "MISSING  $name"
done
```

Expected: 모든 줄이 `OK`로 시작한다.

- [ ] **Step 3: 전체 테스트를 실행하고 커밋한다**

```bash
cd codemarket && ./gradlew test && cd ..
git add docs/team
git commit -m "docs: 팀원 작업 안내서 추가"
```

Expected: `BUILD SUCCESSFUL`

- [ ] **Step 4: GitHub 저장소를 연결한다 (사용자 확인 필요)**

원격 저장소를 만드는 일은 외부에 공개되는 작업이다. 저장소 이름과 공개 범위를 사용자에게 물어본 뒤 진행한다. 비공개면 요금제에 따라 `main` 보호 규칙을 쓸 수 없으니, 그 경우 팀 규칙으로 지킨다.

```bash
gh repo create <사용자가 정한 이름> --private --source . --remote origin --push
```

Expected: `main`이 올라가고 Actions의 `CI`가 통과한다. 로컬에서는 CI를 실행해 보지 않았으므로 이 단계에서 처음 확인한다.

- [ ] **Step 5: 팀원 정보가 오면 `CLAUDE.md`를 갱신한다**

사용자가 팀원 이름과 브랜치를 알려 주면 `CLAUDE.md`의 "팀 역할" 표에서 `미정`을 바꾸고 안내 문구를 지운 뒤 커밋한다. 그때까지는 `미정`으로 둔다.

- [ ] **Step 6: 다음 계획을 작성한다**

기반 단계가 끝나면 날짜를 기다리지 않고 로드맵의 2번(마켓·구매) 계획을 실제 코드 기준으로 작성한다.
