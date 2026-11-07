# Codemarket 외주 단계 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 외주 흐름을 끝까지 만든다. 제작자 지정 요청(O02 요청서, AI 견적 미리 채우기) → 채팅(O03, 3초 폴링, 결제 전 연락처 가림, 파일) → 견적과 계약서 → 계약 동의·모의 결제(O04) → 마일스톤 납품·수정·승인과 7일 자동 승인 → 계약 완료. 그리고 🔔 알림 목록과 상단 메뉴의 안 읽은 표시, 내 정보(U01)의 내 외주 탭, 상품 상세(M02)와 제작자 프로필(O01)의 "문의하기"·"외주 요청", 외주 게시판(O02)·공개 요청 상세·제안을 만든다.

**Architecture:** 외주 코드는 `outsourcing` 패키지에 둔다. 누가 볼 수 있는지는 `ChatAccess`(대화 당사자), `ContractAccess`(계약 당사자), `OutsourcingTargets`(요청을 받을 수 있는 제작자) 한곳씩에서 정하고, 남의 것은 404로 숨긴다. 채팅방에 남는 모든 기록(메시지, 견적·계약·납품 카드, 시스템 메시지)은 `ChatLog` 하나를 거친다. 상태를 바꾸는 서비스는 부모 행(문의 방은 의뢰인 회원 행, 견적은 방 행, 계약과 마일스톤은 계약 행, 제안 고르기와 마감은 요청 행)을 잠그는 조회로 시작하고 READ COMMITTED로 실행한다. 계약 결제는 상품 결제와 같은 규칙(`PaymentCompensation`)을 쓴다. 화면은 Thymeleaf로 그리고, 채팅 메시지만 `chat.js`가 API로 가져와 `textContent`로 그린다.

**Tech Stack:** Java 21, Gradle 9.7.1, Spring Boot 4.1.1(Web MVC, Thymeleaf, Data JPA, Security, Validation), Jackson 3, commonmark, JUnit 6, MySQL 8.0. 새 라이브러리는 없다.

**Spec:** `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` (5.2 외주 테이블, 5.3, 6.4, 7.4 외주 연결, 7.5, 7.6, 7.7, 8, 10, 11, 12, 13.1, 14, 15장). 이전 단계 계획: `docs/superpowers/plans/2026-11-07-codemarket-ai.md`

**검증:** 이 계획의 코드는 2026-11-08에 `feat/ai` 0f8b435를 `git archive`로 복사한 임시 폴더에서, Task마다 이 문서의 브리프를 `task-brief`로 뽑아 Step 1과 Step 3의 파일 블록을 `apply-step.py`로 그대로 적용하는 방식으로 확인했다(MySQL 8.0 컨테이너, 별도 DB). 작성 중에 기준을 ff3f231에서 0f8b435(4단계 수정)로 옮겨 처음부터 다시 확인했다. 모든 Task에서 Step 2는 적힌 대로 실패했고 Step 4는 통과했으며, 전체 테스트는 519개에서 Task마다 늘어 631개가 되었다. 동시성 테스트(문의 방, 결제 두 번, 결제와 탈퇴, 견적 수락과 교체, 수동·자동 승인, 제안 고르기)는 따로 여러 번 돌려도 통과했다. 마지막에 저장한 이 문서에서 모든 Task를 새 복사본에 다시 뽑아 적용하고 문서 수정을 적용해, 확인한 트리와 같음을 diff로 확인했다. `dev` 프로필로 앱을 키 없이 띄워 브라우저(계정마다 따로 세션)로 "단계를 마친 뒤 점검"을 따라갔다: 김민준의 상단 💬 점과 🔔 2, 이서연 프로필의 "외주 요청" → 요청서 → 채팅방, 요청서 카드와 메시지의 연락처 `***`, 이서연이 알림을 눌러 방을 열면 수가 사라짐, 3초 폴링으로 상대 메시지와 견적 카드가 옴, 두 단계 견적(총액이 단계 합) → 수락 → 계약서 → 양측 동의 → "테스트 결제입니다" 확인 창 → 결제(진행 중, 보관 중 ₩3,000,000), 결제 뒤에는 전화번호가 가려지지 않음, 설명·링크·파일 납품(채팅 납품 카드, 파일 받기 200 attachment), 수정 요청 → 수정 시작 → 다시 납품 → 확인 체크 전에는 막힌 승인 버튼 → 승인, 2단계 납품·승인 → 완료(보관 중 ₩0), 이서연의 알림 7개와 "모두 읽음", 김민준의 `/me#outsourcing`, 박지훈의 게시판 → 제안(메일 주소 `***`) → 김민준의 "선택" → 박지훈과의 채팅방, M02 "판매자에게 문의하기"가 같은 문의 방을 다시 여는 것, 남의 계약·방·지정 요청·파일의 404와 비회원의 로그인 이동. 메시지 40개를 더한 방에서 넓은 화면과 390px 모두 입력 칸이 화면 안에 있었고, 390px에서 채팅, 계약, 게시판(목록이 조건보다 위), 요청 상세, 요청서, 내 정보, 알림, 제작자 프로필, 상품 상세에 가로 스크롤이 없었으며, 콘솔 오류는 팀원 1의 `/js/review.js` 404뿐이었다. Claude API는 부르지 않았다(키 없음). GitHub Actions는 아직 돌려 보지 않았다.

**브랜치:** `feat/ai`(0f8b435) 위에 `feat/outsourcing`을 만들어 작업한다. Task 1을 시작하기 전에 `git checkout -b feat/outsourcing`.

## 이 단계에서 정한 것

| 주제 | 결정 | 이유 |
|---|---|---|
| 작업 순서(스펙 13.1) | Task 1~6이 제작자 지정 외주(프로필 → 요청 → 채팅 → 견적 → 계약 → 마일스톤)를 끝까지 만든다. Task 7은 알림 목록, 상단 표시, 내 외주 탭, Task 8은 공개 게시판과 제안, Task 9는 샘플 데이터와 스펙이다 | 13.1의 "공개 요청과 제안을 빼고 제작자 지정 외주만"을 고르면 Task 8을 빼고 입구 몇 곳만 닫는다(아래 "범위를 줄일 때") |
| 연락처 가림 | `ContactMasker` 한곳에서 휴대전화(+82 포함, 구분자 -·.·공백·없음), 지역번호·070·050·1588 번호, 이메일, 계좌번호(하이픈 묶음 10~16자리 또는 숫자 10~16자리), 메신저 초대 링크(open.kakao.com, t.me, discord.gg 등), 메신저 ID를 `***`로 바꾼다. 메신저 이름 뒤 낱말은 숫자·기호(@ . _ # -)가 있거나 "아이디"·"ID"·":"가 붙었을 때만 ID로 본다. 영어 "line"은 메신저 이름으로 보지 않는다 | 원문을 저장하지 않으므로(스펙 7.5) 잘못 가리면 되돌릴 수 없다. "카카오 API", "line 300", 날짜, 금액, 버전은 그대로 둔다 |
| 가림 범위 | 결제가 끝난 계약(`IN_PROGRESS`, `COMPLETED`)이 없는 방의 채팅 글, 요청 제목·본문(공개 게시판에도 보인다), 제안 메시지, 견적의 글(납품물, 단계 이름·설명)을 가린다. 파일 이름은 가리지 않는다 | 스펙은 채팅만 말하지만, 요청·제안·견적도 계약 전에 오가는 글이라 빠지면 그리로 우회한다. 파일은 내용을 가릴 수 없어 이름만 가려도 의미가 없다(15장에 적는다) |
| 지정 요청 대상 | 판매자이고 활동 중이며 외주 받기를 켠 사람만. 판매자가 아니거나 탈퇴했으면 404, 외주를 받지 않으면 409, 본인이면 403. 요청서 화면과 API가 같은 규칙(`OutsourcingTargets.receivable`)을 쓴다. 지정 요청을 받으면 `REQUEST_RECEIVED` 알림이 간다 | 스펙 6.4. 요청은 제작자가 반드시 알아야 하는 일이라 알림 대상에 더한다 |
| 요청서 | `/outsourcing/new` 한 화면. `sellerId`가 있으면 지정 요청, 없으면 공개 요청이다(시안의 "요청 방식" 라디오 대신 주소로 정한다). 제목(100자), 요구사항(5,000자), 플랫폼(웹·모바일 앱·PC·기타 중 하나, 필수), 예산 최소~최대(선택, 1,000원~10억 원), 희망 마감일(선택, 오늘부터). 첨부, 임시 저장, 직거래 금지 동의 체크박스는 뺀다 | 첨부는 스펙 1장의 제외 항목이다. 동의는 저장할 곳이 없고 가림이 실제로 막는다. `outsourcing_request.platform`이 NOT NULL이라 "잘 모르겠어요"는 없다 |
| AI 견적 미리 채우기 | `estimateId`가 있으면 `AiEstimateQueryService.prefill`로 설명, 플랫폼, 금액 범위를 채우고 "견적 다시 보기"(`/ai/estimate?result={id}`)를 건다. 요청을 만들 때 같은 규칙으로 다시 확인하고 `ai_estimate_id`에 붙인다. 읽을 수 없는 견적이면 404 | 스펙 7.4 외주 연결. 읽기 규칙은 AI 패키지의 한곳(4단계 수정 뒤: 본인 것이거나 이 세션에서 비회원일 때 만든 것)을 그대로 쓴다 |
| 문의 방 | `POST /api/chat/rooms {sellerId, productId}`. 같은 의뢰인과 판매자 사이의 요청 없는 방은 하나만 두고 다시 쓴다. 의뢰인의 회원 행을 잠그고(`UserRepository.findWithLockById`) READ COMMITTED에서 찾은 뒤 없으면 만든다. 공개된 그 판매자 상품에서 눌렀으면 "'상품명' 상품 문의로 대화를 시작했습니다."를 남긴다. 외주 받기를 껐어도 문의는 받는다 | 1단계에서 넘어온 항목. `request_id`가 null이라 유일 키로 막을 수 없고 테이블은 동결이다. 숨긴 상품의 이름은 남기지 않는다 |
| 채팅 그리기 | `chat.js`가 `GET /api/chat/rooms/{id}/messages?after=`로 가져와 그린다(처음에는 최근 300개). 3초마다 새 메시지를 가져오고, 견적·계약·납품·시스템 메시지가 오면 카드의 지금 상태를 보이도록 대화 전체를 다시 그린다. 탭이 보이지 않으면 가져오지 않는다. Enter로 보내고 Shift+Enter로 줄을 바꾸며, 한글 조합 중의 Enter는 보내지 않는다 | 스펙 7.5, 8.4(채팅 폴링은 fetch). 한 가지 그리기 경로로 처음 화면과 폴링을 같이 처리한다 |
| 안 읽은 표시 | `chat_room`의 마지막 읽은 메시지 뒤에 상대나 시스템이 남긴 메시지 수. 자기가 보낸 메시지와 자기가 한 일의 시스템 메시지는 `ChatLog`가 읽은 것으로 남긴다. 읽은 위치와 마지막 메시지 시각은 엔티티 대신 칸마다 UPDATE 한 줄로 바꾼다(앞으로만 움직인다) | `ChatRoom`에 `@Version`이 없어, 두 사람이 동시에 보내고 읽으면 엔티티 저장이 서로의 칸을 덮어쓴다 |
| 파일 | 채팅(`CHAT`)과 납품(`DELIVERY`) 파일은 먼저 `POST /api/files`로 올리고 id를 보낸다. 본인이 올린 비공개 파일만 받는다. `GET /api/files/{id}/download`는 올린 사람, 그 파일이 오간 방의 당사자, 그 파일을 납품받은 계약의 당사자만 받고(관리자도 아님) 나머지는 404다. 응답은 2단계의 `FileResponses.attachment`다 | 스펙 8.2, 10장. `stored_file`에 용도 칸이 없어 소유자와 공개 여부로 확인한다(1단계 T6 메모) |
| 견적 | 그 방의 제작자만 보낸다. 마일스톤 1~10개, 합이 총액(1,000원~10억 원), 기한은 오늘부터, 수정 횟수 0~10. 새 견적을 보내면 검토 중(`SENT`) 견적은 `SUPERSEDED`. 수락하면 계약서(`DRAFT`), 거절하면 시스템 메시지. 한 방에는 끝나지 않은 계약(`DRAFT`, `PENDING_PAYMENT`, `IN_PROGRESS`)을 하나만 두고, 그동안은 새 견적을 보내거나 수락할 수 없다. 보내기·수락·거절은 방 행을 잠그고 READ COMMITTED로 실행한다 | 1단계에서 넘어온 항목(`Contract.fromQuote`는 견적 상태와 제작자를 확인하지 않는다): 서비스가 `SENT`인지와 견적의 제작자가 방의 제작자인지 확인한다. 잠금 전에 읽은 스냅샷으로 이미 바뀐 견적을 수락하지 않게 한다 |
| 계약서 | `resources/contract/terms.md`의 `{{...}}`를 한 번에 채워 `terms_snapshot`에 저장한다(사용자 값 안의 `{{...}}`는 다시 바뀌지 않는다). 계약명은 요청 제목, 요청 없는 방이면 "{제작자}님과의 외주". O04는 요약(금액, 기간, 수정 횟수, 납품물, 지식재산권, 하자 보수, 수수료)과 전문(`MarkdownRenderer`, 펼치기)을 보인다 | 스펙 7.5. `quote`에 제목 칸이 없고 테이블은 동결이다. 약관 파일이 바뀌어도 맺은 계약은 그대로다 |
| 계약 동의·결제·취소 | 한 사람은 한 번만 동의한다(`Contract.agree`에 막음). 양측이 동의하면 결제 대기, 의뢰인이 O04 확인 창에서 결제하면 진행 중. 결제는 `OrderService.pay`와 같은 규칙이다: 바깥 트랜잭션에 합류하지 않음(READ COMMITTED 검사), 계약 행 잠금, 승인 뒤 롤백이면 승인 취소. 수수료율은 결제 시점의 `app.fee.outsourcing`. 요청은 조건부 UPDATE로 `OPEN`일 때만 `MATCHED`. 결제 전에는 어느 쪽이든 취소한다 | 1단계에서 넘어온 항목. 승인 취소 코드는 `common/payment/PaymentCompensation`으로 옮겨 상품 결제와 같이 쓴다. 판매자 탈퇴는 결제 전 계약을 취소하므로, 결제와 겹치면 계약 행 잠금과 `@Version`으로 둘 중 하나만 성공한다(테스트로 확인) |
| 마일스톤 | 납품(제작자): 설명·링크(http·https만)·파일 중 하나. 수정 요청(의뢰인): 사유 필수, 마지막 납품에 남긴다. 수정 시작(제작자). 승인(의뢰인): 다음 단계 시작, 마지막이면 계약 완료. 계약 행을 잠그고 READ COMMITTED로 실행하며, 마일스톤은 잠근 뒤에 읽는다 | 스펙 7.5. 링크는 채팅 카드와 O04에 `href`로 들어가므로 `javascript:`를 막는다 |
| 자동 승인 | `MilestoneAutoApproveScheduler`가 매시 정각(`OrderConfirmScheduler`와 같은 방식, 테스트에서는 꺼짐)에 납품 후 7일이 지난 `DELIVERED` 마일스톤을 한 건씩 따로 트랜잭션으로 승인한다(`auto_approved = true`, 승인 시각은 납품 후 7일째). 의뢰인과 제작자 모두에게 알린다. O04는 남은 날(D-n)과 자동 승인 시각을 보인다 | 스펙 7.6. 정산 주(7.8)가 작업이 도는 시각에 따라 어긋나지 않게 한다. 수동 승인과 겹쳐도 한 번만 승인된다(테스트) |
| 알림 | 새 종류 `REQUEST_RECEIVED`, `QUOTE_ACCEPTED`, `CONTRACT_CANCELLED`를 더한다(`notification.type`은 varchar라 테이블은 그대로다). 이슈 공개 여부가 실제로 바뀌면 작성자에게 `ISSUE_STATUS_CHANGED`로 알린다. 🔔 목록(`/notifications`)은 최근 50개, 누르면 읽음으로 남기고 그 화면으로 간다. "모두 읽음". 상단 메뉴에 안 읽은 알림 수(99+)와 💬(안 읽은 대화가 있는 방) 표시 | 스펙 7.7. 3단계에서 넘어온 항목(비공개 전환 알림 없음)을 처리한다. 상단 수는 `HeaderBadges`가 템플릿이 읽을 때만 조회해, 3초마다 오는 채팅 API 요청은 DB를 더 읽지 않는다 |
| 내 외주 탭(U01) | `/me#outsourcing`: 계약(의뢰·제작 모두, 50개)과 지금 할 일("계약서 동의 필요", "결제 필요", "승인 대기 · D-3", "수정 요청됨"), 내가 올린 요청(받은 제안 수), 내가 보낸 제안 | 2단계에서 미룬 항목. 화면 설계의 "알림에서 바로 열 수 있는" 주소다 |
| 공개 게시판·요청 상세 | `/outsourcing`: 공개 요청만, 조건(플랫폼, 예산 범위: 최대 예산 기준, 마감 포함 여부), 정렬(최신·예산 높은·마감 임박, 마감일 없는 요청은 뒤), 20개씩. `/outsourcing/{id}`: 공개 요청은 누구나, 지정 요청은 의뢰인과 그 제작자만(아니면 404). 제안 내용은 의뢰인과 그 판매자만, 나머지는 수만 | 스펙 7.5, 8.1. "제안 적은순"은 뺀다(시안 항목, 11장에 적는다) |
| 제안 | 외주 받기를 켠 판매자가 모집 중 공개 요청마다 하나(중복 409). 제안 받음 알림. 고르기는 의뢰인만, 요청 행을 잠그고 그 제작자와의 방을 만든다(이미 고른 제안을 다시 고르면 같은 방). 마감된 요청과 탈퇴한 판매자의 제안은 고를 수 없다. 마감은 의뢰인만 언제든 | 스펙 7.5. 동시에 눌러도 방이 하나다(테스트) |
| `Contract` 보강 | `agree` 두 번째 동의 409, `markPaid`는 수수료율이 0 이상 1 미만, `getMilestones`는 고칠 수 없는 목록 | 1단계 T8 리뷰의 남은 항목 중 이 단계가 기대는 것 |
| 시안에서 뺀 것 | O02: 첨부, 임시 저장, 동의 체크박스, "제안 적은순". O03: 분쟁 카드, 인증 배지, 평균 응답 시간, 대화 검색, 공유된 파일 목록, 견적 카드의 "수정 요청"(거절로 대신). O04: 분쟁 신청, "해지 시 환불 가능", 해지 요청, 활동 기록, PDF | 스펙 11장. 데이터나 기능이 없다(해지·분쟁은 15장) |
| 샘플 데이터 | 김민준·이서연 계약 방에 요청 → 대화(가려진 연락처 한 줄) → 견적 → 계약서(표준 약관) → 양측 동의 → 결제(10일 전) → 1단계 승인 → 2단계 납품까지의 기록을 남긴다. 김민준은 2단계 납품 소식을 아직 읽지 않았다. 정하은과의 문의 방, 공개 요청 2건(제안 1건), 제안 받음 알림을 더한다 | 시연(14장). 1단계 T10 메모(계약 시각보다 납품이 앞섬)도 고친다 |

## 앞 단계에서 넘어온 항목

| 출처 | 항목 | 처리 |
|---|---|---|
| 1단계 T8 리뷰 | 같은 의뢰인·제작자·요청의 방 재사용. 유일 키도 찾는 메서드도 없고 null `request_id`는 유일 키가 막지 못한다 | 문의 방: Task 2(의뢰인 회원 행 잠금, `inquiriesSentAtTheSameMomentStillOpenOneRoom`). 지정 요청: 요청마다 새 방이라 겹치지 않는다. 제안 고르기: Task 8(요청 행 잠금, `choosingTheSameProposalAtTheSameMomentOpensOneRoom`) |
| 1단계 T8 리뷰 | `Contract.fromQuote`가 견적의 `ACCEPTED`와 제작자를 확인하지 않는다 | Task 4: `QuoteService.accept`가 `SENT`, 견적의 제작자 = 방의 제작자, 끝나지 않은 계약이 없음을 확인한 뒤 `accept()`로 바꾸고 만든다 |
| 스펙 6.4, 1단계 T9 리뷰 | 탈퇴한 판매자는 요청을 받지 않는다. 탈퇴와 결제가 겹치는 경우 | Task 2(`OutsourcingTargets`), Task 3(탈퇴한 상대에게 메시지 409), Task 4(견적 409), Task 5(`paymentAndSellerWithdrawalNeverBothSucceed`), Task 8(탈퇴한 판매자의 제안 고르기 409), Task 9(탈퇴하면 나를 지정한 열린 요청도 마감) |
| 스펙 7.5 | 연락처 가림(`ContactMasker` 한곳, 원문 저장 안 함) | Task 1, Task 3 |
| 2단계 결제 규칙 | 바깥 트랜잭션 금지, 행 잠금, 롤백 보상, READ COMMITTED. 보관 금액은 저장하지 않음 | Task 5(`PaymentCompensation`을 함께 쓰고 `OrderService`도 그리로 옮긴다). 보관 금액은 `Contract.heldAmount()` 계산값만 쓴다 |
| 스펙 7.6 | 7일 자동 승인, 매시, 행마다 트랜잭션 | Task 6 |
| 스펙 7.7 | 🔔 목록과 페이지를 열 때의 수(폴링 없음), 2~4단계가 이미 보내는 알림 | Task 7. 기존 종류(`ORDER_RECEIVED`, `ISSUE_*`, `PRODUCT_*`)도 같은 목록과 아이콘으로 보인다 |
| 3단계 최종 리뷰 M7 | 판매자가 이슈를 비공개로 돌려도 작성자에게 알리지 않는다 | Task 7: 공개 여부가 실제로 바뀔 때만 작성자에게 알린다(`IssuePrivacyNoticeTest`) |
| 2단계, 3단계 | U01 내 외주 탭, O01의 "문의하기"·"외주 요청", M02의 "문의하기" | Task 3(버튼), Task 7(탭) |
| 4단계 | 요청서의 AI 견적 미리 채우기(`prefill`, 본인 것이거나 이 세션의 비회원 견적, 아니면 404)와 A01의 링크 | Task 2. A01이 이미 거는 `/outsourcing/new?estimateId=`와 `?sellerId=&estimateId=`가 이 단계에서 열린다 |
| 1단계 T10 메모 | 샘플 계약의 납품이 계약 시각보다 앞선다 | Task 9: 동의와 결제를 10일 전으로 옮긴다 |

## Global Constraints

- Java 21, Spring Boot `4.1.1`, Gradle `9.7.1`, MySQL `8.0`. 버전을 올리지 않는다. 새 라이브러리를 넣지 않는다.
- 루트 패키지 `kr.ac.mjc.codemarket`. 기능 폴더 안은 `controller/service/repository/model/dto`.
- 테이블 구조는 동결이다(스펙 13장). 엔티티에 칸을 더하지 않는다. 이 단계는 enum 값(`NotificationType`)과 엔티티 메서드(`Contract`)만 바꾼다.
- API 응답은 항상 `{ "success", "message", "data" }`. 실패도 같은 형식이고 400, 401, 403, 404(남의 비공개 자원 포함), 409를 구분한다.
- 엔티티에 공개 setter를 두지 않는다. 상태는 도메인 메서드로만 바꾼다. 여러 사람이 동시에 바꾸는 칸(`chat_room`의 읽은 위치와 마지막 메시지 시각, 요청의 `MATCHED`)만 조건을 건 UPDATE 한 줄로 바꾼다.
- 금액은 `long` 원 단위. 요율 계산은 `BigDecimal`이다. 보관 금액은 저장하지 않는다.
- 현재 시각은 `Clock` 빈에서 얻는다. 시간대는 `Asia/Seoul`이다.
- 상태를 바꾸는 외주 서비스 메서드는 부모 행을 잠그는 조회로 시작하고 `@Transactional(isolation = Isolation.READ_COMMITTED)`로 실행한다. 잠금 전에 바꿀 엔티티를 읽지 않는다(필요하면 id만 읽는 쿼리를 먼저 쓴다).
- 결제는 트랜잭션 밖에서 부르고, 승인 직후 `PaymentCompensation.cancelIfRolledBack`을 등록한다.
- 채팅·요청·제안·견적의 글은 결제가 끝난 계약이 없으면 `ContactMasker`로 가린 뒤에 저장한다. 원문을 어디에도(로그 포함) 남기지 않는다.
- `spring.jpa.open-in-view`는 `false`다. 템플릿과 API에는 엔티티가 아니라 DTO를 넘기고, 지연 로딩은 `@Transactional(readOnly = true)` 서비스 안에서 끝낸다. 테스트에서 지연 연관을 읽을 때는 `TransactionTemplate` 안에서 한다.
- 테스트는 `docker compose up -d db`로 띄운 MySQL(3307)을 쓴다. H2를 쓰지 않는다. 결제는 `FakePaymentGateway`다.
- Git Bash에서 Gradle을 실행할 때는 먼저 `export JAVA_HOME="$HOME/.jdks/ms-21.0.12.1"`을 실행한다. IntelliJ에서는 JDK 21을 고른다.
- 작업 시작 전에 Docker Desktop을 켠다. 커밋 메시지는 `type: 설명` 형식으로 쓴다.
- 요청 DTO의 숫자와 참·거짓은 감싼 타입(`Long`, `Integer`, `Boolean`)과 `@NotNull`로 받는다. Jackson 3은 원시 타입 값이 빠지면 이유 없는 400을 낸다.
- 화면에서 API를 부르는 버튼은 모두 `api.busy(button, async () => { ... })`로 감싼다. 성공한 뒤 다른 화면으로 옮겨 가면 `await new Promise(() => {});`로 버튼을 막아 둔다(4단계 최종 리뷰 M1).
- `th:utext`는 `MarkdownRenderer.render()`의 결과(계약서 전문)에만 쓴다. 사용자가 쓴 글은 모두 `th:text`, 스크립트에서는 `textContent`로 넣고 `innerHTML`에 넣지 않는다. 링크(`href`)에는 서버가 http·https로 확인한 주소만 넣는다.
- 남의 비공개 자원(남의 방, 계약, 마일스톤, 견적, 알림, 지정 요청, 파일)은 404로 숨긴다. 관리자도 대화와 계약은 보지 않는다.
- 템플릿에서 `th:each`와 `th:replace`를 한 요소에 같이 쓰지 않는다.
- `SecurityConfig`는 바꾸지 않는다. `/outsourcing`과 `/outsourcing/{숫자}`는 이미 공개이고 나머지(`/outsourcing/new`, `/chat/**`, `/contracts/**`, `/notifications`, `/api/**`)는 로그인이 필요하다.
- 핵심 코드는 팀원 코드에 의존하지 않는다.
- 이 계획은 2026-11-08의 `feat/ai` 0f8b435(4단계와 그 수정 완료, 테스트 519개)를 기준으로 썼다. 기존 코드 파일을 바꾸는 블록은 그 파일 전체이므로 그대로 덮어쓴다. 문서(스펙)는 파일 전체 대신 바꿀 문장을 적었다.

## 범위를 줄일 때 (스펙 13.1)

- 11월 21일에 "공개 요청과 제안을 빼고 제작자 지정 외주만"을 고르면 Task 8을 건너뛴다. 그러면 `/outsourcing`과 `/outsourcing/{id}`가 없으므로 그리로 가는 입구를 닫는다.
  - `OutsourcingPageController.newRequest`: `sellerId`가 null이면 `"redirect:/creators"`. 공개 요청서가 열리지 않으므로 화면에서 공개 요청을 만들 길이 없다(API는 그대로 둔다).
  - `layout/fragments.html`: 상단 메뉴와 바닥글의 "외주"(`/outsourcing`)를 `/creators`로. `user/mypage.html`: 요청 줄과 제안 줄의 `/outsourcing/{id}` 링크를 뺀다(`<a>`를 `<div>`로). `outsourcing/request-form.html`: "공개 요청으로 올리세요" 문장을 뺀다. 4단계 A01: `ai/estimate.html`의 "여러 제작자에게 제안을 받아 보고 싶다면?" 칸을 숨긴다.
  - 테스트: `RequestFormPageTest.aPublicFormWithoutAnEstimateStartsEmpty`는 `/creators`로 옮겨 가는지 보도록, `MyOutsourcingTabTest`의 요청 줄 확인은 링크 대신 제목만 보도록 고친다.
- 11월 24일에 "알림과 채팅 파일 첨부 제외"를 고르면 Task 7을 건너뛰고, `chat.html`의 📎 칸을 지운다. 알림을 보내는 코드는 그대로 둔다(스펙 7.7).

## 단계를 마친 뒤 점검

모든 Task가 끝나면 앱을 띄워 외주 흐름을 브라우저로 따라간다(스펙 12장의 브라우저 점검은 마무리 단계에서 다시 한다). Task 9가 샘플 데이터를 바꾸므로 기존 개발 DB는 `docker compose down -v`로 지우고 시작한다.

```bash
docker compose up -d db
cd codemarket && ./gradlew bootRun --args='--spring.profiles.active=dev'
```

창 두 개(또는 시크릿 창)로 의뢰인 `minjun@example.com`과 제작자 `seoyeon@example.com`을 따로 로그인한다.

- 김민준: 상단 💬에 점, 🔔에 2. `/creators/3` → "외주 요청" → 요청서(받는 제작자 이서연)에 연락처가 든 요구사항을 쓰고 보낸다 → 채팅방으로 옮겨 가고 요청서 카드의 연락처가 `***`. 전화번호가 든 메시지를 보내면 `***`가 노란색으로 보인다.
- 이서연: 🔔의 "외주를 요청했습니다"를 누르면 그 방이 열린다. 메시지를 보내면 3초 안에 김민준 쪽에 나타난다. "📋 견적 보내기"로 두 단계 견적을 보낸다(총액이 단계 합으로 바뀐다).
- 김민준: 견적 카드의 "수락" → 확인 → 계약 화면(동의 대기). "계약서에 동의". 이서연도 동의하면 김민준에게 "결제하기"가 보이고, 확인 창에 "테스트 결제입니다"가 있다. 결제하면 진행 중, 예치 총액과 보관 중이 총액, 1단계가 진행 중이다. 채팅에 다시 전화번호를 보내면 이번에는 가려지지 않는다.
- 이서연: 1단계 "📦 납품하기"에 설명, 링크, 작은 파일을 넣어 납품한다. 김민준 쪽 채팅에 납품 카드가 오고 파일을 받을 수 있다. 계약 화면에 "승인 대기 중 · D-7".
- 김민준: "수정 요청"(사유) → 이서연 "수정 시작" → 다시 납품 → 김민준 "승인하기"(확인 체크 전에는 버튼이 막혀 있다) → 2단계도 납품·승인하면 계약이 완료, 보관 중 ₩0. 이서연의 🔔 목록에 동의, 결제, 수정 요청, 승인, 완료 알림이 차례로 있고 "모두 읽음"이 된다.
- 김민준의 `/me#outsourcing`에 계약 카드(완료, 진행 중 샘플 계약의 "승인 대기 · D-5")와 올린 요청, 받은 제안 수.
- 박지훈(`jihun@example.com`): `/outsourcing`에서 "스마트스토어 주문 …"을 열어 메일 주소를 넣은 메시지로 제안한다(저장된 제안에는 `***`). 김민준이 그 요청 상세에서 "선택"을 누르면 박지훈과의 채팅방이 열린다.
- 390px 폭: `/chat`은 목록만, `/chat/{id}`는 방만(← 목록) 보이고 입력 칸이 화면 아래에 붙는다. 메시지가 화면보다 많아져도 입력 칸이 화면 밖으로 밀리지 않고 메시지 칸만 스크롤된다(넓은 화면도 같다). 게시판은 목록이 조건보다 먼저다. 모든 화면에 가로 스크롤이 없다.
- 콘솔 오류는 팀원 1의 `/js/review.js` 404 말고는 없다.

---

### Task 1: 결제 전 연락처 가림(ContactMasker)

스펙 7.5의 "패턴은 `ContactMasker` 한곳에 둔다"를 먼저 만든다. DB와 Spring 없이 시험하는 순수 함수다. 원문은 저장하지 않으므로 잘못 가리면 되돌릴 수 없다. 그래서 가릴 것과 가리지 않을 것을 같이 시험한다.

- 가린다: 휴대전화(010-1234-5678, 010 1234 5678, 010.1234.5678, 01012345678, +82 10-…), 지역번호·070·050·1588 번호, 이메일, 계좌번호(하이픈으로 나눈 숫자가 모두 10~16자리, 또는 숫자만 10~16자리), 메신저 초대 링크(open.kakao.com, t.me, discord.gg, instagram.com 등), 메신저 이름 뒤의 ID.
- 메신저 ID는 이름(카톡, 카카오톡, 인스타, 텔레그램, 디스코드 등) 뒤 낱말에 숫자나 기호(@ . _ # -)가 있거나 "아이디"·"ID"·":"가 붙었을 때만 가린다. "카카오 API", "온라인 shop_1"(앞 글자에 붙은 "라인"), 영어 "line 300"은 그대로 둔다.
- 날짜(2026-11-08은 8자리), 금액(쉼표), 시각, 주문 번호, 버전은 그대로 둔다.

**Files:**
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ContactMasker.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/service/ContactMaskerTest.java`

**Interfaces:**
- Consumes: 없음
- Produces: `ContactMasker.mask(String text) → ContactMasker.Result(String text, boolean masked)`(null과 빈 글은 그대로, masked false), 상수 `ContactMasker.MASK`("***")

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/service/ContactMaskerTest.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import static org.assertj.core.api.Assertions.assertThat;

import kr.ac.mjc.codemarket.outsourcing.service.ContactMasker.Result;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 스펙 7.5와 12장: 결제 전 대화의 전화번호, 이메일, 계좌번호, 메신저 ID를 가린다. 잘못 가리면 되돌릴 수 없으므로 흔한 숫자와 낱말은 그대로 둔다. */
class ContactMaskerTest {

    private static String masked(String text) {
        return ContactMasker.mask(text).text();
    }

    @ParameterizedTest
    @ValueSource(strings = {"010-1234-5678", "010 1234 5678", "010.1234.5678", "01012345678", "+82 10-1234-5678", "+821012345678"})
    void masksMobileNumbersWrittenInEveryCommonWay(String phone) {
        Result result = ContactMasker.mask("제 번호는 " + phone + "입니다.");

        assertThat(result.text()).isEqualTo("제 번호는 ***입니다.");
        assertThat(result.masked()).isTrue();
    }

    @Test
    void masksLandlineAndRepresentativeNumbers() {
        assertThat(masked("매장 02-123-4567, 본사 031-1234-5678, 인터넷 070-1234-5678, 대표 1588-1234"))
                .isEqualTo("매장 ***, 본사 ***, 인터넷 ***, 대표 ***");
    }

    @Test
    void masksEmailAddresses() {
        assertThat(masked("연락은 salon.kim+work@gmail.com 으로 주세요")).isEqualTo("연락은 *** 으로 주세요");
    }

    @Test
    void masksBankAccountsWithOrWithoutHyphens() {
        assertThat(masked("국민 123456-01-234567, 신한 110-123-456789, 기업 1002345678901"))
                .isEqualTo("국민 ***, 신한 ***, 기업 ***");
    }

    @Test
    void masksMessengerIdsAndInviteLinks() {
        assertThat(masked("카톡 아이디 salonkim")).isEqualTo("카톡 아이디 ***");
        assertThat(masked("카톡: salonkim")).isEqualTo("카톡: ***");
        assertThat(masked("카카오톡 salon_kim92 로 연락 주세요")).isEqualTo("카카오톡 *** 로 연락 주세요");
        assertThat(masked("인스타 @salon.kim 보세요")).isEqualTo("인스타 *** 보세요");
        assertThat(masked("텔레그램 id salon123")).isEqualTo("텔레그램 id ***");
        assertThat(masked("open.kakao.com/o/sAbCdEf 로 오세요")).isEqualTo("*** 로 오세요");
        assertThat(masked("https://t.me/salonkim")).isEqualTo("***");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "2026-11-08 오후 3:30까지 보내 드릴게요", "총액 ₩3,800,000", "3800000원이면 됩니다", "주문 #1234 확인했습니다",
            "1차 500,000원", "카카오 API와 카카오 로그인을 붙입니다", "온라인 shop_1 화면", "버전 2.3.1에서 고쳤습니다",
            "10 20 30 40 50", "error on line 300"})
    void leavesOrdinaryNumbersAndWordsAlone(String text) {
        Result result = ContactMasker.mask(text);

        assertThat(result.text()).isEqualTo(text);
        assertThat(result.masked()).isFalse();
    }

    @Test
    void masksSeveralThingsInOneMessage() {
        assertThat(masked("제 번호는 010-1234-5678이고 메일은 a@b.co, 계좌는 110-123-456789입니다."))
                .isEqualTo("제 번호는 ***이고 메일은 ***, 계좌는 ***입니다.");
    }

    @Test
    void emptyTextStaysAsItIs() {
        assertThat(ContactMasker.mask(null)).isEqualTo(new Result(null, false));
        assertThat(ContactMasker.mask("")).isEqualTo(new Result("", false));
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*ContactMaskerTest'`

Expected: FAIL. 컴파일 오류. `ContactMaskerTest`에서 `package kr.ac.mjc.codemarket.outsourcing.service.ContactMasker does not exist`, `cannot find symbol` `variable ContactMasker`, `class Result`가 난다. `ContactMasker`가 아직 없다.

- [ ] **Step 3: 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ContactMasker.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import java.util.Locale;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 결제가 끝난 계약이 없는 곳에서 연락처를 가린다(스펙 7.5). 전화번호, 이메일, 계좌번호, 외부 메신저 ID와 메신저 링크를 "***"로 바꾼다.
 * 원문은 저장하지 않으므로 부르는 쪽은 결과만 저장한다. 가리는 규칙은 이 클래스 한곳에만 둔다.
 * <p>
 * 원문이 남지 않아 잘못 가리면 되돌릴 수 없다. 그래서 날짜, 금액, 시각, 짧은 번호는 건드리지 않고,
 * "카카오 API"처럼 메신저 이름 뒤에 오는 낱말은 숫자나 기호(@ . _ # -)가 있거나 "아이디", "ID", ":"가 붙었을 때만 ID로 본다.
 * 영어 "line"은 "line 300"처럼 코드 이야기에 흔해서 메신저 이름으로 보지 않는다(한글 "라인"과 line.me 링크는 가린다).
 */
public final class ContactMasker {

    public static final String MASK = "***";

    /** text는 가린 뒤의 글, masked는 하나라도 가렸는지다. */
    public record Result(String text, boolean masked) {
    }

    private static final Pattern MESSENGER_LINK = Pattern.compile(
            "(?i)(?:https?://)?(?:www\\.)?(?:open\\.kakao\\.com|pf\\.kakao\\.com|qr\\.kakao\\.com|t\\.me|telegram\\.me|discord\\.gg"
                    + "|discord(?:app)?\\.com/(?:users|invite)|instagram\\.com|line\\.me|wa\\.me)/\\S+");

    private static final Pattern EMAIL = Pattern.compile("(?i)[a-z0-9._%+-]+@[a-z0-9-]+(?:\\.[a-z0-9-]+)*\\.[a-z]{2,}");

    /** 휴대전화(+82 포함), 지역번호, 070·050 번호, 1588 같은 대표번호. 숫자 사이에 -, ., 공백이 있어도 된다. */
    private static final Pattern PHONE = Pattern.compile(
            "(?<![\\d+])(?:(?:\\+82[-.\\s]?|0)1[016789]|0(?:2|[3-6][1-5]|70|50[2-8]?))[-.\\s)]?\\d{3,4}[-.\\s]?\\d{4}(?!\\d)"
                    + "|(?<!\\d)1[5-9]\\d{2}-\\d{4}(?!\\d)");

    private static final Pattern MESSENGER_ID = Pattern.compile(
            "(?iu)(?<![\\p{L}\\d])(카카오톡|카톡|카카오|kakaotalk|kakao|라인|텔레그램|텔레|telegram|디스코드|discord|인스타그램|인스타|instagram|insta"
                    + "|위챗|wechat|스카이프|skype)"
                    + "(\\s*(?:아이디|id|계정)?\\s*[:：]?\\s*(?:은|는|이|가|으로|로)?\\s*)"
                    + "(@?[a-z0-9][a-z0-9._#-]{2,})");

    /** 하이픈으로 나눈 숫자 묶음. 숫자가 모두 10~16자리일 때만 계좌번호로 본다(날짜 2026-11-08은 8자리). */
    private static final Pattern DIGIT_GROUPS = Pattern.compile("(?<![\\d-])\\d{2,6}(?:-\\d{2,8}){1,3}(?![\\d-])");

    private static final Pattern DIGIT_RUN = Pattern.compile("(?<!\\d)\\d{10,16}(?!\\d)");

    private ContactMasker() {
    }

    public static Result mask(String text) {
        if (text == null || text.isEmpty()) {
            return new Result(text, false);
        }
        Masking masking = new Masking(text);
        masking.apply(MESSENGER_LINK, m -> MASK);
        masking.apply(EMAIL, m -> MASK);
        masking.apply(PHONE, m -> MASK);
        masking.apply(MESSENGER_ID, m -> looksLikeId(m) ? m.group(1) + m.group(2) + MASK : null);
        masking.apply(DIGIT_GROUPS, m -> {
            long digits = m.group().chars().filter(Character::isDigit).count();
            return digits >= 10 && digits <= 16 ? MASK : null;
        });
        masking.apply(DIGIT_RUN, m -> MASK);
        return new Result(masking.text, masking.changed);
    }

    private static boolean looksLikeId(Matcher m) {
        String connector = m.group(2).toLowerCase(Locale.ROOT);
        String id = m.group(3);
        boolean marked = id.startsWith("@") || id.chars().anyMatch(c -> Character.isDigit(c) || "._#-".indexOf(c) >= 0);
        boolean labelled = connector.contains("아이디") || connector.contains("id") || connector.contains("계정")
                || connector.contains(":") || connector.contains("：");
        return marked || labelled;
    }

    private static final class Masking {

        private String text;
        private boolean changed;

        private Masking(String text) {
            this.text = text;
        }

        /** replacement가 null을 돌려주면 그 부분은 그대로 둔다. */
        private void apply(Pattern pattern, Function<Matcher, String> replacement) {
            Matcher m = pattern.matcher(text);
            StringBuilder out = new StringBuilder();
            while (m.find()) {
                String value = replacement.apply(m);
                if (value == null) {
                    m.appendReplacement(out, Matcher.quoteReplacement(m.group()));
                } else {
                    changed = true;
                    m.appendReplacement(out, Matcher.quoteReplacement(value));
                }
            }
            m.appendTail(out);
            text = out.toString();
        }
    }
}
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*ContactMaskerTest'`

Expected: `BUILD SUCCESSFUL`, 22개 통과(매개변수 테스트는 값마다 한 개로 센다)

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 541개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 결제 전 연락처 가림(ContactMasker) 추가"
```

---

### Task 2: 외주 요청서, 지정 요청, 문의 방

제작자 지정 외주의 입구를 만든다(스펙 7.5 요청, 7.4 외주 연결).

- `/outsourcing/new`(회원): 요청서. `sellerId`가 있으면 그 제작자에게 보내는 지정 요청서(받는 제작자 카드), 없으면 공개 요청서다. `estimateId`가 있으면 `AiEstimateQueryService.prefill`로 요구사항, 플랫폼, 예산(예상 금액 범위)을 채우고 "견적 다시 보기"(`/ai/estimate?result={id}`)를 건다. 읽을 수 없는 견적이나 요청을 받을 수 없는 제작자면 404·409·403이다.
- `POST /api/outsourcing/requests`: 요청을 만든다. 제목과 본문은 연락처를 가려 저장한다(공개 게시판에도 보인다). 지정 요청이면 그 제작자와의 채팅방과 시스템 메시지("김민준님이 외주를 요청했습니다: …")를 만들고 제작자에게 `REQUEST_RECEIVED`를 알린다. 응답의 `url`은 지정 요청이면 `/chat/{roomId}`, 공개 요청이면 `/outsourcing/{id}`(Task 8의 화면)다. AI 견적은 읽을 수 있을 때만 붙인다.
- `POST /api/chat/rooms {sellerId, productId}`: "문의하기". 같은 의뢰인과 판매자 사이의 요청 없는 방을 하나만 두고 다시 쓴다. `request_id`가 null이라 유일 키로 막을 수 없으므로 의뢰인의 회원 행을 잠그고 READ COMMITTED에서 찾는다. 공개된 그 판매자 상품에서 눌렀으면 "'상품명' 상품 문의로 대화를 시작했습니다."를 남긴다. 외주 받기를 껐어도 문의는 받는다(판매자가 아니거나 탈퇴했으면 404, 본인이면 403).
- `ChatLog`: 채팅방에 메시지를 남기는 유일한 곳. 저장하고 방의 마지막 메시지 시각을 UPDATE 한 줄로 바꾸며, 그 일을 한 사람(`actorId`)의 읽은 위치를 옮겨 자기가 한 일이 안 읽은 수에 들지 않게 한다. 읽은 위치는 앞으로만 움직인다(`markClientRead`, `markSellerRead`).

채팅 화면(`/chat/{id}`)은 Task 3에서 만든다. 이 Task가 끝난 뒤 지정 요청을 보내면 Task 3 전까지는 옮겨 간 주소가 404다.

**Files:**
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/repository/UserRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/ChatRoomRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/notification/model/NotificationType.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/OutsourcingRequests.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/RequestForm.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/ChatRequests.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/OutsourcingTargets.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ChatLog.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ChatRoomService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/OutsourcingRequestService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/RequestFormService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/OutsourcingPageController.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/OutsourcingApiController.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/ChatApiController.java`
- Create: `codemarket/src/main/resources/templates/outsourcing/request-form.html`
- Create: `codemarket/src/main/resources/static/js/outsourcing-form.js`
- Create: `codemarket/src/main/resources/static/css/outsourcing.css`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/OutsourcingRequestApiTest.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/InquiryRoomTest.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/RequestFormPageTest.java`

**Interfaces:**
- Consumes: Task 1의 `ContactMasker.mask`; 4단계의 `AiEstimateQueryService.prefill(long estimateId, Long viewerId, Collection<Long> sessionEstimateIds) → EstimatePrefill`, `AiSessionEstimates.ids(HttpSession)`, `AiEstimateRepository`; `NotificationService.notify`; `SellerCard.initialOf`
- Produces: `UserRepository.findWithLockById(Long) → Optional<User>`(PESSIMISTIC_WRITE)
- Produces: `ChatRoomRepository.findFirstByClientIdAndSellerIdAndRequestIsNullOrderByIdAsc(Long, Long)`, `touch(Long roomId, LocalDateTime now)`, `markClientRead(Long roomId, Long messageId)`, `markSellerRead(Long roomId, Long messageId)`(모두 `@Modifying(flushAutomatically = true)`)
- Produces: `NotificationType.REQUEST_RECEIVED`
- Produces: `OutsourcingRequests.CreateRequest(String title, String body, Platform platform, Long budgetMin, Long budgetMax, LocalDate dueDate, Long targetSellerId, Long aiEstimateId)`, `OutsourcingRequests.Created(long id, Long roomId, String url)`
- Produces: `ChatRequests.InquiryRequest(Long sellerId, Long productId)`, `ChatRequests.RoomOpened(long roomId, String url)`
- Produces: `RequestForm(Target target, Estimate estimate, String body, Platform platform, Long budgetMin, Long budgetMax, List<Platform> platforms, String minDueDate)`
- Produces: `OutsourcingTargets.receivable(long sellerId, long clientId) → SellerProfile`(404·403·409), `activeSeller(long sellerId) → SellerProfile`(404)
- Produces: `ChatLog.post(Message, Long actorId) → Message`, `system(ChatRoom, String body, Long actorId) → Message`, `markRead(ChatRoom, long userId, long messageId)`
- Produces: `ChatRoomService.openInquiry(long clientId, long sellerId, Long productId) → RoomOpened`, `OutsourcingRequestService.create(long clientId, CreateRequest, Collection<Long> sessionEstimateIds) → Created`, `RequestFormService.form(long viewerId, Long sellerId, Long estimateId, Collection<Long> sessionEstimateIds) → RequestForm`
- Produces: `GET /outsourcing/new`, `POST /api/outsourcing/requests`, `POST /api/chat/rooms`; 템플릿 `outsourcing/request-form`(`#request-form`의 `data-target-seller-id`, `data-estimate-id`), `outsourcing.css`(`.underline`, `.pick-chip`, `.budget-range`, `.request-target`)

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/OutsourcingRequestApiTest.java`**

```java
package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.service.WithdrawalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

/** 외주 요청(스펙 7.5): 지정 요청은 채팅방과 함께, 공개 요청은 게시판으로. 받을 수 있는 제작자, 입력 검사, 연락처 가림, AI 견적 첨부. */
class OutsourcingRequestApiTest extends IntegrationTestBase {

    @Autowired
    private OutsourcingRequestRepository requests;
    @Autowired
    private ChatRoomRepository rooms;
    @Autowired
    private SellerProfileRepository sellers;
    @Autowired
    private WithdrawalService withdrawals;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private JdbcTemplate jdbc;

    private User client;
    private User seller;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "이서연");
    }

    private static Map<String, Object> form(String title, Long targetSellerId) {
        Map<String, Object> body = new HashMap<>();
        body.put("title", title);
        body.put("body", "손님은 앱으로 예약하고 사장님은 웹에서 예약을 관리합니다.");
        body.put("platform", "MOBILE");
        body.put("budgetMin", 3_000_000);
        body.put("budgetMax", 5_000_000);
        body.put("dueDate", "2026-12-31");
        body.put("targetSellerId", targetSellerId);
        return body;
    }

    private ResultActions create(User as, Map<String, Object> body) throws Exception {
        return create(as, body, new MockHttpSession());
    }

    private ResultActions create(User as, Map<String, Object> body, MockHttpSession session) throws Exception {
        return mvc.perform(post("/api/outsourcing/requests").with(user(testUsers.principal(as))).with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private long idOf(ResultActions result, String path) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), path)).longValue();
    }

    /** API로 AI 견적을 만든다. member가 null이면 비회원이고, session에 견적 id가 남는다. */
    private long estimate(User member, MockHttpSession session) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/ai/estimates").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("input", "미용실 예약 앱", "platform", "MOBILE")));
        if (member != null) {
            request = request.with(user(testUsers.principal(member)));
        }
        return idOf(mvc.perform(request).andExpect(status().isOk()), "$.data.id");
    }

    private List<String> notifications() {
        return jdbc.queryForList("select concat(user_id, ' ', type, ' ', message, ' ', link) from notification order by id", String.class);
    }

    @Test
    void designatedRequestOpensARoomWithTheSellerAndTellsTheSeller() throws Exception {
        ResultActions result = create(client, form("미용실 예약 관리 앱", seller.getId())).andExpect(status().isOk());
        long requestId = idOf(result, "$.data.id");
        long roomId = idOf(result, "$.data.roomId");
        result.andExpect(jsonPath("$.data.url").value("/chat/" + roomId));

        tx.executeWithoutResult(status -> {
            OutsourcingRequest request = requests.findById(requestId).orElseThrow();
            assertThat(request.getTargetSeller().getId()).isEqualTo(seller.getId());
            assertThat(request.getStatus()).isEqualTo(RequestStatus.OPEN);
            assertThat(request.getPlatform()).isEqualTo(Platform.MOBILE);
            assertThat(request.getBudgetMin()).isEqualTo(3_000_000L);
            ChatRoom room = rooms.findById(roomId).orElseThrow();
            assertThat(room.getClient().getId()).isEqualTo(client.getId());
            assertThat(room.getSeller().getId()).isEqualTo(seller.getId());
            assertThat(room.getRequest().getId()).isEqualTo(requestId);
            assertThat(room.getLastMessageAt()).isEqualTo(LocalDateTime.now(clock));
            // 요청을 보낸 의뢰인에게는 자기가 한 일이라 읽은 것으로, 제작자에게는 안 읽은 것으로 남는다.
            assertThat(room.getClientLastReadId()).isEqualTo(jdbc.queryForObject("select max(id) from message", Long.class));
            assertThat(room.getSellerLastReadId()).isNull();
        });
        assertThat(jdbc.queryForList("select concat(type, '|', body) from message where room_id = ?", String.class, roomId))
                .containsExactly("SYSTEM|김민준님이 외주를 요청했습니다: 미용실 예약 관리 앱");
        assertThat(notifications()).containsExactly(
                seller.getId() + " REQUEST_RECEIVED 김민준님이 '미용실 예약 관리 앱' 외주를 요청했습니다. /chat/" + roomId);
    }

    @Test
    void publicRequestGoesToTheBoardWithoutARoom() throws Exception {
        ResultActions result = create(client, form("헬스장 출석 앱", null)).andExpect(status().isOk());
        long requestId = idOf(result, "$.data.id");

        result.andExpect(jsonPath("$.data.url").value("/outsourcing/" + requestId)).andExpect(jsonPath("$.data.roomId").doesNotExist());
        tx.executeWithoutResult(status -> assertThat(requests.findById(requestId).orElseThrow().isPublicRequest()).isTrue());
        assertThat(rooms.count()).isZero();
        assertThat(notifications()).isEmpty();
    }

    @Test
    void onlyActiveSellersWhoTakeOutsourcingReceiveRequests() throws Exception {
        User plain = testUsers.create("plain@example.com", "회원");
        User off = testUsers.createSeller("off@example.com", "쉬는 판매자");
        tx.executeWithoutResult(status -> sellers.findByUserId(off.getId()).ifPresent(SellerProfile::stopOutsourcing));
        User leaving = testUsers.createSeller("leaving@example.com", "떠난 판매자");
        withdrawals.withdraw(leaving.getId(), TestUsers.PASSWORD);

        create(client, form("요청", plain.getId())).andExpect(status().isNotFound());
        create(client, form("요청", leaving.getId())).andExpect(status().isNotFound());
        create(client, form("요청", off.getId())).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("지금은 외주를 받지 않는 제작자입니다."));
        create(seller, form("요청", seller.getId())).andExpect(status().isForbidden());

        assertThat(requests.count()).isZero();
        assertThat(rooms.count()).isZero();
    }

    @Test
    void invalidRequestsAreRejected() throws Exception {
        Map<String, Object> blankTitle = form(" ", null);
        Map<String, Object> noPlatform = form("요청", null);
        noPlatform.put("platform", null);
        Map<String, Object> reversed = form("요청", null);
        reversed.put("budgetMin", 5_000_000);
        reversed.put("budgetMax", 3_000_000);
        Map<String, Object> past = form("요청", null);
        past.put("dueDate", "2026-11-15");
        Map<String, Object> tooSmall = form("요청", null);
        tooSmall.put("budgetMin", 500);

        create(client, blankTitle).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("제목을 입력해 주세요."));
        create(client, noPlatform).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("플랫폼을 골라 주세요."));
        create(client, reversed).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("예산 최소 금액이 최대 금액보다 큽니다."));
        create(client, past).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("희망 마감일은 오늘이나 그 뒤로 골라 주세요."));
        create(client, tooSmall).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("예산은 1,000원 이상으로 입력해 주세요."));

        Map<String, Object> today = form("오늘 마감", null);
        today.put("dueDate", "2026-11-16");
        create(client, today).andExpect(status().isOk());
        assertThat(requests.count()).isEqualTo(1);
    }

    @Test
    void contactDetailsInTheTitleAndBodyAreMaskedBeforeSaving() throws Exception {
        Map<String, Object> body = form("앱 제작 010-1234-5678", null);
        body.put("body", "자세한 건 메일 salon@gmail.com 으로 주세요.");

        long id = idOf(create(client, body).andExpect(status().isOk()), "$.data.id");

        OutsourcingRequest saved = requests.findById(id).orElseThrow();
        assertThat(saved.getTitle()).isEqualTo("앱 제작 ***");
        assertThat(saved.getBody()).isEqualTo("자세한 건 메일 *** 으로 주세요.");
        assertThat(jdbc.queryForObject("select count(*) from outsourcing_request where title like '%5678%' or body like '%salon@%'",
                Long.class)).isZero();
    }

    @Test
    void anAiEstimateIsAttachedOnlyWhenTheClientCanReadIt() throws Exception {
        User other = testUsers.create("other@example.com", "이하은");
        long mine = estimate(client, new MockHttpSession());
        long others = estimate(other, new MockHttpSession());
        MockHttpSession guestSession = new MockHttpSession();
        long guestMade = estimate(null, guestSession);

        Map<String, Object> withMine = form("내 견적", null);
        withMine.put("aiEstimateId", mine);
        Map<String, Object> withOthers = form("남의 견적", null);
        withOthers.put("aiEstimateId", others);
        Map<String, Object> withGuestMade = form("비회원 때 만든 견적", null);
        withGuestMade.put("aiEstimateId", guestMade);

        long attached = idOf(create(client, withMine).andExpect(status().isOk()), "$.data.id");
        create(client, withOthers).andExpect(status().isNotFound());
        long fromSession = idOf(create(client, withGuestMade, guestSession).andExpect(status().isOk()), "$.data.id");

        tx.executeWithoutResult(status -> {
            assertThat(requests.findById(attached).orElseThrow().getAiEstimate().getId()).isEqualTo(mine);
            assertThat(requests.findById(fromSession).orElseThrow().getAiEstimate().getId()).isEqualTo(guestMade);
        });
        assertThat(requests.count()).isEqualTo(2);
    }

    @Test
    void anonymousVisitorsMustLogInFirst() throws Exception {
        mvc.perform(post("/api/outsourcing/requests").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json(form("요청", null))))
                .andExpect(status().isUnauthorized());
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/InquiryRoomTest.java`**

```java
package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.CreateRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.service.OutsourcingRequestService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.Races;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.service.WithdrawalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/** "문의하기"(스펙 7.5): 요청 없는 방은 의뢰인과 판매자 사이에 하나만 두고 다시 쓴다. 동시에 눌러도 하나다. */
class InquiryRoomTest extends IntegrationTestBase {

    @Autowired
    private ChatRoomRepository rooms;
    @Autowired
    private OutsourcingRequestService requestService;
    @Autowired
    private SellerProfileRepository sellers;
    @Autowired
    private WithdrawalService withdrawals;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private JdbcTemplate jdbc;

    private User client;
    private User seller;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "박지훈");
    }

    private ResultActions inquire(User as, long sellerId, Long productId) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("sellerId", sellerId);
        body.put("productId", productId);
        return mvc.perform(post("/api/chat/rooms").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private static long roomId(ResultActions result) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), "$.data.roomId"))
                .longValue();
    }

    private List<String> messages(long roomId) {
        return jdbc.queryForList("select concat(type, '|', body) from message where room_id = ? order by id", String.class, roomId);
    }

    @Test
    void anInquiryOpensOneRoomPerClientAndSellerAndReusesIt() throws Exception {
        Product product = testProducts.published(seller, "ExcelBot Pro", 29_000);

        long first = roomId(inquire(client, seller.getId(), product.getId()).andExpect(status().isOk()));
        ResultActions again = inquire(client, seller.getId(), null).andExpect(status().isOk());

        assertThat(roomId(again)).isEqualTo(first);
        again.andExpect(jsonPath("$.data.url").value("/chat/" + first));
        assertThat(messages(first)).containsExactly("SYSTEM|'ExcelBot Pro' 상품 문의로 대화를 시작했습니다.");
        tx.executeWithoutResult(status -> assertThat(rooms.findById(first).orElseThrow().getRequest()).isNull());

        long requestRoom = requestService.create(client.getId(), new CreateRequest("외주", "내용", Platform.WEB, null, null, null,
                seller.getId(), null), List.of()).roomId();
        assertThat(requestRoom).isNotEqualTo(first);
        assertThat(roomId(inquire(client, seller.getId(), null))).isEqualTo(first);
    }

    @Test
    void inquiriesSentAtTheSameMomentStillOpenOneRoom() throws Exception {
        List<Callable<Long>> clicks = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            clicks.add(() -> roomId(inquire(client, seller.getId(), null).andExpect(status().isOk())));
        }

        List<Long> roomIds = Races.run(clicks);

        assertThat(roomIds).containsOnly(roomIds.getFirst());
        assertThat(rooms.count()).isEqualTo(1);
        assertThat(messages(roomIds.getFirst())).hasSize(1);
    }

    @Test
    void inquiriesNeedAnActiveSellerOtherThanYourself() throws Exception {
        User plain = testUsers.create("plain@example.com", "회원");
        User leaving = testUsers.createSeller("leaving@example.com", "떠난 판매자");
        withdrawals.withdraw(leaving.getId(), TestUsers.PASSWORD);
        User off = testUsers.createSeller("off@example.com", "쉬는 판매자");
        tx.executeWithoutResult(status -> sellers.findByUserId(off.getId()).ifPresent(SellerProfile::stopOutsourcing));

        inquire(client, plain.getId(), null).andExpect(status().isNotFound());
        inquire(client, leaving.getId(), null).andExpect(status().isNotFound());
        inquire(seller, seller.getId(), null).andExpect(status().isForbidden());
        assertThat(rooms.count()).isZero();

        // 외주 받기를 껐어도 상품 문의는 받는다.
        inquire(client, off.getId(), null).andExpect(status().isOk());
    }

    @Test
    void theTitleOfAProductThatIsNotPublicIsNotWrittenIntoTheRoom() throws Exception {
        Product hidden = testProducts.published(seller, ProductType.SOURCE, ProductCategory.AUTOMATION, "숨긴 상품", 10_000, Product::hide);
        Product othersProduct = testProducts.published(testUsers.createSeller("other@example.com", "정하은"), "남의 상품", 10_000);

        long room = roomId(inquire(client, seller.getId(), hidden.getId()).andExpect(status().isOk()));
        long second = roomId(inquire(testUsers.create("c2@example.com", "윤서준"), seller.getId(), othersProduct.getId())
                .andExpect(status().isOk()));

        assertThat(messages(room)).containsExactly("SYSTEM|문의로 대화를 시작했습니다.");
        assertThat(messages(second)).containsExactly("SYSTEM|문의로 대화를 시작했습니다.");
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/RequestFormPageTest.java`**

```java
package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** 외주 요청서(O02 요청 작성, /outsourcing/new): 지정 요청의 제작자 카드, AI 견적 미리 채우기(스펙 7.4 외주 연결), 권한. */
class RequestFormPageTest extends IntegrationTestBase {

    private User client;
    private User seller;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "이서연");
    }

    private long estimate(User member) throws Exception {
        String body = mvc.perform(post("/api/ai/estimates").with(csrf()).with(user(testUsers.principal(member))).session(new MockHttpSession())
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("input", "미용실 예약 앱이 필요해요", "platform", "MOBILE"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return ((Number) JsonPath.read(body, "$.data.id")).longValue();
    }

    private String page(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void aDesignatedFormShowsTheSellerAndIsFilledFromTheEstimate() throws Exception {
        long id = estimate(client);

        String html = page(get("/outsourcing/new").param("sellerId", String.valueOf(seller.getId())).param("estimateId", String.valueOf(id))
                .with(user(testUsers.principal(client))));

        assertThat(html).contains("제작자에게 외주 요청", "받는 제작자", "이서연", "data-target-seller-id=\"" + seller.getId() + "\"",
                        "data-estimate-id=\"" + id + "\"", "미용실 예약 앱이 필요해요</textarea>", "₩5,700,000 ~ ₩10,100,000",
                        "value=\"5700000\"", "value=\"10100000\"", "/ai/estimate?result=" + id, "요청 보내고 대화 시작",
                        "/js/outsourcing-form.js", "/css/outsourcing.css", "min=\"2026-11-16\"")
                .containsPattern("value=\"MOBILE\"\\s+checked");
    }

    @Test
    void aPublicFormWithoutAnEstimateStartsEmpty() throws Exception {
        String html = page(get("/outsourcing/new").with(user(testUsers.principal(client))));

        assertThat(html).contains("공개 요청 올리기", "요청 등록하기", "value=\"WEB\"", "value=\"MOBILE\"", "value=\"PC\"", "value=\"OTHER\"")
                .doesNotContain("data-target-seller-id", "data-estimate-id", "받는 제작자", "checked");
    }

    @Test
    void theFormRefusesSellersWhoCannotReceiveRequestsAndOtherPeoplesEstimates() throws Exception {
        User plain = testUsers.create("plain@example.com", "회원");
        User other = testUsers.create("other@example.com", "이하은");
        long others = estimate(other);

        mvc.perform(get("/outsourcing/new").param("sellerId", String.valueOf(plain.getId())).with(user(testUsers.principal(client))))
                .andExpect(status().isNotFound());
        mvc.perform(get("/outsourcing/new").param("estimateId", String.valueOf(others)).with(user(testUsers.principal(client))))
                .andExpect(status().isNotFound());
        mvc.perform(get("/outsourcing/new").param("sellerId", String.valueOf(seller.getId())).with(user(testUsers.principal(seller))))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymousVisitorsAreSentToLogin() throws Exception {
        mvc.perform(get("/outsourcing/new")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*OutsourcingRequestApiTest' --tests '*InquiryRoomTest' --tests '*RequestFormPageTest'`

Expected: FAIL. 컴파일 오류. `InquiryRoomTest`에서 `package kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests does not exist`, `cannot find symbol` `class CreateRequest`, `class OutsourcingRequestService`가 난다. 요청 DTO와 서비스가 아직 없다(나머지 두 테스트는 HTTP로만 부르므로 이 오류에 걸리지 않는다).

- [ ] **Step 3: 구현한다**

리포지토리와 알림 종류를 먼저 고친다.

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/repository/UserRepository.java`**

```java
package kr.ac.mjc.codemarket.user.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    /**
     * 회원 행을 잠근다. 같은 의뢰인이 같은 판매자에게 "문의하기"를 동시에 눌러도 방이 하나만 생기게 줄을 세운다.
     * 요청 없는 방은 request_id가 null이라 MySQL 유일 키로 막을 수 없다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<User> findWithLockById(Long id);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/ChatRoomRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import java.time.LocalDateTime;
import java.util.Optional;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {

    /** 요청 없이 문의만 하는 방. 같은 의뢰인과 판매자 사이에 하나만 둔다(ChatRoomService가 회원 행을 잠그고 찾는다). */
    Optional<ChatRoom> findFirstByClientIdAndSellerIdAndRequestIsNullOrderByIdAsc(Long clientId, Long sellerId);

    /** 마지막 메시지 시각. 두 사람이 동시에 보내도 서로 덮어쓰지 않게 엔티티 대신 UPDATE 한 줄로 바꾼다. */
    @Modifying(flushAutomatically = true)
    @Query("update ChatRoom r set r.lastMessageAt = :now where r.id = :roomId")
    int touch(@Param("roomId") Long roomId, @Param("now") LocalDateTime now);

    /** 읽은 위치는 앞으로만 움직인다. 상대의 읽은 위치와 마지막 메시지 시각을 덮어쓰지 않게 이 칸만 바꾼다. */
    @Modifying(flushAutomatically = true)
    @Query("""
            update ChatRoom r set r.clientLastReadId = :messageId
            where r.id = :roomId and (r.clientLastReadId is null or r.clientLastReadId < :messageId)
            """)
    int markClientRead(@Param("roomId") Long roomId, @Param("messageId") Long messageId);

    @Modifying(flushAutomatically = true)
    @Query("""
            update ChatRoom r set r.sellerLastReadId = :messageId
            where r.id = :roomId and (r.sellerLastReadId is null or r.sellerLastReadId < :messageId)
            """)
    int markSellerRead(@Param("roomId") Long roomId, @Param("messageId") Long messageId);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/notification/model/NotificationType.java`**

```java
package kr.ac.mjc.codemarket.notification.model;

public enum NotificationType {
    ORDER_RECEIVED,
    /** 판매자에게: 나를 지정한 외주 요청이 왔다. 채팅방으로 연결한다. */
    REQUEST_RECEIVED,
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

요청과 응답 DTO.

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/OutsourcingRequests.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;

/** 외주 요청 API의 요청과 응답. 감싼 타입과 @NotNull을 쓴다(Jackson 3은 원시 타입 값이 빠지면 이유 없는 400을 낸다). */
public final class OutsourcingRequests {

    private OutsourcingRequests() {
    }

    /**
     * targetSellerId가 있으면 그 제작자에게만 보내는 지정 요청이고 채팅방이 함께 열린다. 없으면 게시판에 올리는 공개 요청이다.
     * aiEstimateId는 AI 견적에서 넘어왔을 때만 있다. 예산과 마감일은 고르지 않아도 된다.
     */
    public record CreateRequest(
            @NotBlank(message = "제목을 입력해 주세요.") @Size(max = 100, message = "제목은 100자까지 쓸 수 있습니다.") String title,
            @NotBlank(message = "요구사항을 입력해 주세요.") @Size(max = 5000, message = "요구사항은 5,000자까지 쓸 수 있습니다.") String body,
            @NotNull(message = "플랫폼을 골라 주세요.") Platform platform,
            @Min(value = 1000, message = "예산은 1,000원 이상으로 입력해 주세요.")
            @Max(value = 1_000_000_000, message = "예산은 10억 원까지 입력할 수 있습니다.") Long budgetMin,
            @Min(value = 1000, message = "예산은 1,000원 이상으로 입력해 주세요.")
            @Max(value = 1_000_000_000, message = "예산은 10억 원까지 입력할 수 있습니다.") Long budgetMax,
            LocalDate dueDate,
            Long targetSellerId,
            Long aiEstimateId) {
        public CreateRequest {
            title = title == null ? null : title.strip();
        }
    }

    /** roomId는 지정 요청일 때만 있다. url은 만든 뒤 옮겨 갈 화면이다(지정 요청은 채팅방, 공개 요청은 요청 상세). */
    public record Created(long id, Long roomId, String url) {
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/RequestForm.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.dto;

import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;

/**
 * 외주 요청서(O02 요청 작성, /outsourcing/new). target이 있으면 그 제작자에게 보내는 지정 요청이고, 없으면 공개 요청이다.
 * estimate가 있으면 AI 견적에서 넘어온 것이라 body, platform, 예산이 미리 채워져 있다. minDueDate는 마감일 칸의 최솟값(오늘)이다.
 */
public record RequestForm(Target target, Estimate estimate, String body, Platform platform, Long budgetMin, Long budgetMax,
        List<Platform> platforms, String minDueDate) {

    public record Target(long userId, String nickname, String initial, String headline) {
    }

    /** url은 견적 다시 보기 주소다. 본인 것이든 이 세션에서 만든 것이든 ?result로 열린다. */
    public record Estimate(long id, long minPrice, long maxPrice, String url) {
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/ChatRequests.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.dto;

import jakarta.validation.constraints.NotNull;

/** 채팅 API의 요청과 응답. */
public final class ChatRequests {

    private ChatRequests() {
    }

    /** 상품 상세와 제작자 프로필의 "문의하기". productId는 상품 상세에서 눌렀을 때만 있다. */
    public record InquiryRequest(@NotNull(message = "문의할 판매자를 골라 주세요.") Long sellerId, Long productId) {
    }

    public record RoomOpened(long roomId, String url) {
    }
}
```

서비스. `ChatLog`는 앞으로 견적, 계약, 납품도 모두 이곳을 거쳐 남긴다.

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/OutsourcingTargets.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import org.springframework.stereotype.Component;

/**
 * 외주 요청과 문의를 받을 수 있는 판매자인지 한곳에서 정한다(스펙 6.4). 판매자가 아니거나 탈퇴한 회원은 제작자로 보이지 않으므로 404다.
 * 호출하는 쪽의 트랜잭션 안에서 쓴다.
 */
@Component
public class OutsourcingTargets {

    private final SellerProfileRepository sellers;

    public OutsourcingTargets(SellerProfileRepository sellers) {
        this.sellers = sellers;
    }

    /** 외주 요청을 받을 수 있는 제작자: 활동 중인 판매자이고 외주 받기를 켰으며 요청하는 사람 본인이 아니다. */
    public SellerProfile receivable(long sellerId, long clientId) {
        SellerProfile profile = activeSeller(sellerId);
        if (sellerId == clientId) {
            throw BusinessException.forbidden("본인에게는 외주를 요청할 수 없습니다.");
        }
        if (!profile.isOutsourcingAvailable()) {
            throw BusinessException.conflict("지금은 외주를 받지 않는 제작자입니다.");
        }
        return profile;
    }

    /** 문의를 받을 수 있는 판매자: 활동 중인 판매자. 외주 받기를 껐어도 상품 문의는 받는다. */
    public SellerProfile activeSeller(long sellerId) {
        return sellers.findByUserId(sellerId)
                .filter(profile -> profile.getUser().isActive())
                .orElseThrow(() -> BusinessException.notFound("제작자를 찾을 수 없습니다."));
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ChatLog.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import java.time.Clock;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.Message;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.MessageRepository;
import org.springframework.stereotype.Component;

/**
 * 채팅방에 메시지를 남기는 유일한 곳. 메시지를 저장하고 방의 마지막 메시지 시각을 바꾼다.
 * 요청, 견적, 계약, 납품처럼 대화 밖에서 일어난 일도 시스템 메시지와 카드로 이곳을 거쳐 남긴다.
 * actorId는 그 일을 한 사람이다. 자기가 한 일의 메시지는 읽은 것으로 남겨 안 읽은 수에 들지 않게 한다(자동 처리는 null).
 * 호출하는 쪽의 트랜잭션 안에서 쓴다.
 */
@Component
public class ChatLog {

    private final MessageRepository messages;
    private final ChatRoomRepository rooms;
    private final Clock clock;

    public ChatLog(MessageRepository messages, ChatRoomRepository rooms, Clock clock) {
        this.messages = messages;
        this.rooms = rooms;
        this.clock = clock;
    }

    public Message post(Message message, Long actorId) {
        Message saved = messages.save(message);
        rooms.touch(message.getRoom().getId(), LocalDateTime.now(clock));
        if (actorId != null) {
            markRead(message.getRoom(), actorId, saved.getId());
        }
        return saved;
    }

    public Message system(ChatRoom room, String body, Long actorId) {
        return post(Message.system(room, body), actorId);
    }

    /** userId가 messageId까지 읽은 것으로 남긴다. 읽은 위치는 앞으로만 움직인다. */
    public void markRead(ChatRoom room, long userId, long messageId) {
        if (room.getClient().getId() == userId) {
            rooms.markClientRead(room.getId(), messageId);
        } else if (room.getSeller().getId() == userId) {
            rooms.markSellerRead(room.getId(), messageId);
        }
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ChatRoomService.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatRequests.RoomOpened;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 요청 없이 여는 문의 방(스펙 7.5 "상품 상세와 프로필의 문의하기는 요청 없이 채팅방만 연다").
 * 같은 의뢰인과 판매자 사이의 문의 방은 하나만 두고 다시 쓴다. request_id가 null이라 유일 키로 막을 수 없으므로
 * 의뢰인의 회원 행을 잠가 같은 사람의 동시 요청을 줄 세운다. READ COMMITTED라 잠금을 기다린 뒤에는 앞선 요청이 만든 방을 본다.
 */
@Service
public class ChatRoomService {

    private final ChatRoomRepository rooms;
    private final UserRepository users;
    private final ProductRepository products;
    private final OutsourcingTargets targets;
    private final ChatLog chatLog;

    public ChatRoomService(ChatRoomRepository rooms, UserRepository users, ProductRepository products, OutsourcingTargets targets,
            ChatLog chatLog) {
        this.rooms = rooms;
        this.users = users;
        this.products = products;
        this.targets = targets;
        this.chatLog = chatLog;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RoomOpened openInquiry(long clientId, long sellerId, Long productId) {
        User client = users.findWithLockById(clientId).orElseThrow(() -> BusinessException.notFound("회원을 찾을 수 없습니다."));
        SellerProfile seller = targets.activeSeller(sellerId);
        if (sellerId == clientId) {
            throw BusinessException.forbidden("본인에게는 문의할 수 없습니다.");
        }
        ChatRoom room = rooms.findFirstByClientIdAndSellerIdAndRequestIsNullOrderByIdAsc(clientId, sellerId).orElse(null);
        if (room == null) {
            room = rooms.save(new ChatRoom(client, seller.getUser(), null));
            chatLog.system(room, startNote(sellerId, productId), clientId);
        }
        return new RoomOpened(room.getId(), "/chat/" + room.getId());
    }

    /** 공개된 그 판매자의 상품에서 눌렀으면 상품 이름을 남겨 무엇을 묻는지 알 수 있게 한다. */
    private String startNote(long sellerId, Long productId) {
        if (productId == null) {
            return "문의로 대화를 시작했습니다.";
        }
        return products.findById(productId)
                .filter(p -> p.getSeller().getId() == sellerId && p.getStatus() == ProductStatus.PUBLISHED)
                .map(p -> "'%s' 상품 문의로 대화를 시작했습니다.".formatted(p.getTitle()))
                .orElse("문의로 대화를 시작했습니다.");
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/OutsourcingRequestService.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import kr.ac.mjc.codemarket.ai.model.AiEstimate;
import kr.ac.mjc.codemarket.ai.repository.AiEstimateRepository;
import kr.ac.mjc.codemarket.ai.service.AiEstimateQueryService;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.CreateRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.Created;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 외주 요청(스펙 7.5). 지정 요청은 요청과 채팅방을 함께 만들고 제작자에게 알린다. 공개 요청은 게시판에 올라가 제안을 받는다.
 * 요청 제목과 본문은 공개 게시판에도 보이고 계약 전이므로 연락처를 가려 저장한다(ContactMasker).
 */
@Service
public class OutsourcingRequestService {

    private final OutsourcingRequestRepository requests;
    private final ChatRoomRepository rooms;
    private final UserRepository users;
    private final AiEstimateRepository estimates;
    private final AiEstimateQueryService aiQueries;
    private final OutsourcingTargets targets;
    private final ChatLog chatLog;
    private final NotificationService notifications;
    private final Clock clock;

    public OutsourcingRequestService(OutsourcingRequestRepository requests, ChatRoomRepository rooms, UserRepository users,
            AiEstimateRepository estimates, AiEstimateQueryService aiQueries, OutsourcingTargets targets, ChatLog chatLog,
            NotificationService notifications, Clock clock) {
        this.requests = requests;
        this.rooms = rooms;
        this.users = users;
        this.estimates = estimates;
        this.aiQueries = aiQueries;
        this.targets = targets;
        this.chatLog = chatLog;
        this.notifications = notifications;
        this.clock = clock;
    }

    /**
     * AI 견적을 붙이려면 그 견적을 읽을 수 있어야 한다: 본인 것이거나 이 세션에서 만든 견적(AiEstimateQueryService.prefill의 규칙, 아니면 404).
     * sessionEstimateIds는 AiSessionEstimates.ids(세션)이다.
     */
    @Transactional
    public Created create(long clientId, CreateRequest form, Collection<Long> sessionEstimateIds) {
        if (form.dueDate() != null && form.dueDate().isBefore(LocalDate.now(clock))) {
            throw BusinessException.badRequest("희망 마감일은 오늘이나 그 뒤로 골라 주세요.");
        }
        User target = form.targetSellerId() == null ? null : targets.receivable(form.targetSellerId(), clientId).getUser();
        AiEstimate estimate = null;
        if (form.aiEstimateId() != null) {
            aiQueries.prefill(form.aiEstimateId(), clientId, sessionEstimateIds);
            estimate = estimates.getReferenceById(form.aiEstimateId());
        }
        User client = users.findById(clientId).orElseThrow(() -> BusinessException.notFound("회원을 찾을 수 없습니다."));
        OutsourcingRequest request = requests.save(new OutsourcingRequest(client, target, ContactMasker.mask(form.title()).text(),
                ContactMasker.mask(form.body()).text(), form.platform(), form.budgetMin(), form.budgetMax(), form.dueDate(), estimate));
        if (target == null) {
            return new Created(request.getId(), null, "/outsourcing/" + request.getId());
        }
        ChatRoom room = rooms.save(new ChatRoom(client, target, request));
        chatLog.system(room, "%s님이 외주를 요청했습니다: %s".formatted(client.getNickname(), request.getTitle()), clientId);
        notifications.notify(target.getId(), NotificationType.REQUEST_RECEIVED,
                "%s님이 '%s' 외주를 요청했습니다.".formatted(client.getNickname(), request.getTitle()), "/chat/" + room.getId());
        return new Created(request.getId(), room.getId(), "/chat/" + room.getId());
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/RequestFormService.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.ai.dto.EstimatePrefill;
import kr.ac.mjc.codemarket.ai.service.AiEstimateQueryService;
import kr.ac.mjc.codemarket.outsourcing.dto.RequestForm;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 외주 요청서 화면의 값. sellerId가 있으면 외주를 받을 수 있는 제작자여야 하고(OutsourcingTargets), estimateId가 있으면
 * AiEstimateQueryService.prefill로 설명, 플랫폼, 예상 금액을 미리 채운다(본인 것이거나 이 세션의 견적, 아니면 404).
 */
@Service
public class RequestFormService {

    private static final List<Platform> PLATFORMS = List.of(Platform.WEB, Platform.MOBILE, Platform.PC, Platform.OTHER);

    private final OutsourcingTargets targets;
    private final AiEstimateQueryService aiQueries;
    private final Clock clock;

    public RequestFormService(OutsourcingTargets targets, AiEstimateQueryService aiQueries, Clock clock) {
        this.targets = targets;
        this.aiQueries = aiQueries;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public RequestForm form(long viewerId, Long sellerId, Long estimateId, Collection<Long> sessionEstimateIds) {
        RequestForm.Target target = null;
        if (sellerId != null) {
            SellerProfile profile = targets.receivable(sellerId, viewerId);
            User seller = profile.getUser();
            target = new RequestForm.Target(seller.getId(), seller.getNickname(), SellerCard.initialOf(seller.getNickname()),
                    profile.getHeadline());
        }
        String today = LocalDate.now(clock).toString();
        if (estimateId == null) {
            return new RequestForm(target, null, "", null, null, null, PLATFORMS, today);
        }
        EstimatePrefill prefill = aiQueries.prefill(estimateId, viewerId, sessionEstimateIds);
        RequestForm.Estimate estimate = new RequestForm.Estimate(prefill.estimateId(), prefill.minPrice(), prefill.maxPrice(),
                "/ai/estimate?result=" + prefill.estimateId());
        return new RequestForm(target, estimate, prefill.input(), prefill.platform(), prefill.minPrice(), prefill.maxPrice(),
                PLATFORMS, today);
    }
}
```

컨트롤러.

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/OutsourcingPageController.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.controller;

import jakarta.servlet.http.HttpServletRequest;
import kr.ac.mjc.codemarket.ai.controller.AiSessionEstimates;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.outsourcing.service.RequestFormService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 외주 화면(O02). /outsourcing/new는 회원만 연다(SecurityConfig). sellerId가 있으면 그 제작자에게 보내는 지정 요청서,
 * estimateId가 있으면 AI 견적의 설명과 금액을 미리 채운 요청서다.
 */
@Controller
public class OutsourcingPageController {

    private final RequestFormService forms;

    public OutsourcingPageController(RequestFormService forms) {
        this.forms = forms;
    }

    @GetMapping("/outsourcing/new")
    public String newRequest(@RequestParam(required = false) Long sellerId, @RequestParam(required = false) Long estimateId,
            @AuthenticationPrincipal UserPrincipal principal, HttpServletRequest http, Model model) {
        model.addAttribute("form", forms.form(principal.getId(), sellerId, estimateId, AiSessionEstimates.ids(http.getSession(false))));
        return "outsourcing/request-form";
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/OutsourcingApiController.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import kr.ac.mjc.codemarket.ai.controller.AiSessionEstimates;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.CreateRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.Created;
import kr.ac.mjc.codemarket.outsourcing.service.OutsourcingRequestService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** 외주 요청 API(스펙 8.2). 로그인은 SecurityConfig가, 누가 무엇을 할 수 있는지는 서비스가 확인한다. */
@RestController
public class OutsourcingApiController {

    private final OutsourcingRequestService requests;

    public OutsourcingApiController(OutsourcingRequestService requests) {
        this.requests = requests;
    }

    @PostMapping("/api/outsourcing/requests")
    public ApiResponse<Created> create(@Valid @RequestBody CreateRequest request, @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest http) {
        return ApiResponse.ok(requests.create(principal.getId(), request, AiSessionEstimates.ids(http.getSession(false))));
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/ChatApiController.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.controller;

import jakarta.validation.Valid;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatRequests.InquiryRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatRequests.RoomOpened;
import kr.ac.mjc.codemarket.outsourcing.service.ChatRoomService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** 채팅 API(스펙 8.2). 대화 당사자인지는 서비스가 확인하고, 아니면 방이 있는지도 알리지 않는다(404). */
@RestController
public class ChatApiController {

    private final ChatRoomService rooms;

    public ChatApiController(ChatRoomService rooms) {
        this.rooms = rooms;
    }

    /** "문의하기": 요청 없이 판매자와의 방을 연다. 이미 있으면 그 방을 돌려준다. */
    @PostMapping("/api/chat/rooms")
    public ApiResponse<RoomOpened> openInquiry(@Valid @RequestBody InquiryRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(rooms.openInquiry(principal.getId(), request.sellerId(), request.productId()));
    }
}
```

화면. 시안 `design/outsourcing.html`의 작성 탭을 옮겼다(첨부, 임시 저장, 동의 체크박스, "요청 방식" 라디오는 뺐다).

**`codemarket/src/main/resources/templates/outsourcing/request-form.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head('외주 요청서', '/css/outsourcing.css')}"></head>
<body>
<header th:replace="~{layout/fragments :: gnb('outsourcing')}"></header>

<main class="container page" th:with="f=${form}">
  <div class="crumbs small muted mb-8"><a th:href="@{/outsourcing}">외주</a> › 요청 작성</div>
  <h1 class="page-title" th:text="${f.target != null} ? '제작자에게 외주 요청' : '공개 요청 올리기'">공개 요청 올리기</h1>
  <p class="page-desc" th:if="${f.target != null}">요청을 보내면 제작자와의 채팅방이 바로 열립니다. 채팅에서 요구사항을 맞추고 견적을 받으세요.</p>
  <p class="page-desc" th:if="${f.target == null}">게시판에 올리면 여러 제작자가 금액과 메시지로 제안합니다. 마음에 드는 제안을 고르면 채팅이 열립니다.</p>

  <div class="layout-aside">
    <form class="card card-pad" id="request-form" novalidate
          th:data-target-seller-id="${f.target?.userId}" th:data-estimate-id="${f.estimate?.id}">
      <div th:if="${f.estimate != null}" class="alert alert-ai mb-24"><span>✦</span>
        <div><b>AI 견적에서 가져온 내용</b>이 미리 채워졌어요. 예상 견적
          <b th:text="'₩' + ${#numbers.formatInteger(f.estimate.minPrice, 1, 'COMMA')} + ' ~ ₩' + ${#numbers.formatInteger(f.estimate.maxPrice, 1, 'COMMA')}">₩5,700,000 ~ ₩10,100,000</b>도
          요청서에 함께 첨부됩니다. <a th:href="@{${f.estimate.url}}" class="underline">견적 다시 보기</a></div>
      </div>

      <div th:if="${f.target != null}" class="request-target mb-24">
        <span class="avatar" th:text="${f.target.initial}" aria-hidden="true">이</span>
        <div>
          <div class="xs muted">받는 제작자</div>
          <a th:href="@{/creators/{id}(id=${f.target.userId})}" class="bold" th:text="${f.target.nickname}">이서연</a>
          <div class="small muted" th:text="${f.target.headline}">웹 · 커머스 전문</div>
        </div>
      </div>

      <div class="field">
        <label class="label" for="title">요청 제목<span class="req">*</span></label>
        <input id="title" class="input" maxlength="100" required placeholder="예: 미용실 예약 관리 앱 제작">
      </div>

      <div class="field">
        <label class="label" for="body">요구사항<span class="req">*</span></label>
        <textarea id="body" class="textarea request-body" maxlength="5000" required th:text="${f.body}"
                  placeholder="누가 쓰는지, 꼭 필요한 기능, 참고하는 서비스를 적어 주세요."></textarea>
        <span class="hint">계약 전에는 전화번호, 이메일, 계좌번호, 메신저 ID가 자동으로 가려집니다.</span>
      </div>

      <div class="field">
        <span class="label" id="platform-label">플랫폼<span class="req">*</span></span>
        <div class="row wrap" role="radiogroup" aria-labelledby="platform-label">
          <label class="chip pick-chip" th:each="p : ${f.platforms}">
            <input type="radio" name="platform" class="visually-hidden" th:value="${p.name()}" th:checked="${f.platform == p}">
            <span th:text="${p.label}">웹</span>
          </label>
        </div>
      </div>

      <div class="grid grid-2">
        <div class="field">
          <span class="label" id="budget-label">예산 범위 <span class="subtle small">(선택)</span></span>
          <div class="budget-range" role="group" aria-labelledby="budget-label">
            <input id="budget-min" type="number" class="input" min="1000" step="10000" inputmode="numeric" aria-label="최소 예산(원)" th:value="${f.budgetMin}">
            <span class="muted">~</span>
            <input id="budget-max" type="number" class="input" min="1000" step="10000" inputmode="numeric" aria-label="최대 예산(원)" th:value="${f.budgetMax}">
          </div>
          <span class="hint">원 단위</span>
        </div>
        <div class="field">
          <label class="label" for="due-date">희망 마감일 <span class="subtle small">(선택)</span></label>
          <input id="due-date" type="date" class="input" th:min="${f.minDueDate}">
        </div>
      </div>

      <p class="small muted mb-16" th:if="${f.target == null}">특정 제작자에게만 맡기려면 <a th:href="@{/creators}" class="underline">제작자 프로필</a>에서 "외주 요청"을 누르세요.</p>
      <p class="small muted mb-16" th:if="${f.target != null}">여러 제작자에게 제안을 받으려면
        <a th:href="${f.estimate != null} ? @{/outsourcing/new(estimateId=${f.estimate.id})} : @{/outsourcing/new}" class="underline">공개 요청으로 올리세요</a>.</p>

      <div class="row" style="justify-content:flex-end">
        <button type="submit" class="btn btn-primary btn-lg" th:text="${f.target != null} ? '요청 보내고 대화 시작' : '요청 등록하기'">요청 등록하기</button>
      </div>
    </form>

    <aside class="stack sticky">
      <div class="card card-pad">
        <h3 class="bold mb-16" style="font-size:16px">진행 순서</h3>
        <div class="steps">
          <div class="step current"><div class="step-dot">1</div><div><b class="small">요청 등록</b><div class="xs muted">공개 또는 지정</div></div></div>
          <div class="step"><div class="step-dot">2</div><div><b class="small">제안 · 채팅</b><div class="xs muted">제작자와 요구사항 조율</div></div></div>
          <div class="step"><div class="step-dot">3</div><div><b class="small">견적 수락 · 계약 동의</b><div class="xs muted">계약서 자동 생성</div></div></div>
          <div class="step"><div class="step-dot">4</div><div><b class="small">결제 · 단계별 승인</b><div class="xs muted">승인한 단계만큼 정산</div></div></div>
        </div>
      </div>
      <div class="alert alert-info small"><span>🔒</span><div>결제한 대금은 사이트가 보관하고, 승인한 단계만큼만 제작자에게 정산됩니다. 테스트 결제라 실제 돈은 움직이지 않습니다.</div></div>
    </aside>
  </div>
</main>

<footer th:replace="~{layout/fragments :: footer}"></footer>
<script th:src="@{/js/outsourcing-form.js}"></script>
</body>
</html>
```

**`codemarket/src/main/resources/static/js/outsourcing-form.js`**

```javascript
/* 외주 요청서(O02 요청 작성). 지정 요청이면 채팅방으로, 공개 요청이면 요청 상세로 옮겨 간다. */
document.addEventListener("DOMContentLoaded", () => {
  const form = document.getElementById("request-form");
  if (!form) return;

  const value = (id) => document.getElementById(id).value;
  const amount = (id) => (value(id).trim() === "" ? null : Number(value(id)));
  const idOf = (name) => (form.dataset[name] ? Number(form.dataset[name]) : null);

  form.addEventListener("submit", (e) => {
    e.preventDefault();
    api.busy(form.querySelector("[type=submit]"), async () => {
      const platform = form.querySelector('input[name="platform"]:checked');
      const created = await api.post("/api/outsourcing/requests", {
        title: value("title"),
        body: value("body"),
        platform: platform ? platform.value : null,
        budgetMin: amount("budget-min"),
        budgetMax: amount("budget-max"),
        dueDate: value("due-date") || null,
        targetSellerId: idOf("targetSellerId"),
        aiEstimateId: idOf("estimateId"),
      });
      location.href = created.url;
      // 옮겨 가는 동안 버튼을 막아 둔다. 두 번 눌러 요청이 둘 생기지 않게 한다.
      await new Promise(() => {});
    });
  });
});
```

**`codemarket/src/main/resources/static/css/outsourcing.css`**

```css
/* 외주(O02 요청서). 시안 outsourcing.html의 작성 탭을 옮기고, 플랫폼 라디오 칩과 받는 제작자 카드를 더했다. */
.underline { text-decoration: underline; }
.request-body { min-height: 200px; }
/* 플랫폼은 하나만 고른다. 입력은 숨기고 칩 모양 라벨을 누른다(포커스 표시는 style.css의 label:has 규칙). */
.pick-chip { position: relative; }
.pick-chip:has(input:checked) { border-color: var(--primary); color: var(--primary); background: var(--primary-50); }
.budget-range { display: grid; grid-template-columns: minmax(0, 1fr) auto minmax(0, 1fr); gap: 8px; align-items: center; }
.request-target { display: flex; gap: 12px; align-items: center; padding: 14px 16px; border: 1px solid var(--border);
  border-radius: var(--radius); background: var(--bg-subtle); }
.request-target > div { min-width: 0; overflow-wrap: anywhere; }
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*OutsourcingRequestApiTest' --tests '*InquiryRoomTest' --tests '*RequestFormPageTest'`

Expected: `BUILD SUCCESSFUL`, 15개 통과

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 556개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 외주 요청서와 지정 요청, 문의 방 추가"
```

---

### Task 3: 채팅(O03)

대화 당사자만 여는 채팅 화면과 메시지 API를 만든다(스펙 7.5 채팅, 8.2, 10장).

- `/chat`, `/chat/{roomId}`: 왼쪽 대화 목록(최근 메시지 순 100개, 미리 보기, 안 읽은 수, "계약명 · 상태"·"요청 제목 · 협의 중"·"문의" 배지), 가운데 방(상대 이름과 제작자 프로필 링크, 요청서 카드, 결제 전 가림 안내, 메시지, 입력 칸), 오른쪽 계약 요약(진행률, 지급 완료, 보관 중, 계약 화면 링크). 남의 방은 관리자도 404다. 좁은 화면(720px 이하)에서는 `/chat`이 목록, `/chat/{id}`가 방(← 목록)이다. 그리드 칸의 기본 최소 높이 때문에 긴 대화가 입력 칸을 화면 밖으로 밀지 않도록 칸마다 안에서 스크롤되게 한다.
- `GET /api/chat/rooms/{id}/messages?after=`: `after`가 0이면 최근 300개, 아니면 그 뒤를 300개까지, 모두 오래된 것부터. 견적·계약·납품 카드는 지금 상태를 함께 싣는다(`MessageView`).
- `POST /api/chat/rooms/{id}/messages {body | fileId}`: 2,000자, 빈 글 400, 글과 파일을 함께 보내면 400. 결제가 끝난 계약이 없는 방이면 가려서 저장하고 `masked`를 남긴다. 파일은 본인이 올린 비공개 파일만. 상대가 탈퇴했으면 409.
- `POST /api/chat/rooms/{id}/read {lastMessageId}`: 그 메시지까지 읽음(방의 마지막 메시지보다 큰 값은 마지막까지만, 뒤로 가지 않는다).
- `GET /api/files/{id}/download`: 채팅·납품 파일. 올린 사람, 그 파일이 오간 방의 당사자, 그 파일을 납품받은 계약의 당사자만 첨부 파일로 받는다. 공개 이미지와 그 밖은 404.
- `chat.js`: 처음에 최근 메시지를 그리고 3초마다 새 메시지를 가져온다(탭이 보일 때만). 견적·계약·납품·시스템 메시지가 오면 카드의 상태가 바뀌었을 수 있으므로 전체를 다시 그린다. 가린 자리(`***`)를 강조한다. 견적 카드의 "수락"·"거절"은 의뢰인에게만 보이고 Task 4의 API를 부른다(그 전에는 검토 중 견적이 생기지 않는다). 다른 스크립트가 `chat:refresh` 이벤트를 보내면 바로 다시 그린다(Task 4의 견적 보내기).
- O01과 M02: "💬 문의하기"(`inquiry.js`, 로그인하지 않았으면 로그인 뒤 돌아온다), O01의 "외주 요청"·"외주 요청하기"(외주 받기를 켠 판매자). 본인 프로필과 본인 상품에는 보이지 않는다.

테스트 준비로 `TestOutsourcing`(문의 방, 지정 요청 방, 엔티티로 만든 결제된 계약)을 만들어 `TestSupportConfig`에 등록한다.

**Files:**
- Create (test): `codemarket/src/test/java/kr/ac/mjc/codemarket/support/TestOutsourcing.java`
- Modify (test): `codemarket/src/test/java/kr/ac/mjc/codemarket/support/TestSupportConfig.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/ContractStatus.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/MessageRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/DeliveryRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/ContractRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/ChatRoomRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/ChatRequests.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/MessageView.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/ChatPage.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/OutsourcingLabels.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/QuoteItems.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ChatAccess.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/MessageViews.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ChatService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ChatQueryService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ChatFileService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/ChatFileController.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/ChatPageController.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/ChatApiController.java`
- Create: `codemarket/src/main/resources/templates/chat/chat.html`
- Create: `codemarket/src/main/resources/static/js/chat.js`
- Create: `codemarket/src/main/resources/static/css/chat.css`
- Create: `codemarket/src/main/resources/static/js/inquiry.js`
- Modify: `codemarket/src/main/resources/templates/user/creator.html`
- Modify: `codemarket/src/main/resources/templates/market/detail.html`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/ChatApiTest.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/ChatFileTest.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/ChatPageTest.java`

**Interfaces:**
- Consumes: Task 1의 `ContactMasker`; Task 2의 `ChatLog`, `ChatRoomService`, `OutsourcingRequestService`, `ChatRequests`, `ChatRoomRepository`; 2단계의 `FileResponses.attachment`, `FileStorage`, `order.dto.DownloadFile(String storageKey, String filename)`
- Produces: `ContractStatus.PAID`(`IN_PROGRESS`, `COMPLETED`), `ContractStatus.OPEN`(`DRAFT`, `PENDING_PAYMENT`, `IN_PROGRESS`)
- Produces: `MessageRepository.findTop300ByRoomIdOrderByIdDesc`, `findTop300ByRoomIdAndIdGreaterThanOrderByIdAsc`, `findMaxIdByRoomId(Long) → Optional<Long>`, `findLatestInRooms(Collection<Long>)`, `countUnread(Collection<Long> roomIds, Long userId) → List<RoomUnread(getRoomId, getUnread)>`, `existsFileForMember(Long fileId, Long userId)`; `DeliveryRepository.existsFileForParty(Long fileId, Long userId)`; `ContractRepository.existsByRoomIdAndStatusIn(Long, Collection<ContractStatus>)`, `findByRoomIdInAndStatusNotOrderByIdDesc`; `ChatRoomRepository.findForMember(Long userId, Pageable)`
- Produces: `ChatRequests.SendRequest(String body, Long fileId)`, `ChatRequests.ReadRequest(Long lastMessageId)`
- Produces: `MessageView(long id, String type, boolean mine, String sender, String body, boolean masked, String date, String time, FileView file, QuoteCard quote, ContractCard contract, DeliveryCard delivery)`와 안의 레코드(`FileView(id, name, size, url)`, `QuoteCard(..., boolean canRespond)`, `ContractCard`, `DeliveryCard`)
- Produces: `ChatPage(List<RoomRow> rooms, long unreadTotal, Room room)`, `Room(..., boolean counterpartActive, boolean masking, boolean seller, boolean canQuote, RequestInfo request, ContractInfo contract)`
- Produces: `OutsourcingLabels.won(long)`, `budget(Long, Long)`, `requestStatus/requestBadge`, `quoteStatus/quoteBadge`, `contractStatus/contractBadge`, `milestoneStatus/milestoneBadge`
- Produces: `QuoteItems.read(String json) → List<QuoteMilestone>`, `write(List<QuoteMilestone>) → String`
- Produces: `ChatAccess.room(long roomId, long viewerId) → ChatRoom`(404), 정적 `counterpart(ChatRoom, long)`, `self(ChatRoom, long)`
- Produces: `MessageViews.of(Message, long viewerId) → MessageView`, 정적 `MessageViews.file(StoredFile) → FileView`, `MessageViews.TIME`
- Produces: `ChatService.messages(long roomId, long viewerId, long after)`, `send(long roomId, long senderId, SendRequest) → MessageView`, `markRead(long roomId, long viewerId, long lastMessageId)`; `ChatQueryService.page(long viewerId, Long roomId) → ChatPage`, 정적 `contractInfo(Contract)`; `ChatFileService.prepare(long fileId, long viewerId) → DownloadFile`
- Produces: `GET /chat`, `GET /chat/{roomId}`, `GET·POST /api/chat/rooms/{id}/messages`, `POST /api/chat/rooms/{id}/read`, `GET /api/files/{id}/download`; `chat.js`의 `chat:refresh` 이벤트
- Produces (test): `TestOutsourcing.inquiryRoom(User client, User seller) → long`, `requestRoom(User client, User seller, String title) → long`, `paidContract(long roomId) → long`(설계 600,000원·개발 400,000원, 진행 중)

- [ ] **Step 1: 실패하는 테스트를 작성한다**

테스트 도우미를 만들고 등록한다.

**`codemarket/src/test/java/kr/ac/mjc/codemarket/support/TestOutsourcing.java`**

```java
package kr.ac.mjc.codemarket.support;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.CreateRequest;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.model.Quote;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteMilestone;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.QuoteRepository;
import kr.ac.mjc.codemarket.outsourcing.service.ChatRoomService;
import kr.ac.mjc.codemarket.outsourcing.service.OutsourcingRequestService;
import kr.ac.mjc.codemarket.outsourcing.service.QuoteItems;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.transaction.support.TransactionTemplate;

/** 외주 테스트의 준비 도우미. 채팅방과 계약을 만든다. */
public class TestOutsourcing {

    private final ChatRoomService chatRooms;
    private final OutsourcingRequestService requests;
    private final ChatRoomRepository rooms;
    private final QuoteRepository quotes;
    private final ContractRepository contracts;
    private final QuoteItems quoteItems;
    private final TransactionTemplate tx;
    private final Clock clock;

    public TestOutsourcing(ChatRoomService chatRooms, OutsourcingRequestService requests, ChatRoomRepository rooms, QuoteRepository quotes,
            ContractRepository contracts, QuoteItems quoteItems, TransactionTemplate tx, Clock clock) {
        this.chatRooms = chatRooms;
        this.requests = requests;
        this.rooms = rooms;
        this.quotes = quotes;
        this.contracts = contracts;
        this.quoteItems = quoteItems;
        this.tx = tx;
        this.clock = clock;
    }

    /** 요청 없는 문의 방("문의하기"). */
    public long inquiryRoom(User client, User seller) {
        return chatRooms.openInquiry(client.getId(), seller.getId(), null).roomId();
    }

    /** 지정 요청과 그 채팅방. 방 id를 돌려준다. */
    public long requestRoom(User client, User seller, String title) {
        return requests.create(client.getId(), new CreateRequest(title, title + " 요구사항", Platform.WEB, 1_000_000L, 2_000_000L, null,
                seller.getId(), null), List.of()).roomId();
    }

    /**
     * 두 단계(설계 600,000원, 개발 400,000원)짜리 견적을 수락하고 양측이 동의해 결제까지 끝낸 진행 중 계약. 서비스를 거치지 않고
     * 엔티티로 만든다(결제 기록과 알림은 없다). 계약 id를 돌려준다.
     */
    public long paidContract(long roomId) {
        return tx.execute(status -> {
            ChatRoom room = rooms.findById(roomId).orElseThrow();
            List<QuoteMilestone> items = List.of(new QuoteMilestone("설계", "화면 설계", 600_000, null),
                    new QuoteMilestone("개발", "기능 개발", 400_000, null));
            Quote quote = quotes.save(new Quote(room, room.getSeller(), 1_000_000, quoteItems.write(items), 1, "소스코드"));
            quote.accept();
            Contract contract = contracts.save(Contract.fromQuote(quote, room, "테스트 계약", "약관", items));
            LocalDateTime now = LocalDateTime.now(clock);
            contract.agree(room.getClient().getId(), now);
            contract.agree(room.getSeller().getId(), now);
            contract.markPaid(new BigDecimal("0.10"), now);
            return contract.getId();
        });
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
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.QuoteRepository;
import kr.ac.mjc.codemarket.outsourcing.service.ChatRoomService;
import kr.ac.mjc.codemarket.outsourcing.service.OutsourcingRequestService;
import kr.ac.mjc.codemarket.outsourcing.service.QuoteItems;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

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

    /** ClaudeAiEstimator 대신 쓴다. 테스트는 실제 AI를 부르지 않는다. */
    @Bean
    @Primary
    public FakeAiEstimator fakeAiEstimator() {
        return new FakeAiEstimator();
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

    @Bean
    public TestOutsourcing testOutsourcing(ChatRoomService chatRooms, OutsourcingRequestService requests, ChatRoomRepository rooms,
            QuoteRepository quotes, ContractRepository contracts, QuoteItems quoteItems, TransactionTemplate tx, Clock clock) {
        return new TestOutsourcing(chatRooms, requests, rooms, quotes, contracts, quoteItems, tx, clock);
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/ChatApiTest.java`**

```java
package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.Message;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.MessageRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.service.WithdrawalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/** 채팅 메시지(스펙 7.5): 당사자만, 3초 폴링의 after, 결제 전 연락처 가림, 2,000자, 탈퇴한 상대, 읽은 위치. */
class ChatApiTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private ChatRoomRepository rooms;
    @Autowired
    private MessageRepository messages;
    @Autowired
    private WithdrawalService withdrawals;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private JdbcTemplate jdbc;

    private User client;
    private User seller;
    private long roomId;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "이서연");
        roomId = outsourcing.requestRoom(client, seller, "미용실 예약 앱");
    }

    private ResultActions send(User as, Map<String, Object> body) throws Exception {
        return mvc.perform(post("/api/chat/rooms/" + roomId + "/messages").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private ResultActions say(User as, String text) throws Exception {
        return send(as, Map.of("body", text));
    }

    private ResultActions poll(User as, long after) throws Exception {
        return mvc.perform(get("/api/chat/rooms/" + roomId + "/messages").param("after", String.valueOf(after))
                .with(user(testUsers.principal(as))));
    }

    private ResultActions read(User as, long lastMessageId) throws Exception {
        return mvc.perform(post("/api/chat/rooms/" + roomId + "/read").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("lastMessageId", lastMessageId))));
    }

    private static long id(ResultActions result) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), "$.data.id")).longValue();
    }

    private ChatRoom room() {
        return rooms.findById(roomId).orElseThrow();
    }

    @Test
    void partiesExchangeMessagesAndPollingReturnsOnlyNewOnes() throws Exception {
        long first = id(say(client, "안녕하세요. 요청서 보셨나요?").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.type").value("TEXT"))
                .andExpect(jsonPath("$.data.mine").value(true))
                .andExpect(jsonPath("$.data.masked").value(false))
                .andExpect(jsonPath("$.data.date").value("2026년 11월 16일 (월)"))
                .andExpect(jsonPath("$.data.time").value("오전 10:00")));

        poll(seller, 0).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].type").value("SYSTEM"))
                .andExpect(jsonPath("$.data[0].sender").doesNotExist())
                .andExpect(jsonPath("$.data[1].id").value(first))
                .andExpect(jsonPath("$.data[1].mine").value(false))
                .andExpect(jsonPath("$.data[1].sender").value("김민준"))
                .andExpect(jsonPath("$.data[1].body").value("안녕하세요. 요청서 보셨나요?"));

        long reply = id(say(seller, "네, 견적 드릴게요.").andExpect(status().isOk()));
        poll(client, first).andExpect(jsonPath("$.data.length()").value(1)).andExpect(jsonPath("$.data[0].id").value(reply));
        poll(client, reply).andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void outsidersAndAdminsCannotSeeOrWriteToTheRoom() throws Exception {
        User outsider = testUsers.create("outsider@example.com", "윤서준");
        User admin = testUsers.createAdmin("admin@example.com", "운영자");
        long before = messages.count();

        for (User stranger : List.of(outsider, admin)) {
            poll(stranger, 0).andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("대화방을 찾을 수 없습니다."));
            say(stranger, "끼어들기").andExpect(status().isNotFound());
            read(stranger, 1).andExpect(status().isNotFound());
        }
        mvc.perform(get("/api/chat/rooms/" + roomId + "/messages")).andExpect(status().isUnauthorized());

        assertThat(messages.count()).isEqualTo(before);
    }

    @Test
    void contactDetailsAreMaskedBeforePaymentAndTheOriginalIsNotStored() throws Exception {
        say(client, "제 번호는 010-1234-5678이고 메일은 salon@gmail.com 입니다").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.body").value("제 번호는 ***이고 메일은 *** 입니다"))
                .andExpect(jsonPath("$.data.masked").value(true));

        assertThat(jdbc.queryForObject("select count(*) from message where body like '%5678%' or body like '%salon@%'", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from message where masked = true", Long.class)).isEqualTo(1);
    }

    @Test
    void nothingIsMaskedOnceTheRoomHasAPaidContract() throws Exception {
        outsourcing.paidContract(roomId);

        say(seller, "급한 일은 010-1234-5678로 전화 주세요").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.body").value("급한 일은 010-1234-5678로 전화 주세요"))
                .andExpect(jsonPath("$.data.masked").value(false));
    }

    @Test
    void messagesAreAtMost2000CharactersAndNotBlank() throws Exception {
        say(client, "가".repeat(2001)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("메시지는 2,000자까지 보낼 수 있습니다."));
        say(client, "   ").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("메시지를 입력해 주세요."));
        Map<String, Object> both = new HashMap<>();
        both.put("body", "파일도 같이");
        both.put("fileId", testProducts.productFile(client, "a.txt", "내용").getId());
        send(client, both).andExpect(status().isBadRequest());

        say(client, "가".repeat(2000)).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select count(*) from message where type = 'TEXT'", Long.class)).isEqualTo(1);
    }

    @Test
    void nobodyCanWriteToAMemberWhoHasWithdrawn() throws Exception {
        say(client, "마지막 인사").andExpect(status().isOk());
        withdrawals.withdraw(client.getId(), TestUsers.PASSWORD);

        say(seller, "계세요?").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("탈퇴한 회원에게는 메시지를 보낼 수 없습니다."));
        poll(seller, 0).andExpect(status().isOk()).andExpect(jsonPath("$.data[1].sender").value("탈퇴한 회원"));
    }

    @Test
    void readPositionsMoveForwardOnlyAndStopAtTheLastMessage() throws Exception {
        long first = id(say(client, "첫 메시지"));
        long second = id(say(client, "두 번째"));
        assertThat(room().getClientLastReadId()).isEqualTo(second);
        assertThat(room().getSellerLastReadId()).isNull();

        read(seller, first).andExpect(status().isOk());
        assertThat(room().getSellerLastReadId()).isEqualTo(first);
        read(seller, 1).andExpect(status().isOk());
        assertThat(room().getSellerLastReadId()).isEqualTo(first);
        read(seller, second + 1000).andExpect(status().isOk());
        assertThat(room().getSellerLastReadId()).isEqualTo(second);
        assertThat(room().getClientLastReadId()).isEqualTo(second);
    }

    @Test
    void theFirstLoadReturnsTheLatest300MessagesOldestFirst() throws Exception {
        tx.executeWithoutResult(status -> {
            ChatRoom room = rooms.findById(roomId).orElseThrow();
            List<Message> many = new ArrayList<>();
            for (int i = 1; i <= 305; i++) {
                many.add(Message.text(room, room.getClient(), "메시지 " + i, false));
            }
            messages.saveAll(many);
        });

        poll(seller, 0).andExpect(jsonPath("$.data.length()").value(300))
                .andExpect(jsonPath("$.data[0].body").value("메시지 6"))
                .andExpect(jsonPath("$.data[299].body").value("메시지 305"));
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/ChatFileTest.java`**

```java
package kr.ac.mjc.codemarket.outsourcing;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.Delivery;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.DeliveryRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/** 채팅·납품 파일(스펙 8.2, 10장): 내가 올린 비공개 파일만 보내고, 대화·계약 당사자만 첨부 파일로 내려받는다. */
class ChatFileTest extends IntegrationTestBase {

    private static final byte[] CONTENT = "요구사항 문서".getBytes(StandardCharsets.UTF_8);

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private DeliveryRepository deliveries;
    @Autowired
    private StoredFileRepository files;
    @Autowired
    private TransactionTemplate tx;

    private User client;
    private User seller;
    private User outsider;
    private long roomId;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "이서연");
        outsider = testUsers.create("outsider@example.com", "윤서준");
        roomId = outsourcing.inquiryRoom(client, seller);
    }

    private long upload(User as, String purpose) throws Exception {
        String body = mvc.perform(multipart("/api/files").file(new MockMultipartFile("file", "요구사항.pdf", "application/pdf", CONTENT))
                        .param("purpose", purpose).with(user(testUsers.principal(as))).with(csrf()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return ((Number) JsonPath.read(body, "$.data.id")).longValue();
    }

    private ResultActions sendFile(User as, long fileId) throws Exception {
        return mvc.perform(post("/api/chat/rooms/" + roomId + "/messages").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("fileId", fileId))));
    }

    private ResultActions download(User as, long fileId) throws Exception {
        return mvc.perform(get("/api/files/" + fileId + "/download").with(user(testUsers.principal(as))));
    }

    @Test
    void aFileSentInChatIsDownloadedByBothPartiesOnly() throws Exception {
        long fileId = upload(client, "CHAT");
        download(seller, fileId).andExpect(status().isNotFound());

        sendFile(client, fileId).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.type").value("FILE"))
                .andExpect(jsonPath("$.data.file.name").value("요구사항.pdf"))
                .andExpect(jsonPath("$.data.file.url").value("/api/files/" + fileId + "/download"));

        for (User party : new User[] {client, seller}) {
            download(party, fileId).andExpect(status().isOk())
                    .andExpect(header().string("Content-Disposition", startsWith("attachment;")))
                    .andExpect(header().string("Content-Disposition", containsString("UTF-8''")))
                    .andExpect(content().bytes(CONTENT));
        }
        download(outsider, fileId).andExpect(status().isNotFound());
        download(testUsers.createAdmin("admin@example.com", "운영자"), fileId).andExpect(status().isNotFound());
        mvc.perform(get("/api/files/" + fileId + "/download")).andExpect(status().isUnauthorized());
    }

    @Test
    void onlyYourOwnPrivateUploadCanBeSent() throws Exception {
        long sellersFile = upload(seller, "CHAT");
        StoredFile publicImage = testProducts.image(client);

        sendFile(client, sellersFile).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("보낼 수 없는 파일입니다. 다시 올려 주세요."));
        sendFile(client, publicImage.getId()).andExpect(status().isBadRequest());
        sendFile(client, 999_999).andExpect(status().isBadRequest());
        download(client, publicImage.getId()).andExpect(status().isNotFound());
    }

    @Test
    void deliveredFilesAreForThePartiesOfThatContract() throws Exception {
        long contractId = outsourcing.paidContract(roomId);
        long fileId = upload(seller, "DELIVERY");
        tx.executeWithoutResult(status -> {
            Contract contract = contracts.findById(contractId).orElseThrow();
            deliveries.save(new Delivery(contract.getMilestones().getFirst(), "설계 문서입니다", null, files.findById(fileId).orElseThrow()));
        });

        download(client, fileId).andExpect(status().isOk()).andExpect(content().bytes(CONTENT));
        download(outsider, fileId).andExpect(status().isNotFound());
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/ChatPageTest.java`**

```java
package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.service.WithdrawalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

/** 채팅 화면(O03)과 문의하기 버튼(M02, O01): 대화 목록, 안 읽은 수, 요청서 카드, 가림 안내, 계약 요약, 탈퇴한 상대. */
class ChatPageTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private SellerProfileRepository sellers;
    @Autowired
    private WithdrawalService withdrawals;
    @Autowired
    private TransactionTemplate tx;

    private User client;
    private User seller;
    private long roomId;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "이서연");
        roomId = outsourcing.requestRoom(client, seller, "미용실 예약 앱");
    }

    private String page(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private void say(User as, String text) throws Exception {
        mvc.perform(post("/api/chat/rooms/" + roomId + "/messages").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("body", text)))).andExpect(status().isOk());
    }

    @Test
    void theRoomShowsTheRequestTheMaskingNoticeAndTheConversationList() throws Exception {
        User other = testUsers.createSeller("other@example.com", "박지훈");
        outsourcing.inquiryRoom(client, other);

        String html = page(get("/chat/" + roomId).with(user(testUsers.principal(client))));

        assertThat(html).contains("data-room-id=\"" + roomId + "\"", "/js/chat.js", "/css/chat.css", "이서연", "요청 · 미용실 예약 앱",
                        "📄 외주 요청서", "미용실 예약 앱 요구사항", "웹 · 예산 ₩1,000,000 ~ ₩2,000,000 · 모집 중",
                        "계약 결제 전에는 전화번호, 이메일, 계좌번호, 메신저 ID가 자동으로 가려집니다.", "id=\"chat-form\"", "maxlength=\"2000\"",
                        "href=\"/chat/" + roomId + "\"", "미용실 예약 앱 · 협의 중", "박지훈", "문의", "href=\"/creators/" + seller.getId() + "\"",
                        "제작자가 견적을 보내면")
                .containsPattern("class=\"conv active\"[^>]*href=\"/chat/" + roomId + "\"|href=\"/chat/" + roomId + "\"[^>]*class=\"conv active\"");
    }

    @Test
    void unreadCountsShowInTheListUntilTheRoomIsRead() throws Exception {
        say(client, "안녕하세요");
        say(client, "견적 부탁드려요");

        String sellerView = page(get("/chat").with(user(testUsers.principal(seller))));
        assertThat(sellerView).contains("안 읽음 3", "aria-label=\"안 읽은 메시지 3\"", "왼쪽에서 대화를 고르세요.", "견적 부탁드려요");

        String clientView = page(get("/chat").with(user(testUsers.principal(client))));
        assertThat(clientView).contains("안 읽음 0").doesNotContain("안 읽은 메시지");
    }

    @Test
    void outsidersGetNotFoundAndVisitorsAreSentToLogin() throws Exception {
        User outsider = testUsers.create("outsider@example.com", "윤서준");

        mvc.perform(get("/chat/" + roomId).with(user(testUsers.principal(outsider)))).andExpect(status().isNotFound());
        mvc.perform(get("/chat/" + roomId).with(user(testUsers.principal(testUsers.createAdmin("admin@example.com", "운영자")))))
                .andExpect(status().isNotFound());
        mvc.perform(get("/chat")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        assertThat(page(get("/chat").with(user(testUsers.principal(outsider))))).contains("아직 대화가 없습니다.");
    }

    @Test
    void aWithdrawnCounterpartClosesTheInput() throws Exception {
        withdrawals.withdraw(client.getId(), TestUsers.PASSWORD);

        String html = page(get("/chat/" + roomId).with(user(testUsers.principal(seller))));

        assertThat(html).contains("탈퇴한 회원", "탈퇴한 회원에게는 메시지를 보낼 수 없습니다.", "요구사항을 맞췄으면 견적을 보내 주세요.")
                .doesNotContain("id=\"chat-form\"");
    }

    @Test
    void aPaidContractAppearsBesideTheChatAndEndsMasking() throws Exception {
        long contractId = outsourcing.paidContract(roomId);

        String html = page(get("/chat/" + roomId).with(user(testUsers.principal(seller))));

        assertThat(html).contains("계약 진행 페이지", "href=\"/contracts/" + contractId + "\"", "테스트 계약", "진행 중", "마일스톤 0/2",
                        "보관 중", "₩1,000,000", "테스트 계약 · 진행 중")
                .doesNotContain("자동으로 가려집니다", "href=\"/creators/" + client.getId() + "\"");
    }

    @Test
    void inquiryAndRequestButtonsAreOfferedToOtherPeople() throws Exception {
        Product product = testProducts.published(seller, "Next.js 쇼핑몰 스타터", 89_000);

        assertThat(page(get("/creators/" + seller.getId()).with(user(testUsers.principal(client)))))
                .contains("data-inquiry", "data-seller-id=\"" + seller.getId() + "\"", "href=\"/outsourcing/new?sellerId=" + seller.getId() + "\"",
                        "외주 요청하기", "/js/inquiry.js");
        assertThat(page(get("/creators/" + seller.getId()).with(user(testUsers.principal(seller)))))
                .contains("프로필 수정").doesNotContain("data-inquiry", "/outsourcing/new?sellerId=");
        assertThat(page(get("/products/" + product.getId()).with(user(testUsers.principal(client)))))
                .contains("판매자에게 문의하기", "data-product-id=\"" + product.getId() + "\"", "/js/inquiry.js");
        assertThat(page(get("/products/" + product.getId()))).contains("판매자에게 문의하기");
        assertThat(page(get("/products/" + product.getId()).with(user(testUsers.principal(seller))))).doesNotContain("data-inquiry");

        tx.executeWithoutResult(status -> sellers.findByUserId(seller.getId()).ifPresent(SellerProfile::stopOutsourcing));
        assertThat(page(get("/creators/" + seller.getId()).with(user(testUsers.principal(client)))))
                .contains("data-inquiry").doesNotContain("/outsourcing/new?sellerId=");
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*ChatApiTest' --tests '*ChatFileTest' --tests '*ChatPageTest'`

Expected: FAIL. 컴파일 오류. 테스트 도우미 `TestOutsourcing`과 `TestSupportConfig`에서 `cannot find symbol` `class QuoteItems`가 난다. 견적 항목 변환(`QuoteItems`)과 채팅 코드가 아직 없다.

- [ ] **Step 3: 구현한다**

모델과 리포지토리.

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/ContractStatus.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.model;

import java.util.List;

public enum ContractStatus {
    DRAFT, PENDING_PAYMENT, IN_PROGRESS, COMPLETED, CANCELLED;

    /** 결제가 끝난 계약. 이런 계약이 있는 방에서는 연락처를 가리지 않는다(스펙 7.5). */
    public static final List<ContractStatus> PAID = List.of(IN_PROGRESS, COMPLETED);

    /** 끝나지 않은 계약. 한 방에는 이런 계약을 하나만 둔다. */
    public static final List<ContractStatus> OPEN = List.of(DRAFT, PENDING_PAYMENT, IN_PROGRESS);
}
```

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

    /** 이 파일이 userId가 들어 있는 방의 메시지로 오갔는지. 채팅 파일 다운로드 권한(스펙 10장)에 쓴다. */
    @Query("select count(m) > 0 from Message m where m.file.id = :fileId and (m.room.client.id = :userId or m.room.seller.id = :userId)")
    boolean existsFileForMember(@Param("fileId") Long fileId, @Param("userId") Long userId);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/DeliveryRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.Delivery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DeliveryRepository extends JpaRepository<Delivery, Long> {

    List<Delivery> findByMilestoneIdOrderByIdAsc(Long milestoneId);

    /** 이 파일이 userId가 당사자인 계약의 납품물인지. 납품 파일 다운로드 권한(스펙 10장)에 쓴다. */
    @Query("""
            select count(d) > 0 from Delivery d
            where d.file.id = :fileId and (d.milestone.contract.client.id = :userId or d.milestone.contract.seller.id = :userId)
            """)
    boolean existsFileForParty(@Param("fileId") Long fileId, @Param("userId") Long userId);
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

    /** 결제가 끝난 계약(ContractStatus.PAID)이 있는 방인지. 있으면 채팅의 연락처를 가리지 않는다. */
    boolean existsByRoomIdAndStatusIn(Long roomId, Collection<ContractStatus> statuses);

    /** 대화 목록과 채팅 옆 칸의 계약 요약: 방마다 취소되지 않은 계약을 새것부터. */
    List<Contract> findByRoomIdInAndStatusNotOrderByIdDesc(Collection<Long> roomIds, ContractStatus status);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/ChatRoomRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {

    /** 요청 없이 문의만 하는 방. 같은 의뢰인과 판매자 사이에 하나만 둔다(ChatRoomService가 회원 행을 잠그고 찾는다). */
    Optional<ChatRoom> findFirstByClientIdAndSellerIdAndRequestIsNullOrderByIdAsc(Long clientId, Long sellerId);

    /** 대화 목록: 내가 의뢰인이거나 판매자인 방을 최근 메시지 순으로. */
    @Query("""
            select r from ChatRoom r
            where r.client.id = :userId or r.seller.id = :userId
            order by coalesce(r.lastMessageAt, r.createdAt) desc, r.id desc
            """)
    List<ChatRoom> findForMember(@Param("userId") Long userId, Pageable pageable);

    /** 마지막 메시지 시각. 두 사람이 동시에 보내도 서로 덮어쓰지 않게 엔티티 대신 UPDATE 한 줄로 바꾼다. */
    @Modifying(flushAutomatically = true)
    @Query("update ChatRoom r set r.lastMessageAt = :now where r.id = :roomId")
    int touch(@Param("roomId") Long roomId, @Param("now") LocalDateTime now);

    /** 읽은 위치는 앞으로만 움직인다. 상대의 읽은 위치와 마지막 메시지 시각을 덮어쓰지 않게 이 칸만 바꾼다. */
    @Modifying(flushAutomatically = true)
    @Query("""
            update ChatRoom r set r.clientLastReadId = :messageId
            where r.id = :roomId and (r.clientLastReadId is null or r.clientLastReadId < :messageId)
            """)
    int markClientRead(@Param("roomId") Long roomId, @Param("messageId") Long messageId);

    @Modifying(flushAutomatically = true)
    @Query("""
            update ChatRoom r set r.sellerLastReadId = :messageId
            where r.id = :roomId and (r.sellerLastReadId is null or r.sellerLastReadId < :messageId)
            """)
    int markSellerRead(@Param("roomId") Long roomId, @Param("messageId") Long messageId);
}
```

DTO.

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/ChatRequests.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 채팅 API의 요청과 응답. 감싼 타입과 @NotNull을 쓴다(Jackson 3은 원시 타입 값이 빠지면 이유 없는 400을 낸다). */
public final class ChatRequests {

    private ChatRequests() {
    }

    /** 상품 상세와 제작자 프로필의 "문의하기". productId는 상품 상세에서 눌렀을 때만 있다. */
    public record InquiryRequest(@NotNull(message = "문의할 판매자를 골라 주세요.") Long sellerId, Long productId) {
    }

    public record RoomOpened(long roomId, String url) {
    }

    /** 글(body)과 파일(fileId) 중 하나만 보낸다. 파일은 먼저 POST /api/files(purpose=CHAT)로 올린 내 파일이어야 한다. */
    public record SendRequest(@Size(max = 2000, message = "메시지는 2,000자까지 보낼 수 있습니다.") String body, Long fileId) {
    }

    /** 화면에 그린 마지막 메시지 id. 그 메시지까지 읽은 것으로 남긴다. */
    public record ReadRequest(@NotNull(message = "읽은 메시지를 알려 주세요.") Long lastMessageId) {
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/MessageView.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * 채팅 메시지 한 개(GET /api/chat/rooms/{id}/messages의 한 줄). type은 MessageType 이름이고, 그 종류에 맞는 칸만 값이 있다:
 * FILE은 file, QUOTE는 quote, CONTRACT는 contract, DELIVERY는 delivery. 카드는 지금 상태를 보여 준다.
 * 화면 스크립트는 모든 글을 textContent로 넣는다. date는 "2026년 11월 16일 (월)", time은 "오전 10:00"이다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record MessageView(long id, String type, boolean mine, String sender, String body, boolean masked, String date, String time,
        FileView file, QuoteCard quote, ContractCard contract, DeliveryCard delivery) {

    /** url은 GET /api/files/{id}/download다. size는 "1.2MB"처럼 읽기 쉬운 크기다. */
    public record FileView(long id, String name, String size, String url) {
    }

    /** canRespond는 보는 사람이 의뢰인이고 견적이 아직 검토 중(SENT)일 때만 true다. */
    public record QuoteCard(long id, String status, String statusLabel, String statusBadge, long total, int revisionLimit,
            String deliverables, List<Item> milestones, boolean canRespond) {

        /** dueDate는 "2026-11-30"이고 정하지 않았으면 null이다. */
        public record Item(String title, String description, long amount, String dueDate) {
        }
    }

    public record ContractCard(long id, String title, String status, String statusLabel, String statusBadge, String url) {
    }

    /** link는 http(s) 주소일 때만 값이 있다. url은 그 계약 화면이다. */
    public record DeliveryCard(long id, int seq, String milestoneTitle, long amount, String note, String link, FileView file,
            String url) {
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/ChatPage.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.dto;

import java.util.List;

/**
 * 채팅 화면(O03). rooms는 왼쪽 대화 목록이고, room은 고른 방이다(/chat이면 null). 메시지는 화면 스크립트가 API로 가져온다.
 * unreadTotal은 목록 위의 "안 읽음" 수(모든 방의 안 읽은 메시지 합)다.
 */
public record ChatPage(List<RoomRow> rooms, long unreadTotal, Room room) {

    /** badge는 "미용실 예약 관리 앱 · 진행 중"이나 "문의"처럼 이 방이 무슨 이야기인지다. */
    public record RoomRow(long id, String counterpart, String initial, String preview, String time, long unread, String badge,
            String badgeClass, boolean active) {
    }

    /**
     * profileUserId는 상대가 이 방의 판매자이고 활동 중일 때만 있다(제작자 프로필 링크). counterpartActive가 false면 상대가 탈퇴해 보낼 수 없다.
     * masking은 결제가 끝난 계약이 없어 연락처를 가리는 방인지다. seller는 보는 사람이 이 방의 판매자(제작자)인지다.
     * canQuote는 보는 사람이 제작자이고, 상대가 활동 중이며, 끝나지 않은 계약이 없어 새 견적을 보낼 수 있는지다.
     */
    public record Room(long id, String counterpart, String initial, Long profileUserId, String subtitle, boolean counterpartActive,
            boolean masking, boolean seller, boolean canQuote, RequestInfo request, ContractInfo contract) {
    }

    /** 요청서 카드. budget은 "₩3,000,000 ~ ₩5,000,000"이나 "협의"다. */
    public record RequestInfo(long id, String title, String body, String platform, String budget, String dueDate, String statusLabel) {
    }

    /** 옆 칸의 계약 요약. 금액은 원이다. held는 보관 중인 금액(예치 총액 - 승인된 마일스톤 합)이다. */
    public record ContractInfo(long id, String title, String statusLabel, String statusBadge, int approvedCount, int milestoneCount,
            int percent, long total, long paidOut, long held, String url) {
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/OutsourcingLabels.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.dto;

import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.MilestoneStatus;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteStatus;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;

/** 외주 상태를 화면에 보일 이름과 배지, 금액 표기. 채팅, 계약, 게시판, 내 정보, 알림 문구가 같은 값을 쓴다. */
public final class OutsourcingLabels {

    private OutsourcingLabels() {
    }

    public static String won(long amount) {
        return "₩%,d".formatted(amount);
    }

    /** 예산 범위. 둘 다 없으면 "협의"다. */
    public static String budget(Long min, Long max) {
        if (min != null && max != null) {
            return won(min) + " ~ " + won(max);
        }
        if (min != null) {
            return won(min) + " 이상";
        }
        return max != null ? won(max) + " 이하" : "협의";
    }

    public static String requestStatus(RequestStatus status) {
        return switch (status) {
            case OPEN -> "모집 중";
            case MATCHED -> "매칭 완료";
            case CLOSED -> "마감";
        };
    }

    public static String requestBadge(RequestStatus status) {
        return switch (status) {
            case OPEN -> "badge-success";
            case MATCHED -> "badge-primary";
            case CLOSED -> "badge-gray";
        };
    }

    public static String quoteStatus(QuoteStatus status) {
        return switch (status) {
            case SENT -> "검토 중";
            case ACCEPTED -> "수락됨";
            case DECLINED -> "거절됨";
            case SUPERSEDED -> "새 견적으로 바뀜";
        };
    }

    public static String quoteBadge(QuoteStatus status) {
        return switch (status) {
            case SENT -> "badge-primary";
            case ACCEPTED -> "badge-success";
            case DECLINED, SUPERSEDED -> "badge-gray";
        };
    }

    public static String contractStatus(ContractStatus status) {
        return switch (status) {
            case DRAFT -> "동의 대기";
            case PENDING_PAYMENT -> "결제 대기";
            case IN_PROGRESS -> "진행 중";
            case COMPLETED -> "완료";
            case CANCELLED -> "취소됨";
        };
    }

    public static String contractBadge(ContractStatus status) {
        return switch (status) {
            case DRAFT, PENDING_PAYMENT -> "badge-warning";
            case IN_PROGRESS -> "badge-primary";
            case COMPLETED -> "badge-success";
            case CANCELLED -> "badge-gray";
        };
    }

    public static String milestoneStatus(MilestoneStatus status) {
        return switch (status) {
            case PENDING -> "대기";
            case IN_PROGRESS -> "진행 중";
            case DELIVERED -> "납품됨 · 승인 대기";
            case REVISION_REQUESTED -> "수정 요청됨";
            case APPROVED -> "승인 완료";
        };
    }

    public static String milestoneBadge(MilestoneStatus status) {
        return switch (status) {
            case PENDING -> "badge-gray";
            case IN_PROGRESS -> "badge-primary";
            case DELIVERED -> "badge-warning";
            case REVISION_REQUESTED -> "badge-danger";
            case APPROVED -> "badge-success";
        };
    }
}
```

서비스.

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/QuoteItems.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteMilestone;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** quote.milestones JSON 컬럼과 마일스톤 목록 사이의 변환(스펙 5.1 "JSON 컬럼은 서비스에서 변환"). 날짜는 "2026-11-30" 문자열이다. */
@Component
public class QuoteItems {

    private static final TypeReference<List<QuoteMilestone>> LIST = new TypeReference<>() {
    };

    private final JsonMapper jsonMapper;

    public QuoteItems(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    public List<QuoteMilestone> read(String json) {
        return jsonMapper.readValue(json, LIST);
    }

    public String write(List<QuoteMilestone> items) {
        return jsonMapper.writeValueAsString(items);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ChatAccess.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.stereotype.Component;

/**
 * 채팅방은 대화 당사자(의뢰인과 판매자)만 연다. 관리자도 아니다. 남의 방은 있는지조차 알리지 않는다(404, 스펙 8.3).
 * 호출하는 쪽의 트랜잭션 안에서 쓴다.
 */
@Component
public class ChatAccess {

    private final ChatRoomRepository rooms;

    public ChatAccess(ChatRoomRepository rooms) {
        this.rooms = rooms;
    }

    public ChatRoom room(long roomId, long viewerId) {
        return rooms.findById(roomId).filter(room -> room.isMember(viewerId)).orElseThrow(ChatAccess::notFound);
    }

    /** 대화 상대. 의뢰인이면 판매자를, 판매자면 의뢰인을 돌려준다. */
    public static User counterpart(ChatRoom room, long viewerId) {
        return room.getClient().getId() == viewerId ? room.getSeller() : room.getClient();
    }

    public static User self(ChatRoom room, long viewerId) {
        return room.getClient().getId() == viewerId ? room.getClient() : room.getSeller();
    }

    static BusinessException notFound() {
        return BusinessException.notFound("대화방을 찾을 수 없습니다.");
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/MessageViews.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Pattern;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.outsourcing.dto.MessageView;
import kr.ac.mjc.codemarket.outsourcing.dto.MessageView.ContractCard;
import kr.ac.mjc.codemarket.outsourcing.dto.MessageView.DeliveryCard;
import kr.ac.mjc.codemarket.outsourcing.dto.MessageView.FileView;
import kr.ac.mjc.codemarket.outsourcing.dto.MessageView.QuoteCard;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingLabels;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.Delivery;
import kr.ac.mjc.codemarket.outsourcing.model.Message;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.model.Quote;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteStatus;
import org.springframework.stereotype.Component;

/** 메시지 엔티티를 화면용 MessageView로 바꾼다. 읽기 트랜잭션 안에서 쓴다(지연 로딩). */
@Component
public class MessageViews {

    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy년 M월 d일 (E)", Locale.KOREAN);
    static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("a h:mm", Locale.KOREAN);
    private static final Pattern WEB_URL = Pattern.compile("(?i)https?://\\S+");

    private final QuoteItems quoteItems;

    public MessageViews(QuoteItems quoteItems) {
        this.quoteItems = quoteItems;
    }

    public MessageView of(Message message, long viewerId) {
        boolean mine = message.getSender() != null && message.getSender().getId() == viewerId;
        String sender = message.getSender() == null ? null : message.getSender().getNickname();
        return new MessageView(message.getId(), message.getType().name(), mine, sender, message.getBody(), message.isMasked(),
                message.getCreatedAt().format(DATE), message.getCreatedAt().format(TIME),
                message.getFile() == null ? null : file(message.getFile()),
                message.getQuote() == null ? null : quote(message.getQuote(), viewerId),
                message.getContract() == null ? null : contract(message.getContract()),
                message.getDelivery() == null ? null : delivery(message.getDelivery()));
    }

    public static FileView file(StoredFile file) {
        return new FileView(file.getId(), file.getOriginalName(), size(file.getSizeBytes()), "/api/files/" + file.getId() + "/download");
    }

    /** 1.2MB, 340KB, 12B처럼 보인다. */
    static String size(long bytes) {
        if (bytes >= 1024L * 1024) {
            return "%.1fMB".formatted(bytes / (1024.0 * 1024));
        }
        return bytes >= 1024 ? "%dKB".formatted(Math.round(bytes / 1024.0)) : bytes + "B";
    }

    private QuoteCard quote(Quote quote, long viewerId) {
        boolean canRespond = quote.getStatus() == QuoteStatus.SENT && quote.getRoom().getClient().getId() == viewerId;
        return new QuoteCard(quote.getId(), quote.getStatus().name(), OutsourcingLabels.quoteStatus(quote.getStatus()),
                OutsourcingLabels.quoteBadge(quote.getStatus()), quote.getTotal(), quote.getRevisionLimit(), quote.getDeliverables(),
                quoteItems.read(quote.getMilestones()).stream()
                        .map(item -> new QuoteCard.Item(item.title(), item.description(), item.amount(),
                                item.dueDate() == null ? null : item.dueDate().toString()))
                        .toList(),
                canRespond);
    }

    private static ContractCard contract(Contract contract) {
        return new ContractCard(contract.getId(), contract.getTitle(), contract.getStatus().name(),
                OutsourcingLabels.contractStatus(contract.getStatus()), OutsourcingLabels.contractBadge(contract.getStatus()),
                "/contracts/" + contract.getId());
    }

    private static DeliveryCard delivery(Delivery delivery) {
        Milestone milestone = delivery.getMilestone();
        String link = delivery.getLink() != null && WEB_URL.matcher(delivery.getLink()).matches() ? delivery.getLink() : null;
        return new DeliveryCard(delivery.getId(), milestone.getSeq(), milestone.getTitle(), milestone.getAmount(), delivery.getNote(),
                link, delivery.getFile() == null ? null : file(delivery.getFile()), "/contracts/" + milestone.getContract().getId());
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ChatService.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatRequests.SendRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.MessageView;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.Message;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.MessageRepository;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 채팅 메시지(스펙 7.5). 대화 당사자만 읽고 쓴다(ChatAccess). 메시지는 2,000자까지이고 수정과 삭제는 없다.
 * 결제가 끝난 계약이 없는 방에서는 저장하기 전에 연락처를 가리고 masked를 표시한다. 원문은 저장하지 않는다.
 * 탈퇴한 상대에게는 보낼 수 없다(스펙 6.4).
 */
@Service
public class ChatService {

    private final ChatAccess access;
    private final MessageRepository messages;
    private final ContractRepository contracts;
    private final StoredFileRepository files;
    private final ChatLog chatLog;
    private final MessageViews views;

    public ChatService(ChatAccess access, MessageRepository messages, ContractRepository contracts, StoredFileRepository files,
            ChatLog chatLog, MessageViews views) {
        this.access = access;
        this.messages = messages;
        this.contracts = contracts;
        this.files = files;
        this.chatLog = chatLog;
        this.views = views;
    }

    /** after가 0이면 최근 300개, 아니면 그 뒤에 온 메시지를 300개까지. 모두 오래된 것부터다. */
    @Transactional(readOnly = true)
    public List<MessageView> messages(long roomId, long viewerId, long after) {
        access.room(roomId, viewerId);
        List<Message> found = after > 0
                ? messages.findTop300ByRoomIdAndIdGreaterThanOrderByIdAsc(roomId, after)
                : messages.findTop300ByRoomIdOrderByIdDesc(roomId).reversed();
        return found.stream().map(message -> views.of(message, viewerId)).toList();
    }

    @Transactional
    public MessageView send(long roomId, long senderId, SendRequest request) {
        ChatRoom room = access.room(roomId, senderId);
        if (!ChatAccess.counterpart(room, senderId).isActive()) {
            throw BusinessException.conflict("탈퇴한 회원에게는 메시지를 보낼 수 없습니다.");
        }
        User sender = ChatAccess.self(room, senderId);
        String body = request.body() == null ? "" : request.body().strip();
        Message message;
        if (request.fileId() != null) {
            if (!body.isEmpty()) {
                throw BusinessException.badRequest("메시지와 파일은 따로 보내 주세요.");
            }
            message = Message.file(room, sender, attachable(request.fileId(), senderId));
        } else if (body.isEmpty()) {
            throw BusinessException.badRequest("메시지를 입력해 주세요.");
        } else if (contracts.existsByRoomIdAndStatusIn(roomId, ContractStatus.PAID)) {
            message = Message.text(room, sender, body, false);
        } else {
            ContactMasker.Result masked = ContactMasker.mask(body);
            message = Message.text(room, sender, masked.text(), masked.masked());
        }
        return views.of(chatLog.post(message, senderId), senderId);
    }

    /** lastMessageId까지 읽은 것으로 남긴다. 방에 없는 큰 id를 보내도 방의 마지막 메시지까지만 움직인다. */
    @Transactional
    public void markRead(long roomId, long viewerId, long lastMessageId) {
        ChatRoom room = access.room(roomId, viewerId);
        long upTo = Math.min(lastMessageId, messages.findMaxIdByRoomId(roomId).orElse(0L));
        if (upTo > 0) {
            chatLog.markRead(room, viewerId, upTo);
        }
    }

    /** 내가 올린 비공개 파일만 보낼 수 있다. 공개 이미지(스크린샷, 프로필)나 남의 파일은 받지 않는다. */
    private StoredFile attachable(long fileId, long senderId) {
        return files.findById(fileId)
                .filter(file -> file.getOwner().getId() == senderId && !file.isPublicFile())
                .orElseThrow(() -> BusinessException.badRequest("보낼 수 없는 파일입니다. 다시 올려 주세요."));
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ChatQueryService.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatPage;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatPage.ContractInfo;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatPage.RequestInfo;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatPage.Room;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatPage.RoomRow;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingLabels;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.Message;
import kr.ac.mjc.codemarket.outsourcing.model.MilestoneStatus;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.MessageRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.MessageRepository.RoomUnread;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 채팅 화면(O03)의 대화 목록과 고른 방. 대화 목록은 최근 메시지 순으로 100개까지 보인다.
 * 안 읽은 수는 chat_room의 마지막 읽은 메시지 뒤에 상대나 시스템이 남긴 메시지 수다(스펙 7.5).
 */
@Service
public class ChatQueryService {

    private static final int MAX_ROOMS = 100;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN);

    private final ChatAccess access;
    private final ChatRoomRepository rooms;
    private final MessageRepository messages;
    private final ContractRepository contracts;
    private final Clock clock;

    public ChatQueryService(ChatAccess access, ChatRoomRepository rooms, MessageRepository messages, ContractRepository contracts,
            Clock clock) {
        this.access = access;
        this.rooms = rooms;
        this.messages = messages;
        this.contracts = contracts;
        this.clock = clock;
    }

    /** roomId가 null이면 목록만 보인다. 남의 방이면 404다. */
    @Transactional(readOnly = true)
    public ChatPage page(long viewerId, Long roomId) {
        ChatRoom current = roomId == null ? null : access.room(roomId, viewerId);
        List<ChatRoom> mine = new ArrayList<>(rooms.findForMember(viewerId, PageRequest.of(0, MAX_ROOMS)));
        if (current != null && mine.stream().noneMatch(room -> room.getId().equals(current.getId()))) {
            mine.add(current);
        }
        List<Long> ids = mine.stream().map(ChatRoom::getId).toList();
        Map<Long, Message> latest = new HashMap<>();
        Map<Long, Long> unread = new HashMap<>();
        Map<Long, Contract> contractByRoom = new HashMap<>();
        if (!ids.isEmpty()) {
            messages.findLatestInRooms(ids).forEach(message -> latest.put(message.getRoom().getId(), message));
            for (RoomUnread row : messages.countUnread(ids, viewerId)) {
                unread.put(row.getRoomId(), row.getUnread().longValue());
            }
            contracts.findByRoomIdInAndStatusNotOrderByIdDesc(ids, ContractStatus.CANCELLED)
                    .forEach(contract -> contractByRoom.putIfAbsent(contract.getRoom().getId(), contract));
        }
        List<RoomRow> rows = mine.stream()
                .map(room -> row(room, viewerId, latest.get(room.getId()), unread.getOrDefault(room.getId(), 0L),
                        contractByRoom.get(room.getId()), current != null && room.getId().equals(current.getId())))
                .toList();
        long unreadTotal = unread.values().stream().mapToLong(Long::longValue).sum();
        return new ChatPage(rows, unreadTotal, current == null ? null : room(current, viewerId, contractByRoom.get(current.getId())));
    }

    private RoomRow row(ChatRoom room, long viewerId, Message latest, long unread, Contract contract, boolean active) {
        User other = ChatAccess.counterpart(room, viewerId);
        String badge;
        String badgeClass;
        if (contract != null) {
            badge = contract.getTitle() + " · " + OutsourcingLabels.contractStatus(contract.getStatus());
            badgeClass = OutsourcingLabels.contractBadge(contract.getStatus());
        } else if (room.getRequest() != null) {
            badge = room.getRequest().getTitle() + " · 협의 중";
            badgeClass = "badge-gray";
        } else {
            badge = "문의";
            badgeClass = "badge-gray";
        }
        LocalDateTime at = room.getLastMessageAt() != null ? room.getLastMessageAt() : room.getCreatedAt();
        return new RoomRow(room.getId(), other.getNickname(), SellerCard.initialOf(other.getNickname()), preview(latest), when(at),
                unread, badge, badgeClass, active);
    }

    private Room room(ChatRoom room, long viewerId, Contract contract) {
        User other = ChatAccess.counterpart(room, viewerId);
        boolean viewerIsSeller = room.getSeller().getId() == viewerId;
        Long profile = !viewerIsSeller && other.isActive() ? other.getId() : null;
        OutsourcingRequest request = room.getRequest();
        String subtitle = request != null ? "요청 · " + request.getTitle() : "문의";
        boolean masking = !contracts.existsByRoomIdAndStatusIn(room.getId(), ContractStatus.PAID);
        boolean canQuote = viewerIsSeller && other.isActive() && !contracts.existsByRoomIdAndStatusIn(room.getId(), ContractStatus.OPEN);
        RequestInfo requestInfo = request == null ? null
                : new RequestInfo(request.getId(), request.getTitle(), request.getBody(), request.getPlatform().getLabel(),
                        OutsourcingLabels.budget(request.getBudgetMin(), request.getBudgetMax()),
                        request.getDueDate() == null ? null : request.getDueDate().toString(),
                        OutsourcingLabels.requestStatus(request.getStatus()));
        return new Room(room.getId(), other.getNickname(), SellerCard.initialOf(other.getNickname()), profile, subtitle, other.isActive(),
                masking, viewerIsSeller, canQuote, requestInfo, contract == null ? null : contractInfo(contract));
    }

    static ContractInfo contractInfo(Contract contract) {
        int count = contract.getMilestones().size();
        int approved = (int) contract.getMilestones().stream().filter(m -> m.getStatus() == MilestoneStatus.APPROVED).count();
        long paidOut = contract.paidOutAmount();
        int percent = contract.getTotal() == 0 ? 0 : (int) (paidOut * 100 / contract.getTotal());
        return new ContractInfo(contract.getId(), contract.getTitle(), OutsourcingLabels.contractStatus(contract.getStatus()),
                OutsourcingLabels.contractBadge(contract.getStatus()), approved, count, percent, contract.getTotal(), paidOut,
                contract.heldAmount(), "/contracts/" + contract.getId());
    }

    private static String preview(Message latest) {
        if (latest == null) {
            return "";
        }
        return switch (latest.getType()) {
            case TEXT, SYSTEM -> latest.getBody();
            case FILE -> "📎 " + latest.getBody();
            case QUOTE -> "📋 견적을 보냈습니다.";
            case CONTRACT -> "📄 계약서가 만들어졌습니다.";
            case DELIVERY -> "📦 납품했습니다.";
        };
    }

    private String when(LocalDateTime at) {
        return at.toLocalDate().equals(LocalDate.now(clock)) ? at.format(MessageViews.TIME) : at.format(DAY);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ChatFileService.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.order.dto.DownloadFile;
import kr.ac.mjc.codemarket.outsourcing.repository.DeliveryRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.MessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 채팅·납품 파일 다운로드(GET /api/files/{id}/download, 스펙 8.2, 10장)의 권한. 올린 사람 본인, 그 파일이 오간 방의 당사자,
 * 그 파일을 납품받은 계약의 당사자만 받는다. 관리자도 아니다. 그 밖에는 파일이 있는지 알리지 않는다(404).
 * 공개 이미지는 /files/{id}로 받으므로 여기서는 내주지 않는다. 상품 파일은 상품 다운로드 API로만 받는다(채팅에 붙이지 않은 한).
 */
@Service
public class ChatFileService {

    private final StoredFileRepository files;
    private final MessageRepository messages;
    private final DeliveryRepository deliveries;

    public ChatFileService(StoredFileRepository files, MessageRepository messages, DeliveryRepository deliveries) {
        this.files = files;
        this.messages = messages;
        this.deliveries = deliveries;
    }

    @Transactional(readOnly = true)
    public DownloadFile prepare(long fileId, long viewerId) {
        return files.findById(fileId)
                .filter(file -> !file.isPublicFile())
                .filter(file -> file.getOwner().getId() == viewerId
                        || messages.existsFileForMember(fileId, viewerId)
                        || deliveries.existsFileForParty(fileId, viewerId))
                .map(file -> new DownloadFile(file.getStorageKey(), file.getOriginalName()))
                .orElseThrow(() -> BusinessException.notFound("파일을 찾을 수 없습니다."));
    }
}
```

컨트롤러.

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/ChatFileController.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.controller;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.file.FileResponses;
import kr.ac.mjc.codemarket.common.file.FileStorage;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.order.dto.DownloadFile;
import kr.ac.mjc.codemarket.outsourcing.service.ChatFileService;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** 채팅·납품 파일 다운로드. 권한 확인은 트랜잭션 안에서 끝내고 파일은 트랜잭션 밖에서 보낸다. 받기만 하므로 구매 확정 같은 부수 효과는 없다. */
@RestController
public class ChatFileController {

    private final ChatFileService chatFiles;
    private final FileStorage storage;

    public ChatFileController(ChatFileService chatFiles, FileStorage storage) {
        this.chatFiles = chatFiles;
        this.storage = storage;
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
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/ChatPageController.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.controller;

import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.outsourcing.service.ChatQueryService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** 채팅(O03). 로그인한 회원만 열고(SecurityConfig), 방은 대화 당사자만 연다(ChatAccess, 아니면 404). 메시지는 chat.js가 API로 가져온다. */
@Controller
public class ChatPageController {

    private final ChatQueryService chats;

    public ChatPageController(ChatQueryService chats) {
        this.chats = chats;
    }

    @GetMapping("/chat")
    public String list(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        model.addAttribute("page", chats.page(principal.getId(), null));
        return "chat/chat";
    }

    @GetMapping("/chat/{roomId:\\d+}")
    public String room(@PathVariable long roomId, @AuthenticationPrincipal UserPrincipal principal, Model model) {
        model.addAttribute("page", chats.page(principal.getId(), roomId));
        return "chat/chat";
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/ChatApiController.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.controller;

import jakarta.validation.Valid;
import java.util.List;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatRequests.InquiryRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatRequests.ReadRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatRequests.RoomOpened;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatRequests.SendRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.MessageView;
import kr.ac.mjc.codemarket.outsourcing.service.ChatRoomService;
import kr.ac.mjc.codemarket.outsourcing.service.ChatService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 채팅 API(스펙 8.2). 대화 당사자인지는 서비스가 확인하고, 아니면 방이 있는지도 알리지 않는다(404). */
@RestController
public class ChatApiController {

    private final ChatRoomService rooms;
    private final ChatService chats;

    public ChatApiController(ChatRoomService rooms, ChatService chats) {
        this.rooms = rooms;
        this.chats = chats;
    }

    /** "문의하기": 요청 없이 판매자와의 방을 연다. 이미 있으면 그 방을 돌려준다. */
    @PostMapping("/api/chat/rooms")
    public ApiResponse<RoomOpened> openInquiry(@Valid @RequestBody InquiryRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(rooms.openInquiry(principal.getId(), request.sellerId(), request.productId()));
    }

    /** 3초마다 부른다(스펙 7.5). after가 0이면 최근 300개를 돌려준다. */
    @GetMapping("/api/chat/rooms/{id}/messages")
    public ApiResponse<List<MessageView>> messages(@PathVariable long id, @RequestParam(defaultValue = "0") long after,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(chats.messages(id, principal.getId(), after));
    }

    @PostMapping("/api/chat/rooms/{id}/messages")
    public ApiResponse<MessageView> send(@PathVariable long id, @Valid @RequestBody SendRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(chats.send(id, principal.getId(), request));
    }

    @PostMapping("/api/chat/rooms/{id}/read")
    public ApiResponse<Void> read(@PathVariable long id, @Valid @RequestBody ReadRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        chats.markRead(id, principal.getId(), request.lastMessageId());
        return ApiResponse.ok();
    }
}
```

화면. 시안 `design/chat.html`을 옮겼다(분쟁 카드, 인증 배지, 평균 응답 시간, 대화 검색, 공유된 파일 목록은 뺐다).

**`codemarket/src/main/resources/templates/chat/chat.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head('채팅', '/css/chat.css')}"></head>
<body class="chat-page">
<header th:replace="~{layout/fragments :: gnb('outsourcing')}"></header>

<div class="chat-layout" th:classappend="${page.room != null} ? 'has-room' : 'no-room'">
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
</div>
<script th:src="@{/js/chat.js}"></script>
</body>
</html>
```

**`codemarket/src/main/resources/static/js/chat.js`**

```javascript
/* 채팅(O03). 메시지를 API로 가져와 그리고, 3초마다 새 메시지를 가져온다(스펙 7.5). 사용자가 쓴 글은 모두 textContent로 넣는다.
   견적·계약·납품 카드가 새로 오면 카드의 상태가 바뀌었을 수 있으므로 대화 전체를 다시 그린다. */
document.addEventListener("DOMContentLoaded", () => {
  const room = document.getElementById("chat-room");
  if (!room) return;
  const roomId = room.dataset.roomId;
  const thread = document.getElementById("chat-thread");
  const list = document.getElementById("chat-messages");
  const form = document.getElementById("chat-form");
  const text = document.getElementById("chat-text");
  const fileInput = document.getElementById("chat-file");
  const sendButton = document.getElementById("chat-send");
  const MAX_FILE = 100 * 1024 * 1024;

  let lastId = 0;
  let lastDate = null;
  let lastReadSent = 0;
  let loading = false;
  let rendered = new Set();

  const el = (tag, className, content) => {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (content != null) node.textContent = content;
    return node;
  };
  const won = (amount) => "₩" + Number(amount).toLocaleString("ko-KR");
  const atBottom = () => thread.scrollHeight - thread.scrollTop - thread.clientHeight < 80;
  const toBottom = () => { thread.scrollTop = thread.scrollHeight; };

  // 가린 자리(***)를 눈에 띄게 한다. 나머지 글은 그대로 텍스트로 넣는다.
  function bubble(body, masked) {
    const node = el("div", "bubble");
    if (!masked) {
      node.textContent = body;
      return node;
    }
    body.split("***").forEach((part, i) => {
      if (i > 0) node.appendChild(el("span", "masked", "***"));
      node.appendChild(document.createTextNode(part));
    });
    return node;
  }

  function fileBox(file) {
    const box = el("div", "file-msg");
    box.appendChild(el("span", "file-icon", "📄"));
    const info = el("div", "file-info");
    info.appendChild(el("b", "chat-wrap", file.name));
    info.appendChild(el("div", "xs subtle", file.size));
    box.appendChild(info);
    const link = el("a", "btn btn-ghost btn-sm", "받기");
    link.href = file.url;
    box.appendChild(link);
    return box;
  }

  function card(kind, title) {
    const node = el("div", "system-card");
    node.appendChild(el("div", "system-card-head " + kind, title));
    const body = el("div", "system-card-body");
    node.appendChild(body);
    return [node, body];
  }

  function quoteCard(quote) {
    const [node, body] = card("quote", "📋 견적 카드");
    const table = el("table", "mini-table");
    quote.milestones.forEach((item, i) => {
      const row = el("tr");
      const name = el("td", "chat-wrap", `${i + 1}. ${item.title}`);
      if (item.dueDate) name.appendChild(el("span", "xs subtle", ` ~${item.dueDate}`));
      row.appendChild(name);
      row.appendChild(el("td", null, won(item.amount)));
      table.appendChild(row);
    });
    body.appendChild(table);
    const total = el("div", "row-between");
    total.appendChild(el("span", "muted small", "총액"));
    total.appendChild(el("span", "price", won(quote.total)));
    body.appendChild(total);
    body.appendChild(el("div", "xs muted mt-8 chat-wrap", `단계마다 수정 ${quote.revisionLimit}회 · 납품물: ${quote.deliverables}`));
    const actions = el("div", "row mt-16");
    if (quote.canRespond) {
      const decline = el("button", "btn btn-outline btn-sm chat-grow", "거절");
      decline.type = "button";
      decline.dataset.quoteAction = "decline";
      decline.dataset.quoteId = quote.id;
      const accept = el("button", "btn btn-primary btn-sm chat-grow", "수락");
      accept.type = "button";
      accept.dataset.quoteAction = "accept";
      accept.dataset.quoteId = quote.id;
      actions.append(decline, accept);
    } else {
      actions.appendChild(el("span", "badge " + quote.statusBadge, quote.statusLabel));
    }
    body.appendChild(actions);
    return node;
  }

  function contractCard(contract) {
    const [node, body] = card("quote", "📄 계약서");
    body.appendChild(el("b", "chat-wrap", contract.title));
    const row = el("div", "row-between mt-8");
    row.appendChild(el("span", "badge " + contract.statusBadge, contract.statusLabel));
    const link = el("a", "btn btn-outline btn-sm", "계약 보기");
    link.href = contract.url;
    row.appendChild(link);
    body.appendChild(row);
    return node;
  }

  function deliveryCard(delivery) {
    const [node, body] = card("delivery", `📦 납품 · 마일스톤 ${delivery.seq}`);
    const head = el("div", "row-between");
    head.appendChild(el("b", "chat-wrap", delivery.milestoneTitle));
    head.appendChild(el("span", "price", won(delivery.amount)));
    body.appendChild(head);
    if (delivery.note) body.appendChild(el("p", "small mt-8 chat-pre", delivery.note));
    if (delivery.link && /^https?:\/\//i.test(delivery.link)) {
      const link = el("a", "small mt-8 chat-link", "🔗 " + delivery.link);
      link.href = delivery.link;
      link.target = "_blank";
      link.rel = "noopener noreferrer nofollow";
      body.appendChild(link);
    }
    if (delivery.file) {
      const box = fileBox(delivery.file);
      box.classList.add("mt-8");
      body.appendChild(box);
    }
    const open = el("a", "btn btn-outline btn-sm btn-block mt-16", "계약 화면에서 확인하기");
    open.href = delivery.url;
    body.appendChild(open);
    return node;
  }

  function render(message) {
    if (rendered.has(message.id)) return;
    rendered.add(message.id);
    lastId = Math.max(lastId, message.id);
    if (message.date !== lastDate) {
      list.appendChild(el("div", "system-note", message.date));
      lastDate = message.date;
    }
    if (message.type === "SYSTEM") {
      list.appendChild(el("div", "system-note chat-wrap", message.body));
      return;
    }
    const center = message.type === "CONTRACT";
    const wrap = el("div", "msg" + (message.mine ? " me" : "") + (center ? " msg-center" : ""));
    if (message.type === "TEXT") wrap.appendChild(bubble(message.body, message.masked));
    else if (message.type === "FILE") wrap.appendChild(fileBox(message.file));
    else if (message.type === "QUOTE") wrap.appendChild(quoteCard(message.quote));
    else if (message.type === "CONTRACT") wrap.appendChild(contractCard(message.contract));
    else if (message.type === "DELIVERY") wrap.appendChild(deliveryCard(message.delivery));
    wrap.appendChild(el("span", "msg-time", message.time));
    list.appendChild(wrap);
  }

  function markRead() {
    if (lastId <= lastReadSent || document.visibilityState !== "visible") return;
    lastReadSent = lastId;
    api.post(`/api/chat/rooms/${roomId}/read`, { lastMessageId: lastId }).catch(() => {});
  }

  async function load(full) {
    if (loading) return;
    loading = true;
    let reload = false;
    try {
      const messages = await api.get(`/api/chat/rooms/${roomId}/messages?after=${full ? 0 : lastId}`);
      const stay = full || atBottom();
      if (full) {
        list.replaceChildren();
        rendered = new Set();
        lastDate = null;
      }
      reload = !full && messages.some((m) => !["TEXT", "FILE"].includes(m.type));
      if (!reload) {
        messages.forEach(render);
        if (stay) toBottom();
        markRead();
      }
    } catch (e) {
      // 실패 메시지는 api.js가 이미 보였다. 다음 차례에 다시 가져온다.
    } finally {
      loading = false;
    }
    if (reload) await load(true);
  }

  function showSent(message) {
    render(message);
    toBottom();
  }

  async function sendText() {
    const body = text.value.trim();
    if (!body || sendButton.disabled) return;
    await api.busy(sendButton, async () => {
      showSent(await api.post(`/api/chat/rooms/${roomId}/messages`, { body }));
      text.value = "";
    });
  }

  form?.addEventListener("submit", (e) => {
    e.preventDefault();
    sendText();
  });
  // Enter로 보내고 Shift+Enter로 줄을 바꾼다. 한글을 조합하는 중의 Enter는 보내지 않는다.
  text?.addEventListener("keydown", (e) => {
    if (e.key === "Enter" && !e.shiftKey && !e.isComposing) {
      e.preventDefault();
      sendText();
    }
  });

  fileInput?.addEventListener("change", async () => {
    const file = fileInput.files[0];
    fileInput.value = "";
    if (!file) return;
    if (file.size > MAX_FILE) {
      api.showError("파일은 100MB까지 보낼 수 있습니다.");
      return;
    }
    await api.busy(sendButton, async () => {
      const data = new FormData();
      data.append("file", file);
      data.append("purpose", "CHAT");
      const stored = await api.upload("/api/files", data);
      showSent(await api.post(`/api/chat/rooms/${roomId}/messages`, { fileId: stored.id }));
    });
  });

  list.addEventListener("click", (e) => {
    const button = e.target.closest("[data-quote-action]");
    if (!button) return;
    const accept = button.dataset.quoteAction === "accept";
    if (accept && !confirm("견적을 수락하면 이 내용으로 계약서가 만들어집니다. 수락할까요?")) return;
    api.busy(button, async () => {
      const result = await api.post(`/api/quotes/${button.dataset.quoteId}/${button.dataset.quoteAction}`);
      if (accept && result?.url) {
        location.href = result.url;
        await new Promise(() => {});
      }
      await load(true);
    });
  });

  // 견적 보내기처럼 이 화면의 다른 스크립트가 대화를 바꾸면 이 이벤트로 바로 다시 그린다.
  document.addEventListener("chat:refresh", () => load(true));
  document.addEventListener("visibilitychange", () => {
    if (document.visibilityState === "visible") load(false);
  });
  setInterval(() => {
    if (document.visibilityState === "visible") load(false);
  }, 3000);
  load(true);
});
```

**`codemarket/src/main/resources/static/css/chat.css`**

```css
/* 채팅(O03). 시안 chat.html의 <style>을 옮기고, 방 머리, 요청서 카드, 입력 칸, 좁은 화면의 목록·방 전환을 더했다.
   넓은 화면에서는 페이지가 아니라 세 칸이 각각 스크롤된다. */
.chat-page { overflow: hidden; }
/* 그리드 칸의 기본 최소 높이는 내용 높이라 그대로 두면 대화가 길 때 칸이 화면보다 길어져 입력 칸이 밖으로 밀린다. 칸마다 안에서 스크롤되게 한다. */
.chat-layout > * { min-height: 0; }
.chat-room { overflow: hidden; }
.chat-list-head { display: flex; justify-content: space-between; align-items: baseline; padding: 16px; }
.chat-list-title { font-size: 17px; font-weight: 700; }
.chat-list .conv { color: inherit; }
.conv-body { flex: 1; min-width: 0; }
.conv-name, .conv-preview { display: block; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.conv-badge { max-width: 100%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; display: inline-block; }
.chat-empty { padding: 0 16px 16px; }
.chat-room-head { display: flex; align-items: center; gap: 10px; padding: 12px 20px; border-bottom: 1px solid var(--border); background: var(--bg); }
.chat-room-title { flex: 1; min-width: 0; }
.chat-subtitle { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.chat-back { display: none; }
.chat-placeholder { display: grid; place-items: center; background: var(--bg-subtle); }
.chat-messages { display: flex; flex-direction: column; gap: 14px; }
.chat-wrap { overflow-wrap: anywhere; }
.chat-pre { white-space: pre-wrap; overflow-wrap: anywhere; }
.bubble { white-space: pre-wrap; overflow-wrap: anywhere; }
.msg-center { align-self: center; align-items: center; max-width: 100%; }
.request-card { align-self: center; width: 520px; }
.request-card .request-body { white-space: pre-wrap; overflow-wrap: anywhere; max-height: 240px; overflow-y: auto; }
.chat-text { flex: 1; min-height: 40px; max-height: 120px; resize: none; border-radius: 20px; padding-top: 9px; line-height: 1.4; }
.chat-attach { cursor: pointer; position: relative; }
.chat-closed { justify-content: center; }
.chat-grow { flex: 1; }
.chat-link { display: block; overflow-wrap: anywhere; color: var(--primary); }
.chat-kv { grid-template-columns: 80px 1fr; }
.mini-table { width: 100%; font-size: 13px; border-collapse: collapse; margin: 10px 0; }
.mini-table td { padding: 6px 0; border-bottom: 1px solid var(--border); }
.mini-table td:last-child { text-align: right; font-variant-numeric: tabular-nums; white-space: nowrap; padding-left: 8px; }
.file-msg { display: flex; gap: 10px; align-items: center; padding: 10px 14px; border: 1px solid var(--border); border-radius: 12px;
  background: var(--bg); font-size: 14px; max-width: 100%; }
.file-info { flex: 1; min-width: 0; }
.file-icon { width: 36px; height: 36px; border-radius: 8px; background: var(--primary-50); color: var(--primary); display: grid;
  place-items: center; flex-shrink: 0; }

/* 좁은 화면: /chat은 목록만, /chat/{id}는 방만 보인다(style.css가 720px 이하에서 목록을 숨긴다). */
@media (max-width: 720px) {
  .chat-layout { height: calc(100dvh - 64px); }
  .chat-layout.no-room .chat-list { display: block; }
  .chat-layout.no-room .chat-placeholder { display: none; }
  .chat-back { display: inline-grid; }
  .chat-room-head { padding: 10px 12px; }
  .chat-thread { padding: 16px 12px; }
  .request-card { width: 100%; }
}
```

문의하기 버튼(M02, O01).

**`codemarket/src/main/resources/static/js/inquiry.js`**

```javascript
/* 상품 상세(M02)와 제작자 프로필(O01)의 "문의하기". 요청 없이 판매자와의 채팅방을 열고(이미 있으면 그 방) 그리로 옮겨 간다.
   로그인하지 않았으면 api.js가 로그인 화면으로 보냈다가 이 화면으로 돌려보낸다. */
document.addEventListener("DOMContentLoaded", () => {
  document.querySelectorAll("[data-inquiry]").forEach((button) => {
    button.addEventListener("click", () => api.busy(button, async () => {
      const room = await api.post("/api/chat/rooms", {
        sellerId: Number(button.dataset.sellerId),
        productId: button.dataset.productId ? Number(button.dataset.productId) : null,
      });
      location.href = room.url;
      await new Promise(() => {});
    }));
  });
});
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
        <div class="stack" style="gap:8px" th:if="${detail.seller.active}">
          <button th:if="${detail.buyState != 'OWNER'}" type="button" class="btn btn-outline btn-block" data-inquiry
                  th:data-seller-id="${detail.seller.userId}" th:data-product-id="${detail.id}">💬 판매자에게 문의하기</button>
          <a th:href="@{/creators/{id}(id=${detail.seller.userId})}" class="btn btn-ghost btn-block btn-sm">프로필 보기</a>
        </div>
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
<script th:src="@{/js/inquiry.js}"></script>
<script th:src="@{/js/review.js}" defer></script>
</body>
</html>
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*ChatApiTest' --tests '*ChatFileTest' --tests '*ChatPageTest'`

Expected: `BUILD SUCCESSFUL`, 17개 통과

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 573개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 채팅(O03)과 메시지 폴링, 연락처 가림, 채팅 파일, 문의하기 버튼 추가"
```

---

### Task 4: 견적과 계약서

채팅방에서 견적을 주고받고, 수락하면 표준 약관을 채운 계약서(`DRAFT`)가 생긴다(스펙 7.5 견적과 계약).

- `POST /api/chat/rooms/{id}/quotes`(그 방의 제작자): 마일스톤 1~10개, 합이 총액(1,000원~10억 원), 기한은 오늘부터, 수정 횟수 0~10, 납품물 필수. 결제 전 방이면 납품물과 단계 이름·설명을 가린다. 검토 중 견적은 `SUPERSEDED`. 의뢰인에게 `QUOTE_RECEIVED`. 끝나지 않은 계약이 있거나 의뢰인이 탈퇴했으면 409.
- `POST /api/quotes/{id}/accept`(의뢰인): `SENT`이고 견적의 제작자가 방의 제작자이며 끝나지 않은 계약이 없을 때만. 견적은 `ACCEPTED`, 계약서는 `ContractTerms`가 `resources/contract/terms.md`를 채운 `DRAFT`. 계약명은 요청 제목(문의 방이면 "{제작자}님과의 외주"). 채팅에 계약서 카드, 제작자에게 `QUOTE_ACCEPTED`. 응답은 계약 화면 주소(Task 5).
- `POST /api/quotes/{id}/decline`(의뢰인): `DECLINED`와 시스템 메시지.
- 같은 방의 보내기·수락·거절은 방 행을 잠그고 READ COMMITTED로 실행한다. 견적은 id만 읽는 쿼리로 방을 찾아 잠근 뒤에 읽는다(잠금 전 스냅샷으로 이미 바뀐 견적을 수락하지 않게).
- 채팅 화면: 제작자에게 "📋 견적 보내기"와 견적 창(단계 추가·빼기, 총액은 단계 합). 끝나지 않은 계약이 있거나 상대가 탈퇴했으면 보이지 않는다.

**Files:**
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/notification/model/NotificationType.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/QuoteRequests.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/QuoteRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/ChatRoomRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ChatAccess.java`
- Create: `codemarket/src/main/resources/contract/terms.md`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ContractTerms.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/QuoteService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/QuoteApiController.java`
- Modify: `codemarket/src/main/resources/templates/chat/chat.html`
- Modify: `codemarket/src/main/resources/static/css/chat.css`
- Create: `codemarket/src/main/resources/static/js/quote-form.js`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/QuoteFlowTest.java`

**Interfaces:**
- Consumes: Task 3의 `ChatAccess`, `QuoteItems`, `ChatLog`, `ContractStatus.OPEN/PAID`, `ContractRepository.existsByRoomIdAndStatusIn`, `chat.js`의 `chat:refresh`; 1단계의 `Quote`, `Contract.fromQuote`, `QuoteMilestone.validate`
- Produces: `NotificationType.QUOTE_ACCEPTED`
- Produces: `QuoteRequests.QuoteRequest(Long total, Integer revisionLimit, String deliverables, List<MilestoneItem> milestones)`, `QuoteRequests.MilestoneItem(String title, String description, Long amount, LocalDate dueDate)`, `QuoteRequests.QuoteSent(long id)`, `QuoteRequests.Accepted(long contractId, String url)`
- Produces: `QuoteRepository.findByRoomIdAndStatus(Long, QuoteStatus)`, `findRoomIdById(Long) → Optional<Long>`; `ChatRoomRepository.findWithLockById(Long)`; `ChatAccess.lockedRoom(long roomId, long viewerId)`
- Produces: `ContractTerms.render(String title, String client, String seller, long total, String deliverables, int revisionLimit, List<QuoteMilestone> items) → String`(마크다운)
- Produces: `QuoteService.send(long roomId, long sellerId, QuoteRequest) → QuoteSent`, `accept(long quoteId, long clientId) → Accepted`, `decline(long quoteId, long clientId)`
- Produces: `POST /api/chat/rooms/{roomId}/quotes`, `POST /api/quotes/{id}/accept`, `POST /api/quotes/{id}/decline`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/QuoteFlowTest.java`**

```java
package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.QuoteRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.Races;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.service.WithdrawalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/** 견적과 계약서(스펙 7.5): 제작자만 보내고, 새 견적은 이전 것을 대체하며, 의뢰인이 수락하면 표준 약관을 채운 계약서(DRAFT)가 생긴다. */
class QuoteFlowTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private QuoteRepository quotes;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private WithdrawalService withdrawals;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private JdbcTemplate jdbc;

    private User client;
    private User seller;
    private long roomId;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "이서연");
        roomId = outsourcing.requestRoom(client, seller, "미용실 예약 앱");
    }

    private static Map<String, Object> item(String title, long amount, String dueDate) {
        Map<String, Object> item = new HashMap<>();
        item.put("title", title);
        item.put("description", title + " 설명");
        item.put("amount", amount);
        item.put("dueDate", dueDate);
        return item;
    }

    private static Map<String, Object> quote(long total, List<Map<String, Object>> items) {
        Map<String, Object> body = new HashMap<>();
        body.put("total", total);
        body.put("revisionLimit", 2);
        body.put("deliverables", "앱 소스코드, 관리자 웹");
        body.put("milestones", items);
        return body;
    }

    private static Map<String, Object> twoSteps() {
        return quote(1_000_000, List.of(item("설계", 600_000, "2026-11-30"), item("개발", 400_000, null)));
    }

    private ResultActions send(User as, Map<String, Object> body) throws Exception {
        return mvc.perform(post("/api/chat/rooms/" + roomId + "/quotes").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private long sent(Map<String, Object> body) throws Exception {
        return id(send(seller, body).andExpect(status().isOk()), "$.data.id");
    }

    private ResultActions answer(User as, long quoteId, String action) throws Exception {
        return mvc.perform(post("/api/quotes/" + quoteId + "/" + action).with(user(testUsers.principal(as))).with(csrf()));
    }

    private ResultActions poll(User as) throws Exception {
        return mvc.perform(get("/api/chat/rooms/" + roomId + "/messages").with(user(testUsers.principal(as))));
    }

    private static long id(ResultActions result, String path) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), path)).longValue();
    }

    private QuoteStatus statusOf(long quoteId) {
        return quotes.findById(quoteId).orElseThrow().getStatus();
    }

    @Test
    void theSellersQuoteAppearsAsACardAndTheClientIsNotified() throws Exception {
        long quoteId = sent(twoSteps());

        poll(client).andExpect(jsonPath("$.data[1].type").value("QUOTE"))
                .andExpect(jsonPath("$.data[1].quote.id").value(quoteId))
                .andExpect(jsonPath("$.data[1].quote.total").value(1_000_000))
                .andExpect(jsonPath("$.data[1].quote.revisionLimit").value(2))
                .andExpect(jsonPath("$.data[1].quote.milestones[0].title").value("설계"))
                .andExpect(jsonPath("$.data[1].quote.milestones[0].dueDate").value("2026-11-30"))
                .andExpect(jsonPath("$.data[1].quote.milestones[1].amount").value(400_000))
                .andExpect(jsonPath("$.data[1].quote.statusLabel").value("검토 중"))
                .andExpect(jsonPath("$.data[1].quote.canRespond").value(true));
        poll(seller).andExpect(jsonPath("$.data[1].quote.canRespond").value(false)).andExpect(jsonPath("$.data[1].mine").value(true));
        assertThat(jdbc.queryForList("select concat(user_id, ' ', type, ' ', message, ' ', link) from notification where type = 'QUOTE_RECEIVED'",
                String.class)).containsExactly(client.getId() + " QUOTE_RECEIVED 이서연님이 견적을 보냈습니다. (₩1,000,000) /chat/" + roomId);
    }

    @Test
    void aNewQuoteReplacesTheOneUnderReview() throws Exception {
        long first = sent(twoSteps());
        long second = sent(quote(900_000, List.of(item("한 번에", 900_000, null))));

        assertThat(statusOf(first)).isEqualTo(QuoteStatus.SUPERSEDED);
        assertThat(statusOf(second)).isEqualTo(QuoteStatus.SENT);
        answer(client, first, "accept").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("새 견적이 와서 이 견적은 더 쓸 수 없습니다. 최근 견적을 확인해 주세요."));
    }

    @Test
    void onlyTheRoomsSellerSendsQuotes() throws Exception {
        send(client, twoSteps()).andExpect(status().isForbidden());
        send(testUsers.createSeller("other@example.com", "박지훈"), twoSteps()).andExpect(status().isNotFound());
        assertThat(quotes.count()).isZero();
    }

    @Test
    void invalidQuotesAreRejected() throws Exception {
        List<Map<String, Object>> eleven = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            eleven.add(item("단계 " + i, 10_000, null));
        }
        Map<String, Object> noDeliverables = twoSteps();
        noDeliverables.put("deliverables", " ");
        Map<String, Object> tooManyRevisions = twoSteps();
        tooManyRevisions.put("revisionLimit", 11);

        send(seller, quote(1_000_000, List.of(item("설계", 600_000, null), item("개발", 300_000, null)))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("마일스톤 금액의 합이 총액과 다릅니다."));
        send(seller, quote(1_000_000, List.of())).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("마일스톤은 1~10개여야 합니다."));
        send(seller, quote(110_000, eleven)).andExpect(status().isBadRequest());
        send(seller, quote(1_000_000, List.of(item("설계", 1_000_000, "2026-11-15")))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("마일스톤 기한은 오늘이나 그 뒤로 골라 주세요."));
        send(seller, noDeliverables).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("납품물을 입력해 주세요."));
        send(seller, tooManyRevisions).andExpect(status().isBadRequest());
        assertThat(quotes.count()).isZero();
    }

    @Test
    void acceptingCreatesADraftContractFromTheStandardTerms() throws Exception {
        long quoteId = sent(twoSteps());

        ResultActions accepted = answer(client, quoteId, "accept").andExpect(status().isOk());
        long contractId = id(accepted, "$.data.contractId");
        accepted.andExpect(jsonPath("$.data.url").value("/contracts/" + contractId));

        assertThat(statusOf(quoteId)).isEqualTo(QuoteStatus.ACCEPTED);
        tx.executeWithoutResult(status -> {
            Contract contract = contracts.findById(contractId).orElseThrow();
            assertThat(contract.getStatus()).isEqualTo(ContractStatus.DRAFT);
            assertThat(contract.getTitle()).isEqualTo("미용실 예약 앱");
            assertThat(contract.getTotal()).isEqualTo(1_000_000);
            assertThat(contract.getRevisionLimit()).isEqualTo(2);
            assertThat(contract.getFeeRate()).isNull();
            assertThat(contract.getMilestones()).extracting(m -> m.getTitle() + " " + m.getAmount() + " " + m.getDueDate())
                    .containsExactly("설계 600000 2026-11-30", "개발 400000 null");
            assertThat(contract.getTermsSnapshot()).contains("계약명: 미용실 예약 앱", "의뢰인: 김민준", "제작자: 이서연",
                    "계약 금액: 1,000,000원", "납품물: 앱 소스코드, 관리자 웹", "단계마다 2회", "1. 설계 — ₩600,000 (기한 2026-11-30)",
                    "2. 개발 — ₩400,000", "수수료 10%", "Codemarket의 표준 외주 약관").doesNotContain("{{");
        });
        poll(client).andExpect(jsonPath("$.data[2].type").value("CONTRACT"))
                .andExpect(jsonPath("$.data[2].contract.statusLabel").value("동의 대기"))
                .andExpect(jsonPath("$.data[2].contract.url").value("/contracts/" + contractId))
                .andExpect(jsonPath("$.data[1].quote.statusLabel").value("수락됨"))
                .andExpect(jsonPath("$.data[1].quote.canRespond").value(false));
        assertThat(jdbc.queryForList("select concat(user_id, ' ', message, ' ', link) from notification where type = 'QUOTE_ACCEPTED'",
                String.class)).containsExactly(seller.getId() + " 김민준님이 견적을 수락했습니다. 계약서를 확인하고 동의해 주세요. /contracts/" + contractId);
    }

    @Test
    void onlyTheClientAnswersAQuoteAndOnlyOnce() throws Exception {
        long quoteId = sent(twoSteps());

        answer(seller, quoteId, "accept").andExpect(status().isForbidden());
        answer(testUsers.create("outsider@example.com", "윤서준"), quoteId, "accept").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("견적을 찾을 수 없습니다."));
        answer(client, quoteId, "accept").andExpect(status().isOk());
        answer(client, quoteId, "accept").andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("이미 수락한 견적입니다."));
        answer(client, quoteId, "decline").andExpect(status().isConflict());
        assertThat(contracts.count()).isEqualTo(1);
    }

    @Test
    void decliningLeavesANoteAndTheSellerMayQuoteAgain() throws Exception {
        long quoteId = sent(twoSteps());

        answer(client, quoteId, "decline").andExpect(status().isOk());

        assertThat(statusOf(quoteId)).isEqualTo(QuoteStatus.DECLINED);
        assertThat(jdbc.queryForList("select body from message where type = 'SYSTEM' order by id", String.class))
                .contains("김민준님이 견적을 거절했습니다.");
        sent(twoSteps());
        assertThat(contracts.count()).isZero();
    }

    @Test
    void aRoomHoldsOneUnfinishedContractAtATime() throws Exception {
        long contractId = id(answer(client, sent(twoSteps()), "accept"), "$.data.contractId");

        send(seller, twoSteps()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("끝나지 않은 계약이 있어 새 견적을 보낼 수 없습니다. 계약을 마치거나 취소한 뒤 보내 주세요."));

        tx.executeWithoutResult(status -> contracts.findById(contractId).orElseThrow().cancel());
        long next = sent(twoSteps());
        answer(client, next, "accept").andExpect(status().isOk());
        assertThat(contracts.count()).isEqualTo(2);
    }

    @Test
    void quoteTextIsMaskedBeforePayment() throws Exception {
        Map<String, Object> body = quote(1_000_000, List.of(item("카톡 아이디 salonkim 상담", 1_000_000, null)));
        body.put("deliverables", "소스코드, 문의는 010-1234-5678");

        long quoteId = sent(body);

        assertThat(quotes.findById(quoteId).orElseThrow().getDeliverables()).isEqualTo("소스코드, 문의는 ***");
        poll(client).andExpect(jsonPath("$.data[1].quote.milestones[0].title").value("카톡 아이디 *** 상담"));
    }

    @Test
    void acceptingAndReplacingAtTheSameMomentLeaveOneConsistentResult() throws Exception {
        long first = sent(twoSteps());

        List<Callable<Integer>> race = List.of(
                () -> answer(client, first, "accept").andReturn().getResponse().getStatus(),
                () -> send(seller, twoSteps()).andReturn().getResponse().getStatus());
        List<Integer> statuses = Races.run(race);

        if (statuses.get(0) == 200) {
            assertThat(statuses.get(1)).isEqualTo(409);
            assertThat(statusOf(first)).isEqualTo(QuoteStatus.ACCEPTED);
            assertThat(contracts.count()).isEqualTo(1);
        } else {
            assertThat(statuses).containsExactly(409, 200);
            assertThat(statusOf(first)).isEqualTo(QuoteStatus.SUPERSEDED);
            assertThat(contracts.count()).isZero();
        }
    }

    @Test
    void theChatPageOffersTheQuoteFormToTheSellerUntilAContractIsOpen() throws Exception {
        String sellerView = page(seller);
        assertThat(sellerView).contains("data-modal-open=\"quote-modal\"", "id=\"quote-form\"", "id=\"quote-item-template\"", "/js/quote-form.js");
        assertThat(page(client)).doesNotContain("quote-modal", "/js/quote-form.js");

        answer(client, sent(twoSteps()), "accept").andExpect(status().isOk());

        assertThat(page(seller)).doesNotContain("quote-modal").contains("계약 보기");
    }

    private String page(User as) throws Exception {
        return mvc.perform(get("/chat/" + roomId).with(user(testUsers.principal(as)))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void noQuoteGoesToOrComesFromAMemberWhoHasWithdrawn() throws Exception {
        long quoteId = sent(twoSteps());
        withdrawals.withdraw(client.getId(), TestUsers.PASSWORD);

        send(seller, twoSteps()).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("탈퇴한 회원에게는 견적을 보낼 수 없습니다."));
        assertThat(statusOf(quoteId)).isEqualTo(QuoteStatus.SENT);
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*QuoteFlowTest'`

Expected: FAIL. 컴파일은 되고(`QuoteFlowTest`는 HTTP로만 부른다) 12개가 모두 실패한다. 견적 API가 없어 `Status expected:<200> but was:<404>`(9개), `Status expected:<400> but was:<404>`, `Status expected:<403> but was:<404>`가 나고, `theChatPageOffersTheQuoteFormToTheSellerUntilAContractIsOpen`은 채팅 화면에 `data-modal-open="quote-modal"`이 없어 실패한다.

- [ ] **Step 3: 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/notification/model/NotificationType.java`**

```java
package kr.ac.mjc.codemarket.notification.model;

public enum NotificationType {
    ORDER_RECEIVED,
    /** 판매자에게: 나를 지정한 외주 요청이 왔다. 채팅방으로 연결한다. */
    REQUEST_RECEIVED,
    PROPOSAL_RECEIVED,
    PROPOSAL_SELECTED,
    QUOTE_RECEIVED,
    /** 제작자에게: 의뢰인이 견적을 수락해 계약서가 만들어졌다. 계약서에 동의해야 결제로 넘어간다. */
    QUOTE_ACCEPTED,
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

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/QuoteRequests.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** 견적 API의 요청과 응답(스펙 7.5 견적과 계약). 감싼 타입과 @NotNull을 쓴다. */
public final class QuoteRequests {

    private QuoteRequests() {
    }

    /** 마일스톤은 1~10개이고 금액의 합이 total과 같아야 한다(QuoteMilestone.validate). 수정 횟수는 계약서에 표시만 한다. */
    public record QuoteRequest(
            @NotNull(message = "총액을 입력해 주세요.") @Min(value = 1000, message = "견적 금액은 1,000원 이상이어야 합니다.")
            @Max(value = 1_000_000_000, message = "견적 금액은 10억 원까지 입력할 수 있습니다.") Long total,
            @NotNull(message = "수정 횟수를 입력해 주세요.") @Min(value = 0, message = "수정 횟수는 0~10회로 입력해 주세요.")
            @Max(value = 10, message = "수정 횟수는 0~10회로 입력해 주세요.") Integer revisionLimit,
            @NotBlank(message = "납품물을 입력해 주세요.") @Size(max = 1000, message = "납품물은 1,000자까지 쓸 수 있습니다.") String deliverables,
            @NotNull(message = "마일스톤을 입력해 주세요.") @Size(min = 1, max = 10, message = "마일스톤은 1~10개여야 합니다.")
            List<@Valid @NotNull(message = "마일스톤 정보가 올바르지 않습니다.") MilestoneItem> milestones) {
        public QuoteRequest {
            deliverables = deliverables == null ? null : deliverables.strip();
        }
    }

    /** dueDate는 고르지 않아도 된다. 고르면 오늘이나 그 뒤여야 한다. */
    public record MilestoneItem(
            @NotBlank(message = "마일스톤 제목을 입력해 주세요.") @Size(max = 100, message = "마일스톤 제목은 100자까지 쓸 수 있습니다.") String title,
            @Size(max = 1000, message = "마일스톤 설명은 1,000자까지 쓸 수 있습니다.") String description,
            @NotNull(message = "마일스톤 금액을 입력해 주세요.") @Min(value = 1, message = "마일스톤 금액은 0원보다 커야 합니다.") Long amount,
            LocalDate dueDate) {
        public MilestoneItem {
            title = title == null ? null : title.strip();
            description = description == null || description.isBlank() ? null : description.strip();
        }
    }

    public record QuoteSent(long id) {
    }

    /** 수락하면 계약서(DRAFT)가 만들어진다. url은 그 계약 화면이다. */
    public record Accepted(long contractId, String url) {
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/QuoteRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.outsourcing.model.Quote;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QuoteRepository extends JpaRepository<Quote, Long> {

    /** 새 견적을 보내면 이 방의 검토 중(SENT) 견적은 SUPERSEDED가 된다. */
    List<Quote> findByRoomIdAndStatus(Long roomId, QuoteStatus status);

    /** 견적의 방 id만 읽는다. 방을 잠근 뒤에 견적을 읽기 위해서다(엔티티를 먼저 읽으면 잠금 전의 값이 남는다). */
    @Query("select q.room.id from Quote q where q.id = :id")
    Optional<Long> findRoomIdById(@Param("id") Long id);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/ChatRoomRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {

    /** 요청 없이 문의만 하는 방. 같은 의뢰인과 판매자 사이에 하나만 둔다(ChatRoomService가 회원 행을 잠그고 찾는다). */
    Optional<ChatRoom> findFirstByClientIdAndSellerIdAndRequestIsNullOrderByIdAsc(Long clientId, Long sellerId);

    /** 방 행을 잠근다. 같은 방의 견적 보내기, 수락, 거절이 줄을 서서 서로 덮어쓰지 않게 한다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ChatRoom> findWithLockById(Long id);

    /** 대화 목록: 내가 의뢰인이거나 판매자인 방을 최근 메시지 순으로. */
    @Query("""
            select r from ChatRoom r
            where r.client.id = :userId or r.seller.id = :userId
            order by coalesce(r.lastMessageAt, r.createdAt) desc, r.id desc
            """)
    List<ChatRoom> findForMember(@Param("userId") Long userId, Pageable pageable);

    /** 마지막 메시지 시각. 두 사람이 동시에 보내도 서로 덮어쓰지 않게 엔티티 대신 UPDATE 한 줄로 바꾼다. */
    @Modifying(flushAutomatically = true)
    @Query("update ChatRoom r set r.lastMessageAt = :now where r.id = :roomId")
    int touch(@Param("roomId") Long roomId, @Param("now") LocalDateTime now);

    /** 읽은 위치는 앞으로만 움직인다. 상대의 읽은 위치와 마지막 메시지 시각을 덮어쓰지 않게 이 칸만 바꾼다. */
    @Modifying(flushAutomatically = true)
    @Query("""
            update ChatRoom r set r.clientLastReadId = :messageId
            where r.id = :roomId and (r.clientLastReadId is null or r.clientLastReadId < :messageId)
            """)
    int markClientRead(@Param("roomId") Long roomId, @Param("messageId") Long messageId);

    @Modifying(flushAutomatically = true)
    @Query("""
            update ChatRoom r set r.sellerLastReadId = :messageId
            where r.id = :roomId and (r.sellerLastReadId is null or r.sellerLastReadId < :messageId)
            """)
    int markSellerRead(@Param("roomId") Long roomId, @Param("messageId") Long messageId);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ChatAccess.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.stereotype.Component;

/**
 * 채팅방은 대화 당사자(의뢰인과 판매자)만 연다. 관리자도 아니다. 남의 방은 있는지조차 알리지 않는다(404, 스펙 8.3).
 * 호출하는 쪽의 트랜잭션 안에서 쓴다.
 */
@Component
public class ChatAccess {

    private final ChatRoomRepository rooms;

    public ChatAccess(ChatRoomRepository rooms) {
        this.rooms = rooms;
    }

    public ChatRoom room(long roomId, long viewerId) {
        return rooms.findById(roomId).filter(room -> room.isMember(viewerId)).orElseThrow(ChatAccess::notFound);
    }

    /** room과 같지만 행을 잠근다. 견적처럼 방 안의 상태를 바꾸는 쪽이 READ COMMITTED 트랜잭션에서 쓴다. */
    public ChatRoom lockedRoom(long roomId, long viewerId) {
        return rooms.findWithLockById(roomId).filter(room -> room.isMember(viewerId)).orElseThrow(ChatAccess::notFound);
    }

    /** 대화 상대. 의뢰인이면 판매자를, 판매자면 의뢰인을 돌려준다. */
    public static User counterpart(ChatRoom room, long viewerId) {
        return room.getClient().getId() == viewerId ? room.getSeller() : room.getClient();
    }

    public static User self(ChatRoom room, long viewerId) {
        return room.getClient().getId() == viewerId ? room.getClient() : room.getSeller();
    }

    static BusinessException notFound() {
        return BusinessException.notFound("대화방을 찾을 수 없습니다.");
    }
}
```

표준 약관과 그것을 채우는 곳.

**`codemarket/src/main/resources/contract/terms.md`**

```markdown
# 외주 계약서

이 계약서는 {{appName}}의 표준 외주 약관입니다. 의뢰인과 제작자가 계약 화면에서 각각 동의하고 의뢰인이 대금을 결제하면 계약이 시작됩니다.

## 1. 계약 내용

- 계약명: {{title}}
- 의뢰인: {{client}}
- 제작자: {{seller}}
- 계약 금액: {{total}}원 (부가세 포함)
- 납품물: {{deliverables}}
- 수정 요청: 단계마다 {{revisionLimit}}회 (안내용이며, 횟수를 넘긴 요청도 막지 않습니다)

## 2. 단계별 일정과 금액

{{milestones}}

## 3. 대금 보관과 정산

1. 의뢰인이 결제한 대금은 사이트가 보관합니다. 지금은 테스트 결제라 실제로 돈이 오가지 않습니다.
2. 제작자가 단계를 납품하면 의뢰인은 승인하거나 사유와 함께 수정을 요청합니다. 승인한 단계의 금액은 제작자에게 정산됩니다.
3. 납품한 뒤 7일 안에 의뢰인이 승인하거나 수정을 요청하지 않으면 그 단계는 자동으로 승인됩니다.
4. 정산 금액에서 수수료 {{feeRate}}를 뺍니다. 수수료는 제작자가 부담합니다.

## 4. 지식재산권

계약 금액을 모두 정산하면 납품물의 저작재산권은 의뢰인에게 넘어갑니다. 제작자는 미리 알린 오픈소스와 원래 갖고 있던 범용 코드를 계속 쓸 수 있습니다.

## 5. 하자 보수

계약이 끝난 뒤 30일 동안, 계약 내용과 다르게 동작하는 부분은 제작자가 무상으로 고칩니다.

## 6. 취소

결제 전에는 의뢰인과 제작자 누구든 계약을 취소할 수 있습니다. 결제한 뒤의 해지와 분쟁 처리는 아직 이 사이트에서 제공하지 않습니다.

## 7. 직거래 금지

계약 결제 전에는 채팅의 연락처와 계좌번호가 자동으로 가려집니다. 사이트 밖에서 대금을 주고받으면 보관과 정산의 보호를 받을 수 없습니다.
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ContractTerms.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingLabels;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteMilestone;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * 표준 약관(resources/contract/terms.md)에 계약 값을 채운다(스펙 7.5). 결과는 contract.terms_snapshot에 그대로 남아,
 * 나중에 약관 파일이 바뀌어도 맺은 계약의 내용은 바뀌지 않는다. 결과는 마크다운이라 화면은 MarkdownRenderer로 그린다.
 * 사용자가 쓴 값은 한 번에 채워 넣으므로 값 안의 {{...}}는 다시 바뀌지 않는다. 줄바꿈은 목록 모양을 깨지 않게 공백으로 바꾼다.
 */
@Component
public class ContractTerms {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{(\\w+)}}");

    private final String template;
    private final AppProperties properties;

    public ContractTerms(AppProperties properties) {
        this.properties = properties;
        try (InputStream in = new ClassPathResource("contract/terms.md").getInputStream()) {
            this.template = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("contract/terms.md를 읽지 못했습니다.", e);
        }
    }

    public String render(String title, String client, String seller, long total, String deliverables, int revisionLimit,
            List<QuoteMilestone> items) {
        Map<String, String> values = Map.of(
                "appName", properties.name(),
                "title", oneLine(title),
                "client", oneLine(client),
                "seller", oneLine(seller),
                "total", "%,d".formatted(total),
                "deliverables", oneLine(deliverables),
                "revisionLimit", String.valueOf(revisionLimit),
                "feeRate", percent(properties.fee().outsourcing()),
                "milestones", milestones(items));
        Matcher m = PLACEHOLDER.matcher(template);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String value = values.get(m.group(1));
            m.appendReplacement(out, Matcher.quoteReplacement(value == null ? m.group() : value));
        }
        m.appendTail(out);
        return out.toString();
    }

    private static String milestones(List<QuoteMilestone> items) {
        return IntStream.range(0, items.size())
                .mapToObj(i -> {
                    QuoteMilestone item = items.get(i);
                    String due = item.dueDate() == null ? "" : " (기한 " + item.dueDate() + ")";
                    return "%d. %s — %s%s".formatted(i + 1, oneLine(item.title()), OutsourcingLabels.won(item.amount()), due);
                })
                .collect(Collectors.joining("\n"));
    }

    private static String percent(BigDecimal rate) {
        return rate.movePointRight(2).stripTrailingZeros().toPlainString() + "%";
    }

    private static String oneLine(String value) {
        return value == null ? "" : value.replaceAll("\\s+", " ").strip();
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/QuoteService.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingLabels;
import kr.ac.mjc.codemarket.outsourcing.dto.QuoteRequests.Accepted;
import kr.ac.mjc.codemarket.outsourcing.dto.QuoteRequests.MilestoneItem;
import kr.ac.mjc.codemarket.outsourcing.dto.QuoteRequests.QuoteRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.QuoteRequests.QuoteSent;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.Message;
import kr.ac.mjc.codemarket.outsourcing.model.Quote;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteMilestone;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.QuoteRepository;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 견적과 계약서 만들기(스펙 7.5). 제작자가 견적을 보내면 그 방의 검토 중 견적은 SUPERSEDED가 되고, 의뢰인이 수락하면 표준 약관을 채운
 * 계약서(DRAFT)가 생긴다. 한 방에는 끝나지 않은 계약(DRAFT, PENDING_PAYMENT, IN_PROGRESS)을 하나만 둔다.
 * <p>
 * 같은 방의 보내기, 수락, 거절은 방 행을 잠가 줄을 세운다. READ COMMITTED라 잠금을 기다린 뒤에는 앞선 요청이 커밋한 견적 상태를 읽는다
 * (REPEATABLE READ면 잠금 전에 잡힌 스냅샷을 읽어, 이미 SUPERSEDED된 견적을 수락할 수 있다). 결제 전 방이면 견적의 글도 연락처를 가린다.
 */
@Service
public class QuoteService {

    private final ChatAccess access;
    private final ChatRoomRepository rooms;
    private final QuoteRepository quotes;
    private final ContractRepository contracts;
    private final QuoteItems quoteItems;
    private final ContractTerms terms;
    private final ChatLog chatLog;
    private final NotificationService notifications;
    private final Clock clock;

    public QuoteService(ChatAccess access, ChatRoomRepository rooms, QuoteRepository quotes, ContractRepository contracts,
            QuoteItems quoteItems, ContractTerms terms, ChatLog chatLog, NotificationService notifications, Clock clock) {
        this.access = access;
        this.rooms = rooms;
        this.quotes = quotes;
        this.contracts = contracts;
        this.quoteItems = quoteItems;
        this.terms = terms;
        this.chatLog = chatLog;
        this.notifications = notifications;
        this.clock = clock;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public QuoteSent send(long roomId, long sellerId, QuoteRequest request) {
        ChatRoom room = access.lockedRoom(roomId, sellerId);
        if (room.getSeller().getId() != sellerId) {
            throw BusinessException.forbidden("제작자만 견적을 보낼 수 있습니다.");
        }
        if (!room.getClient().isActive()) {
            throw BusinessException.conflict("탈퇴한 회원에게는 견적을 보낼 수 없습니다.");
        }
        if (contracts.existsByRoomIdAndStatusIn(roomId, ContractStatus.OPEN)) {
            throw BusinessException.conflict("끝나지 않은 계약이 있어 새 견적을 보낼 수 없습니다. 계약을 마치거나 취소한 뒤 보내 주세요.");
        }
        boolean masking = !contracts.existsByRoomIdAndStatusIn(roomId, ContractStatus.PAID);
        LocalDate today = LocalDate.now(clock);
        List<QuoteMilestone> items = request.milestones().stream().map(item -> milestone(item, today, masking)).toList();
        QuoteMilestone.validate(items, request.total());

        quotes.findByRoomIdAndStatus(roomId, QuoteStatus.SENT).forEach(Quote::supersede);
        Quote quote = quotes.save(new Quote(room, room.getSeller(), request.total(), quoteItems.write(items), request.revisionLimit(),
                text(request.deliverables(), masking)));
        chatLog.post(Message.quote(room, room.getSeller(), quote), sellerId);
        notifications.notify(room.getClient().getId(), NotificationType.QUOTE_RECEIVED,
                "%s님이 견적을 보냈습니다. (%s)".formatted(room.getSeller().getNickname(), OutsourcingLabels.won(request.total())),
                "/chat/" + roomId);
        return new QuoteSent(quote.getId());
    }

    /** 수락하면 견적은 ACCEPTED, 표준 약관을 채운 계약서는 DRAFT가 된다. 양측이 계약 화면에서 동의해야 결제할 수 있다. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Accepted accept(long quoteId, long clientId) {
        Quote quote = lockedQuote(quoteId, clientId);
        ChatRoom room = quote.getRoom();
        requireClient(room, clientId, "의뢰인만 견적을 수락할 수 있습니다.");
        requireSent(quote);
        if (quote.getSeller().getId().longValue() != room.getSeller().getId().longValue()) {
            throw BusinessException.conflict("이 대화의 제작자가 보낸 견적이 아닙니다.");
        }
        if (!room.getSeller().isActive()) {
            throw BusinessException.conflict("탈퇴한 제작자의 견적은 수락할 수 없습니다.");
        }
        if (contracts.existsByRoomIdAndStatusIn(room.getId(), ContractStatus.OPEN)) {
            throw BusinessException.conflict("끝나지 않은 계약이 있어 새 견적을 수락할 수 없습니다.");
        }
        quote.accept();

        List<QuoteMilestone> items = quoteItems.read(quote.getMilestones());
        User client = room.getClient();
        User seller = room.getSeller();
        String title = room.getRequest() != null ? room.getRequest().getTitle() : seller.getNickname() + "님과의 외주";
        String snapshot = terms.render(title, client.getNickname(), seller.getNickname(), quote.getTotal(), quote.getDeliverables(),
                quote.getRevisionLimit(), items);
        Contract contract = contracts.save(Contract.fromQuote(quote, room, title, snapshot, items));
        chatLog.post(Message.contract(room, contract), clientId);
        notifications.notify(seller.getId(), NotificationType.QUOTE_ACCEPTED,
                "%s님이 견적을 수락했습니다. 계약서를 확인하고 동의해 주세요.".formatted(client.getNickname()), "/contracts/" + contract.getId());
        return new Accepted(contract.getId(), "/contracts/" + contract.getId());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void decline(long quoteId, long clientId) {
        Quote quote = lockedQuote(quoteId, clientId);
        ChatRoom room = quote.getRoom();
        requireClient(room, clientId, "의뢰인만 견적을 거절할 수 있습니다.");
        requireSent(quote);
        quote.decline();
        chatLog.system(room, "%s님이 견적을 거절했습니다.".formatted(room.getClient().getNickname()), clientId);
    }

    /** 방을 먼저 잠그고 견적을 읽는다. 대화 당사자가 아니면 견적이 있는지 알리지 않는다(404). */
    private Quote lockedQuote(long quoteId, long viewerId) {
        Long roomId = quotes.findRoomIdById(quoteId).orElseThrow(QuoteService::quoteNotFound);
        rooms.findWithLockById(roomId).filter(room -> room.isMember(viewerId)).orElseThrow(QuoteService::quoteNotFound);
        return quotes.findById(quoteId).orElseThrow(QuoteService::quoteNotFound);
    }

    private static void requireClient(ChatRoom room, long userId, String message) {
        if (room.getClient().getId() != userId) {
            throw BusinessException.forbidden(message);
        }
    }

    private static void requireSent(Quote quote) {
        switch (quote.getStatus()) {
            case SENT -> {
            }
            case SUPERSEDED -> throw BusinessException.conflict("새 견적이 와서 이 견적은 더 쓸 수 없습니다. 최근 견적을 확인해 주세요.");
            case ACCEPTED -> throw BusinessException.conflict("이미 수락한 견적입니다.");
            case DECLINED -> throw BusinessException.conflict("이미 거절한 견적입니다.");
        }
    }

    private static QuoteMilestone milestone(MilestoneItem item, LocalDate today, boolean masking) {
        if (item.dueDate() != null && item.dueDate().isBefore(today)) {
            throw BusinessException.badRequest("마일스톤 기한은 오늘이나 그 뒤로 골라 주세요.");
        }
        return new QuoteMilestone(text(item.title(), masking), text(item.description(), masking), item.amount(), item.dueDate());
    }

    private static String text(String value, boolean masking) {
        return masking && value != null ? ContactMasker.mask(value).text() : value;
    }

    private static BusinessException quoteNotFound() {
        return BusinessException.notFound("견적을 찾을 수 없습니다.");
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/QuoteApiController.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.controller;

import jakarta.validation.Valid;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.outsourcing.dto.QuoteRequests.Accepted;
import kr.ac.mjc.codemarket.outsourcing.dto.QuoteRequests.QuoteRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.QuoteRequests.QuoteSent;
import kr.ac.mjc.codemarket.outsourcing.service.QuoteService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** 견적 API(스펙 8.2). 보내기는 그 방의 제작자, 수락과 거절은 의뢰인만 한다. 대화 당사자가 아니면 404다. */
@RestController
public class QuoteApiController {

    private final QuoteService quotes;

    public QuoteApiController(QuoteService quotes) {
        this.quotes = quotes;
    }

    @PostMapping("/api/chat/rooms/{roomId}/quotes")
    public ApiResponse<QuoteSent> send(@PathVariable long roomId, @Valid @RequestBody QuoteRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(quotes.send(roomId, principal.getId(), request));
    }

    @PostMapping("/api/quotes/{id}/accept")
    public ApiResponse<Accepted> accept(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(quotes.accept(id, principal.getId()));
    }

    @PostMapping("/api/quotes/{id}/decline")
    public ApiResponse<Void> decline(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        quotes.decline(id, principal.getId());
        return ApiResponse.ok();
    }
}
```

채팅 화면에 견적 창을 더한다.

**`codemarket/src/main/resources/templates/chat/chat.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head('채팅', '/css/chat.css')}"></head>
<body class="chat-page">
<header th:replace="~{layout/fragments :: gnb('outsourcing')}"></header>

<div class="chat-layout" th:classappend="${page.room != null} ? 'has-room' : 'no-room'">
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
</div>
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
      <input class="input" data-field="amount" type="number" min="1" step="10000" placeholder="금액(원)" aria-label="금액(원)">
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

**`codemarket/src/main/resources/static/css/chat.css`**

```css
/* 채팅(O03). 시안 chat.html의 <style>을 옮기고, 방 머리, 요청서 카드, 입력 칸, 좁은 화면의 목록·방 전환을 더했다.
   넓은 화면에서는 페이지가 아니라 세 칸이 각각 스크롤된다. */
.chat-page { overflow: hidden; }
/* 그리드 칸의 기본 최소 높이는 내용 높이라 그대로 두면 대화가 길 때 칸이 화면보다 길어져 입력 칸이 밖으로 밀린다. 칸마다 안에서 스크롤되게 한다. */
.chat-layout > * { min-height: 0; }
.chat-room { overflow: hidden; }
.chat-list-head { display: flex; justify-content: space-between; align-items: baseline; padding: 16px; }
.chat-list-title { font-size: 17px; font-weight: 700; }
.chat-list .conv { color: inherit; }
.conv-body { flex: 1; min-width: 0; }
.conv-name, .conv-preview { display: block; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.conv-badge { max-width: 100%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; display: inline-block; }
.chat-empty { padding: 0 16px 16px; }
.chat-room-head { display: flex; align-items: center; gap: 10px; padding: 12px 20px; border-bottom: 1px solid var(--border); background: var(--bg); }
.chat-room-title { flex: 1; min-width: 0; }
.chat-subtitle { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.chat-back { display: none; }
.chat-placeholder { display: grid; place-items: center; background: var(--bg-subtle); }
.chat-messages { display: flex; flex-direction: column; gap: 14px; }
.chat-wrap { overflow-wrap: anywhere; }
.chat-pre { white-space: pre-wrap; overflow-wrap: anywhere; }
.bubble { white-space: pre-wrap; overflow-wrap: anywhere; }
.msg-center { align-self: center; align-items: center; max-width: 100%; }
.request-card { align-self: center; width: 520px; }
.request-card .request-body { white-space: pre-wrap; overflow-wrap: anywhere; max-height: 240px; overflow-y: auto; }
.chat-text { flex: 1; min-height: 40px; max-height: 120px; resize: none; border-radius: 20px; padding-top: 9px; line-height: 1.4; }
.chat-attach { cursor: pointer; position: relative; }
.chat-closed { justify-content: center; }
.chat-grow { flex: 1; }
.chat-link { display: block; overflow-wrap: anywhere; color: var(--primary); }
.chat-kv { grid-template-columns: 80px 1fr; }
.mini-table { width: 100%; font-size: 13px; border-collapse: collapse; margin: 10px 0; }
.mini-table td { padding: 6px 0; border-bottom: 1px solid var(--border); }
.mini-table td:last-child { text-align: right; font-variant-numeric: tabular-nums; white-space: nowrap; padding-left: 8px; }
.file-msg { display: flex; gap: 10px; align-items: center; padding: 10px 14px; border: 1px solid var(--border); border-radius: 12px;
  background: var(--bg); font-size: 14px; max-width: 100%; }
.file-info { flex: 1; min-width: 0; }
.file-icon { width: 36px; height: 36px; border-radius: 8px; background: var(--primary-50); color: var(--primary); display: grid;
  place-items: center; flex-shrink: 0; }
.quote-modal { max-width: 640px; }
.quote-item { border: 1px solid var(--border); border-radius: var(--radius); padding: 10px; }
.quote-item-row { display: grid; grid-template-columns: minmax(0, 2fr) minmax(0, 1fr) minmax(0, 1fr) auto; gap: 8px; align-items: center; }
.quote-revisions { max-width: 120px; }

/* 좁은 화면: /chat은 목록만, /chat/{id}는 방만 보인다(style.css가 720px 이하에서 목록을 숨긴다). */
@media (max-width: 720px) {
  .chat-layout { height: calc(100dvh - 64px); }
  .chat-layout.no-room .chat-list { display: block; }
  .chat-layout.no-room .chat-placeholder { display: none; }
  .chat-back { display: inline-grid; }
  .chat-room-head { padding: 10px 12px; }
  .chat-thread { padding: 16px 12px; }
  .request-card { width: 100%; }
  .quote-item-row { grid-template-columns: minmax(0, 1fr) minmax(0, 1fr) auto; }
  .quote-item-row [data-field="title"] { grid-column: 1 / -1; }
}
```

**`codemarket/src/main/resources/static/js/quote-form.js`**

```javascript
/* 채팅(O03)의 "견적 보내기"(제작자). 단계(마일스톤) 금액의 합이 총액이다. 보낸 뒤에는 chat.js에 알려 대화를 바로 다시 그린다. */
document.addEventListener("DOMContentLoaded", () => {
  const form = document.getElementById("quote-form");
  if (!form) return;
  const roomId = document.getElementById("chat-room").dataset.roomId;
  const items = document.getElementById("quote-items");
  const template = document.getElementById("quote-item-template");
  const totalBox = document.getElementById("quote-total");
  const addButton = document.getElementById("quote-add");
  const MAX = 10;

  const rows = () => [...items.querySelectorAll(".quote-item")];
  const field = (row, name) => row.querySelector(`[data-field="${name}"]`).value.trim();
  const amount = (row) => (field(row, "amount") === "" ? null : Number(field(row, "amount")));
  const total = () => rows().reduce((sum, row) => sum + (amount(row) || 0), 0);

  function refresh() {
    totalBox.textContent = "₩" + total().toLocaleString("ko-KR");
    addButton.disabled = rows().length >= MAX;
    rows().forEach((row) => { row.querySelector("[data-remove]").disabled = rows().length === 1; });
  }

  function add() {
    items.appendChild(template.content.cloneNode(true));
    refresh();
  }

  addButton.addEventListener("click", add);
  items.addEventListener("click", (e) => {
    const remove = e.target.closest("[data-remove]");
    if (remove && rows().length > 1) {
      remove.closest(".quote-item").remove();
      refresh();
    }
  });
  items.addEventListener("input", refresh);
  add();

  form.addEventListener("submit", (e) => {
    e.preventDefault();
    api.busy(form.querySelector("[type=submit]"), async () => {
      await api.post(`/api/chat/rooms/${roomId}/quotes`, {
        total: total(),
        revisionLimit: Number(document.getElementById("quote-revisions").value || 0),
        deliverables: document.getElementById("quote-deliverables").value,
        milestones: rows().map((row) => ({
          title: field(row, "title"),
          description: field(row, "description") || null,
          amount: amount(row),
          dueDate: field(row, "dueDate") || null,
        })),
      });
      form.closest(".modal-backdrop").classList.remove("open");
      form.reset();
      items.replaceChildren();
      add();
      document.dispatchEvent(new CustomEvent("chat:refresh"));
    });
  });
});
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*QuoteFlowTest'`

Expected: `BUILD SUCCESSFUL`, 12개 통과

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 585개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 견적 보내기·수락·거절과 표준 약관 계약서 추가"
```

---

### Task 5: 계약 화면(O04)과 동의·결제·취소

계약서에 양측이 동의하고 의뢰인이 결제하면 계약이 시작된다(스펙 7.5, O04).

- `POST /api/contracts/{id}/agree`(당사자, 한 번만): 양측이 동의하면 `PENDING_PAYMENT`. 상대에게 `CONTRACT_AGREED`(양측이 다 동의했으면 의뢰인에게 "결제하면 계약이 시작됩니다"). 상대가 탈퇴했으면 409.
- `POST /api/contracts/{id}/pay`(의뢰인): `OrderService.pay`와 같은 규칙이다. 바깥 트랜잭션에 합류하면 `IllegalStateException`, 계약 행 잠금, 승인(`PaymentRequest("contract-{id}", 총액)`) 직후 `PaymentCompensation.cancelIfRolledBack` 등록, 수수료율은 결제 시점의 `app.fee.outsourcing`, `payment` 기록(유일 키 `contract_id`), 요청은 `OPEN`일 때만 `MATCHED`(의뢰인이 마감했으면 그대로), 첫 마일스톤 시작, 제작자에게 `CONTRACT_PAID`. 상태별 409 문구: 동의 전, 이미 결제, 취소됨, 제작자 탈퇴.
- `POST /api/contracts/{id}/cancel`(당사자): 결제 전만. 상대에게 `CONTRACT_CANCELLED`.
- `/contracts/{id}`(당사자, 관리자도 404): 머리(상태, 제작자 프로필 링크, 계약일·작성일, 채팅), 결제 전 칸(양측 동의 상태, "계약서에 동의", "결제하기" 확인 창의 "테스트 결제입니다. 실제로 결제되지 않습니다.", "계약 취소"), 예치 총액·지급 완료·보관 중, 진행률과 최종 납기, 자동 승인 경고(D-n), 마일스톤 타임라인과 납품 기록, 계약서 요약·전문, 결제와 취소 안내. 마일스톤 버튼은 Task 6에서 더한다(화면 값 `MilestoneRow.can*`은 이 Task에서 만든다).
- 승인 취소 코드는 `common/payment/PaymentCompensation`으로 옮겨 `OrderService`도 그것을 쓴다(동작은 그대로).
- `Contract`: 두 번째 동의 409("이미 동의했습니다."), `markPaid` 수수료율 0 이상 1 미만, `getMilestones()`는 고칠 수 없는 목록.

테스트 도우미 `TestOutsourcing`에 서비스로 만드는 `draftContract`(견적 보내기 → 수락)와 `startedContract`(동의 → 결제)를 더한다.

**Files:**
- Modify (test): `codemarket/src/test/java/kr/ac/mjc/codemarket/support/TestOutsourcing.java`
- Modify (test): `codemarket/src/test/java/kr/ac/mjc/codemarket/support/TestSupportConfig.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/model/Contract.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/payment/PaymentCompensation.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/order/service/OrderService.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/notification/model/NotificationType.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/ContractRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/OutsourcingRequestRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/DeliveryRepository.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/ContractView.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ContractAccess.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ContractService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ContractQueryService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/ContractPageController.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/ContractApiController.java`
- Create: `codemarket/src/main/resources/templates/outsourcing/contract.html`
- Create: `codemarket/src/main/resources/static/js/contract.js`
- Create: `codemarket/src/main/resources/static/css/contract.css`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/model/ContractRulesTest.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/ContractPaymentTest.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/ContractPageTest.java`

**Interfaces:**
- Consumes: Task 3의 `ChatLog`, `MessageViews.file`, `OutsourcingLabels`; Task 4의 `QuoteService`; 2단계의 `PaymentGateway`, `Payment.forContract`, `PaymentRepository`; `MarkdownRenderer.render`
- Produces: `PaymentCompensation.cancelIfRolledBack(String transactionId, long amount, String paymentKey)`; `OrderService` 생성자에 `PaymentCompensation`이 더해진다
- Produces: `NotificationType.CONTRACT_CANCELLED`
- Produces: `ContractRepository.findWithLockById(Long)`; `OutsourcingRequestRepository.markMatched(Long id, LocalDateTime now) → int`; `DeliveryRepository.findByMilestoneContractIdOrderByIdAsc(Long)`
- Produces: `ContractAccess.viewable(long contractId, long viewerId)`, `locked(long contractId, long viewerId)`(404), 정적 `self`, `counterpart`
- Produces: `ContractService.AUTO_APPROVE_AFTER`(7일), `agree(long contractId, long userId)`, `cancel(long contractId, long userId)`, `pay(long contractId, long clientId)`, 정적 `link(Contract) → "/contracts/{id}"`
- Produces: `ContractView(...)`와 `Agreement`, `AutoApproval(int seq, String title, String deadline, long daysLeft)`, `MilestoneRow(long id, int seq, String title, String description, long amount, String schedule, String status, String statusLabel, String statusBadge, String stepClass, boolean autoApproved, List<DeliveryRow> deliveries, boolean canDeliver, boolean canStartRevision, boolean canApprove, boolean canRequestRevision)`, `DeliveryRow`
- Produces: `ContractQueryService.page(long contractId, long viewerId) → ContractView`
- Produces: `GET /contracts/{id}`, `POST /api/contracts/{id}/agree`, `/pay`, `/cancel`; `contract.html`의 `#contract[data-contract-id]`, `[data-contract-action]`, `#pay-modal`
- Produces (test): `TestOutsourcing.draftContract(long roomId) → long`(설계 600,000원 기한 2026-11-30, 개발 400,000원), `startedContract(long roomId) → long`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/support/TestOutsourcing.java`**

```java
package kr.ac.mjc.codemarket.support;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.CreateRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.QuoteRequests.MilestoneItem;
import kr.ac.mjc.codemarket.outsourcing.dto.QuoteRequests.QuoteRequest;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.model.Quote;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteMilestone;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.QuoteRepository;
import kr.ac.mjc.codemarket.outsourcing.service.ChatRoomService;
import kr.ac.mjc.codemarket.outsourcing.service.ContractService;
import kr.ac.mjc.codemarket.outsourcing.service.OutsourcingRequestService;
import kr.ac.mjc.codemarket.outsourcing.service.QuoteItems;
import kr.ac.mjc.codemarket.outsourcing.service.QuoteService;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.transaction.support.TransactionTemplate;

/** 외주 테스트의 준비 도우미. 채팅방과 계약을 만든다. */
public class TestOutsourcing {

    private final ChatRoomService chatRooms;
    private final OutsourcingRequestService requests;
    private final QuoteService quoteService;
    private final ContractService contractService;
    private final ChatRoomRepository rooms;
    private final QuoteRepository quotes;
    private final ContractRepository contracts;
    private final QuoteItems quoteItems;
    private final TransactionTemplate tx;
    private final Clock clock;

    public TestOutsourcing(ChatRoomService chatRooms, OutsourcingRequestService requests, QuoteService quoteService,
            ContractService contractService, ChatRoomRepository rooms, QuoteRepository quotes, ContractRepository contracts,
            QuoteItems quoteItems, TransactionTemplate tx, Clock clock) {
        this.chatRooms = chatRooms;
        this.requests = requests;
        this.quoteService = quoteService;
        this.contractService = contractService;
        this.rooms = rooms;
        this.quotes = quotes;
        this.contracts = contracts;
        this.quoteItems = quoteItems;
        this.tx = tx;
        this.clock = clock;
    }

    /** 요청 없는 문의 방("문의하기"). */
    public long inquiryRoom(User client, User seller) {
        return chatRooms.openInquiry(client.getId(), seller.getId(), null).roomId();
    }

    /** 지정 요청과 그 채팅방. 방 id를 돌려준다. */
    public long requestRoom(User client, User seller, String title) {
        return requests.create(client.getId(), new CreateRequest(title, title + " 요구사항", Platform.WEB, 1_000_000L, 2_000_000L, null,
                seller.getId(), null), List.of()).roomId();
    }

    /** 제작자가 두 단계(설계 600,000원 기한 2026-11-30, 개발 400,000원) 견적을 보내고 의뢰인이 수락한 계약서(DRAFT). 계약 id를 돌려준다. */
    public long draftContract(long roomId) {
        long[] parties = tx.execute(status -> {
            ChatRoom room = rooms.findById(roomId).orElseThrow();
            return new long[] {room.getClient().getId(), room.getSeller().getId()};
        });
        long quoteId = quoteService.send(roomId, parties[1], new QuoteRequest(1_000_000L, 1, "소스코드", List.of(
                new MilestoneItem("설계", "화면 설계", 600_000L, LocalDate.of(2026, 11, 30)),
                new MilestoneItem("개발", "기능 개발", 400_000L, null)))).id();
        return quoteService.accept(quoteId, parties[0]).contractId();
    }

    /** draftContract에 양측이 동의하고 의뢰인이 결제까지 마친 진행 중 계약. 결제 기록과 알림이 남는다. 계약 id를 돌려준다. */
    public long startedContract(long roomId) {
        long contractId = draftContract(roomId);
        long[] parties = tx.execute(status -> {
            ChatRoom room = rooms.findById(roomId).orElseThrow();
            return new long[] {room.getClient().getId(), room.getSeller().getId()};
        });
        contractService.agree(contractId, parties[0]);
        contractService.agree(contractId, parties[1]);
        contractService.pay(contractId, parties[0]);
        return contractId;
    }

    /**
     * 두 단계(설계 600,000원, 개발 400,000원)짜리 견적을 수락하고 양측이 동의해 결제까지 끝낸 진행 중 계약. 서비스를 거치지 않고
     * 엔티티로 만든다(결제 기록과 알림은 없다). 계약 id를 돌려준다.
     */
    public long paidContract(long roomId) {
        return tx.execute(status -> {
            ChatRoom room = rooms.findById(roomId).orElseThrow();
            List<QuoteMilestone> items = List.of(new QuoteMilestone("설계", "화면 설계", 600_000, null),
                    new QuoteMilestone("개발", "기능 개발", 400_000, null));
            Quote quote = quotes.save(new Quote(room, room.getSeller(), 1_000_000, quoteItems.write(items), 1, "소스코드"));
            quote.accept();
            Contract contract = contracts.save(Contract.fromQuote(quote, room, "테스트 계약", "약관", items));
            LocalDateTime now = LocalDateTime.now(clock);
            contract.agree(room.getClient().getId(), now);
            contract.agree(room.getSeller().getId(), now);
            contract.markPaid(new BigDecimal("0.10"), now);
            return contract.getId();
        });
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
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.QuoteRepository;
import kr.ac.mjc.codemarket.outsourcing.service.ChatRoomService;
import kr.ac.mjc.codemarket.outsourcing.service.ContractService;
import kr.ac.mjc.codemarket.outsourcing.service.OutsourcingRequestService;
import kr.ac.mjc.codemarket.outsourcing.service.QuoteItems;
import kr.ac.mjc.codemarket.outsourcing.service.QuoteService;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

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

    /** ClaudeAiEstimator 대신 쓴다. 테스트는 실제 AI를 부르지 않는다. */
    @Bean
    @Primary
    public FakeAiEstimator fakeAiEstimator() {
        return new FakeAiEstimator();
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

    @Bean
    public TestOutsourcing testOutsourcing(ChatRoomService chatRooms, OutsourcingRequestService requests, QuoteService quoteService,
            ContractService contractService, ChatRoomRepository rooms, QuoteRepository quotes, ContractRepository contracts,
            QuoteItems quoteItems, TransactionTemplate tx, Clock clock) {
        return new TestOutsourcing(chatRooms, requests, quoteService, contractService, rooms, quotes, contracts, quoteItems, tx, clock);
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/model/ContractRulesTest.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.model;

import static kr.ac.mjc.codemarket.support.Entities.NOW;
import static kr.ac.mjc.codemarket.support.Entities.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** 외주 단계에서 Contract에 더한 규칙: 한 사람은 한 번만 동의하고, 수수료율은 0 이상 1 미만이며, 마일스톤 목록은 밖에서 고칠 수 없다. */
class ContractRulesTest {

    private static Contract draft() {
        ChatRoom room = new ChatRoom(user(1), user(2), null);
        Quote quote = new Quote(room, user(2), 1_000_000, "[]", 1, "소스코드");
        return Contract.fromQuote(quote, room, "외주", "약관",
                List.of(new QuoteMilestone("설계", null, 600_000, null), new QuoteMilestone("개발", null, 400_000, null)));
    }

    @Test
    void aPartyAgreesOnlyOnceAndKeepsTheFirstTime() {
        Contract contract = draft();
        contract.agree(1, NOW);

        assertThatThrownBy(() -> contract.agree(1, NOW.plusHours(1)))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(e.getMessage()).isEqualTo("이미 동의했습니다.");
                });
        assertThat(contract.getClientAgreedAt()).isEqualTo(NOW);
        assertThat(contract.getStatus()).isEqualTo(ContractStatus.DRAFT);
    }

    @Test
    void theFeeRateMustBeAtLeastZeroAndBelowOne() {
        for (BigDecimal wrong : new BigDecimal[] {null, new BigDecimal("-0.01"), BigDecimal.ONE}) {
            Contract contract = draft();
            contract.agree(1, NOW);
            contract.agree(2, NOW);
            assertThatThrownBy(() -> contract.markPaid(wrong, NOW)).isInstanceOf(IllegalArgumentException.class);
            assertThat(contract.getStatus()).isEqualTo(ContractStatus.PENDING_PAYMENT);
        }
        Contract free = draft();
        free.agree(1, NOW);
        free.agree(2, NOW);
        free.markPaid(BigDecimal.ZERO, NOW);
        assertThat(free.getStatus()).isEqualTo(ContractStatus.IN_PROGRESS);
    }

    @Test
    void milestonesCannotBeChangedThroughTheGetter() {
        Contract contract = draft();

        assertThatThrownBy(() -> contract.getMilestones().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThat(contract.getMilestones()).hasSize(2);
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/ContractPaymentTest.java`**

```java
package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.payment.PaymentRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.MilestoneStatus;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.support.FakePaymentGateway.Refund;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.Races;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.model.UserStatus;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import kr.ac.mjc.codemarket.user.service.WithdrawalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 계약 동의, 결제, 취소(스펙 7.5): 양측 동의 → 결제 대기 → 의뢰인 결제 → 진행 중. 결제는 상품 결제와 같은 안전 규칙을 따른다
 * (행 잠금, 한 번만 결제, 승인 뒤 롤백이면 승인 취소). 판매자 탈퇴와 겹쳐도 둘 다 성공하지 않는다.
 */
class ContractPaymentTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private OutsourcingRequestRepository requests;
    @Autowired
    private UserRepository users;
    @Autowired
    private WithdrawalService withdrawals;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private JdbcTemplate jdbc;

    private User client;
    private User seller;
    private long roomId;
    private long contractId;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "이서연");
        roomId = outsourcing.requestRoom(client, seller, "미용실 예약 앱");
        contractId = outsourcing.draftContract(roomId);
    }

    private ResultActions act(User as, String action) throws Exception {
        return act(as, contractId, action);
    }

    private ResultActions act(User as, long id, String action) throws Exception {
        return mvc.perform(post("/api/contracts/" + id + "/" + action).with(user(testUsers.principal(as))).with(csrf()));
    }

    private void bothAgree(long id) throws Exception {
        act(client, id, "agree").andExpect(status().isOk());
        act(seller, id, "agree").andExpect(status().isOk());
    }

    private Contract contract(long id) {
        return contracts.findById(id).orElseThrow();
    }

    private List<String> notifications(String type) {
        return jdbc.queryForList("select concat(user_id, ' ', message, ' ', link) from notification where type = ? order by id",
                String.class, type);
    }

    private long payments() {
        return jdbc.queryForObject("select count(*) from payment where contract_id is not null", Long.class);
    }

    @Test
    void bothAgreeThenTheClientPaysAndTheFirstMilestoneStarts() throws Exception {
        act(client, "agree").andExpect(status().isOk());
        assertThat(contract(contractId).getStatus()).isEqualTo(ContractStatus.DRAFT);
        act(seller, "agree").andExpect(status().isOk());
        assertThat(contract(contractId).getStatus()).isEqualTo(ContractStatus.PENDING_PAYMENT);

        act(client, "pay").andExpect(status().isOk());

        tx.executeWithoutResult(status -> {
            Contract paid = contract(contractId);
            assertThat(paid.getStatus()).isEqualTo(ContractStatus.IN_PROGRESS);
            assertThat(paid.getFeeRate()).isEqualByComparingTo("0.10");
            assertThat(paid.getPaidAt()).isEqualTo(LocalDateTime.now(clock));
            assertThat(paid.getMilestones()).extracting(m -> m.getStatus())
                    .containsExactly(MilestoneStatus.IN_PROGRESS, MilestoneStatus.PENDING);
            assertThat(paid.heldAmount()).isEqualTo(1_000_000);
            assertThat(paid.getRequest().getStatus()).isEqualTo(RequestStatus.MATCHED);
        });
        assertThat(paymentGateway.confirms()).containsExactly(new PaymentRequest("contract-" + contractId, 1_000_000));
        assertThat(jdbc.queryForList("select concat(payer_id, ' ', amount, ' ', status) from payment where contract_id = ?", String.class,
                contractId)).containsExactly(client.getId() + " 1000000 PAID");
        assertThat(jdbc.queryForList("select body from message where room_id = ? and type = 'SYSTEM' order by id", String.class, roomId))
                .endsWith("김민준님이 계약서에 동의했습니다.",
                        "이서연님이 계약서에 동의했습니다. 양측이 동의해 의뢰인이 결제하면 계약이 시작됩니다.",
                        "결제가 끝나 계약이 시작되었습니다. 대금(₩1,000,000)은 단계를 승인할 때까지 보관됩니다.");
        String link = " /contracts/" + contractId;
        assertThat(notifications("CONTRACT_AGREED")).containsExactly(
                seller.getId() + " 김민준님이 '미용실 예약 앱' 계약서에 동의했습니다. 계약서를 확인하고 동의해 주세요." + link,
                client.getId() + " 양측이 '미용실 예약 앱' 계약서에 동의했습니다. 결제하면 계약이 시작됩니다." + link);
        assertThat(notifications("CONTRACT_PAID")).containsExactly(
                seller.getId() + " 김민준님이 '미용실 예약 앱' 계약을 결제했습니다. 첫 단계를 시작해 주세요." + link);
    }

    @Test
    void onlyTheClientPaysAndOnlyOnceBothHaveAgreed() throws Exception {
        act(client, "pay").andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("양측이 계약서에 동의해야 결제할 수 있습니다."));
        act(client, "agree").andExpect(status().isOk());
        act(client, "agree").andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("이미 동의했습니다."));
        act(seller, "agree").andExpect(status().isOk());

        act(seller, "pay").andExpect(status().isForbidden());
        act(testUsers.create("outsider@example.com", "윤서준"), "pay").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("계약을 찾을 수 없습니다."));
        act(testUsers.createAdmin("admin@example.com", "운영자"), "pay").andExpect(status().isNotFound());
        act(client, "pay").andExpect(status().isOk());
        act(client, "pay").andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("이미 결제한 계약입니다."));

        assertThat(paymentGateway.confirms()).hasSize(1);
        assertThat(payments()).isEqualTo(1);
    }

    @Test
    void eitherPartyCancelsBeforePaymentButNotAfter() throws Exception {
        act(seller, "agree").andExpect(status().isOk());
        act(client, "cancel").andExpect(status().isOk());

        assertThat(contract(contractId).getStatus()).isEqualTo(ContractStatus.CANCELLED);
        assertThat(notifications("CONTRACT_CANCELLED")).containsExactly(
                seller.getId() + " 김민준님이 '미용실 예약 앱' 계약을 취소했습니다. /contracts/" + contractId);
        act(client, "pay").andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("취소된 계약입니다."));
        act(seller, "agree").andExpect(status().isConflict());

        long started = outsourcing.startedContract(roomId);
        act(seller, started, "cancel").andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("결제 전 계약만 취소할 수 있습니다."));
        assertThat(contract(started).getStatus()).isEqualTo(ContractStatus.IN_PROGRESS);
    }

    @Test
    void paymentsSentAtTheSameMomentChargeOnce() throws Exception {
        bothAgree(contractId);

        List<Callable<Integer>> clicks = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            clicks.add(() -> act(client, "pay").andReturn().getResponse().getStatus());
        }
        List<Integer> statuses = Races.run(clicks);

        assertThat(statuses).containsOnlyOnce(200).filteredOn(s -> s != 200).containsOnly(409);
        assertThat(paymentGateway.confirms()).hasSize(1);
        assertThat(payments()).isEqualTo(1);
    }

    @Test
    void aFailureAfterTheApprovalCancelsTheCharge() throws Exception {
        paymentGateway.useTransactionId("same-tx");
        outsourcing.startedContract(outsourcing.requestRoom(client, seller, "다른 외주"));
        bothAgree(contractId);

        act(client, "pay").andExpect(status().isConflict());

        assertThat(contract(contractId).getStatus()).isEqualTo(ContractStatus.PENDING_PAYMENT);
        assertThat(paymentGateway.refunds()).containsExactly(new Refund("same-tx", 1_000_000));
        assertThat(payments()).isEqualTo(1);
    }

    @Test
    void paymentAndSellerWithdrawalNeverBothSucceed() throws Exception {
        bothAgree(contractId);

        List<Callable<String>> race = List.of(
                () -> {
                    try {
                        withdrawals.withdraw(seller.getId(), TestUsers.PASSWORD);
                        return "withdrawn";
                    } catch (BusinessException | org.springframework.dao.ConcurrencyFailureException e) {
                        return "kept";
                    }
                },
                () -> String.valueOf(act(client, "pay").andReturn().getResponse().getStatus()));
        List<String> results = Races.run(race);

        ContractStatus status = contract(contractId).getStatus();
        if (status == ContractStatus.IN_PROGRESS) {
            assertThat(results).containsExactly("kept", "200");
            assertThat(users.findById(seller.getId()).orElseThrow().getStatus()).isEqualTo(UserStatus.ACTIVE);
            assertThat(payments()).isEqualTo(1);
        } else {
            assertThat(status).isEqualTo(ContractStatus.CANCELLED);
            assertThat(results).containsExactly("withdrawn", "409");
            assertThat(payments()).isZero();
            assertThat(paymentGateway.refunds()).hasSameSizeAs(paymentGateway.confirms());
        }
    }

    @Test
    void aRequestTheClientClosedStaysClosedAfterPayment() throws Exception {
        tx.executeWithoutResult(s -> contract(contractId).getRequest().close());
        bothAgree(contractId);

        act(client, "pay").andExpect(status().isOk());

        tx.executeWithoutResult(s -> {
            OutsourcingRequest request = contract(contractId).getRequest();
            assertThat(request.getStatus()).isEqualTo(RequestStatus.CLOSED);
        });
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/ContractPageTest.java`**

```java
package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.Delivery;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.DeliveryRepository;
import kr.ac.mjc.codemarket.outsourcing.service.ContractService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/** 계약 화면(O04): 당사자만, 결제 전 동의와 결제 버튼, 보관 금액, 마일스톤과 납품 기록, 자동 승인까지 남은 날, 계약서 전문. */
class ContractPageTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private ContractService contractService;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private DeliveryRepository deliveries;
    @Autowired
    private TransactionTemplate tx;

    private User client;
    private User seller;
    private long roomId;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "이서연");
        roomId = outsourcing.requestRoom(client, seller, "미용실 예약 앱");
    }

    private String page(long contractId, User as) throws Exception {
        return mvc.perform(get("/contracts/" + contractId).with(user(testUsers.principal(as)))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void aDraftShowsTheAgreementButtonsAndTheTerms() throws Exception {
        long contractId = outsourcing.draftContract(roomId);

        String html = page(contractId, client);

        assertThat(html).contains("미용실 예약 앱", "동의 대기", "계약 동의 · 결제", "data-contract-action=\"agree\"",
                        "data-contract-action=\"cancel\"", "· 동의 전", "결제 전", "1. 설계", "기한 11.30", "2. 개발", "₩600,000",
                        "href=\"/chat/" + roomId + "\"", "href=\"/creators/" + seller.getId() + "\"", "/js/contract.js", "/css/contract.css",
                        "계약서 전문 보기", "<li>계약명: 미용실 예약 앱</li>", "10% (제작자 부담)", "· 작성일 2026.11.16")
                .doesNotContain("pay-modal", "data-modal-open=\"pay-modal\"");
    }

    @Test
    void onceBothAgreeOnlyTheClientIsOfferedPayment() throws Exception {
        long contractId = outsourcing.draftContract(roomId);
        contractService.agree(contractId, client.getId());
        contractService.agree(contractId, seller.getId());

        assertThat(page(contractId, client)).contains("결제 대기", "data-modal-open=\"pay-modal\"", "id=\"pay-modal\"",
                "테스트 결제입니다. 실제로 결제되지 않습니다.", "<b>₩1,000,000</b>을 결제합니다.").doesNotContain("data-contract-action=\"agree\"");
        assertThat(page(contractId, seller)).contains("data-contract-action=\"cancel\"").doesNotContain("pay-modal");
    }

    @Test
    void aStartedContractShowsWhatIsHeldAndWhatIsPaidOut() throws Exception {
        long contractId = outsourcing.startedContract(roomId);

        String html = page(contractId, seller);

        assertThat(html).contains("진행 중", "· 계약일 2026.11.16", "2026.11.16 결제 · 테스트 결제", "승인한 단계 0개", "₩1,000,000",
                        "0 / 2 단계 · 최종 납기 2026.11.30", "2026.11.16 ~ 2026.11.30", "단계마다 수정 1회 (안내)")
                .doesNotContain("계약 동의 · 결제", "data-contract-action");
    }

    @Test
    void aDeliveredStepShowsTheDeliveryAndTheDaysLeftBeforeAutoApproval() throws Exception {
        long contractId = outsourcing.startedContract(roomId);
        tx.executeWithoutResult(status -> {
            Contract contract = contracts.findById(contractId).orElseThrow();
            Milestone first = contract.getMilestones().getFirst();
            first.deliver(LocalDateTime.now(clock));
            deliveries.save(new Delivery(first, "설계 문서를 올렸습니다.\n확인 부탁드려요.", "https://example.com/plan", null));
        });
        clock.advance(Duration.ofDays(2));

        String html = page(contractId, client);

        assertThat(html).contains("마일스톤 1 승인 대기 중 · D-5", "2026년 11월 23일 (월) 오전 10:00까지 승인하거나 수정을 요청하지 않으면",
                "납품됨 · 승인 대기", "기한 11.30 · 납품 11.16", "📦 납품 11.16 10:00", "설계 문서를 올렸습니다.\n확인 부탁드려요.",
                "href=\"https://example.com/plan\"", "rel=\"noopener noreferrer nofollow\"");
    }

    @Test
    void outsidersAndAdminsGetNotFoundAndVisitorsAreSentToLogin() throws Exception {
        long contractId = outsourcing.draftContract(roomId);

        mvc.perform(get("/contracts/" + contractId).with(user(testUsers.principal(testUsers.create("outsider@example.com", "윤서준")))))
                .andExpect(status().isNotFound());
        mvc.perform(get("/contracts/" + contractId).with(user(testUsers.principal(testUsers.createAdmin("admin@example.com", "운영자")))))
                .andExpect(status().isNotFound());
        mvc.perform(get("/contracts/" + contractId)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*ContractRulesTest' --tests '*ContractPaymentTest' --tests '*ContractPageTest'`

Expected: FAIL. 컴파일 오류. `TestOutsourcing`, `TestSupportConfig`, `ContractPageTest`에서 `cannot find symbol` `class ContractService`가 난다.

- [ ] **Step 3: 구현한다**

엔티티와 결제 보상. `OrderService`는 승인 취소 코드를 `PaymentCompensation`으로 옮긴 것 말고는 그대로다.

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
import java.util.Collections;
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

    /** 한 사람은 한 번만 동의한다. 다시 동의해 동의 시각이 바뀌지 않게 한다. */
    public void agree(long userId, LocalDateTime now) {
        if (status != ContractStatus.DRAFT) {
            throw BusinessException.conflict("이미 동의가 끝난 계약입니다.");
        }
        if (client.getId() == userId) {
            requireNotAgreed(clientAgreedAt);
            clientAgreedAt = now;
        } else if (seller.getId() == userId) {
            requireNotAgreed(sellerAgreedAt);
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
        if (feeRate == null || feeRate.signum() < 0 || feeRate.compareTo(BigDecimal.ONE) >= 0) {
            throw new IllegalArgumentException("Fee rate must be at least 0 and below 1: " + feeRate);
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

    private static void requireNotAgreed(LocalDateTime agreedAt) {
        if (agreedAt != null) {
            throw BusinessException.conflict("이미 동의했습니다.");
        }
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

    /** 순서대로의 마일스톤. 고칠 수 없는 목록이다(상태는 approveMilestone 같은 메서드로만 바꾼다). */
    public List<Milestone> getMilestones() {
        return Collections.unmodifiableList(milestones);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/payment/PaymentCompensation.java`**

```java
package kr.ac.mjc.codemarket.common.payment;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 결제 승인 뒤의 보상. 승인한 다음 DB가 롤백되면 승인을 취소해 돈만 빠져나가는 일이 없게 한다. 커밋 결과를 알 수 없으면 취소하지 않고
 * 사람이 대사할 수 있게 기록만 한다. 상품 주문(OrderService.pay)과 외주 계약(ContractService.pay)이 같은 규칙을 쓴다.
 * 결제 트랜잭션 안에서, 승인(PaymentGateway.confirm) 바로 뒤에 부른다.
 */
@Component
public class PaymentCompensation {

    private static final Logger log = LoggerFactory.getLogger(PaymentCompensation.class);

    private final PaymentGateway gateway;

    public PaymentCompensation(PaymentGateway gateway) {
        this.gateway = gateway;
    }

    /** paymentKey는 가맹점 주문 번호("order-{id}", "contract-{id}")이고 기록에만 쓴다. */
    public void cancelIfRolledBack(String transactionId, long amount, String paymentKey) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_UNKNOWN) {
                    // 커밋 결과를 알 수 없다. 환불하지 않고 사람이 대사할 수 있게 남긴다.
                    log.error("Payment outcome unknown, reconcile manually: tx={}, key={}", transactionId, paymentKey);
                    return;
                }
                if (status != STATUS_ROLLED_BACK) {
                    return;
                }
                try {
                    gateway.refund(transactionId, amount);
                } catch (RuntimeException e) {
                    log.error("Payment cancel after rollback failed: tx={}", transactionId, e);
                }
            }
        });
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/order/service/OrderService.java`**

```java
package kr.ac.mjc.codemarket.order.service;

import java.sql.Connection;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.payment.PaymentCompensation;
import kr.ac.mjc.codemarket.common.payment.PaymentGateway;
import kr.ac.mjc.codemarket.common.payment.PaymentRequest;
import kr.ac.mjc.codemarket.common.payment.PaymentResult;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.order.model.License;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.model.Payment;
import kr.ac.mjc.codemarket.order.repository.LicenseRepository;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.order.repository.PaymentRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** 주문 생성과 모의 결제(스펙 7.2의 1, 2단계). */
@Service
public class OrderService {

    public static final String ALREADY_BOUGHT = "이미 구매한 상품입니다. 내 정보에서 내려받을 수 있습니다.";

    private static final List<OrderStatus> PURCHASED = List.of(OrderStatus.PAID, OrderStatus.CONFIRMED);

    private final OrderRepository orders;
    private final LicenseTierRepository tiers;
    private final ProductRepository products;
    private final PaymentRepository payments;
    private final LicenseRepository licenses;
    private final LicenseKeyGenerator licenseKeys;
    private final PaymentGateway gateway;
    private final PaymentCompensation compensation;
    private final NotificationService notifications;
    private final UserRepository users;
    private final AppProperties properties;
    private final Clock clock;

    public OrderService(OrderRepository orders, LicenseTierRepository tiers, ProductRepository products, PaymentRepository payments,
            LicenseRepository licenses, LicenseKeyGenerator licenseKeys, PaymentGateway gateway, PaymentCompensation compensation,
            NotificationService notifications, UserRepository users, AppProperties properties, Clock clock) {
        this.orders = orders;
        this.tiers = tiers;
        this.products = products;
        this.payments = payments;
        this.licenses = licenses;
        this.licenseKeys = licenseKeys;
        this.gateway = gateway;
        this.compensation = compensation;
        this.notifications = notifications;
        this.users = users;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * 결제 전 주문을 만든다. 같은 등급의 결제 전 주문이 있고 가격이 그대로면 그 주문을 다시 쓴다.
     * 가격이 바뀌었으면 새 주문을 만든다. 결제하지 않은 옛 주문은 그대로 두어도 해가 없다.
     */
    @Transactional
    public long create(long buyerId, long licenseTierId) {
        LicenseTier tier = tiers.findById(licenseTierId).orElseThrow(() -> BusinessException.notFound("라이선스를 찾을 수 없습니다."));
        Product product = tier.getProduct();
        if (product.getStatus() != ProductStatus.PUBLISHED && !product.isOwnedBy(buyerId)) {
            throw BusinessException.notFound("상품을 찾을 수 없습니다.");
        }
        if (orders.existsByBuyerIdAndProductIdAndStatusIn(buyerId, product.getId(), PURCHASED)) {
            throw BusinessException.conflict(ALREADY_BOUGHT);
        }
        Optional<Order> pending = orders.findFirstByBuyerIdAndLicenseTierIdAndStatusOrderByIdDesc(buyerId, licenseTierId, OrderStatus.PENDING_PAYMENT);
        if (pending.isPresent() && tier.isActive() && pending.get().getAmount() == tier.getPrice()) {
            return pending.get().getId();
        }
        // 본인 상품(403)과 판매를 멈춘 등급(409)은 Order가 거절한다. 공개되지 않은 상품은 위에서 이미 404로 걸러진다.
        return orders.save(new Order(users.getReferenceById(buyerId), tier)).getId();
    }

    /**
     * 환불 제한 고지에 동의한 시각을 남기고 결제한다. 수수료율 저장, 라이선스 발급, 판매 수 증가를 한 트랜잭션에서 한다.
     * 주문 행을 잠가 같은 주문을 두 번 결제하지 않는다.
     * READ COMMITTED로 실행한다. 아래 '이미 구매했는지' 확인이 잠금 없는 일반 조회인데도, 상품 행 UPDATE를 기다린 뒤에는
     * 매번 새 스냅샷을 읽어 먼저 커밋된 다른 결제의 PAID 주문을 보기 때문이다(REPEATABLE READ는 첫 읽기 시점 스냅샷을 계속 쓴다).
     * 바깥 트랜잭션에 합류하면 이 격리 수준이 적용되지 않아 같은 구매자의 이중 결제를 놓칠 수 있으므로, 호출하는 쪽은 트랜잭션 밖에서 불러야 한다.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void pay(long orderId, long buyerId, boolean refundPolicyAgreed) {
        Integer isolation = TransactionSynchronizationManager.getCurrentTransactionIsolationLevel();
        if (isolation == null || isolation != Connection.TRANSACTION_READ_COMMITTED) {
            throw new IllegalStateException("OrderService.pay must start its own READ COMMITTED transaction");
        }
        if (!refundPolicyAgreed) {
            throw BusinessException.badRequest("환불 안내에 동의해 주세요.");
        }
        Order order = orders.findWithLockById(orderId)
                .filter(o -> o.isBoughtBy(buyerId))
                .orElseThrow(() -> BusinessException.notFound("주문을 찾을 수 없습니다."));
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw BusinessException.conflict(order.getStatus() == OrderStatus.REFUNDED
                    ? "환불된 주문입니다. 다시 구매하려면 상품 화면에서 주문해 주세요."
                    : "이미 결제한 주문입니다.");
        }
        // 결제 전 주문을 다시 쓸 때도 등급과 가격을 다시 확인한다.
        LicenseTier tier = order.getLicenseTier();
        if (!tier.isActive()) {
            throw BusinessException.conflict("판매를 멈춘 라이선스입니다. 상품 페이지에서 다시 골라 주세요.");
        }
        if (tier.getPrice() != order.getAmount()) {
            throw BusinessException.conflict("가격이 바뀌었습니다. 상품 페이지에서 다시 구매해 주세요.");
        }
        Product product = order.getProduct();
        // 공개 상품일 때만 판매 수가 오른다. 탈퇴로 숨겨졌거나 재심사 중이면 0행이고 결제하지 않는다.
        if (products.increaseSalesIfPublished(product.getId()) == 0) {
            throw BusinessException.conflict("지금은 판매하지 않는 상품입니다.");
        }
        // 위 UPDATE가 상품 행의 X 잠금을 잡았으므로 같은 상품의 결제는 여기서 줄을 선다. 반드시 UPDATE '뒤'에 확인해야 한다.
        // 기다린 뒤 READ COMMITTED의 새 스냅샷으로 읽으므로 앞선 결제가 커밋한 PAID 주문을 놓치지 않는다.
        // 일부러 잠금 읽기를 쓰지 않는다. 주문 행을 더 잠그면 환불(주문 행 -> 상품 행)과 순서가 뒤집혀 교착이 난다.
        // 지금 결제하는 주문은 아직 PENDING_PAYMENT라 걸리지 않는다.
        if (orders.existsByBuyerIdAndProductIdAndStatusIn(buyerId, product.getId(), PURCHASED)) {
            throw BusinessException.conflict(ALREADY_BOUGHT);
        }

        LocalDateTime now = LocalDateTime.now(clock);
        PaymentResult result = gateway.confirm(new PaymentRequest("order-" + order.getId(), order.getAmount()));
        compensation.cancelIfRolledBack(result.transactionId(), order.getAmount(), "order-" + order.getId());
        order.pay(properties.fee().market(), now);
        payments.save(Payment.forOrder(order, result.method(), result.gateway(), result.transactionId(), now));
        licenses.save(new License(order, licenseKeys.generate()));
        notifications.notify(product.getSeller().getId(), NotificationType.ORDER_RECEIVED,
                "'%s' 주문이 들어왔습니다.".formatted(product.getTitle()), "/seller/products");
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/notification/model/NotificationType.java`**

```java
package kr.ac.mjc.codemarket.notification.model;

public enum NotificationType {
    ORDER_RECEIVED,
    /** 판매자에게: 나를 지정한 외주 요청이 왔다. 채팅방으로 연결한다. */
    REQUEST_RECEIVED,
    PROPOSAL_RECEIVED,
    PROPOSAL_SELECTED,
    QUOTE_RECEIVED,
    /** 제작자에게: 의뢰인이 견적을 수락해 계약서가 만들어졌다. 계약서에 동의해야 결제로 넘어간다. */
    QUOTE_ACCEPTED,
    CONTRACT_AGREED,
    CONTRACT_PAID,
    /** 상대에게: 결제 전 계약을 한쪽이 취소했다. */
    CONTRACT_CANCELLED,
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

리포지토리.

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/ContractRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContractRepository extends JpaRepository<Contract, Long> {

    /** 계약 행을 잠근다. 같은 계약의 동의, 결제, 취소, 마일스톤 처리와 자동 승인이 줄을 서서 서로 덮어쓰지 않게 한다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Contract> findWithLockById(Long id);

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

    /** 결제가 끝난 계약(ContractStatus.PAID)이 있는 방인지. 있으면 채팅의 연락처를 가리지 않는다. */
    boolean existsByRoomIdAndStatusIn(Long roomId, Collection<ContractStatus> statuses);

    /** 대화 목록과 채팅 옆 칸의 계약 요약: 방마다 취소되지 않은 계약을 새것부터. */
    List<Contract> findByRoomIdInAndStatusNotOrderByIdDesc(Collection<Long> roomIds, ContractStatus status);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/OutsourcingRequestRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import java.time.LocalDateTime;
import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OutsourcingRequestRepository extends JpaRepository<OutsourcingRequest, Long> {

    List<OutsourcingRequest> findByClientIdAndStatus(Long clientId, RequestStatus status);

    /**
     * 계약 결제가 끝나면 모집 중인 요청을 MATCHED로 바꾼다(스펙 7.5). 의뢰인이 이미 마감했으면 그대로 둔다(OutsourcingRequest.markMatched와 같은 규칙).
     * 마감과 동시에 일어나도 서로 덮어쓰지 않게 조건을 건 UPDATE 한 줄로 바꾼다.
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            update OutsourcingRequest r set r.status = kr.ac.mjc.codemarket.outsourcing.model.RequestStatus.MATCHED, r.updatedAt = :now
            where r.id = :id and r.status = kr.ac.mjc.codemarket.outsourcing.model.RequestStatus.OPEN
            """)
    int markMatched(@Param("id") Long id, @Param("now") LocalDateTime now);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/DeliveryRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.Delivery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DeliveryRepository extends JpaRepository<Delivery, Long> {

    List<Delivery> findByMilestoneIdOrderByIdAsc(Long milestoneId);

    /** 계약 화면의 납품 기록: 이 계약의 모든 납품을 오래된 것부터. */
    List<Delivery> findByMilestoneContractIdOrderByIdAsc(Long contractId);

    /** 이 파일이 userId가 당사자인 계약의 납품물인지. 납품 파일 다운로드 권한(스펙 10장)에 쓴다. */
    @Query("""
            select count(d) > 0 from Delivery d
            where d.file.id = :fileId and (d.milestone.contract.client.id = :userId or d.milestone.contract.seller.id = :userId)
            """)
    boolean existsFileForParty(@Param("fileId") Long fileId, @Param("userId") Long userId);
}
```

화면 값과 서비스.

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/ContractView.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.dto;

import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.dto.MessageView.FileView;

/**
 * 계약 화면(O04). 금액은 원이다. 보관 중(held)은 저장하지 않고 예치 총액에서 승인된 마일스톤 합을 뺀 값이다(스펙 7.5).
 * client는 보는 사람이 의뢰인인지다. can으로 시작하는 값은 지금 보는 사람이 누를 수 있는 버튼이다.
 * termsHtml은 MarkdownRenderer의 결과라 th:utext로 그린다. autoApproval은 승인 대기 중인 단계가 있을 때만 있다.
 */
public record ContractView(long id, String title, String status, String statusLabel, String statusBadge, boolean client,
        String clientName, String sellerName, Long sellerProfileId, String contractDate, long roomId,
        boolean prePayment, Agreement clientAgreement, Agreement sellerAgreement, boolean canAgree, boolean canPay, boolean canCancel,
        boolean paid, String paidDate, long total, long paidOut, long held, int approvedCount, int milestoneCount, int percent,
        String finalDue, AutoApproval autoApproval, List<MilestoneRow> milestones,
        int revisionLimit, String deliverables, String feeRateLabel, String termsHtml) {

    /** at은 동의한 시각("2026.11.16 10:00")이고 아직이면 null이다. */
    public record Agreement(String name, String at) {
    }

    /** deadline은 "2026년 11월 23일 (월) 오전 10:00", daysLeft는 남은 날(올림, 지났으면 0)이다. */
    public record AutoApproval(int seq, String title, String deadline, long daysLeft) {
    }

    /**
     * schedule은 "기한 11.30 · 납품 11.20 · 승인 11.21"처럼 있는 날짜만 이은 것이다. stepClass는 타임라인의 점 모양이다:
     * done(승인), current(진행 중·납품됨·수정 요청), 빈 값(대기). canDeliver와 canStartRevision은 제작자, canApprove와
     * canRequestRevision은 의뢰인에게만 true다.
     */
    public record MilestoneRow(long id, int seq, String title, String description, long amount, String schedule, String status,
            String statusLabel, String statusBadge, String stepClass, boolean autoApproved, List<DeliveryRow> deliveries,
            boolean canDeliver, boolean canStartRevision, boolean canApprove, boolean canRequestRevision) {
    }

    /** link는 http(s) 주소일 때만 있다. revisionReason은 의뢰인이 이 납품에 대해 수정을 요청했을 때만 있다. */
    public record DeliveryRow(String date, String note, String link, FileView file, String revisionReason) {
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ContractAccess.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.stereotype.Component;

/**
 * 계약은 당사자(의뢰인과 제작자)만 본다. 관리자도 아니다. 남의 계약은 있는지조차 알리지 않는다(404, 스펙 8.3, 12장 "남의 계약 404").
 * 호출하는 쪽의 트랜잭션 안에서 쓴다.
 */
@Component
public class ContractAccess {

    private final ContractRepository contracts;

    public ContractAccess(ContractRepository contracts) {
        this.contracts = contracts;
    }

    public Contract viewable(long contractId, long viewerId) {
        return contracts.findById(contractId).filter(contract -> contract.isParty(viewerId)).orElseThrow(ContractAccess::notFound);
    }

    /** viewable과 같지만 행을 잠근다. 계약을 바꾸는 쪽이 READ COMMITTED 트랜잭션의 첫 조회로 쓴다. */
    public Contract locked(long contractId, long viewerId) {
        return contracts.findWithLockById(contractId).filter(contract -> contract.isParty(viewerId)).orElseThrow(ContractAccess::notFound);
    }

    public static User self(Contract contract, long userId) {
        return contract.getClient().getId() == userId ? contract.getClient() : contract.getSeller();
    }

    public static User counterpart(Contract contract, long userId) {
        return contract.getClient().getId() == userId ? contract.getSeller() : contract.getClient();
    }

    static BusinessException notFound() {
        return BusinessException.notFound("계약을 찾을 수 없습니다.");
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ContractService.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import java.sql.Connection;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.payment.PaymentCompensation;
import kr.ac.mjc.codemarket.common.payment.PaymentGateway;
import kr.ac.mjc.codemarket.common.payment.PaymentRequest;
import kr.ac.mjc.codemarket.common.payment.PaymentResult;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.order.model.Payment;
import kr.ac.mjc.codemarket.order.repository.PaymentRepository;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingLabels;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 계약 동의, 결제, 취소(스펙 7.5, O04). 양측이 동의하면 결제 대기(PENDING_PAYMENT), 의뢰인이 결제하면 진행 중(IN_PROGRESS)이 되고 첫 마일스톤이 시작된다.
 * 결제 전에는 어느 쪽이든 취소할 수 있다.
 * <p>
 * 모든 메서드는 계약 행을 잠그는 조회로 시작하고 READ COMMITTED로 실행한다. 잠금을 기다린 뒤에는 앞선 요청(다른 쪽의 동의, 탈퇴로 인한 취소)이
 * 커밋한 값을 읽는다. 결제는 상품 결제(OrderService.pay)와 같은 규칙을 따른다: 바깥 트랜잭션에 합류하지 않고, 승인 뒤 DB가 롤백되면
 * 승인을 취소한다(PaymentCompensation). 결제 기록의 contract_id가 유일 키라 같은 계약이 두 번 결제되지 않는다.
 */
@Service
public class ContractService {

    /** 납품 후 이 기간 안에 의뢰인이 승인하거나 수정을 요청하지 않으면 자동으로 승인된다(스펙 7.6). */
    public static final Duration AUTO_APPROVE_AFTER = Duration.ofDays(7);

    private final ContractAccess access;
    private final PaymentRepository payments;
    private final OutsourcingRequestRepository requests;
    private final PaymentGateway gateway;
    private final PaymentCompensation compensation;
    private final ChatLog chatLog;
    private final NotificationService notifications;
    private final AppProperties properties;
    private final Clock clock;

    public ContractService(ContractAccess access, PaymentRepository payments, OutsourcingRequestRepository requests, PaymentGateway gateway,
            PaymentCompensation compensation, ChatLog chatLog, NotificationService notifications, AppProperties properties, Clock clock) {
        this.access = access;
        this.payments = payments;
        this.requests = requests;
        this.gateway = gateway;
        this.compensation = compensation;
        this.chatLog = chatLog;
        this.notifications = notifications;
        this.properties = properties;
        this.clock = clock;
    }

    /** 한 사람은 한 번만 동의한다. 양측이 모두 동의하면 결제 대기가 되고 의뢰인에게 결제를 알린다. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void agree(long contractId, long userId) {
        Contract contract = access.locked(contractId, userId);
        User me = ContractAccess.self(contract, userId);
        User other = ContractAccess.counterpart(contract, userId);
        if (!other.isActive()) {
            throw BusinessException.conflict("상대가 탈퇴해 계약을 진행할 수 없습니다.");
        }
        contract.agree(userId, LocalDateTime.now(clock));
        String link = link(contract);
        if (contract.getStatus() == ContractStatus.PENDING_PAYMENT) {
            chatLog.system(contract.getRoom(), "%s님이 계약서에 동의했습니다. 양측이 동의해 의뢰인이 결제하면 계약이 시작됩니다."
                    .formatted(me.getNickname()), userId);
            String message = other.getId().equals(contract.getClient().getId())
                    ? "양측이 '%s' 계약서에 동의했습니다. 결제하면 계약이 시작됩니다.".formatted(contract.getTitle())
                    : "%s님도 '%s' 계약서에 동의했습니다. 의뢰인의 결제를 기다립니다.".formatted(me.getNickname(), contract.getTitle());
            notifications.notify(other.getId(), NotificationType.CONTRACT_AGREED, message, link);
        } else {
            chatLog.system(contract.getRoom(), "%s님이 계약서에 동의했습니다.".formatted(me.getNickname()), userId);
            notifications.notify(other.getId(), NotificationType.CONTRACT_AGREED,
                    "%s님이 '%s' 계약서에 동의했습니다. 계약서를 확인하고 동의해 주세요.".formatted(me.getNickname(), contract.getTitle()), link);
        }
    }

    /** 결제 전(DRAFT, PENDING_PAYMENT) 계약만 어느 쪽이든 취소한다. 견적은 수락된 채로 남고, 제작자는 새 견적을 보낼 수 있다. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancel(long contractId, long userId) {
        Contract contract = access.locked(contractId, userId);
        User me = ContractAccess.self(contract, userId);
        User other = ContractAccess.counterpart(contract, userId);
        contract.cancel();
        chatLog.system(contract.getRoom(), "%s님이 계약을 취소했습니다.".formatted(me.getNickname()), userId);
        if (other.isActive()) {
            notifications.notify(other.getId(), NotificationType.CONTRACT_CANCELLED,
                    "%s님이 '%s' 계약을 취소했습니다.".formatted(me.getNickname(), contract.getTitle()), link(contract));
        }
    }

    /**
     * 의뢰인이 확인 창에서 결제한다(모의 결제). 수수료율은 결제 시점의 값(app.fee.outsourcing)을 저장하고, 요청은 MATCHED가 된다.
     * 보관 금액은 저장하지 않는다(Contract.heldAmount). 트랜잭션 밖에서 불러야 한다.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void pay(long contractId, long clientId) {
        Integer isolation = TransactionSynchronizationManager.getCurrentTransactionIsolationLevel();
        if (isolation == null || isolation != Connection.TRANSACTION_READ_COMMITTED) {
            throw new IllegalStateException("ContractService.pay must start its own READ COMMITTED transaction");
        }
        Contract contract = access.locked(contractId, clientId);
        if (contract.getClient().getId() != clientId) {
            throw BusinessException.forbidden("의뢰인만 결제할 수 있습니다.");
        }
        switch (contract.getStatus()) {
            case PENDING_PAYMENT -> {
            }
            case DRAFT -> throw BusinessException.conflict("양측이 계약서에 동의해야 결제할 수 있습니다.");
            case IN_PROGRESS, COMPLETED -> throw BusinessException.conflict("이미 결제한 계약입니다.");
            case CANCELLED -> throw BusinessException.conflict("취소된 계약입니다.");
        }
        if (!contract.getSeller().isActive()) {
            throw BusinessException.conflict("제작자가 탈퇴해 결제할 수 없습니다.");
        }

        LocalDateTime now = LocalDateTime.now(clock);
        String key = "contract-" + contract.getId();
        PaymentResult result = gateway.confirm(new PaymentRequest(key, contract.getTotal()));
        compensation.cancelIfRolledBack(result.transactionId(), contract.getTotal(), key);
        contract.markPaid(properties.fee().outsourcing(), now);
        payments.save(Payment.forContract(contract, result.method(), result.gateway(), result.transactionId(), now));
        if (contract.getRequest() != null) {
            requests.markMatched(contract.getRequest().getId(), now);
        }
        chatLog.system(contract.getRoom(), "결제가 끝나 계약이 시작되었습니다. 대금(%s)은 단계를 승인할 때까지 보관됩니다."
                .formatted(OutsourcingLabels.won(contract.getTotal())), clientId);
        notifications.notify(contract.getSeller().getId(), NotificationType.CONTRACT_PAID,
                "%s님이 '%s' 계약을 결제했습니다. 첫 단계를 시작해 주세요.".formatted(contract.getClient().getNickname(), contract.getTitle()),
                link(contract));
    }

    static String link(Contract contract) {
        return "/contracts/" + contract.getId();
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/ContractQueryService.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.markdown.MarkdownRenderer;
import kr.ac.mjc.codemarket.outsourcing.dto.ContractView;
import kr.ac.mjc.codemarket.outsourcing.dto.ContractView.Agreement;
import kr.ac.mjc.codemarket.outsourcing.dto.ContractView.AutoApproval;
import kr.ac.mjc.codemarket.outsourcing.dto.ContractView.DeliveryRow;
import kr.ac.mjc.codemarket.outsourcing.dto.ContractView.MilestoneRow;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingLabels;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.Delivery;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.model.MilestoneStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.DeliveryRepository;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 계약 화면(O04)의 값. 당사자만 본다(ContractAccess, 아니면 404). */
@Service
public class ContractQueryService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy.MM.dd");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm");
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("MM.dd");
    private static final DateTimeFormatter SHORT_TIME = DateTimeFormatter.ofPattern("MM.dd HH:mm");
    private static final DateTimeFormatter DEADLINE = DateTimeFormatter.ofPattern("yyyy년 M월 d일 (E) a h:mm", Locale.KOREAN);
    private static final Pattern WEB_URL = Pattern.compile("(?i)https?://\\S+");

    private final ContractAccess access;
    private final DeliveryRepository deliveries;
    private final MarkdownRenderer markdown;
    private final AppProperties properties;
    private final Clock clock;

    public ContractQueryService(ContractAccess access, DeliveryRepository deliveries, MarkdownRenderer markdown, AppProperties properties,
            Clock clock) {
        this.access = access;
        this.deliveries = deliveries;
        this.markdown = markdown;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ContractView page(long contractId, long viewerId) {
        Contract contract = access.viewable(contractId, viewerId);
        boolean client = contract.getClient().getId() == viewerId;
        User seller = contract.getSeller();
        User counterpart = ContractAccess.counterpart(contract, viewerId);
        ContractStatus status = contract.getStatus();
        boolean prePayment = status == ContractStatus.DRAFT || status == ContractStatus.PENDING_PAYMENT;
        LocalDateTime myAgreement = client ? contract.getClientAgreedAt() : contract.getSellerAgreedAt();

        List<Milestone> milestones = contract.getMilestones();
        Map<Long, List<Delivery>> byMilestone = deliveries.findByMilestoneContractIdOrderByIdAsc(contract.getId()).stream()
                .collect(Collectors.groupingBy(delivery -> delivery.getMilestone().getId()));
        List<MilestoneRow> rows = milestones.stream()
                .map(m -> row(m, byMilestone.getOrDefault(m.getId(), List.of()), client, status == ContractStatus.IN_PROGRESS))
                .toList();
        int approved = (int) milestones.stream().filter(m -> m.getStatus() == MilestoneStatus.APPROVED).count();
        long paidOut = contract.paidOutAmount();
        LocalDate finalDue = milestones.stream().map(Milestone::getDueDate).filter(Objects::nonNull).max(LocalDate::compareTo).orElse(null);
        BigDecimal feeRate = contract.getFeeRate() != null ? contract.getFeeRate() : properties.fee().outsourcing();
        LocalDateTime dated = contract.getPaidAt() != null ? contract.getPaidAt() : contract.getCreatedAt();

        return new ContractView(contract.getId(), contract.getTitle(), status.name(), OutsourcingLabels.contractStatus(status),
                OutsourcingLabels.contractBadge(status), client, contract.getClient().getNickname(), seller.getNickname(),
                seller.isActive() ? seller.getId() : null, dated.format(DATE), contract.getRoom().getId(),
                prePayment, agreement(contract.getClient(), contract.getClientAgreedAt()), agreement(seller, contract.getSellerAgreedAt()),
                status == ContractStatus.DRAFT && myAgreement == null && counterpart.isActive(),
                client && status == ContractStatus.PENDING_PAYMENT && seller.isActive(), prePayment,
                contract.getPaidAt() != null, contract.getPaidAt() == null ? null : contract.getPaidAt().format(DATE),
                contract.getTotal(), paidOut, contract.heldAmount(), approved, milestones.size(),
                contract.getTotal() == 0 ? 0 : (int) (paidOut * 100 / contract.getTotal()),
                finalDue == null ? null : finalDue.format(DATE), autoApproval(milestones), rows,
                contract.getRevisionLimit(), contract.getQuote().getDeliverables(),
                feeRate.movePointRight(2).stripTrailingZeros().toPlainString() + "%", markdown.render(contract.getTermsSnapshot()));
    }

    private static Agreement agreement(User user, LocalDateTime at) {
        return new Agreement(user.getNickname(), at == null ? null : at.format(DATE_TIME));
    }

    /** 승인을 기다리는 첫 단계. 납품 후 7일이 지나면 자동 처리 작업이 승인한다. */
    private AutoApproval autoApproval(List<Milestone> milestones) {
        LocalDateTime now = LocalDateTime.now(clock);
        return milestones.stream()
                .filter(m -> m.getStatus() == MilestoneStatus.DELIVERED)
                .findFirst()
                .map(m -> {
                    LocalDateTime deadline = m.getDeliveredAt().plus(ContractService.AUTO_APPROVE_AFTER);
                    long hours = Math.max(0, Duration.between(now, deadline).toHours());
                    return new AutoApproval(m.getSeq(), m.getTitle(), deadline.format(DEADLINE), (hours + 23) / 24);
                })
                .orElse(null);
    }

    private static MilestoneRow row(Milestone m, List<Delivery> delivered, boolean client, boolean contractInProgress) {
        MilestoneStatus status = m.getStatus();
        String stepClass = switch (status) {
            case APPROVED -> "done";
            case IN_PROGRESS, DELIVERED, REVISION_REQUESTED -> "current";
            case PENDING -> "";
        };
        List<DeliveryRow> rows = delivered.stream()
                .map(d -> new DeliveryRow(d.getCreatedAt().format(SHORT_TIME), d.getNote(),
                        d.getLink() != null && WEB_URL.matcher(d.getLink()).matches() ? d.getLink() : null,
                        d.getFile() == null ? null : MessageViews.file(d.getFile()), d.getRevisionReason()))
                .toList();
        List<String> schedule = new ArrayList<>();
        if (m.getDueDate() != null) {
            schedule.add("기한 " + m.getDueDate().format(SHORT));
        }
        if (m.getDeliveredAt() != null) {
            schedule.add("납품 " + m.getDeliveredAt().format(SHORT));
        }
        if (m.getApprovedAt() != null) {
            schedule.add((m.isAutoApproved() ? "자동 승인 " : "승인 ") + m.getApprovedAt().format(SHORT));
        }
        boolean seller = !client;
        return new MilestoneRow(m.getId(), m.getSeq(), m.getTitle(), m.getDescription(), m.getAmount(), String.join(" · ", schedule),
                status.name(), OutsourcingLabels.milestoneStatus(status), OutsourcingLabels.milestoneBadge(status), stepClass,
                m.isAutoApproved(), rows,
                contractInProgress && seller && status == MilestoneStatus.IN_PROGRESS,
                contractInProgress && seller && status == MilestoneStatus.REVISION_REQUESTED,
                contractInProgress && client && status == MilestoneStatus.DELIVERED,
                contractInProgress && client && status == MilestoneStatus.DELIVERED);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/ContractPageController.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.controller;

import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.outsourcing.service.ContractQueryService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** 계약(O04). 로그인한 회원만 열고(SecurityConfig), 계약은 당사자만 본다(ContractAccess, 아니면 404). */
@Controller
public class ContractPageController {

    private final ContractQueryService contracts;

    public ContractPageController(ContractQueryService contracts) {
        this.contracts = contracts;
    }

    @GetMapping("/contracts/{id:\\d+}")
    public String contract(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal, Model model) {
        model.addAttribute("contract", contracts.page(id, principal.getId()));
        return "outsourcing/contract";
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/ContractApiController.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.controller;

import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.outsourcing.service.ContractService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** 계약 API(스펙 8.2). 동의와 취소는 당사자, 결제는 의뢰인만 한다. 당사자가 아니면 404다. */
@RestController
public class ContractApiController {

    private final ContractService contracts;

    public ContractApiController(ContractService contracts) {
        this.contracts = contracts;
    }

    @PostMapping("/api/contracts/{id}/agree")
    public ApiResponse<Void> agree(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        contracts.agree(id, principal.getId());
        return ApiResponse.ok();
    }

    @PostMapping("/api/contracts/{id}/pay")
    public ApiResponse<Void> pay(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        contracts.pay(id, principal.getId());
        return ApiResponse.ok();
    }

    @PostMapping("/api/contracts/{id}/cancel")
    public ApiResponse<Void> cancel(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        contracts.cancel(id, principal.getId());
        return ApiResponse.ok();
    }
}
```

화면. 시안 `design/contract.html`을 옮겼다(분쟁 신청, "해지 시 환불 가능", 해지 요청, 활동 기록, PDF는 뺐다).

**`codemarket/src/main/resources/templates/outsourcing/contract.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head(${contract.title} + ' — 계약', '/css/contract.css')}"></head>
<body>
<header th:replace="~{layout/fragments :: gnb('outsourcing')}"></header>

<main class="container page" id="contract" th:with="c=${contract}" th:data-contract-id="${contract.id}">
  <div class="crumbs small muted mb-8"><a th:href="@{/me#outsourcing}">내 외주</a> › <span th:text="'계약 #' + ${c.id}">계약 #12</span></div>
  <div class="row-between wrap mb-24">
    <div class="contract-head-main">
      <div class="row wrap mb-8">
        <h1 class="page-title contract-title" th:text="${c.title}">미용실 예약 관리 앱</h1>
        <span class="badge" th:classappend="${c.statusBadge}" th:text="${c.statusLabel}">진행 중</span>
      </div>
      <div class="row wrap small muted">
        <span>제작자
          <a th:if="${c.sellerProfileId != null}" th:href="@{/creators/{id}(id=${c.sellerProfileId})}" class="bold contract-name" th:text="${c.sellerName}">이서연</a>
          <b th:if="${c.sellerProfileId == null}" class="contract-name" th:text="${c.sellerName}">탈퇴한 회원</b></span>
        <span>· 의뢰인 <b class="contract-name" th:text="${c.clientName}">김민준</b></span>
        <span th:text="(${c.paid} ? '· 계약일 ' : '· 작성일 ') + ${c.contractDate}">· 계약일 2026.10.03</span>
      </div>
    </div>
    <a th:href="@{/chat/{id}(id=${c.roomId})}" class="btn btn-outline">💬 채팅</a>
  </div>

  <section th:if="${c.prePayment}" class="card card-pad mb-24" aria-labelledby="pre-title">
    <h2 class="contract-subhead" id="pre-title">계약 동의 · 결제</h2>
    <p class="small muted" th:if="${c.status == 'DRAFT'}">양측이 계약서에 동의하면 의뢰인이 결제할 수 있습니다. 결제하면 계약이 시작되고 첫 단계가 진행됩니다.</p>
    <p class="small muted" th:if="${c.status == 'PENDING_PAYMENT'}">양측이 동의했습니다. 의뢰인이 결제하면 계약이 시작되고 첫 단계가 진행됩니다.</p>
    <ul class="agreements mt-16">
      <li><span class="agreement-mark" th:classappend="${c.clientAgreement.at == null} ? 'waiting'" th:text="${c.clientAgreement.at != null} ? '✔' : '○'" aria-hidden="true">✔</span>
        의뢰인 <b th:text="${c.clientAgreement.name}">김민준</b>
        <span class="muted" th:text="${c.clientAgreement.at != null} ? '· 동의 ' + ${c.clientAgreement.at} : '· 동의 전'">· 동의 전</span></li>
      <li><span class="agreement-mark" th:classappend="${c.sellerAgreement.at == null} ? 'waiting'" th:text="${c.sellerAgreement.at != null} ? '✔' : '○'" aria-hidden="true">○</span>
        제작자 <b th:text="${c.sellerAgreement.name}">이서연</b>
        <span class="muted" th:text="${c.sellerAgreement.at != null} ? '· 동의 ' + ${c.sellerAgreement.at} : '· 동의 전'">· 동의 전</span></li>
    </ul>
    <div class="row wrap mt-16">
      <button th:if="${c.canAgree}" type="button" class="btn btn-primary" data-contract-action="agree">계약서에 동의</button>
      <button th:if="${c.canPay}" type="button" class="btn btn-primary" data-modal-open="pay-modal">결제하기</button>
      <button th:if="${c.canCancel}" type="button" class="btn btn-ghost" data-contract-action="cancel">계약 취소</button>
    </div>
  </section>
  <div th:if="${c.status == 'CANCELLED'}" class="alert alert-warning mb-24" role="status">이 계약은 취소되었습니다. 제작자는 채팅에서 새 견적을 보낼 수 있습니다.</div>

  <div class="grid grid-3 mb-16">
    <div class="card stat"><div class="stat-label">예치 총액</div>
      <div class="stat-value" th:text="'₩' + ${#numbers.formatInteger(c.paid ? c.total : 0, 1, 'COMMA')}">₩3,800,000</div>
      <div class="stat-delta muted" th:text="${c.paid} ? ${c.paidDate} + ' 결제 · 테스트 결제' : '결제 전'">결제 전</div></div>
    <div class="card stat"><div class="stat-label">지급 완료</div>
      <div class="stat-value up" th:text="'₩' + ${#numbers.formatInteger(c.paidOut, 1, 'COMMA')}">₩600,000</div>
      <div class="stat-delta muted" th:text="'승인한 단계 ' + ${c.approvedCount} + '개'">승인한 단계 1개</div></div>
    <div class="card stat"><div class="stat-label">보관 중</div>
      <div class="stat-value" th:text="'₩' + ${#numbers.formatInteger(c.held, 1, 'COMMA')}">₩3,200,000</div>
      <div class="stat-delta muted">승인 전 단계의 금액</div></div>
  </div>
  <div class="card card-pad mb-24">
    <div class="row-between wrap small mb-8"><b>전체 진행률</b>
      <span class="muted" th:text="${c.approvedCount} + ' / ' + ${c.milestoneCount} + ' 단계' + (${c.finalDue != null} ? ' · 최종 납기 ' + ${c.finalDue} : '')">1 / 4 단계</span></div>
    <div class="progress" role="progressbar" aria-label="승인한 금액의 비율" aria-valuemin="0" aria-valuemax="100" th:aria-valuenow="${c.percent}">
      <span th:style="'width:' + ${c.percent} + '%'"></span></div>
  </div>

  <div class="layout-aside">
    <div class="contract-main">
      <div th:if="${c.autoApproval != null}" class="alert alert-warning mb-24"><span>⏰</span>
        <div><b th:text="'마일스톤 ' + ${c.autoApproval.seq} + ' 승인 대기 중 · D-' + ${c.autoApproval.daysLeft}">마일스톤 2 승인 대기 중 · D-5</b><br>
          <span th:text="${c.autoApproval.deadline} + '까지 승인하거나 수정을 요청하지 않으면 자동으로 승인되어 제작자에게 정산됩니다.'">자동 승인 안내</span></div>
      </div>

      <div class="card">
        <div class="card-head"><h3>마일스톤</h3><span class="small muted" th:text="'단계마다 수정 ' + ${c.revisionLimit} + '회 (안내)'">단계마다 수정 2회 (안내)</span></div>
        <div class="card-body">
          <div class="steps">
            <div class="step" th:each="m : ${c.milestones}" th:classappend="${m.stepClass}">
              <div class="step-dot" th:text="${m.status == 'APPROVED'} ? '✓' : ${m.seq}">1</div>
              <div class="step-body">
                <div class="row-between wrap">
                  <b class="contract-name" th:text="${m.seq} + '. ' + ${m.title}">1. 기획 · 화면설계</b>
                  <span class="row"><span class="badge" th:classappend="${m.statusBadge}" th:text="${m.autoApproved} ? '자동 승인' : ${m.statusLabel}">승인 완료</span>
                    <span class="price" th:text="'₩' + ${#numbers.formatInteger(m.amount, 1, 'COMMA')}">₩600,000</span></span>
                </div>
                <div class="small muted mt-8" th:if="${!#strings.isEmpty(m.schedule)}" th:text="${m.schedule}">기한 10.16 · 납품 10.15 · 승인 10.17</div>
                <p th:if="${m.description != null}" class="small mt-8 contract-pre-wrap" th:text="${m.description}">화면 구성과 데이터 설계</p>
                <div th:each="d : ${m.deliveries}" class="delivery mt-16">
                  <div class="small bold mb-8" th:text="'📦 납품 ' + ${d.date}">📦 납품 11.05 14:13</div>
                  <p th:if="${d.note != null}" class="small contract-pre-wrap" th:text="${d.note}">납품 설명</p>
                  <div class="row wrap mt-8" th:if="${d.link != null or d.file != null}">
                    <a th:if="${d.link != null}" th:href="${d.link}" class="tag" target="_blank" rel="noopener noreferrer nofollow" th:text="'🔗 ' + ${d.link}">🔗 테스트 링크</a>
                    <a th:if="${d.file != null}" th:href="@{${d.file.url}}" class="tag" th:text="'🗂 ' + ${d.file.name} + ' (' + ${d.file.size} + ')'">🗂 파일</a>
                  </div>
                  <p th:if="${d.revisionReason != null}" class="small mt-8 revision-reason" th:text="'수정 요청: ' + ${d.revisionReason}">수정 요청: 사유</p>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <aside class="stack sticky">
      <div class="card">
        <div class="card-head"><h3>계약서</h3></div>
        <div class="card-body">
          <dl class="kv small contract-kv">
            <dt>계약 금액</dt><dd class="price" th:text="'₩' + ${#numbers.formatInteger(c.total, 1, 'COMMA')} + ' (부가세 포함)'">₩3,800,000 (부가세 포함)</dd>
            <dt>기간</dt><dd th:text="(${c.paidDate} ?: '결제일') + ' ~ ' + (${c.finalDue} ?: '협의')">2026.10.03 ~ 2026.12.11</dd>
            <dt>수정 횟수</dt><dd th:text="'단계마다 ' + ${c.revisionLimit} + '회 (안내)'">단계마다 2회 (안내)</dd>
            <dt>납품물</dt><dd th:text="${c.deliverables}">앱 소스코드, 관리자 웹</dd>
            <dt>지식재산권</dt><dd>대금 완납 시 의뢰인에게 이전</dd>
            <dt>하자 보수</dt><dd>완료 후 30일 무상</dd>
            <dt>수수료</dt><dd th:text="${c.feeRateLabel} + ' (제작자 부담)'">10% (제작자 부담)</dd>
          </dl>
          <div class="divider"></div>
          <div class="xs muted">
            <div th:text="${c.clientAgreement.at != null} ? '✔ ' + ${c.clientAgreement.name} + ' 동의 ' + ${c.clientAgreement.at} : '○ ' + ${c.clientAgreement.name} + ' 동의 전'">✔ 김민준 동의</div>
            <div th:text="${c.sellerAgreement.at != null} ? '✔ ' + ${c.sellerAgreement.name} + ' 동의 ' + ${c.sellerAgreement.at} : '○ ' + ${c.sellerAgreement.name} + ' 동의 전'">✔ 이서연 동의</div>
          </div>
          <details class="terms mt-16"><summary class="small bold">계약서 전문 보기</summary>
            <div class="prose small mt-8" th:utext="${c.termsHtml}"></div></details>
        </div>
      </div>
      <div class="card card-pad">
        <h3 class="contract-subhead">결제와 취소</h3>
        <ul class="small muted contract-rules">
          <li>결제 전에는 어느 쪽이든 계약을 취소할 수 있습니다.</li>
          <li>결제한 뒤에는 이 사이트에서 해지할 수 없습니다.</li>
          <li>승인한 단계의 금액은 돌려받을 수 없습니다.</li>
          <li>납품 후 7일 동안 답이 없으면 자동으로 승인됩니다.</li>
        </ul>
      </div>
    </aside>
  </div>
</main>

<div th:if="${contract.canPay}" class="modal-backdrop" id="pay-modal">
  <div class="modal" role="dialog" aria-modal="true" aria-labelledby="pay-title">
    <div class="modal-head"><h3 id="pay-title">계약 대금 결제</h3><button type="button" class="icon-btn" data-modal-close aria-label="닫기">✕</button></div>
    <div class="modal-body">
      <p class="mb-16"><b th:text="'₩' + ${#numbers.formatInteger(contract.total, 1, 'COMMA')}">₩3,800,000</b>을 결제합니다. 대금은 사이트가 보관하고, 단계를 승인할 때마다 제작자에게 정산됩니다.</p>
      <div class="alert alert-info small"><span>ℹ</span><div>테스트 결제입니다. 실제로 결제되지 않습니다.</div></div>
    </div>
    <div class="modal-foot"><button type="button" class="btn btn-ghost" data-modal-close>취소</button>
      <button type="button" class="btn btn-primary" data-contract-action="pay">결제하기</button></div>
  </div>
</div>

<footer th:replace="~{layout/fragments :: footer}"></footer>
<script th:src="@{/js/contract.js}"></script>
</body>
</html>
```

**`codemarket/src/main/resources/static/js/contract.js`**

```javascript
/* 계약(O04). 계약서 동의, 결제(확인 창), 취소. 성공하면 화면을 다시 불러 바뀐 상태를 보인다. */
document.addEventListener("DOMContentLoaded", () => {
  const root = document.getElementById("contract");
  if (!root) return;
  const contractId = root.dataset.contractId;
  const questions = {
    cancel: "결제 전 계약을 취소할까요? 되돌릴 수 없고, 다시 계약하려면 제작자가 새 견적을 보내야 합니다.",
  };

  document.addEventListener("click", (e) => {
    const button = e.target.closest("[data-contract-action]");
    if (!button) return;
    const action = button.dataset.contractAction;
    if (questions[action] && !confirm(questions[action])) return;
    api.busy(button, async () => {
      await api.post(`/api/contracts/${contractId}/${action}`);
      location.reload();
      await new Promise(() => {});
    });
  });
});
```

**`codemarket/src/main/resources/static/css/contract.css`**

```css
/* 계약(O04). 시안 contract.html의 배치를 옮기고, 결제 전 동의 칸과 납품 기록 모양을 더했다.
   분쟁 신청, 해지 요청, "해지 시 환불 가능", 활동 기록, PDF는 뺐다(스펙 11장). */
.contract-head-main { min-width: 0; }
.contract-title { margin: 0; overflow-wrap: anywhere; }
.contract-name { overflow-wrap: anywhere; }
.contract-subhead { font-size: 16px; font-weight: 700; margin-bottom: 8px; }
.agreements { display: grid; gap: 6px; font-size: 14px; }
.agreement-mark { display: inline-block; width: 20px; color: var(--success); font-weight: 700; }
.agreement-mark.waiting { color: var(--text-3); }
.contract-main, .step-body { min-width: 0; }
.contract-pre-wrap { white-space: pre-wrap; overflow-wrap: anywhere; }
.delivery { background: var(--bg-subtle); border: 1px solid var(--border); border-radius: var(--radius); padding: 14px; }
.delivery .tag { max-width: 100%; height: auto; min-height: 26px; overflow-wrap: anywhere; }
.revision-reason { color: var(--danger); overflow-wrap: anywhere; }
.contract-kv { grid-template-columns: 90px 1fr; }
.contract-rules { list-style: disc; padding-left: 18px; display: grid; gap: 4px; }
.terms summary { cursor: pointer; }
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*ContractRulesTest' --tests '*ContractPaymentTest' --tests '*ContractPageTest'`

Expected: `BUILD SUCCESSFUL`, 15개 통과

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 600개 통과. 2단계의 주문 결제 테스트(`OrderApiTest`, `PurchaseApiTest`)도 그대로 통과한다.

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 계약 화면(O04)과 계약 동의·모의 결제·취소 추가"
```

---
### Task 6: 마일스톤 납품·수정·승인과 7일 자동 승인

진행 중 계약의 마일스톤을 처리한다(스펙 7.5 마일스톤, 7.6).

- `POST /api/milestones/{id}/deliver {note, link, fileId}`(제작자, `IN_PROGRESS`·`REVISION_REQUESTED` 단계): 셋 중 하나는 필수, 링크는 http·https만, 파일은 본인이 `DELIVERY`로 올린 비공개 파일. 단계는 `DELIVERED`, `delivery` 기록, 채팅에 납품 카드, 의뢰인에게 `DELIVERED`(7일 뒤 자동 승인 안내).
- `POST /api/milestones/{id}/request-revision {reason}`(의뢰인, `DELIVERED`): 사유는 마지막 납품에 남는다. 제작자에게 `REVISION_REQUESTED`. 남은 수정 횟수는 표시용이다(1단계의 `Contract.requestRevision`).
- `POST /api/milestones/{id}/start-revision`(제작자, `REVISION_REQUESTED`): 다시 진행 중.
- `POST /api/milestones/{id}/approve`(의뢰인, `DELIVERED`): `APPROVED`, 다음 단계 시작, 마지막이면 계약 `COMPLETED`. 제작자에게 `DELIVERY_APPROVED`.
- 모두 계약 행을 잠그고 READ COMMITTED로 실행한다. 마일스톤은 id만 읽는 쿼리로 계약을 찾아 잠근 뒤에 계약의 목록에서 꺼낸다. 남의 마일스톤은 404, 당사자지만 역할이 아니면 403, 상태가 맞지 않으면 409.
- `MilestoneAutoApproveScheduler`: 매시 정각(`Asia/Seoul`). `app.scheduling.enabled`가 꺼진 테스트에서는 돌지 않는다(`OrderConfirmScheduler`와 같다). 납품 후 7일이 지난 `DELIVERED` 단계를 한 건씩 따로 트랜잭션으로 승인하고(`auto_approved`, 승인 시각은 납품 후 7일째), 의뢰인과 제작자 모두에게 알린다. 한 건이 실패해도 나머지는 계속한다.
- O04: 단계마다 "📦 납품하기"(납품 창: 설명, 링크, 파일), "수정 시작", "수정 요청"(사유 창), "승인하기"(확인 체크를 해야 버튼이 켜진다)를 Task 5의 `MilestoneRow.can*`에 따라 보인다.

**Files:**
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/MilestoneRepository.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/MilestoneRequests.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/MilestoneService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/MilestoneAutoApproveScheduler.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/MilestoneApiController.java`
- Modify: `codemarket/src/main/resources/templates/outsourcing/contract.html`
- Modify: `codemarket/src/main/resources/static/js/contract.js`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/MilestoneFlowTest.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/MilestoneAutoApproveTest.java`

**Interfaces:**
- Consumes: Task 5의 `ContractService.AUTO_APPROVE_AFTER`, `ContractService.link`, `ContractAccess.locked`, `ContractRepository.findWithLockById`, `TestOutsourcing.startedContract`, `contract.html`의 `MilestoneRow.can*`; Task 3의 `ChatLog`; 1단계의 `Contract.deliverMilestone`, `requestRevision`, `startRevision`, `approveMilestone(Milestone, boolean auto, LocalDateTime at)`, `Delivery`
- Produces: `MilestoneRepository.findContractIdById(Long) → Optional<Long>`, `findIdsByStatusDeliveredBefore(MilestoneStatus, LocalDateTime) → List<Long>`
- Produces: `MilestoneRequests.DeliverRequest(String note, String link, Long fileId)`, `MilestoneRequests.RevisionRequest(String reason)`
- Produces: `MilestoneService.deliver(long milestoneId, long sellerId, DeliverRequest)`, `requestRevision(long milestoneId, long clientId, String reason)`, `startRevision(long milestoneId, long sellerId)`, `approve(long milestoneId, long clientId)`, `autoApproveOverdue() → int`
- Produces: `MilestoneAutoApproveScheduler.approveOverdueMilestones()`(`@Scheduled(cron = "0 0 * * * *", zone = "Asia/Seoul")`)
- Produces: `POST /api/milestones/{id}/deliver`, `/request-revision`, `/start-revision`, `/approve`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/MilestoneFlowTest.java`**

```java
package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.Delivery;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.model.MilestoneStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.DeliveryRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/** 마일스톤(스펙 7.5): 납품 → 수정 요청 → 수정 시작 → 다시 납품 → 승인, 마지막 승인으로 계약 완료. 역할, 순서, 납품 내용 검사, 화면 버튼. */
class MilestoneFlowTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private DeliveryRepository deliveries;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private JdbcTemplate jdbc;

    private User client;
    private User seller;
    private long roomId;
    private long contractId;
    private long first;
    private long second;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "이서연");
        roomId = outsourcing.requestRoom(client, seller, "미용실 예약 앱");
        contractId = outsourcing.startedContract(roomId);
        List<Long> ids = tx.execute(status -> contract().getMilestones().stream().map(Milestone::getId).toList());
        first = ids.get(0);
        second = ids.get(1);
    }

    private Contract contract() {
        return contracts.findById(contractId).orElseThrow();
    }

    private long held() {
        Long held = tx.execute(status -> contract().heldAmount());
        return held;
    }

    private Milestone milestone(long id) {
        return tx.execute(status -> contract().getMilestones().stream().filter(m -> m.getId() == id).findFirst().orElseThrow());
    }

    private ResultActions deliver(User as, long milestoneId, String note, String link, Long fileId) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("note", note);
        body.put("link", link);
        body.put("fileId", fileId);
        return mvc.perform(post("/api/milestones/" + milestoneId + "/deliver").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private ResultActions act(User as, long milestoneId, String action) throws Exception {
        return mvc.perform(post("/api/milestones/" + milestoneId + "/" + action).with(user(testUsers.principal(as))).with(csrf()));
    }

    private ResultActions revise(User as, long milestoneId, String reason) throws Exception {
        return mvc.perform(post("/api/milestones/" + milestoneId + "/request-revision").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("reason", reason))));
    }

    private List<String> notifications(String type) {
        return jdbc.queryForList("select concat(user_id, ' ', message) from notification where type = ? order by id", String.class, type);
    }

    private String page(User as) throws Exception {
        return mvc.perform(get("/contracts/" + contractId).with(user(testUsers.principal(as)))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void aStepIsDeliveredRevisedRedeliveredAndApprovedAndTheLastApprovalCompletesTheContract() throws Exception {
        deliver(seller, first, "설계 문서를 올렸습니다.", "https://example.com/plan", null).andExpect(status().isOk());
        assertThat(milestone(first).getStatus()).isEqualTo(MilestoneStatus.DELIVERED);
        mvc.perform(get("/api/chat/rooms/" + roomId + "/messages").with(user(testUsers.principal(client))))
                .andExpect(jsonPath("$.data[?(@.type == 'DELIVERY')].delivery.seq").value(1))
                .andExpect(jsonPath("$.data[?(@.type == 'DELIVERY')].delivery.link").value("https://example.com/plan"));
        assertThat(notifications("DELIVERY_SUBMITTED")).containsExactly(
                client.getId() + " 이서연님이 '설계' 단계를 납품했습니다. 7일 안에 승인하거나 수정을 요청해 주세요.");

        revise(client, first, "버튼 색을 바꿔 주세요").andExpect(status().isOk());
        assertThat(milestone(first).getStatus()).isEqualTo(MilestoneStatus.REVISION_REQUESTED);
        assertThat(deliveries.findByMilestoneIdOrderByIdAsc(first)).extracting(Delivery::getRevisionReason).containsExactly("버튼 색을 바꿔 주세요");
        assertThat(notifications("REVISION_REQUESTED")).containsExactly(seller.getId() + " 김민준님이 '설계' 단계의 수정을 요청했습니다.");

        act(seller, first, "start-revision").andExpect(status().isOk());
        assertThat(milestone(first).getStatus()).isEqualTo(MilestoneStatus.IN_PROGRESS);
        clock.advance(Duration.ofDays(1));
        deliver(seller, first, "색을 바꿨습니다.", null, null).andExpect(status().isOk());
        assertThat(milestone(first).getDeliveredAt()).isEqualTo(LocalDateTime.now(clock));

        act(client, first, "approve").andExpect(status().isOk());
        Milestone approved = milestone(first);
        assertThat(approved.getStatus()).isEqualTo(MilestoneStatus.APPROVED);
        assertThat(approved.getApprovedAt()).isEqualTo(LocalDateTime.now(clock));
        assertThat(approved.isAutoApproved()).isFalse();
        assertThat(milestone(second).getStatus()).isEqualTo(MilestoneStatus.IN_PROGRESS);
        assertThat(held()).isEqualTo(400_000);

        deliver(seller, second, "완성본입니다.", null, null).andExpect(status().isOk());
        act(client, second, "approve").andExpect(status().isOk());

        Contract done = contract();
        assertThat(done.getStatus()).isEqualTo(ContractStatus.COMPLETED);
        assertThat(done.getCompletedAt()).isEqualTo(LocalDateTime.now(clock));
        assertThat(held()).isZero();
        assertThat(notifications("DELIVERY_APPROVED")).containsExactly(
                seller.getId() + " 김민준님이 '설계' 단계를 승인했습니다.",
                seller.getId() + " 김민준님이 '개발' 단계를 승인했습니다. 모든 단계가 승인되어 계약이 완료되었습니다.");
        assertThat(jdbc.queryForList("select body from message where room_id = ? and type = 'SYSTEM' order by id desc limit 1", String.class,
                roomId)).containsExactly("김민준님이 '개발' 단계를 승인했습니다. 단계 금액(₩400,000)은 제작자 정산으로 넘어갑니다. 모든 단계가 승인되어 계약이 완료되었습니다.");
    }

    @Test
    void eachStepBelongsToOneSide() throws Exception {
        User outsider = testUsers.create("outsider@example.com", "윤서준");

        deliver(client, first, "의뢰인이 납품", null, null).andExpect(status().isForbidden());
        deliver(outsider, first, "남이 납품", null, null).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("마일스톤을 찾을 수 없습니다."));
        deliver(seller, first, "납품", null, null).andExpect(status().isOk());
        act(seller, first, "approve").andExpect(status().isForbidden());
        revise(seller, first, "셀프 수정").andExpect(status().isForbidden());
        act(outsider, first, "approve").andExpect(status().isNotFound());
        revise(client, first, "고쳐 주세요").andExpect(status().isOk());
        act(client, first, "start-revision").andExpect(status().isForbidden());

        assertThat(milestone(first).getStatus()).isEqualTo(MilestoneStatus.REVISION_REQUESTED);
    }

    @Test
    void stepsMustFollowTheOrder() throws Exception {
        act(client, first, "approve").andExpect(status().isConflict());
        revise(client, first, "아직 납품 전").andExpect(status().isConflict());
        act(seller, first, "start-revision").andExpect(status().isConflict());
        deliver(seller, second, "다음 단계 먼저", null, null).andExpect(status().isConflict());

        long draftRoom = outsourcing.requestRoom(client, seller, "다른 외주");
        long draft = outsourcing.draftContract(draftRoom);
        long draftStep = tx.execute(status -> contracts.findById(draft).orElseThrow().getMilestones().getFirst().getId());
        deliver(seller, draftStep, "결제 전 납품", null, null).andExpect(status().isConflict());
    }

    @Test
    void aDeliveryNeedsContentASafeLinkAndTheSellersOwnFile() throws Exception {
        long clientsFile = testProducts.productFile(client, "a.txt", "내용").getId();
        long sellersFile = testProducts.productFile(seller, "build.zip", "결과물").getId();

        deliver(seller, first, " ", " ", null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("설명, 링크, 파일 중 하나는 있어야 합니다."));
        deliver(seller, first, null, "javascript:alert(1)", null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("링크는 http:// 또는 https://로 시작하는 주소만 넣을 수 있습니다."));
        deliver(seller, first, null, null, clientsFile).andExpect(status().isBadRequest());
        revise(client, first, " ").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("수정 요청 사유를 입력해 주세요."));
        assertThat(milestone(first).getStatus()).isEqualTo(MilestoneStatus.IN_PROGRESS);

        deliver(seller, first, null, null, sellersFile).andExpect(status().isOk());
        mvc.perform(get("/api/files/" + sellersFile + "/download").with(user(testUsers.principal(client)))).andExpect(status().isOk());
    }

    @Test
    void theContractPageOffersEachSideItsNextStep() throws Exception {
        assertThat(page(seller)).contains("data-milestone-open=\"deliver\"", "id=\"deliver-modal\"").doesNotContain("data-milestone-open=\"approve\"");
        assertThat(page(client)).doesNotContain("data-milestone-open=\"deliver\"", "data-milestone-open=\"approve\"");

        deliver(seller, first, "설계 문서", null, null).andExpect(status().isOk());
        assertThat(page(client)).contains("data-milestone-open=\"approve\"", "data-milestone-open=\"revision\"",
                "data-milestone-name=\"1. 설계\"", "data-milestone-amount=\"₩600,000\"", "납품물을 확인했고 요구사항을 충족함에 동의합니다.");
        assertThat(page(seller)).doesNotContain("data-milestone-open=\"approve\"", "data-milestone-open=\"deliver\"");

        revise(client, first, "고쳐 주세요").andExpect(status().isOk());
        assertThat(page(seller)).contains("data-milestone-action=\"start-revision\"", "수정 요청: 고쳐 주세요");
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/MilestoneAutoApproveTest.java`**

```java
package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Callable;
import kr.ac.mjc.codemarket.outsourcing.dto.MilestoneRequests.DeliverRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.model.MilestoneStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.service.MilestoneAutoApproveScheduler;
import kr.ac.mjc.codemarket.outsourcing.service.MilestoneService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.Races;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** 자동 처리(스펙 7.6): 납품 후 7일이 지난 DELIVERED 마일스톤을 매시 승인한다(auto_approved = true). 승인 시각은 납품 후 7일째다. */
class MilestoneAutoApproveTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private MilestoneService milestoneService;
    @Autowired
    private MilestoneAutoApproveScheduler scheduler;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private JdbcTemplate jdbc;

    private User client;
    private User seller;
    private long contractId;
    private long first;
    private long second;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "이서연");
        contractId = outsourcing.startedContract(outsourcing.requestRoom(client, seller, "미용실 예약 앱"));
        List<Long> ids = tx.execute(status -> contracts.findById(contractId).orElseThrow().getMilestones().stream().map(Milestone::getId).toList());
        first = ids.get(0);
        second = ids.get(1);
    }

    private Milestone milestone(long id) {
        return tx.execute(status -> contracts.findById(contractId).orElseThrow().getMilestones().stream()
                .filter(m -> m.getId() == id).findFirst().orElseThrow());
    }

    private void deliver(long milestoneId) {
        milestoneService.deliver(milestoneId, seller.getId(), new DeliverRequest("납품합니다.", null, null));
    }

    private List<String> approvals() {
        return jdbc.queryForList("select concat(user_id, ' ', message) from notification where type = 'DELIVERY_APPROVED' order by id",
                String.class);
    }

    @Test
    void aDeliveryLeftUnansweredForSevenDaysIsApprovedOnTheHour() {
        LocalDateTime deliveredAt = LocalDateTime.now(clock);
        deliver(first);

        clock.advance(Duration.ofDays(7).minusHours(1));
        scheduler.approveOverdueMilestones();
        assertThat(milestone(first).getStatus()).isEqualTo(MilestoneStatus.DELIVERED);

        clock.advance(Duration.ofHours(2));
        scheduler.approveOverdueMilestones();

        Milestone approved = milestone(first);
        assertThat(approved.getStatus()).isEqualTo(MilestoneStatus.APPROVED);
        assertThat(approved.isAutoApproved()).isTrue();
        assertThat(approved.getApprovedAt()).isEqualTo(deliveredAt.plusDays(7));
        assertThat(milestone(second).getStatus()).isEqualTo(MilestoneStatus.IN_PROGRESS);
        String message = "'설계' 단계가 납품 7일이 지나 자동으로 승인되었습니다.";
        assertThat(approvals()).containsExactly(seller.getId() + " " + message, client.getId() + " " + message);
        assertThat(jdbc.queryForObject("select count(*) from message where type = 'SYSTEM' and body = ?", Long.class, message)).isEqualTo(1);
    }

    @Test
    void theLastAutomaticApprovalCompletesTheContract() {
        deliver(first);
        milestoneService.approve(first, client.getId());
        LocalDateTime deliveredAt = LocalDateTime.now(clock);
        deliver(second);

        clock.advance(Duration.ofDays(8));

        assertThat(milestoneService.autoApproveOverdue()).isEqualTo(1);
        Contract done = contracts.findById(contractId).orElseThrow();
        assertThat(done.getStatus()).isEqualTo(ContractStatus.COMPLETED);
        assertThat(done.getCompletedAt()).isEqualTo(deliveredAt.plusDays(7));
        assertThat(milestoneService.autoApproveOverdue()).isZero();
    }

    @Test
    void aRevisionRequestStopsTheClockUntilTheNextDelivery() {
        deliver(first);
        milestoneService.requestRevision(first, client.getId(), "고쳐 주세요");

        clock.advance(Duration.ofDays(8));

        assertThat(milestoneService.autoApproveOverdue()).isZero();
        assertThat(milestone(first).getStatus()).isEqualTo(MilestoneStatus.REVISION_REQUESTED);
    }

    @Test
    void approvingByHandAndByTheJobAtTheSameMomentApprovesOnce() throws Exception {
        deliver(first);
        clock.advance(Duration.ofDays(7));

        List<Callable<Object>> race = List.of(
                () -> mvc.perform(post("/api/milestones/" + first + "/approve").with(user(testUsers.principal(client))).with(csrf()))
                        .andReturn().getResponse().getStatus(),
                () -> milestoneService.autoApproveOverdue());
        Races.run(race);

        assertThat(milestone(first).getStatus()).isEqualTo(MilestoneStatus.APPROVED);
        assertThat(milestone(second).getStatus()).isEqualTo(MilestoneStatus.IN_PROGRESS);
        assertThat(approvals()).filteredOn(line -> line.startsWith(seller.getId() + " ")).hasSize(1);
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*MilestoneFlowTest' --tests '*MilestoneAutoApproveTest'`

Expected: FAIL. 컴파일 오류. `MilestoneAutoApproveTest`에서 `package kr.ac.mjc.codemarket.outsourcing.dto.MilestoneRequests does not exist`, `cannot find symbol` `class DeliverRequest`, `class MilestoneService`, `class MilestoneAutoApproveScheduler`가 난다.

- [ ] **Step 3: 구현한다**

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/MilestoneRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.model.MilestoneStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MilestoneRepository extends JpaRepository<Milestone, Long> {

    /** 마일스톤의 계약 id만 읽는다. 계약 행을 잠근 뒤에 마일스톤을 읽기 위해서다(엔티티를 먼저 읽으면 잠금 전의 값이 남는다). */
    @Query("select m.contract.id from Milestone m where m.id = :id")
    Optional<Long> findContractIdById(@Param("id") Long id);

    /** 자동 승인 대상: cutoff 이전에 납품되어 아직 승인을 기다리는 마일스톤의 id(스펙 7.6). */
    @Query("select m.id from Milestone m where m.status = :status and m.deliveredAt <= :cutoff order by m.id")
    List<Long> findIdsByStatusDeliveredBefore(@Param("status") MilestoneStatus status, @Param("cutoff") LocalDateTime cutoff);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/MilestoneRequests.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 마일스톤 API의 요청(스펙 7.5 마일스톤). */
public final class MilestoneRequests {

    private MilestoneRequests() {
    }

    /**
     * 설명(note), 링크(link), 파일(fileId) 중 하나는 있어야 한다. 링크는 http(s) 주소만, 파일은 먼저 POST /api/files(purpose=DELIVERY)로
     * 올린 제작자 본인의 파일만 받는다.
     */
    public record DeliverRequest(
            @Size(max = 2000, message = "납품 설명은 2,000자까지 쓸 수 있습니다.") String note,
            @Size(max = 500, message = "링크는 500자까지 넣을 수 있습니다.") String link,
            Long fileId) {
        public DeliverRequest {
            note = note == null || note.isBlank() ? null : note.strip();
            link = link == null || link.isBlank() ? null : link.strip();
        }
    }

    public record RevisionRequest(
            @NotBlank(message = "수정 요청 사유를 입력해 주세요.") @Size(max = 1000, message = "수정 요청 사유는 1,000자까지 쓸 수 있습니다.") String reason) {
        public RevisionRequest {
            reason = reason == null ? null : reason.strip();
        }
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/MilestoneService.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.regex.Pattern;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.outsourcing.dto.MilestoneRequests.DeliverRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingLabels;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.Delivery;
import kr.ac.mjc.codemarket.outsourcing.model.Message;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.model.MilestoneStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.DeliveryRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.MilestoneRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 마일스톤(스펙 7.5, 7.6). 제작자가 납품하면 DELIVERED, 의뢰인은 승인하거나 사유와 함께 수정을 요청한다. 수정 요청을 받은 제작자가 "수정 시작"을
 * 누르면 IN_PROGRESS로 돌아간다. 승인하면 다음 단계가 시작되고, 마지막까지 승인되면 계약이 COMPLETED가 된다. 수정 횟수는 강제하지 않는다.
 * 납품 후 7일이 지나도록 답이 없으면 매시 작업이 승인한다(auto_approved = true).
 * <p>
 * 모든 처리는 계약 행을 잠근 뒤 마일스톤을 읽고, READ COMMITTED로 실행한다. 그래서 수동 승인과 자동 승인이 겹쳐도 한 번만 승인된다.
 */
@Service
public class MilestoneService {

    private static final Logger log = LoggerFactory.getLogger(MilestoneService.class);
    private static final Pattern WEB_URL = Pattern.compile("(?i)https?://\\S+");

    private final MilestoneRepository milestones;
    private final ContractRepository contracts;
    private final DeliveryRepository deliveries;
    private final StoredFileRepository files;
    private final ChatLog chatLog;
    private final NotificationService notifications;
    private final TransactionTemplate rowTx;
    private final Clock clock;

    public MilestoneService(MilestoneRepository milestones, ContractRepository contracts, DeliveryRepository deliveries,
            StoredFileRepository files, ChatLog chatLog, NotificationService notifications, PlatformTransactionManager txManager,
            Clock clock) {
        this.milestones = milestones;
        this.contracts = contracts;
        this.deliveries = deliveries;
        this.files = files;
        this.chatLog = chatLog;
        this.notifications = notifications;
        this.rowTx = new TransactionTemplate(txManager);
        this.rowTx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        this.clock = clock;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deliver(long milestoneId, long sellerId, DeliverRequest request) {
        Milestone milestone = lockedMilestone(milestoneId, sellerId);
        Contract contract = milestone.getContract();
        requireSeller(contract, sellerId, "제작자만 납품할 수 있습니다.");
        if (request.link() != null && !WEB_URL.matcher(request.link()).matches()) {
            throw BusinessException.badRequest("링크는 http:// 또는 https://로 시작하는 주소만 넣을 수 있습니다.");
        }
        StoredFile file = request.fileId() == null ? null : files.findById(request.fileId())
                .filter(f -> f.getOwner().getId() == sellerId && !f.isPublicFile())
                .orElseThrow(() -> BusinessException.badRequest("첨부할 수 없는 파일입니다. 다시 올려 주세요."));
        Delivery delivery = new Delivery(milestone, request.note(), request.link(), file);
        milestone.deliver(LocalDateTime.now(clock));
        deliveries.save(delivery);
        chatLog.post(Message.delivery(contract.getRoom(), contract.getSeller(), delivery), sellerId);
        notifications.notify(contract.getClient().getId(), NotificationType.DELIVERY_SUBMITTED,
                "%s님이 '%s' 단계를 납품했습니다. 7일 안에 승인하거나 수정을 요청해 주세요.".formatted(contract.getSeller().getNickname(),
                        milestone.getTitle()), ContractService.link(contract));
    }

    /** 사유는 가장 최근 납품에 남긴다. 제작자가 "수정 시작"을 누를 때까지 자동 승인되지 않는다. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void requestRevision(long milestoneId, long clientId, String reason) {
        Milestone milestone = lockedMilestone(milestoneId, clientId);
        Contract contract = milestone.getContract();
        requireClient(contract, clientId, "의뢰인만 수정을 요청할 수 있습니다.");
        milestone.requestRevision();
        deliveries.findByMilestoneIdOrderByIdAsc(milestone.getId()).getLast().recordRevisionReason(reason);
        chatLog.system(contract.getRoom(), "%s님이 '%s' 단계의 수정을 요청했습니다: %s".formatted(contract.getClient().getNickname(),
                milestone.getTitle(), reason), clientId);
        notifications.notify(contract.getSeller().getId(), NotificationType.REVISION_REQUESTED,
                "%s님이 '%s' 단계의 수정을 요청했습니다.".formatted(contract.getClient().getNickname(), milestone.getTitle()),
                ContractService.link(contract));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void startRevision(long milestoneId, long sellerId) {
        Milestone milestone = lockedMilestone(milestoneId, sellerId);
        Contract contract = milestone.getContract();
        requireSeller(contract, sellerId, "제작자만 수정을 시작할 수 있습니다.");
        milestone.startRevision();
        chatLog.system(contract.getRoom(), "%s님이 '%s' 단계 수정을 시작했습니다.".formatted(contract.getSeller().getNickname(),
                milestone.getTitle()), sellerId);
    }

    /** 승인하면 그 단계의 금액이 제작자 정산으로 넘어가고 되돌릴 수 없다. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void approve(long milestoneId, long clientId) {
        Milestone milestone = lockedMilestone(milestoneId, clientId);
        Contract contract = milestone.getContract();
        requireClient(contract, clientId, "의뢰인만 승인할 수 있습니다.");
        contract.approveMilestone(milestone, false, LocalDateTime.now(clock));
        recordApproval(contract, milestone, clientId);
    }

    /**
     * 납품 후 7일이 지난 DELIVERED 마일스톤을 승인하고 건수를 돌려준다(스펙 7.6). 승인 시각은 납품 후 7일째로 한다(정산 주 계산이 어긋나지 않게).
     * 한 건씩 따로 트랜잭션을 써서 한 건의 실패가 나머지를 막지 않는다.
     */
    public int autoApproveOverdue() {
        LocalDateTime cutoff = LocalDateTime.now(clock).minus(ContractService.AUTO_APPROVE_AFTER);
        int approved = 0;
        for (Long id : milestones.findIdsByStatusDeliveredBefore(MilestoneStatus.DELIVERED, cutoff)) {
            try {
                Boolean done = rowTx.execute(status -> approveOverdue(id, cutoff));
                if (Boolean.TRUE.equals(done)) {
                    approved++;
                }
            } catch (RuntimeException e) {
                log.warn("Milestone auto-approve failed: id={}", id, e);
            }
        }
        return approved;
    }

    private boolean approveOverdue(long milestoneId, LocalDateTime cutoff) {
        Long contractId = milestones.findContractIdById(milestoneId).orElse(null);
        if (contractId == null) {
            return false;
        }
        Contract contract = contracts.findWithLockById(contractId).orElseThrow();
        Milestone milestone = find(contract, milestoneId);
        if (contract.getStatus() != ContractStatus.IN_PROGRESS || milestone.getStatus() != MilestoneStatus.DELIVERED
                || milestone.getDeliveredAt().isAfter(cutoff)) {
            return false;
        }
        contract.approveMilestone(milestone, true, milestone.getDeliveredAt().plus(ContractService.AUTO_APPROVE_AFTER));
        recordApproval(contract, milestone, null);
        return true;
    }

    /** actorId가 null이면 자동 승인이다. 의뢰인에게도 알린다. */
    private void recordApproval(Contract contract, Milestone milestone, Long actorId) {
        boolean completed = contract.getStatus() == ContractStatus.COMPLETED;
        String done = completed ? " 모든 단계가 승인되어 계약이 완료되었습니다." : "";
        String amount = OutsourcingLabels.won(milestone.getAmount());
        String link = ContractService.link(contract);
        if (actorId == null) {
            String message = "'%s' 단계가 납품 7일이 지나 자동으로 승인되었습니다.%s".formatted(milestone.getTitle(), done);
            chatLog.system(contract.getRoom(), message, null);
            notifications.notify(contract.getSeller().getId(), NotificationType.DELIVERY_APPROVED, message, link);
            notifications.notify(contract.getClient().getId(), NotificationType.DELIVERY_APPROVED, message, link);
            return;
        }
        String client = contract.getClient().getNickname();
        chatLog.system(contract.getRoom(), "%s님이 '%s' 단계를 승인했습니다. 단계 금액(%s)은 제작자 정산으로 넘어갑니다.%s".formatted(client,
                milestone.getTitle(), amount, done), actorId);
        notifications.notify(contract.getSeller().getId(), NotificationType.DELIVERY_APPROVED,
                "%s님이 '%s' 단계를 승인했습니다.%s".formatted(client, milestone.getTitle(), done), link);
    }

    /** 계약 행을 잠근 뒤 마일스톤을 읽는다. 당사자가 아니면 마일스톤이 있는지 알리지 않는다(404). */
    private Milestone lockedMilestone(long milestoneId, long viewerId) {
        Long contractId = milestones.findContractIdById(milestoneId).orElseThrow(MilestoneService::notFound);
        Contract contract = contracts.findWithLockById(contractId).filter(c -> c.isParty(viewerId)).orElseThrow(MilestoneService::notFound);
        return find(contract, milestoneId);
    }

    private static Milestone find(Contract contract, long milestoneId) {
        return contract.getMilestones().stream().filter(m -> m.getId() == milestoneId).findFirst().orElseThrow(MilestoneService::notFound);
    }

    private static void requireSeller(Contract contract, long userId, String message) {
        if (contract.getSeller().getId() != userId) {
            throw BusinessException.forbidden(message);
        }
    }

    private static void requireClient(Contract contract, long userId, String message) {
        if (contract.getClient().getId() != userId) {
            throw BusinessException.forbidden(message);
        }
    }

    private static BusinessException notFound() {
        return BusinessException.notFound("마일스톤을 찾을 수 없습니다.");
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/MilestoneAutoApproveScheduler.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 매시 정각에 납품 후 7일이 지난 마일스톤을 자동 승인한다(스펙 7.6). 구매 자동 확정(OrderConfirmScheduler)과 같은 방식이다. */
@Component
public class MilestoneAutoApproveScheduler {

    private static final Logger log = LoggerFactory.getLogger(MilestoneAutoApproveScheduler.class);

    private final MilestoneService milestones;

    public MilestoneAutoApproveScheduler(MilestoneService milestones) {
        this.milestones = milestones;
    }

    @Scheduled(cron = "0 0 * * * *", zone = "Asia/Seoul")
    public void approveOverdueMilestones() {
        int approved = milestones.autoApproveOverdue();
        if (approved > 0) {
            log.info("Auto-approved {} milestones delivered more than 7 days ago", approved);
        }
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/MilestoneApiController.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.controller;

import jakarta.validation.Valid;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.outsourcing.dto.MilestoneRequests.DeliverRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.MilestoneRequests.RevisionRequest;
import kr.ac.mjc.codemarket.outsourcing.service.MilestoneService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** 마일스톤 API(스펙 8.2). 납품과 수정 시작은 제작자, 승인과 수정 요청은 의뢰인만 한다. 계약 당사자가 아니면 404다. */
@RestController
public class MilestoneApiController {

    private final MilestoneService milestones;

    public MilestoneApiController(MilestoneService milestones) {
        this.milestones = milestones;
    }

    @PostMapping("/api/milestones/{id}/deliver")
    public ApiResponse<Void> deliver(@PathVariable long id, @Valid @RequestBody DeliverRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        milestones.deliver(id, principal.getId(), request);
        return ApiResponse.ok();
    }

    @PostMapping("/api/milestones/{id}/start-revision")
    public ApiResponse<Void> startRevision(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        milestones.startRevision(id, principal.getId());
        return ApiResponse.ok();
    }

    @PostMapping("/api/milestones/{id}/approve")
    public ApiResponse<Void> approve(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        milestones.approve(id, principal.getId());
        return ApiResponse.ok();
    }

    @PostMapping("/api/milestones/{id}/request-revision")
    public ApiResponse<Void> requestRevision(@PathVariable long id, @Valid @RequestBody RevisionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        milestones.requestRevision(id, principal.getId(), request.reason());
        return ApiResponse.ok();
    }
}
```

계약 화면에 단계 버튼과 창을 더한다.

**`codemarket/src/main/resources/templates/outsourcing/contract.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head(${contract.title} + ' — 계약', '/css/contract.css')}"></head>
<body>
<header th:replace="~{layout/fragments :: gnb('outsourcing')}"></header>

<main class="container page" id="contract" th:with="c=${contract}" th:data-contract-id="${contract.id}">
  <div class="crumbs small muted mb-8"><a th:href="@{/me#outsourcing}">내 외주</a> › <span th:text="'계약 #' + ${c.id}">계약 #12</span></div>
  <div class="row-between wrap mb-24">
    <div class="contract-head-main">
      <div class="row wrap mb-8">
        <h1 class="page-title contract-title" th:text="${c.title}">미용실 예약 관리 앱</h1>
        <span class="badge" th:classappend="${c.statusBadge}" th:text="${c.statusLabel}">진행 중</span>
      </div>
      <div class="row wrap small muted">
        <span>제작자
          <a th:if="${c.sellerProfileId != null}" th:href="@{/creators/{id}(id=${c.sellerProfileId})}" class="bold contract-name" th:text="${c.sellerName}">이서연</a>
          <b th:if="${c.sellerProfileId == null}" class="contract-name" th:text="${c.sellerName}">탈퇴한 회원</b></span>
        <span>· 의뢰인 <b class="contract-name" th:text="${c.clientName}">김민준</b></span>
        <span th:text="(${c.paid} ? '· 계약일 ' : '· 작성일 ') + ${c.contractDate}">· 계약일 2026.10.03</span>
      </div>
    </div>
    <a th:href="@{/chat/{id}(id=${c.roomId})}" class="btn btn-outline">💬 채팅</a>
  </div>

  <section th:if="${c.prePayment}" class="card card-pad mb-24" aria-labelledby="pre-title">
    <h2 class="contract-subhead" id="pre-title">계약 동의 · 결제</h2>
    <p class="small muted" th:if="${c.status == 'DRAFT'}">양측이 계약서에 동의하면 의뢰인이 결제할 수 있습니다. 결제하면 계약이 시작되고 첫 단계가 진행됩니다.</p>
    <p class="small muted" th:if="${c.status == 'PENDING_PAYMENT'}">양측이 동의했습니다. 의뢰인이 결제하면 계약이 시작되고 첫 단계가 진행됩니다.</p>
    <ul class="agreements mt-16">
      <li><span class="agreement-mark" th:classappend="${c.clientAgreement.at == null} ? 'waiting'" th:text="${c.clientAgreement.at != null} ? '✔' : '○'" aria-hidden="true">✔</span>
        의뢰인 <b th:text="${c.clientAgreement.name}">김민준</b>
        <span class="muted" th:text="${c.clientAgreement.at != null} ? '· 동의 ' + ${c.clientAgreement.at} : '· 동의 전'">· 동의 전</span></li>
      <li><span class="agreement-mark" th:classappend="${c.sellerAgreement.at == null} ? 'waiting'" th:text="${c.sellerAgreement.at != null} ? '✔' : '○'" aria-hidden="true">○</span>
        제작자 <b th:text="${c.sellerAgreement.name}">이서연</b>
        <span class="muted" th:text="${c.sellerAgreement.at != null} ? '· 동의 ' + ${c.sellerAgreement.at} : '· 동의 전'">· 동의 전</span></li>
    </ul>
    <div class="row wrap mt-16">
      <button th:if="${c.canAgree}" type="button" class="btn btn-primary" data-contract-action="agree">계약서에 동의</button>
      <button th:if="${c.canPay}" type="button" class="btn btn-primary" data-modal-open="pay-modal">결제하기</button>
      <button th:if="${c.canCancel}" type="button" class="btn btn-ghost" data-contract-action="cancel">계약 취소</button>
    </div>
  </section>
  <div th:if="${c.status == 'CANCELLED'}" class="alert alert-warning mb-24" role="status">이 계약은 취소되었습니다. 제작자는 채팅에서 새 견적을 보낼 수 있습니다.</div>

  <div class="grid grid-3 mb-16">
    <div class="card stat"><div class="stat-label">예치 총액</div>
      <div class="stat-value" th:text="'₩' + ${#numbers.formatInteger(c.paid ? c.total : 0, 1, 'COMMA')}">₩3,800,000</div>
      <div class="stat-delta muted" th:text="${c.paid} ? ${c.paidDate} + ' 결제 · 테스트 결제' : '결제 전'">결제 전</div></div>
    <div class="card stat"><div class="stat-label">지급 완료</div>
      <div class="stat-value up" th:text="'₩' + ${#numbers.formatInteger(c.paidOut, 1, 'COMMA')}">₩600,000</div>
      <div class="stat-delta muted" th:text="'승인한 단계 ' + ${c.approvedCount} + '개'">승인한 단계 1개</div></div>
    <div class="card stat"><div class="stat-label">보관 중</div>
      <div class="stat-value" th:text="'₩' + ${#numbers.formatInteger(c.held, 1, 'COMMA')}">₩3,200,000</div>
      <div class="stat-delta muted">승인 전 단계의 금액</div></div>
  </div>
  <div class="card card-pad mb-24">
    <div class="row-between wrap small mb-8"><b>전체 진행률</b>
      <span class="muted" th:text="${c.approvedCount} + ' / ' + ${c.milestoneCount} + ' 단계' + (${c.finalDue != null} ? ' · 최종 납기 ' + ${c.finalDue} : '')">1 / 4 단계</span></div>
    <div class="progress" role="progressbar" aria-label="승인한 금액의 비율" aria-valuemin="0" aria-valuemax="100" th:aria-valuenow="${c.percent}">
      <span th:style="'width:' + ${c.percent} + '%'"></span></div>
  </div>

  <div class="layout-aside">
    <div class="contract-main">
      <div th:if="${c.autoApproval != null}" class="alert alert-warning mb-24"><span>⏰</span>
        <div><b th:text="'마일스톤 ' + ${c.autoApproval.seq} + ' 승인 대기 중 · D-' + ${c.autoApproval.daysLeft}">마일스톤 2 승인 대기 중 · D-5</b><br>
          <span th:text="${c.autoApproval.deadline} + '까지 승인하거나 수정을 요청하지 않으면 자동으로 승인되어 제작자에게 정산됩니다.'">자동 승인 안내</span></div>
      </div>

      <div class="card">
        <div class="card-head"><h3>마일스톤</h3><span class="small muted" th:text="'단계마다 수정 ' + ${c.revisionLimit} + '회 (안내)'">단계마다 수정 2회 (안내)</span></div>
        <div class="card-body">
          <div class="steps">
            <div class="step" th:each="m : ${c.milestones}" th:classappend="${m.stepClass}">
              <div class="step-dot" th:text="${m.status == 'APPROVED'} ? '✓' : ${m.seq}">1</div>
              <div class="step-body">
                <div class="row-between wrap">
                  <b class="contract-name" th:text="${m.seq} + '. ' + ${m.title}">1. 기획 · 화면설계</b>
                  <span class="row"><span class="badge" th:classappend="${m.statusBadge}" th:text="${m.autoApproved} ? '자동 승인' : ${m.statusLabel}">승인 완료</span>
                    <span class="price" th:text="'₩' + ${#numbers.formatInteger(m.amount, 1, 'COMMA')}">₩600,000</span></span>
                </div>
                <div class="small muted mt-8" th:if="${!#strings.isEmpty(m.schedule)}" th:text="${m.schedule}">기한 10.16 · 납품 10.15 · 승인 10.17</div>
                <p th:if="${m.description != null}" class="small mt-8 contract-pre-wrap" th:text="${m.description}">화면 구성과 데이터 설계</p>
                <div th:each="d : ${m.deliveries}" class="delivery mt-16">
                  <div class="small bold mb-8" th:text="'📦 납품 ' + ${d.date}">📦 납품 11.05 14:13</div>
                  <p th:if="${d.note != null}" class="small contract-pre-wrap" th:text="${d.note}">납품 설명</p>
                  <div class="row wrap mt-8" th:if="${d.link != null or d.file != null}">
                    <a th:if="${d.link != null}" th:href="${d.link}" class="tag" target="_blank" rel="noopener noreferrer nofollow" th:text="'🔗 ' + ${d.link}">🔗 테스트 링크</a>
                    <a th:if="${d.file != null}" th:href="@{${d.file.url}}" class="tag" th:text="'🗂 ' + ${d.file.name} + ' (' + ${d.file.size} + ')'">🗂 파일</a>
                  </div>
                  <p th:if="${d.revisionReason != null}" class="small mt-8 revision-reason" th:text="'수정 요청: ' + ${d.revisionReason}">수정 요청: 사유</p>
                </div>
                <div class="row wrap mt-16" th:if="${m.canDeliver or m.canStartRevision or m.canApprove}">
                  <button th:if="${m.canApprove}" type="button" class="btn btn-success" data-milestone-open="approve"
                          th:data-milestone-id="${m.id}" th:data-milestone-name="${m.seq} + '. ' + ${m.title}"
                          th:data-milestone-amount="'₩' + ${#numbers.formatInteger(m.amount, 1, 'COMMA')}">✔ 승인하기</button>
                  <button th:if="${m.canRequestRevision}" type="button" class="btn btn-outline" data-milestone-open="revision"
                          th:data-milestone-id="${m.id}" th:data-milestone-name="${m.seq} + '. ' + ${m.title}">수정 요청</button>
                  <button th:if="${m.canDeliver}" type="button" class="btn btn-primary" data-milestone-open="deliver"
                          th:data-milestone-id="${m.id}" th:data-milestone-name="${m.seq} + '. ' + ${m.title}">📦 납품하기</button>
                  <button th:if="${m.canStartRevision}" type="button" class="btn btn-primary" data-milestone-action="start-revision"
                          th:data-milestone-id="${m.id}">수정 시작</button>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <aside class="stack sticky">
      <div class="card">
        <div class="card-head"><h3>계약서</h3></div>
        <div class="card-body">
          <dl class="kv small contract-kv">
            <dt>계약 금액</dt><dd class="price" th:text="'₩' + ${#numbers.formatInteger(c.total, 1, 'COMMA')} + ' (부가세 포함)'">₩3,800,000 (부가세 포함)</dd>
            <dt>기간</dt><dd th:text="(${c.paidDate} ?: '결제일') + ' ~ ' + (${c.finalDue} ?: '협의')">2026.10.03 ~ 2026.12.11</dd>
            <dt>수정 횟수</dt><dd th:text="'단계마다 ' + ${c.revisionLimit} + '회 (안내)'">단계마다 2회 (안내)</dd>
            <dt>납품물</dt><dd th:text="${c.deliverables}">앱 소스코드, 관리자 웹</dd>
            <dt>지식재산권</dt><dd>대금 완납 시 의뢰인에게 이전</dd>
            <dt>하자 보수</dt><dd>완료 후 30일 무상</dd>
            <dt>수수료</dt><dd th:text="${c.feeRateLabel} + ' (제작자 부담)'">10% (제작자 부담)</dd>
          </dl>
          <div class="divider"></div>
          <div class="xs muted">
            <div th:text="${c.clientAgreement.at != null} ? '✔ ' + ${c.clientAgreement.name} + ' 동의 ' + ${c.clientAgreement.at} : '○ ' + ${c.clientAgreement.name} + ' 동의 전'">✔ 김민준 동의</div>
            <div th:text="${c.sellerAgreement.at != null} ? '✔ ' + ${c.sellerAgreement.name} + ' 동의 ' + ${c.sellerAgreement.at} : '○ ' + ${c.sellerAgreement.name} + ' 동의 전'">✔ 이서연 동의</div>
          </div>
          <details class="terms mt-16"><summary class="small bold">계약서 전문 보기</summary>
            <div class="prose small mt-8" th:utext="${c.termsHtml}"></div></details>
        </div>
      </div>
      <div class="card card-pad">
        <h3 class="contract-subhead">결제와 취소</h3>
        <ul class="small muted contract-rules">
          <li>결제 전에는 어느 쪽이든 계약을 취소할 수 있습니다.</li>
          <li>결제한 뒤에는 이 사이트에서 해지할 수 없습니다.</li>
          <li>승인한 단계의 금액은 돌려받을 수 없습니다.</li>
          <li>납품 후 7일 동안 답이 없으면 자동으로 승인됩니다.</li>
        </ul>
      </div>
    </aside>
  </div>
</main>

<div th:if="${contract.canPay}" class="modal-backdrop" id="pay-modal">
  <div class="modal" role="dialog" aria-modal="true" aria-labelledby="pay-title">
    <div class="modal-head"><h3 id="pay-title">계약 대금 결제</h3><button type="button" class="icon-btn" data-modal-close aria-label="닫기">✕</button></div>
    <div class="modal-body">
      <p class="mb-16"><b th:text="'₩' + ${#numbers.formatInteger(contract.total, 1, 'COMMA')}">₩3,800,000</b>을 결제합니다. 대금은 사이트가 보관하고, 단계를 승인할 때마다 제작자에게 정산됩니다.</p>
      <div class="alert alert-info small"><span>ℹ</span><div>테스트 결제입니다. 실제로 결제되지 않습니다.</div></div>
    </div>
    <div class="modal-foot"><button type="button" class="btn btn-ghost" data-modal-close>취소</button>
      <button type="button" class="btn btn-primary" data-contract-action="pay">결제하기</button></div>
  </div>
</div>

<div class="modal-backdrop" id="approve-modal">
  <div class="modal" role="dialog" aria-modal="true" aria-labelledby="approve-title">
    <div class="modal-head"><h3 id="approve-title"><span data-milestone-name>단계</span> 승인</h3><button type="button" class="icon-btn" data-modal-close aria-label="닫기">✕</button></div>
    <div class="modal-body">
      <p class="mb-16">승인하면 <b data-milestone-amount>₩0</b>이 제작자 정산으로 넘어가며, <b>취소하거나 환불할 수 없습니다.</b></p>
      <label class="checkbox"><input type="checkbox" id="approve-check"> 납품물을 확인했고 요구사항을 충족함에 동의합니다.</label>
    </div>
    <div class="modal-foot"><button type="button" class="btn btn-ghost" data-modal-close>취소</button>
      <button type="button" class="btn btn-success" data-milestone-submit="approve" disabled>승인하기</button></div>
  </div>
</div>

<div class="modal-backdrop" id="revision-modal">
  <div class="modal" role="dialog" aria-modal="true" aria-labelledby="revision-title">
    <div class="modal-head"><h3 id="revision-title"><span data-milestone-name>단계</span> 수정 요청</h3><button type="button" class="icon-btn" data-modal-close aria-label="닫기">✕</button></div>
    <div class="modal-body">
      <div class="field"><label class="label" for="revision-reason">수정 사유<span class="req">*</span></label>
        <textarea id="revision-reason" class="textarea" maxlength="1000" placeholder="어떤 부분을 어떻게 고쳐야 하는지 구체적으로 적어 주세요."></textarea></div>
      <p class="xs muted">수정 횟수는 계약서에 표시만 하고 막지 않습니다. 제작자가 다시 납품하면 자동 승인까지의 7일도 다시 셉니다.</p>
    </div>
    <div class="modal-foot"><button type="button" class="btn btn-ghost" data-modal-close>취소</button>
      <button type="button" class="btn btn-primary" data-milestone-submit="revision">요청 보내기</button></div>
  </div>
</div>

<div class="modal-backdrop" id="deliver-modal">
  <div class="modal" role="dialog" aria-modal="true" aria-labelledby="deliver-title">
    <div class="modal-head"><h3 id="deliver-title"><span data-milestone-name>단계</span> 납품</h3><button type="button" class="icon-btn" data-modal-close aria-label="닫기">✕</button></div>
    <div class="modal-body">
      <p class="small muted mb-16">설명, 링크, 파일 중 하나는 있어야 합니다. 납품하면 의뢰인에게 알림이 가고, 7일 안에 답이 없으면 자동으로 승인됩니다.</p>
      <div class="field"><label class="label" for="deliver-note">납품 설명</label>
        <textarea id="deliver-note" class="textarea" maxlength="2000" placeholder="무엇을 만들었는지, 어떻게 확인하는지 적어 주세요."></textarea></div>
      <div class="field"><label class="label" for="deliver-link">링크</label>
        <input id="deliver-link" class="input" maxlength="500" placeholder="https://"></div>
      <div class="field"><label class="label" for="deliver-file">파일 <span class="subtle small">(최대 100MB)</span></label>
        <input id="deliver-file" type="file" class="input"></div>
    </div>
    <div class="modal-foot"><button type="button" class="btn btn-ghost" data-modal-close>취소</button>
      <button type="button" class="btn btn-primary" data-milestone-submit="deliver">납품하기</button></div>
  </div>
</div>

<footer th:replace="~{layout/fragments :: footer}"></footer>
<script th:src="@{/js/contract.js}"></script>
</body>
</html>
```

**`codemarket/src/main/resources/static/js/contract.js`**

```javascript
/* 계약(O04). 계약서 동의, 결제(확인 창), 취소, 마일스톤 납품·승인·수정 요청·수정 시작. 성공하면 화면을 다시 불러 바뀐 상태를 보인다. */
document.addEventListener("DOMContentLoaded", () => {
  const root = document.getElementById("contract");
  if (!root) return;
  const contractId = root.dataset.contractId;
  const MAX_FILE = 100 * 1024 * 1024;
  const questions = {
    cancel: "결제 전 계약을 취소할까요? 되돌릴 수 없고, 다시 계약하려면 제작자가 새 견적을 보내야 합니다.",
    "start-revision": "수정을 시작할까요? 다시 납품할 때까지 이 단계는 진행 중이 됩니다.",
  };
  let milestoneId = null;

  async function done() {
    location.reload();
    await new Promise(() => {});
  }

  async function deliver() {
    const file = document.getElementById("deliver-file").files[0];
    if (file && file.size > MAX_FILE) {
      api.showError("파일은 100MB까지 올릴 수 있습니다.");
      return;
    }
    let fileId = null;
    if (file) {
      const data = new FormData();
      data.append("file", file);
      data.append("purpose", "DELIVERY");
      fileId = (await api.upload("/api/files", data)).id;
    }
    await api.post(`/api/milestones/${milestoneId}/deliver`, {
      note: document.getElementById("deliver-note").value,
      link: document.getElementById("deliver-link").value,
      fileId,
    });
  }

  const submits = {
    approve: () => api.post(`/api/milestones/${milestoneId}/approve`),
    revision: () => api.post(`/api/milestones/${milestoneId}/request-revision`, {
      reason: document.getElementById("revision-reason").value,
    }),
    deliver,
  };

  document.getElementById("approve-check")?.addEventListener("change", (e) => {
    document.querySelector('[data-milestone-submit="approve"]').disabled = !e.target.checked;
  });

  document.addEventListener("click", (e) => {
    const opener = e.target.closest("[data-milestone-open]");
    if (opener) {
      milestoneId = opener.dataset.milestoneId;
      const modal = document.getElementById(opener.dataset.milestoneOpen + "-modal");
      modal.querySelectorAll("[data-milestone-name]").forEach((node) => { node.textContent = opener.dataset.milestoneName; });
      modal.querySelectorAll("[data-milestone-amount]").forEach((node) => { node.textContent = opener.dataset.milestoneAmount; });
      modal.classList.add("open");
      return;
    }

    const submit = e.target.closest("[data-milestone-submit]");
    if (submit) {
      api.busy(submit, async () => {
        await submits[submit.dataset.milestoneSubmit]();
        await done();
      });
      return;
    }

    const button = e.target.closest("[data-contract-action], [data-milestone-action]");
    if (!button) return;
    const action = button.dataset.contractAction || button.dataset.milestoneAction;
    if (questions[action] && !confirm(questions[action])) return;
    const url = button.dataset.contractAction
      ? `/api/contracts/${contractId}/${action}`
      : `/api/milestones/${button.dataset.milestoneId}/${action}`;
    api.busy(button, async () => {
      await api.post(url);
      await done();
    });
  });
});
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*MilestoneFlowTest' --tests '*MilestoneAutoApproveTest'`

Expected: `BUILD SUCCESSFUL`, 9개 통과

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 609개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 마일스톤 납품·수정 요청·승인과 7일 자동 승인 추가"
```

---

### Task 7: 알림 목록, 상단 표시, 내 외주 탭

지정 외주 흐름이 끝났으니 사용자가 할 일을 놓치지 않게 한다(스펙 7.7, U01).

- `/notifications`(🔔): 최근 50개, 종류별 아이콘, 안 읽은 것 강조, 시각("방금 전", "3시간 전", 날짜). 누르면 `POST /api/notifications/{id}/read`로 읽음으로 남기고 돌려받은 주소로 간다(링크가 없으면 그대로). "모두 읽음"은 `POST /api/notifications/read-all`. 남의 알림은 404.
- 상단 메뉴: 로그인했으면 🔔에 안 읽은 수(100 이상은 99+), 💬에 안 읽은 대화가 있다는 점, 프로필 메뉴에 "알림". 수는 페이지를 열 때만 센다(폴링 없음, 스펙 7.7). `GlobalModelAdvice`는 `HeaderBadges`를 모델에 넣기만 하고, 수는 템플릿이 처음 읽을 때 센다. 그래서 3초마다 오는 채팅 API 요청은 DB를 더 읽지 않는다.
- 이슈 비공개 전환 알림(3단계에서 넘어온 항목): 판매자가 이슈의 공개 여부를 실제로 바꾸면 작성자에게 `ISSUE_STATUS_CHANGED`로 알린다. 같은 값으로 다시 보내면 알리지 않는다.
- `/me#outsourcing`(U01의 "내 외주" 탭): 계약(의뢰·제작, 50개, 지금 할 일: "계약서 동의 필요", "상대 동의 대기", "결제 필요", "결제 대기", "n단계 진행 중", "승인 대기 · D-n"(의뢰인), "의뢰인 확인 중"(제작자), "수정 요청됨"(제작자), "수정 중"(의뢰인). 끝난 계약은 상태 배지만), 내가 올린 요청(지정·공개, 받은 제안 수), 내가 보낸 제안. 탭 이름 옆에 수.

**Files:**
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/notification/repository/NotificationRepository.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/notification/dto/NotificationView.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/notification/service/NotificationService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/notification/controller/NotificationPageController.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/notification/controller/NotificationApiController.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/MessageRepository.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/UnreadChats.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/web/HeaderBadges.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/web/GlobalModelAdvice.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/issue/service/IssueService.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/ContractRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/OutsourcingRequestRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/ProposalRepository.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/MyOutsourcing.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/MyOutsourcingService.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/controller/MyPageController.java`
- Modify: `codemarket/src/main/resources/templates/layout/fragments.html`
- Create: `codemarket/src/main/resources/templates/notification/list.html`
- Create: `codemarket/src/main/resources/static/js/notifications.js`
- Create: `codemarket/src/main/resources/static/css/notifications.css`
- Modify: `codemarket/src/main/resources/templates/user/mypage.html`
- Create: `codemarket/src/main/resources/static/css/mypage.css`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/notification/NotificationPageTest.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/issue/IssuePrivacyNoticeTest.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/MyOutsourcingTabTest.java`

**Interfaces:**
- Consumes: Task 3의 `OutsourcingLabels`, `ContractStatus`; Task 5의 `ContractService.AUTO_APPROVE_AFTER`, `TestOutsourcing.draftContract/startedContract`; Task 6의 `MilestoneService.deliver`(`MyOutsourcingTabTest`); 3단계의 `IssueService.changePrivacy`
- Produces: `NotificationRepository.findTop50ByUserIdOrderByIdDesc(Long)`, `findByIdAndUserId(Long, Long)`, `markAllRead(Long userId, LocalDateTime now) → int`
- Produces: `NotificationView(long id, String icon, String message, String link, String time, boolean unread)`; `NotificationService.unreadCount(long userId) → long`, `recent(long userId) → List<NotificationView>`, `markRead(long notificationId, long userId) → String link`(404), `markAllRead(long userId)`
- Produces: `GET /notifications`, `POST /api/notifications/{id}/read` → `Opened(String link)`, `POST /api/notifications/read-all`
- Produces: `MessageRepository.countRoomsWithUnread(Long userId) → long`, `UnreadChats.rooms(long userId) → long`
- Produces: `HeaderBadges(long userId, NotificationService, UnreadChats)`: `getNotifications() → long`, `getNotificationLabel() → String`, `getChats() → long`(처음 읽을 때 한 번 센다); 모델 이름 `headerBadges`(로그인하지 않았으면 null)
- Produces: `ContractRepository.findForParty(Long userId, Pageable)`, `OutsourcingRequestRepository.findTop50ByClientIdOrderByIdDesc(Long)`, `ProposalRepository.countByRequestIds(Collection<Long>) → List<RequestProposals(getRequestId, getProposals)>`, `findTop50BySellerIdOrderByIdDesc(Long)`
- Produces: `MyOutsourcing(List<ContractCard> contracts, List<RequestCard> requests, List<ProposalCard> proposals)`, `count()`; `MyOutsourcingService.mine(long userId) → MyOutsourcing`; `/me`의 모델 이름 `outsourcing`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/notification/NotificationPageTest.java`**

```java
package kr.ac.mjc.codemarket.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** 🔔 알림 목록(스펙 7.7): 본인 알림만 새것부터, 눌러서 읽기와 모두 읽음, 모든 화면의 상단 메뉴에 안 읽은 알림 수와 💬 표시. */
class NotificationPageTest extends IntegrationTestBase {

    @Autowired
    private NotificationService notifications;
    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private JdbcTemplate jdbc;

    private User client;
    private User seller;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "이서연");
    }

    private String page(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private long idOf(String message) {
        return jdbc.queryForObject("select id from notification where message = ?", Long.class, message);
    }

    @Test
    void theListShowsMyNotificationsNewestFirst() throws Exception {
        notifications.notify(client.getId(), NotificationType.QUOTE_RECEIVED, "이서연님이 견적을 보냈습니다.", "/chat/1");
        clock.advance(Duration.ofHours(3));
        notifications.notify(client.getId(), NotificationType.DELIVERY_SUBMITTED, "이서연님이 '설계' 단계를 납품했습니다.", "/contracts/1");
        clock.advance(Duration.ofMinutes(30));
        notifications.notify(client.getId(), NotificationType.ISSUE_COMMENTED, "새 댓글이 달렸습니다.", "/products/1/issues/1");
        notifications.notify(seller.getId(), NotificationType.ORDER_RECEIVED, "판매자에게만 가는 알림", "/seller/products");

        String html = page(get("/notifications").with(user(testUsers.principal(client))));

        assertThat(html).contains("/css/notifications.css", "/js/notifications.js", "data-read-all", "🐞", "📦", "📋",
                        "href=\"/contracts/1\"", "방금 전", "30분 전", "3시간 전")
                .doesNotContain("판매자에게만 가는 알림");
        assertThat(html.indexOf("새 댓글이 달렸습니다.")).isLessThan(html.indexOf("단계를 납품했습니다."));
        assertThat(html.indexOf("단계를 납품했습니다.")).isLessThan(html.indexOf("견적을 보냈습니다."));
        assertThat(html.split("class=\"notification-dot\"", -1)).hasSize(4);
    }

    @Test
    void openingANotificationMarksItReadAndOnlyTheOwnerCan() throws Exception {
        notifications.notify(client.getId(), NotificationType.CONTRACT_PAID, "계약이 시작되었습니다.", "/contracts/7");
        notifications.notify(client.getId(), NotificationType.QUOTE_RECEIVED, "견적이 왔습니다.", "/chat/3");
        long id = idOf("계약이 시작되었습니다.");

        mvc.perform(post("/api/notifications/" + id + "/read").with(user(testUsers.principal(seller))).with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/notifications/" + id + "/read").with(user(testUsers.principal(client))).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.link").value("/contracts/7"));
        assertThat(notifications.unreadCount(client.getId())).isEqualTo(1);

        mvc.perform(post("/api/notifications/read-all").with(user(testUsers.principal(client))).with(csrf())).andExpect(status().isOk());
        assertThat(notifications.unreadCount(client.getId())).isZero();
        assertThat(page(get("/notifications").with(user(testUsers.principal(client))))).doesNotContain("data-read-all", "notification-dot");
        mvc.perform(post("/api/notifications/read-all").with(csrf())).andExpect(status().isUnauthorized());
    }

    @Test
    void everyPageHeaderShowsUnreadNotificationsAndUnreadChats() throws Exception {
        notifications.notify(client.getId(), NotificationType.QUOTE_RECEIVED, "견적 1", "/chat/1");
        notifications.notify(client.getId(), NotificationType.QUOTE_RECEIVED, "견적 2", "/chat/1");
        long roomId = outsourcing.inquiryRoom(client, seller);
        mvc.perform(post("/api/chat/rooms/" + roomId + "/messages").with(user(testUsers.principal(seller))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("body", "안녕하세요")))).andExpect(status().isOk());

        assertThat(page(get("/market").with(user(testUsers.principal(client)))))
                .contains("href=\"/notifications\"", "aria-label=\"알림, 안 읽은 알림 2개\"", "aria-label=\"채팅, 안 읽은 대화 1개\"",
                        "class=\"dot\"");

        notifications.markAllRead(client.getId());
        long last = jdbc.queryForObject("select max(id) from message where room_id = ?", Long.class, roomId);
        mvc.perform(post("/api/chat/rooms/" + roomId + "/read").with(user(testUsers.principal(client))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("lastMessageId", last)))).andExpect(status().isOk());

        assertThat(page(get("/market").with(user(testUsers.principal(client)))))
                .contains("aria-label=\"알림\"", "aria-label=\"채팅\"").doesNotContain("class=\"dot\"", "안 읽은 알림");
        assertThat(page(get("/market"))).doesNotContain("href=\"/notifications\"");
    }

    @Test
    void anEmptyListSaysSoAndVisitorsMustLogIn() throws Exception {
        assertThat(page(get("/notifications").with(user(testUsers.principal(client))))).contains("아직 알림이 없습니다.");
        mvc.perform(get("/notifications")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/issue/IssuePrivacyNoticeTest.java`**

```java
package kr.ac.mjc.codemarket.issue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

/** 판매자가 이슈의 공개 여부를 바꾸면 작성자에게 알린다(3단계에서 넘어온 항목). 실제로 바뀔 때만 알린다. */
class IssuePrivacyNoticeTest extends IntegrationTestBase {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void theAuthorIsToldWhenTheSellerChangesWhoCanSeeTheIssue() throws Exception {
        User seller = testUsers.createSeller("seller@example.com", "박지훈");
        Product product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        User author = testIssues.buyer(product, "author@example.com", "윤서준");
        long issueId = testIssues.open(product, author, IssueType.BUG, "키 하나로 여러 PC에서 인증됩니다");

        for (boolean value : new boolean[] {true, true, false}) {
            mvc.perform(post("/api/issues/" + issueId + "/private").with(user(testUsers.principal(seller))).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("privateIssue", value)))).andExpect(status().isOk());
        }

        List<String> notices = jdbc.queryForList("select concat(user_id, ' ', message, ' ', link) from notification "
                + "where type = 'ISSUE_STATUS_CHANGED' order by id", String.class);
        String link = " /products/" + product.getId() + "/issues/" + issueId;
        assertThat(notices).containsExactly(
                author.getId() + " 판매자가 'ExcelBot Pro' 이슈(#" + issueId + ")를 비공개로 바꿨습니다. 작성자, 판매자, 관리자만 볼 수 있습니다." + link,
                author.getId() + " 판매자가 'ExcelBot Pro' 이슈(#" + issueId + ")를 다시 공개했습니다." + link);
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/MyOutsourcingTabTest.java`**

```java
package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.dto.MilestoneRequests.DeliverRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.CreateRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.model.Proposal;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ProposalRepository;
import kr.ac.mjc.codemarket.outsourcing.service.MilestoneService;
import kr.ac.mjc.codemarket.outsourcing.service.OutsourcingRequestService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/** 내 정보(U01)의 내 외주 탭: 의뢰한 계약과 맡은 계약, 지금 할 일, 올린 요청과 받은 제안 수, 보낸 제안. */
class MyOutsourcingTabTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private OutsourcingRequestService requestService;
    @Autowired
    private MilestoneService milestones;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private OutsourcingRequestRepository requests;
    @Autowired
    private ProposalRepository proposals;
    @Autowired
    private TransactionTemplate tx;

    private String me(User as) throws Exception {
        return mvc.perform(get("/me").with(user(testUsers.principal(as)))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void theTabShowsContractsWithTheNextStepRequestsAndProposals() throws Exception {
        User client = testUsers.create("client@example.com", "김민준");
        User seller = testUsers.createSeller("seller@example.com", "이서연");
        User other = testUsers.createSeller("other@example.com", "박지훈");
        long draftRoom = outsourcing.requestRoom(client, seller, "미용실 예약 앱");
        long draft = outsourcing.draftContract(draftRoom);
        long startedRoom = outsourcing.requestRoom(client, seller, "관리자 웹");
        long started = outsourcing.startedContract(startedRoom);
        long firstStep = tx.execute(status -> contracts.findById(started).orElseThrow().getMilestones().stream().map(Milestone::getId)
                .findFirst().orElseThrow());
        milestones.deliver(firstStep, seller.getId(), new DeliverRequest("설계 문서", null, null));
        long board = requestService.create(client.getId(), new CreateRequest("헬스장 출석 앱", "QR 출석", Platform.MOBILE, 4_000_000L,
                6_000_000L, null, null, null), List.of()).id();
        tx.executeWithoutResult(status -> {
            OutsourcingRequest request = requests.findById(board).orElseThrow();
            proposals.save(new Proposal(request, other, 4_500_000, "8주 안에 끝낼 수 있습니다."));
        });

        String clientView = me(client);
        assertThat(clientView).contains("data-tab=\"outsourcing\"", "href=\"#outsourcing\"", "/css/mypage.css", "미용실 예약 앱", "관리자 웹",
                        "의뢰 · 제작자 이서연", "계약서 동의 필요", "승인 대기 · D-7", "href=\"/contracts/" + draft + "\"",
                        "href=\"/chat/" + startedRoom + "\"", "₩1,000,000", "승인한 단계 0 / 2",
                        "내가 올린 요청", "공개 요청 · 모집 중", "헬스장 출석 앱", "받은 제안 1건", "예산 ₩4,000,000 ~ ₩6,000,000",
                        "지정 요청 · 매칭 완료", "href=\"/outsourcing/" + board + "\"")
                .doesNotContain("내가 보낸 제안", "아직 외주가 없습니다.");

        assertThat(me(seller)).contains("제작 · 의뢰인 김민준", "의뢰인 확인 중", "계약서 동의 필요").doesNotContain("내가 올린 요청");
        assertThat(me(other)).contains("내가 보낸 제안", "헬스장 출석 앱", "₩4,500,000", "검토 중");
    }

    @Test
    void anEmptyTabSuggestsWhereToStart() throws Exception {
        assertThat(me(testUsers.create("new@example.com", "새 회원")))
                .contains("아직 외주가 없습니다.", "href=\"/outsourcing/new\"", "href=\"/creators\"");
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*NotificationPageTest' --tests '*IssuePrivacyNoticeTest' --tests '*MyOutsourcingTabTest'`

Expected: FAIL. 컴파일 오류. `NotificationPageTest`에서 `cannot find symbol` `method markAllRead(Long)`이 난다. `NotificationService.markAllRead`가 아직 없다(나머지 두 테스트는 HTTP로만 부른다).

- [ ] **Step 3: 구현한다**

알림 목록.

**`codemarket/src/main/java/kr/ac/mjc/codemarket/notification/repository/NotificationRepository.java`**

```java
package kr.ac.mjc.codemarket.notification.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.notification.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    long countByUserIdAndReadAtIsNull(Long userId);

    /** 알림 목록(🔔): 최근 50개. */
    List<Notification> findTop50ByUserIdOrderByIdDesc(Long userId);

    Optional<Notification> findByIdAndUserId(Long id, Long userId);

    @Modifying(flushAutomatically = true)
    @Query("update Notification n set n.readAt = :now where n.user.id = :userId and n.readAt is null")
    int markAllRead(@Param("userId") Long userId, @Param("now") LocalDateTime now);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/notification/dto/NotificationView.java`**

```java
package kr.ac.mjc.codemarket.notification.dto;

/** 알림 목록의 한 줄. link는 사이트 안의 주소("/contracts/3")이고, time은 "방금 전", "3시간 전", "11월 2일"처럼 보인다. */
public record NotificationView(long id, String icon, String message, String link, String time, boolean unread) {
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/notification/service/NotificationService.java`**

```java
package kr.ac.mjc.codemarket.notification.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.notification.dto.NotificationView;
import kr.ac.mjc.codemarket.notification.model.Notification;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.repository.NotificationRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 사이트 안 알림(스펙 7.7). 각 기능이 notify()를 부르고, 회원은 🔔 목록(/notifications)에서 본다. 페이지를 열 때 안 읽은 수를 보여 주며
 * 폴링하지 않는다. 일반 채팅 메시지는 알림을 만들지 않는다(💬 표시로만 알린다).
 */
@Service
public class NotificationService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN);

    private final NotificationRepository notifications;
    private final UserRepository users;
    private final Clock clock;

    public NotificationService(NotificationRepository notifications, UserRepository users, Clock clock) {
        this.notifications = notifications;
        this.users = users;
        this.clock = clock;
    }

    @Transactional
    public void notify(long userId, NotificationType type, String message, String link) {
        notifications.save(new Notification(users.getReferenceById(userId), type, message, link));
    }

    @Transactional(readOnly = true)
    public long unreadCount(long userId) {
        return notifications.countByUserIdAndReadAtIsNull(userId);
    }

    /** 최근 50개를 새것부터. */
    @Transactional(readOnly = true)
    public List<NotificationView> recent(long userId) {
        LocalDateTime now = LocalDateTime.now(clock);
        return notifications.findTop50ByUserIdOrderByIdDesc(userId).stream()
                .map(n -> new NotificationView(n.getId(), icon(n.getType()), n.getMessage(), n.getLink(), when(n.getCreatedAt(), now),
                        n.getReadAt() == null))
                .toList();
    }

    /** 읽은 것으로 남기고 옮겨 갈 주소를 돌려준다. 남의 알림은 있는지 알리지 않는다(404). */
    @Transactional
    public String markRead(long notificationId, long userId) {
        Notification notification = notifications.findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> BusinessException.notFound("알림을 찾을 수 없습니다."));
        notification.markRead(LocalDateTime.now(clock));
        return notification.getLink();
    }

    @Transactional
    public void markAllRead(long userId) {
        notifications.markAllRead(userId, LocalDateTime.now(clock));
    }

    private static String when(LocalDateTime at, LocalDateTime now) {
        Duration ago = Duration.between(at, now);
        if (ago.toMinutes() < 1) {
            return "방금 전";
        }
        if (ago.toHours() < 1) {
            return ago.toMinutes() + "분 전";
        }
        if (ago.toDays() < 1) {
            return ago.toHours() + "시간 전";
        }
        return at.toLocalDate().equals(now.toLocalDate().minusDays(1)) ? "어제" : at.format(DAY);
    }

    private static String icon(NotificationType type) {
        return switch (type) {
            case ORDER_RECEIVED -> "🛒";
            case REQUEST_RECEIVED -> "📨";
            case PROPOSAL_RECEIVED, PROPOSAL_SELECTED -> "🙋";
            case QUOTE_RECEIVED, QUOTE_ACCEPTED -> "📋";
            case CONTRACT_AGREED, CONTRACT_PAID, CONTRACT_CANCELLED -> "📄";
            case DELIVERY_SUBMITTED, DELIVERY_APPROVED -> "📦";
            case REVISION_REQUESTED -> "🔁";
            case ISSUE_OPENED, ISSUE_STATUS_CHANGED, ISSUE_COMMENTED -> "🐞";
            case PRODUCT_APPROVED, PRODUCT_REJECTED -> "🏷";
        };
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/notification/controller/NotificationPageController.java`**

```java
package kr.ac.mjc.codemarket.notification.controller;

import java.util.List;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.notification.dto.NotificationView;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** 🔔 알림 목록(스펙 7.7). 로그인한 회원 본인의 알림만 보인다(SecurityConfig가 로그인을 요구한다). */
@Controller
public class NotificationPageController {

    private final NotificationService notifications;

    public NotificationPageController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping("/notifications")
    public String list(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        List<NotificationView> items = notifications.recent(principal.getId());
        model.addAttribute("items", items);
        model.addAttribute("unread", items.stream().filter(NotificationView::unread).count());
        return "notification/list";
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/notification/controller/NotificationApiController.java`**

```java
package kr.ac.mjc.codemarket.notification.controller;

import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** 알림 API(스펙 8.2). 회원 본인의 알림만 바꾼다. 남의 알림은 404다. */
@RestController
public class NotificationApiController {

    /** 읽은 뒤 옮겨 갈 주소. */
    public record Opened(String link) {
    }

    private final NotificationService notifications;

    public NotificationApiController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @PostMapping("/api/notifications/{id}/read")
    public ApiResponse<Opened> read(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(new Opened(notifications.markRead(id, principal.getId())));
    }

    @PostMapping("/api/notifications/read-all")
    public ApiResponse<Void> readAll(@AuthenticationPrincipal UserPrincipal principal) {
        notifications.markAllRead(principal.getId());
        return ApiResponse.ok();
    }
}
```

상단 메뉴의 수. `HeaderBadges`는 요청마다 만들고 템플릿이 읽을 때 센다.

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

    /** 상단 메뉴의 💬 표시: 안 읽은 메시지가 있는 방의 수. */
    @Query("""
            select count(distinct r.id)
            from Message m join m.room r left join m.sender s
            where (s is null or s.id <> :userId)
              and ((r.client.id = :userId and m.id > coalesce(r.clientLastReadId, 0))
                or (r.seller.id = :userId and m.id > coalesce(r.sellerLastReadId, 0)))
            """)
    long countRoomsWithUnread(@Param("userId") Long userId);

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

/** 상단 메뉴의 💬 표시(스펙 7.7 "일반 채팅 메시지는 💬 표시로만 알린다"). 안 읽은 메시지가 있는 방의 수다. */
@Service
public class UnreadChats {

    private final MessageRepository messages;

    public UnreadChats(MessageRepository messages) {
        this.messages = messages;
    }

    @Transactional(readOnly = true)
    public long rooms(long userId) {
        return messages.countRoomsWithUnread(userId);
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/web/HeaderBadges.java`**

```java
package kr.ac.mjc.codemarket.common.web;

import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.outsourcing.service.UnreadChats;

/**
 * 상단 메뉴의 🔔 안 읽은 알림 수와 💬 안 읽은 대화 수. 템플릿이 값을 처음 읽을 때 한 번만 조회한다.
 * 모든 요청(API 포함)에 모델 값이 만들어지므로, 화면을 그리지 않는 API 요청은 DB를 조회하지 않게 미뤄 둔다. 폴링하지 않는다(스펙 7.7).
 */
public class HeaderBadges {

    private final long userId;
    private final NotificationService notifications;
    private final UnreadChats chats;
    private Long notificationCount;
    private Long chatCount;

    public HeaderBadges(long userId, NotificationService notifications, UnreadChats chats) {
        this.userId = userId;
        this.notifications = notifications;
        this.chats = chats;
    }

    public long getNotifications() {
        if (notificationCount == null) {
            notificationCount = notifications.unreadCount(userId);
        }
        return notificationCount;
    }

    /** 99를 넘으면 "99+"로 보인다. */
    public String getNotificationLabel() {
        return getNotifications() > 99 ? "99+" : String.valueOf(getNotifications());
    }

    public long getChats() {
        if (chatCount == null) {
            chatCount = chats.rooms(userId);
        }
        return chatCount;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/common/web/GlobalModelAdvice.java`**

```java
package kr.ac.mjc.codemarket.common.web;

import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.outsourcing.service.UnreadChats;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** 모든 템플릿에서 쓰는 값. 공통 레이아웃이 읽는다. */
@ControllerAdvice
public class GlobalModelAdvice {

    private final AppProperties properties;
    private final NotificationService notifications;
    private final UnreadChats chats;

    public GlobalModelAdvice(AppProperties properties, NotificationService notifications, UnreadChats chats) {
        this.properties = properties;
        this.notifications = notifications;
        this.chats = chats;
    }

    @ModelAttribute("appName")
    public String appName() {
        return properties.name();
    }

    @ModelAttribute("currentUser")
    public UserPrincipal currentUser(@AuthenticationPrincipal UserPrincipal principal) {
        return principal;
    }

    /** 상단 메뉴의 🔔·💬 수. 레이아웃이 읽을 때만 조회한다(HeaderBadges). 로그인하지 않았으면 null이다. */
    @ModelAttribute("headerBadges")
    public HeaderBadges headerBadges(@AuthenticationPrincipal UserPrincipal principal) {
        return principal == null ? null : new HeaderBadges(principal.getId(), notifications, chats);
    }
}
```

이슈 공개 여부 알림. `changePrivacy`만 바뀌었다.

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
        Product product = issue.getProduct();
        issue.reopen(userId); // 작성자, 닫힘, 한 번 규칙은 엔티티가 확인한다. 아래에서 던지면 트랜잭션이 되돌린다.
        if (!access.canWrite(product, userId)) {
            throw BusinessException.forbidden("이 상품을 구매한 회원만 다시 열 수 있습니다.");
        }
        comments.save(new IssueComment(issue, users.getReferenceById(userId), IssueCommentKind.STATUS_CHANGE, "이슈를 다시 열었습니다."));
        notifyIfActive(product.getSeller(), NotificationType.ISSUE_STATUS_CHANGED,
                "'%s' 이슈(#%d)가 다시 열렸습니다.".formatted(product.getTitle(), issue.getId()), link(issue));
    }

    /**
     * 보안 문제처럼 공개하면 안 되는 이슈를 판매자가 비공개로 돌린다. 비공개 이슈는 작성자, 판매자, 관리자만 본다.
     * 공개 여부가 실제로 바뀌면 작성자에게 알린다(내 글이 누구에게 보이는지가 바뀌므로).
     */
    @Transactional
    public void changePrivacy(long issueId, long userId, boolean admin, boolean privateIssue) {
        Issue issue = access.lockedIssue(issueId, userId, admin);
        Product product = issue.getProduct();
        requireSeller(product, userId, "판매자만 공개 여부를 바꿀 수 있습니다.");
        if (issue.isPrivateIssue() == privateIssue) {
            return;
        }
        issue.changePrivacy(privateIssue);
        String message = privateIssue
                ? "판매자가 '%s' 이슈(#%d)를 비공개로 바꿨습니다. 작성자, 판매자, 관리자만 볼 수 있습니다."
                : "판매자가 '%s' 이슈(#%d)를 다시 공개했습니다.";
        notifyIfActive(issue.getAuthor(), NotificationType.ISSUE_STATUS_CHANGED, message.formatted(product.getTitle(), issue.getId()),
                link(issue));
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

내 외주 탭.

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/ContractRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContractRepository extends JpaRepository<Contract, Long> {

    /** 계약 행을 잠근다. 같은 계약의 동의, 결제, 취소, 마일스톤 처리와 자동 승인이 줄을 서서 서로 덮어쓰지 않게 한다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Contract> findWithLockById(Long id);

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

    /** 내 정보(U01)의 내 외주: 내가 의뢰인이거나 제작자인 계약을 새것부터. */
    @Query("select c from Contract c where c.client.id = :userId or c.seller.id = :userId order by c.id desc")
    List<Contract> findForParty(@Param("userId") Long userId, Pageable pageable);

    /** 결제가 끝난 계약(ContractStatus.PAID)이 있는 방인지. 있으면 채팅의 연락처를 가리지 않는다. */
    boolean existsByRoomIdAndStatusIn(Long roomId, Collection<ContractStatus> statuses);

    /** 대화 목록과 채팅 옆 칸의 계약 요약: 방마다 취소되지 않은 계약을 새것부터. */
    List<Contract> findByRoomIdInAndStatusNotOrderByIdDesc(Collection<Long> roomIds, ContractStatus status);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/OutsourcingRequestRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import java.time.LocalDateTime;
import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OutsourcingRequestRepository extends JpaRepository<OutsourcingRequest, Long> {

    List<OutsourcingRequest> findByClientIdAndStatus(Long clientId, RequestStatus status);

    /** 내 정보(U01)의 내 외주: 내가 올린 요청 50개를 새것부터. */
    List<OutsourcingRequest> findTop50ByClientIdOrderByIdDesc(Long clientId);

    /**
     * 계약 결제가 끝나면 모집 중인 요청을 MATCHED로 바꾼다(스펙 7.5). 의뢰인이 이미 마감했으면 그대로 둔다(OutsourcingRequest.markMatched와 같은 규칙).
     * 마감과 동시에 일어나도 서로 덮어쓰지 않게 조건을 건 UPDATE 한 줄로 바꾼다.
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            update OutsourcingRequest r set r.status = kr.ac.mjc.codemarket.outsourcing.model.RequestStatus.MATCHED, r.updatedAt = :now
            where r.id = :id and r.status = kr.ac.mjc.codemarket.outsourcing.model.RequestStatus.OPEN
            """)
    int markMatched(@Param("id") Long id, @Param("now") LocalDateTime now);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/ProposalRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.Proposal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProposalRepository extends JpaRepository<Proposal, Long> {

    /** 요청별 제안 수. */
    interface RequestProposals {
        Long getRequestId();

        Number getProposals();
    }

    List<Proposal> findByRequestIdOrderByIdDesc(Long requestId);

    long countByRequestId(Long requestId);

    /** 게시판과 내 외주의 "제안 N": 여러 요청의 제안 수를 한 번에 센다. 제안이 없는 요청은 결과에 없다. */
    @Query("select p.request.id as requestId, count(p) as proposals from Proposal p where p.request.id in :requestIds group by p.request.id")
    List<RequestProposals> countByRequestIds(@Param("requestIds") Collection<Long> requestIds);

    /** 내 정보(U01)의 내 외주: 내가 보낸 제안 50개를 새것부터. */
    List<Proposal> findTop50BySellerIdOrderByIdDesc(Long sellerId);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/MyOutsourcing.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.dto;

import java.util.List;

/**
 * 내 정보(U01)의 내 외주 탭. 계약(의뢰한 것과 맡은 것), 내가 올린 요청, 내가 보낸 제안을 각각 새것부터 50개까지 보인다.
 * 금액은 원이다.
 */
public record MyOutsourcing(List<ContractCard> contracts, List<RequestCard> requests, List<ProposalCard> proposals) {

    /** 탭 옆의 수. */
    public int count() {
        return contracts.size() + requests.size() + proposals.size();
    }

    /**
     * role은 "의뢰"(내가 의뢰인) 또는 "제작"(내가 제작자)이다. note는 지금 할 일이나 기다리는 일("결제 필요", "승인 대기 · D-3")이고
     * noteBadge는 그 배지 색이다. 할 일이 내 차례면 badge-warning이다. 끝난(완료·취소) 계약은 둘 다 null이다.
     */
    public record ContractCard(long id, String title, String role, String counterpart, String statusLabel, String statusBadge,
            long total, int approvedCount, int milestoneCount, int percent, String note, String noteBadge, long roomId) {
    }

    /** kind는 "공개 요청" 또는 "지정 요청"이다. budget은 "₩3,000,000 ~ ₩5,000,000"이나 "협의"다. */
    public record RequestCard(long id, String title, String kind, String statusLabel, String statusBadge, String createdDate,
            String budget, String dueDate, String platform, long proposalCount, boolean publicRequest) {
    }

    public record ProposalCard(long requestId, String requestTitle, long price, String statusLabel, String statusBadge, String date) {
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/MyOutsourcingService.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import kr.ac.mjc.codemarket.outsourcing.dto.MyOutsourcing;
import kr.ac.mjc.codemarket.outsourcing.dto.MyOutsourcing.ContractCard;
import kr.ac.mjc.codemarket.outsourcing.dto.MyOutsourcing.ProposalCard;
import kr.ac.mjc.codemarket.outsourcing.dto.MyOutsourcing.RequestCard;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingLabels;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.model.MilestoneStatus;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.ProposalStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ProposalRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ProposalRepository.RequestProposals;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 내 정보(U01)의 내 외주 탭. 계약 카드에는 지금 누가 무엇을 해야 하는지("결제 필요", "승인 대기 · D-3")를 함께 보인다. */
@Service
public class MyOutsourcingService {

    private static final int MAX = 50;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final ContractRepository contracts;
    private final OutsourcingRequestRepository requests;
    private final ProposalRepository proposals;
    private final Clock clock;

    public MyOutsourcingService(ContractRepository contracts, OutsourcingRequestRepository requests, ProposalRepository proposals,
            Clock clock) {
        this.contracts = contracts;
        this.requests = requests;
        this.proposals = proposals;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public MyOutsourcing mine(long userId) {
        LocalDateTime now = LocalDateTime.now(clock);
        List<ContractCard> contractCards = contracts.findForParty(userId, PageRequest.of(0, MAX)).stream()
                .map(contract -> card(contract, contract.getClient().getId() == userId, now))
                .toList();

        List<OutsourcingRequest> mine = requests.findTop50ByClientIdOrderByIdDesc(userId);
        Map<Long, Long> counts = new HashMap<>();
        if (!mine.isEmpty()) {
            for (RequestProposals row : proposals.countByRequestIds(mine.stream().map(OutsourcingRequest::getId).toList())) {
                counts.put(row.getRequestId(), row.getProposals().longValue());
            }
        }
        List<RequestCard> requestCards = mine.stream()
                .map(r -> new RequestCard(r.getId(), r.getTitle(), r.isPublicRequest() ? "공개 요청" : "지정 요청",
                        OutsourcingLabels.requestStatus(r.getStatus()), OutsourcingLabels.requestBadge(r.getStatus()),
                        r.getCreatedAt().format(DATE), OutsourcingLabels.budget(r.getBudgetMin(), r.getBudgetMax()),
                        r.getDueDate() == null ? null : r.getDueDate().format(DATE), r.getPlatform().getLabel(),
                        counts.getOrDefault(r.getId(), 0L), r.isPublicRequest()))
                .toList();

        List<ProposalCard> proposalCards = proposals.findTop50BySellerIdOrderByIdDesc(userId).stream()
                .map(p -> new ProposalCard(p.getRequest().getId(), p.getRequest().getTitle(), p.getPrice(),
                        p.getStatus() == ProposalStatus.SELECTED ? "선택됨" : "검토 중",
                        p.getStatus() == ProposalStatus.SELECTED ? "badge-success" : "badge-gray", p.getCreatedAt().format(DATE)))
                .toList();
        return new MyOutsourcing(contractCards, requestCards, proposalCards);
    }

    private static ContractCard card(Contract contract, boolean client, LocalDateTime now) {
        List<Milestone> milestones = contract.getMilestones();
        int approved = (int) milestones.stream().filter(m -> m.getStatus() == MilestoneStatus.APPROVED).count();
        long paidOut = contract.paidOutAmount();
        String[] note = note(contract, client, now);
        return new ContractCard(contract.getId(), contract.getTitle(), client ? "의뢰" : "제작",
                (client ? contract.getSeller() : contract.getClient()).getNickname(),
                OutsourcingLabels.contractStatus(contract.getStatus()), OutsourcingLabels.contractBadge(contract.getStatus()),
                contract.getTotal(), approved, milestones.size(), contract.getTotal() == 0 ? 0 : (int) (paidOut * 100 / contract.getTotal()),
                note[0], note[1], contract.getRoom().getId());
    }

    /** {문구, 배지}. 내 차례면 badge-warning이다. 끝난 계약은 상태 배지로 충분하므로 {null, null}이다. */
    private static String[] note(Contract contract, boolean client, LocalDateTime now) {
        return switch (contract.getStatus()) {
            case DRAFT -> (client ? contract.getClientAgreedAt() : contract.getSellerAgreedAt()) == null
                    ? new String[] {"계약서 동의 필요", "badge-warning"} : new String[] {"상대 동의 대기", "badge-gray"};
            case PENDING_PAYMENT -> client ? new String[] {"결제 필요", "badge-warning"} : new String[] {"결제 대기", "badge-gray"};
            case IN_PROGRESS -> inProgress(contract, client, now);
            case COMPLETED, CANCELLED -> new String[] {null, null};
        };
    }

    private static String[] inProgress(Contract contract, boolean client, LocalDateTime now) {
        Optional<Milestone> delivered = first(contract, MilestoneStatus.DELIVERED);
        if (delivered.isPresent()) {
            if (!client) {
                return new String[] {"의뢰인 확인 중", "badge-gray"};
            }
            LocalDateTime deadline = delivered.get().getDeliveredAt().plus(ContractService.AUTO_APPROVE_AFTER);
            long hours = Math.max(0, Duration.between(now, deadline).toHours());
            return new String[] {"승인 대기 · D-" + (hours + 23) / 24, "badge-warning"};
        }
        Optional<Milestone> revision = first(contract, MilestoneStatus.REVISION_REQUESTED);
        if (revision.isPresent()) {
            return client ? new String[] {"수정 중", "badge-gray"} : new String[] {"수정 요청됨", "badge-danger"};
        }
        return first(contract, MilestoneStatus.IN_PROGRESS)
                .map(m -> new String[] {m.getSeq() + "단계 진행 중", "badge-primary"})
                .orElse(new String[] {"진행 중", "badge-primary"});
    }

    private static Optional<Milestone> first(Contract contract, MilestoneStatus status) {
        return contract.getMilestones().stream().filter(m -> m.getStatus() == status).findFirst();
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/user/controller/MyPageController.java`**

```java
package kr.ac.mjc.codemarket.user.controller;

import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.issue.service.IssueQueryService;
import kr.ac.mjc.codemarket.order.service.MyPurchaseService;
import kr.ac.mjc.codemarket.outsourcing.service.MyOutsourcingService;
import kr.ac.mjc.codemarket.user.service.MyPageQueryService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** 내 정보(U01). 탭마다 주소(#purchases, #outsourcing, #issues, #settings)가 있어 알림에서 바로 연다. */
@Controller
public class MyPageController {

    private final MyPageQueryService myPage;
    private final MyPurchaseService purchases;
    private final IssueQueryService issues;
    private final MyOutsourcingService outsourcing;

    public MyPageController(MyPageQueryService myPage, MyPurchaseService purchases, IssueQueryService issues,
            MyOutsourcingService outsourcing) {
        this.myPage = myPage;
        this.purchases = purchases;
        this.issues = issues;
        this.outsourcing = outsourcing;
    }

    @GetMapping("/me")
    public String me(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        model.addAttribute("me", myPage.profile(principal.getId()));
        model.addAttribute("purchases", purchases.purchases(principal.getId()));
        model.addAttribute("myIssues", issues.mine(principal.getId()));
        model.addAttribute("outsourcing", outsourcing.mine(principal.getId()));
        return "user/mypage";
    }
}
```

화면.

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

**`codemarket/src/main/resources/templates/notification/list.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head('알림', '/css/notifications.css')}"></head>
<body>
<header th:replace="~{layout/fragments :: gnb('home')}"></header>

<main class="container page notification-page">
  <div class="row-between wrap mb-16">
    <div>
      <h1 class="page-title">알림</h1>
      <p class="page-desc notification-desc">주문, 외주, 이슈 소식을 모아 봅니다. 최근 50개까지 보입니다.</p>
    </div>
    <button th:if="${unread > 0}" type="button" class="btn btn-outline btn-sm" data-read-all>모두 읽음</button>
  </div>

  <div class="card" th:if="${!#lists.isEmpty(items)}">
    <a th:each="n : ${items}" th:href="@{${n.link}}" class="list-item notification-item" th:classappend="${n.unread} ? 'is-unread'"
       th:data-notification-id="${n.id}">
      <span class="notification-icon" aria-hidden="true" th:text="${n.icon}">📦</span>
      <div class="notification-body">
        <div th:text="${n.message}">이서연님이 '화면 개발' 단계를 납품했습니다.</div>
        <div class="xs subtle mt-8" th:text="${n.time}">방금 전</div>
      </div>
      <span th:if="${n.unread}" class="notification-dot" role="img" aria-label="안 읽음"></span>
    </a>
  </div>
  <div class="card card-pad notification-empty" th:if="${#lists.isEmpty(items)}">
    <p class="bold mb-8">아직 알림이 없습니다.</p>
    <p class="small muted">주문, 외주 요청, 견적, 납품, 이슈 소식이 생기면 여기에 모입니다.</p>
  </div>
</main>

<footer th:replace="~{layout/fragments :: footer}"></footer>
<script th:src="@{/js/notifications.js}"></script>
</body>
</html>
```

**`codemarket/src/main/resources/static/js/notifications.js`**

```javascript
/* 알림 목록(🔔). 누르면 읽은 것으로 남기고 알림의 화면으로 옮겨 간다. "모두 읽음"은 목록을 다시 불러온다. */
document.addEventListener("DOMContentLoaded", () => {
  document.querySelectorAll("[data-notification-id]").forEach((item) => {
    item.addEventListener("click", (e) => {
      if (e.ctrlKey || e.metaKey || e.shiftKey || e.button !== 0) return;
      e.preventDefault();
      api.busy(null, async () => {
        const opened = await api.post(`/api/notifications/${item.dataset.notificationId}/read`);
        // 알림 주소는 서버가 만든 사이트 안 주소다. 혹시 모를 바깥 주소는 따라가지 않는다.
        location.href = /^\/(?!\/)/.test(opened.link) ? opened.link : "/";
      });
    });
  });

  document.querySelector("[data-read-all]")?.addEventListener("click", (e) => api.busy(e.currentTarget, async () => {
    await api.post("/api/notifications/read-all");
    location.reload();
    await new Promise(() => {});
  }));
});
```

**`codemarket/src/main/resources/static/css/notifications.css`**

```css
/* 알림 목록(🔔). 시안에는 상단 메뉴의 펼침 목록만 있어, 같은 모양의 줄을 한 화면으로 옮겼다. */
.notification-page { max-width: 760px; }
.notification-desc { margin-bottom: 0; }
.notification-item { align-items: center; color: inherit; }
.notification-item.is-unread { background: var(--primary-50); }
.notification-icon { font-size: 20px; width: 28px; text-align: center; flex-shrink: 0; }
.notification-body { flex: 1; min-width: 0; overflow-wrap: anywhere; }
.notification-dot { width: 8px; height: 8px; border-radius: 999px; background: var(--danger); flex-shrink: 0; }
.notification-empty { text-align: center; }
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

**`codemarket/src/main/resources/static/css/mypage.css`**

```css
/* 내 정보(U01). 내 외주 탭의 카드와 목록. 긴 요청 제목이 좁은 화면에서 넘치지 않게 한다. */
.my-out-head { font-size: 16px; font-weight: 700; margin: 24px 0 12px; }
.my-out-body { flex: 1; min-width: 0; }
.my-out-title { min-width: 0; overflow-wrap: anywhere; }
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*NotificationPageTest' --tests '*IssuePrivacyNoticeTest' --tests '*MyOutsourcingTabTest'`

Expected: `BUILD SUCCESSFUL`, 7개 통과

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 616개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 알림 목록과 상단 안 읽은 표시, 내 외주 탭, 이슈 공개 여부 알림 추가"
```

---

### Task 8: 외주 게시판(O02), 공개 요청 상세, 제안

공개 요청을 올리고 판매자가 제안하고 의뢰인이 골라 대화를 시작한다(스펙 7.5 요청). 범위를 줄이면 이 Task를 건너뛴다(위 "범위를 줄일 때").

- `/outsourcing`(공개): 공개 요청만(지정 요청은 보이지 않는다). 조건은 플랫폼(여럿), 예산 범위(최대 예산 기준: 100만원 미만, 100 ~ 500만원, 500만원 초과), "마감된 요청도 보기", 정렬은 최신·예산 높은 순·마감 임박(마감일 없는 요청은 뒤). 20개씩, 줄마다 요약, 플랫폼, 예산, 마감, 제안 수, 올린 지. 좁은 화면에서는 목록이 조건보다 먼저다.
- `/outsourcing/{id}`(공개 요청은 누구나, 지정 요청은 의뢰인과 그 제작자만, 아니면 404): 요청 본문, 예산, 마감, AI 견적 링크(의뢰인에게만). 의뢰인에게는 받은 제안(판매자, 금액, 메시지, "선택"·"대화 열기") 과 "요청 마감", 판매자에게는 제안 창 또는 보낸 제안, 그 밖에는 제안 수만.
- `POST /api/outsourcing/requests/{id}/proposals {price, message}`: 외주 받기를 켠 활동 중인 판매자, 모집 중인 공개 요청, 본인 요청이 아님, 요청마다 하나(409). 메시지는 가려서 저장. 의뢰인에게 `PROPOSAL_RECEIVED`.
- `POST /api/proposals/{id}/select`(의뢰인): 요청 행을 잠그고 그 제작자와의 방을 만들거나(이미 고른 제안이면 같은 방) 연다. 제안은 `SELECTED`, 시스템 메시지, 판매자에게 `PROPOSAL_SELECTED`. 마감된 요청과 탈퇴한 판매자의 제안은 409.
- `POST /api/outsourcing/requests/{id}/close`(의뢰인): 언제든 `CLOSED`.

**Files:**
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/OutsourcingRequestRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/ProposalRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/ChatRoomRepository.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/BoardQuery.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/BoardPage.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/RequestDetail.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/ProposalRequests.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/BoardQueryService.java`
- Create: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/RequestBoardService.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/OutsourcingPageController.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/OutsourcingApiController.java`
- Create: `codemarket/src/main/resources/templates/outsourcing/board.html`
- Create: `codemarket/src/main/resources/templates/outsourcing/request.html`
- Create: `codemarket/src/main/resources/static/js/request-detail.js`
- Modify: `codemarket/src/main/resources/static/css/outsourcing.css`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/OutsourcingBoardTest.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/ProposalFlowTest.java`

**Interfaces:**
- Consumes: Task 1의 `ContactMasker`; Task 2의 `OutsourcingRequestService.create`, `OutsourcingTargets.activeSeller`, `ChatLog`, `ChatRequests.RoomOpened`; Task 3의 `OutsourcingLabels`; Task 7의 `ProposalRepository.countByRequestIds`
- Produces: `OutsourcingRequestRepository.findWithLockById(Long)`, `searchBoard(boolean openOnly, Collection<Platform>, Long minBudget, Long maxBudget, Pageable) → Page<OutsourcingRequest>`, `countByTargetSellerIsNullAndStatus(RequestStatus) → long`
- Produces: `ProposalRepository.existsByRequestIdAndSellerId(Long, Long)`, `findByRequestIdAndSellerId(Long, Long)`, `findRequestIdById(Long) → Optional<Long>`; `ChatRoomRepository.findByRequestIdOrderByIdAsc(Long)`, `findFirstByRequestIdAndSellerIdOrderByIdAsc(Long, Long)`
- Produces: `BoardQuery(List<Platform> platforms, Budget budget, boolean openOnly, SortOption sort, int page)`, `BoardQuery.from(List<String> platform, String budget, String status, String sort, String page)`, `PAGE_SIZE`(20), `url(int)`; `BoardPage(...)`와 `Row`, `PageLink`; `RequestDetail(...)`와 `ProposalRow`
- Produces: `ProposalRequests.ProposalRequest(Long price, String message)`, `ProposalRequests.ProposalSent(long id)`
- Produces: `BoardQueryService.board(BoardQuery) → BoardPage`, `detail(long requestId, Long viewerId) → RequestDetail`(404); `RequestBoardService.propose(long requestId, long sellerId, ProposalRequest) → ProposalSent`, `select(long proposalId, long clientId) → RoomOpened`, `close(long requestId, long clientId)`
- Produces: `GET /outsourcing`, `GET /outsourcing/{id}`(모델 이름 `detail`), `POST /api/outsourcing/requests/{id}/proposals`, `POST /api/proposals/{id}/select`, `POST /api/outsourcing/requests/{id}/close`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/OutsourcingBoardTest.java`**

```java
package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.CreateRequest;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.model.Proposal;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ProposalRepository;
import kr.ac.mjc.codemarket.outsourcing.service.OutsourcingRequestService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

/** 외주 게시판(O02)과 요청 상세: 공개 요청만, 조건과 정렬, 쪽 나누기. 제안 내용은 의뢰인과 그 제작자만, 나머지는 수만(스펙 7.5). */
class OutsourcingBoardTest extends IntegrationTestBase {

    @Autowired
    private OutsourcingRequestService requestService;
    @Autowired
    private OutsourcingRequestRepository requests;
    @Autowired
    private ProposalRepository proposals;
    @Autowired
    private TransactionTemplate tx;

    private User client;
    private User seller;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "박지훈");
    }

    private long request(String title, Platform platform, Long min, Long max, LocalDate due, Long target) {
        return requestService.create(client.getId(), new CreateRequest(title, title + " 요구사항입니다.", platform, min, max, due, target, null),
                List.of()).id();
    }

    private void propose(long requestId, User by, long price, String message) {
        tx.executeWithoutResult(status -> proposals.save(new Proposal(requests.findById(requestId).orElseThrow(), by, price, message)));
    }

    private String page(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void theBoardListsOpenPublicRequestsNewestFirstWithProposalCounts() throws Exception {
        long older = request("엑셀 자동화", Platform.PC, 800_000L, 1_500_000L, LocalDate.of(2026, 11, 18), null);
        clock.advance(Duration.ofHours(2));
        long newer = request("학원 출결 웹앱", Platform.WEB, 2_000_000L, 3_500_000L, null, null);
        request("지정 요청", Platform.WEB, null, null, null, seller.getId());
        long closed = request("이미 끝난 외주", Platform.WEB, null, null, null, null);
        tx.executeWithoutResult(status -> requests.findById(closed).orElseThrow().close());
        propose(older, seller, 1_200_000, "비슷한 경험이 있습니다.");

        String html = page(get("/outsourcing"));

        assertThat(html).contains("모집 중 <b>2</b>건", "이 조건 <b>2</b>건", "href=\"/outsourcing/" + newer + "\"", "엑셀 자동화 요구사항입니다.",
                        "💰 ₩800,000 ~ ₩1,500,000", "· 🙋 제안 1", "· 🙋 제안 0", "마감 임박", "· 📅 D-2", "2시간 전", "방금 전", "/css/outsourcing.css",
                        "href=\"/outsourcing/new\"")
                .doesNotContain("지정 요청</div>", "이미 끝난 외주", "비슷한 경험이 있습니다.");
        assertThat(html.indexOf("학원 출결 웹앱")).isLessThan(html.indexOf("엑셀 자동화"));
    }

    @Test
    void filtersAndSortingNarrowTheBoard() throws Exception {
        request("작은 웹", Platform.WEB, 300_000L, 900_000L, LocalDate.of(2026, 12, 31), null);
        request("중간 앱", Platform.MOBILE, 2_000_000L, 4_000_000L, LocalDate.of(2026, 12, 1), null);
        request("큰 웹", Platform.WEB, 5_000_000L, 9_000_000L, null, null);
        long closed = request("마감된 웹", Platform.WEB, 1_000_000L, 2_000_000L, null, null);
        tx.executeWithoutResult(status -> requests.findById(closed).orElseThrow().close());

        assertThat(page(get("/outsourcing").param("platform", "WEB"))).contains("작은 웹", "큰 웹").doesNotContain("중간 앱", "마감된 웹");
        assertThat(page(get("/outsourcing").param("budget", "under1m"))).contains("작은 웹").doesNotContain("중간 앱", "큰 웹");
        assertThat(page(get("/outsourcing").param("budget", "1m-5m"))).contains("중간 앱").doesNotContain("작은 웹", "큰 웹");
        assertThat(page(get("/outsourcing").param("status", "all").param("platform", "WEB"))).contains("마감된 웹", "작은 웹");

        String byBudget = page(get("/outsourcing").param("sort", "budget"));
        assertThat(byBudget.indexOf("큰 웹")).isLessThan(byBudget.indexOf("중간 앱"));
        assertThat(byBudget.indexOf("중간 앱")).isLessThan(byBudget.indexOf("작은 웹"));
        String byDue = page(get("/outsourcing").param("sort", "due"));
        assertThat(byDue.indexOf("중간 앱")).isLessThan(byDue.indexOf("작은 웹"));
        assertThat(byDue.indexOf("작은 웹")).isLessThan(byDue.indexOf("큰 웹"));
    }

    @Test
    void theBoardIsSplitIntoPagesOfTwenty() throws Exception {
        for (int i = 1; i <= 21; i++) {
            request("요청 " + String.format("%02d", i), Platform.WEB, null, null, null, null);
        }

        String first = page(get("/outsourcing"));
        String second = page(get("/outsourcing").param("page", "2"));

        assertThat(first).contains("요청 21", "요청 02", "href=\"/outsourcing?page=2\"").doesNotContain("요청 01<");
        assertThat(second).contains("요청 01").doesNotContain("요청 02<");
    }

    @Test
    void proposalsAreShownOnlyToTheClientAndToTheSellerWhoSentThem() throws Exception {
        long id = request("헬스장 출석 앱", Platform.MOBILE, 4_000_000L, 6_000_000L, null, null);
        User other = testUsers.createSeller("other@example.com", "정하은");
        propose(id, seller, 4_500_000, "8주 안에 끝낼 수 있습니다.");
        propose(id, other, 5_000_000, "운영 경험이 많습니다.");

        assertThat(page(get("/outsourcing/" + id).with(user(testUsers.principal(client)))))
                .contains("받은 제안 2", "8주 안에 끝낼 수 있습니다.", "운영 경험이 많습니다.", "data-select-proposal", "data-close-request",
                        "₩4,500,000", "/js/request-detail.js");
        assertThat(page(get("/outsourcing/" + id).with(user(testUsers.principal(seller)))))
                .contains("내 제안", "8주 안에 끝낼 수 있습니다.", "검토 중", "제안 2건")
                .doesNotContain("운영 경험이 많습니다.", "data-select-proposal", "id=\"proposal-form\"");
        assertThat(page(get("/outsourcing/" + id).with(user(testUsers.principal(testUsers.createSeller("third@example.com", "최도윤"))))))
                .contains("id=\"proposal-form\"", "제안 2건").doesNotContain("8주 안에", "운영 경험");
        assertThat(page(get("/outsourcing/" + id))).contains("헬스장 출석 앱 요구사항입니다.", "제안 2건", "로그인하고 제안하기")
                .doesNotContain("8주 안에", "운영 경험", "data-close-request");
        assertThat(page(get("/outsourcing/" + id).with(user(testUsers.principal(testUsers.create("plain@example.com", "회원"))))))
                .contains("판매자로 등록하면 제안할 수 있어요.");
    }

    @Test
    void aDesignatedRequestIsVisibleToItsPartiesOnly() throws Exception {
        long id = request("지정 외주", Platform.WEB, null, null, null, seller.getId());

        assertThat(page(get("/outsourcing/" + id).with(user(testUsers.principal(seller))))).contains("지정 외주 요구사항입니다.", "지정 요청", "💬 채팅");
        assertThat(page(get("/outsourcing/" + id).with(user(testUsers.principal(client))))).contains("받는 제작자 박지훈", "data-close-request");
        mvc.perform(get("/outsourcing/" + id).with(user(testUsers.principal(testUsers.create("outsider@example.com", "윤서준")))))
                .andExpect(status().isNotFound());
        mvc.perform(get("/outsourcing/" + id)).andExpect(status().isNotFound());
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/ProposalFlowTest.java`**

```java
package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.CreateRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.model.ProposalStatus;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ProposalRepository;
import kr.ac.mjc.codemarket.outsourcing.service.OutsourcingRequestService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.Races;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.service.WithdrawalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/** 공개 요청의 제안(스펙 7.5): 판매자는 요청마다 하나, 의뢰인이 고르면 채팅방이 열리고 여러 제안을 고를 수 있다. 의뢰인은 언제든 마감한다. */
class ProposalFlowTest extends IntegrationTestBase {

    @Autowired
    private OutsourcingRequestService requestService;
    @Autowired
    private OutsourcingRequestRepository requests;
    @Autowired
    private ProposalRepository proposals;
    @Autowired
    private ChatRoomRepository rooms;
    @Autowired
    private SellerProfileRepository sellers;
    @Autowired
    private WithdrawalService withdrawals;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private JdbcTemplate jdbc;

    private User client;
    private User seller;
    private long requestId;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        requestId = requestService.create(client.getId(), new CreateRequest("헬스장 출석 앱", "QR로 출석합니다.", Platform.MOBILE, 4_000_000L,
                6_000_000L, null, null, null), List.of()).id();
    }

    private ResultActions propose(User as, long id, Long price, String message) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("price", price);
        body.put("message", message);
        return mvc.perform(post("/api/outsourcing/requests/" + id + "/proposals").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private long proposed(User as) throws Exception {
        return id(propose(as, requestId, 4_500_000L, "8주 안에 끝낼 수 있습니다.").andExpect(status().isOk()), "$.data.id");
    }

    private ResultActions select(User as, long proposalId) throws Exception {
        return mvc.perform(post("/api/proposals/" + proposalId + "/select").with(user(testUsers.principal(as))).with(csrf()));
    }

    private ResultActions close(User as, long id) throws Exception {
        return mvc.perform(post("/api/outsourcing/requests/" + id + "/close").with(user(testUsers.principal(as))).with(csrf()));
    }

    private static long id(ResultActions result, String path) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), path)).longValue();
    }

    @Test
    void aSellerProposesOnceAndTheClientIsNotified() throws Exception {
        long proposalId = id(propose(seller, requestId, 4_500_000L, "연락은 010-1234-5678로 주세요").andExpect(status().isOk()), "$.data.id");

        assertThat(proposals.findById(proposalId).orElseThrow().getMessage()).isEqualTo("연락은 ***로 주세요");
        propose(seller, requestId, 4_000_000L, "다시 제안").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이미 이 요청에 제안했습니다."));
        assertThat(jdbc.queryForList("select concat(user_id, ' ', message, ' ', link) from notification where type = 'PROPOSAL_RECEIVED'",
                String.class)).containsExactly(client.getId() + " '헬스장 출석 앱' 요청에 새 제안이 왔습니다. (박지훈님, ₩4,500,000) /outsourcing/" + requestId);
    }

    @Test
    void onlySellersTakingOutsourcingProposeToOpenPublicRequests() throws Exception {
        User off = testUsers.createSeller("off@example.com", "쉬는 판매자");
        tx.executeWithoutResult(status -> sellers.findByUserId(off.getId()).ifPresent(SellerProfile::stopOutsourcing));
        long designated = requestService.create(client.getId(), new CreateRequest("지정", "내용", Platform.WEB, null, null, null,
                seller.getId(), null), List.of()).id();

        propose(testUsers.create("plain@example.com", "회원"), requestId, 1_000_000L, "제안").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("판매자만 제안할 수 있습니다. 내 정보의 설정에서 판매자로 등록해 주세요."));
        propose(off, requestId, 1_000_000L, "제안").andExpect(status().isForbidden());
        propose(testUsers.createSeller("other@example.com", "정하은"), designated, 1_000_000L, "제안").andExpect(status().isNotFound());
        propose(seller, designated, 1_000_000L, "제안").andExpect(status().isConflict());
        propose(seller, requestId, 500L, "제안").andExpect(status().isBadRequest());
        propose(seller, requestId, 1_000_000L, " ").andExpect(status().isBadRequest());
        mvc.perform(post("/api/outsourcing/requests/" + requestId + "/proposals").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("price", 1_000_000, "message", "제안")))).andExpect(status().isUnauthorized());
        assertThat(proposals.count()).isZero();

        User sellerClient = testUsers.createSeller("seller-client@example.com", "판매자 의뢰인");
        long own = requestService.create(sellerClient.getId(), new CreateRequest("내 요청", "내용", Platform.WEB, null, null, null, null,
                null), List.of()).id();
        propose(sellerClient, own, 1_000_000L, "셀프 제안").andExpect(status().isForbidden());
    }

    @Test
    void choosingAProposalOpensAChatAndTheSameChoiceReturnsTheSameRoom() throws Exception {
        long first = proposed(seller);
        User other = testUsers.createSeller("other@example.com", "정하은");
        long second = proposed(other);

        long roomId = id(select(client, first).andExpect(status().isOk()), "$.data.roomId");
        select(client, first).andExpect(status().isOk()).andExpect(jsonPath("$.data.roomId").value(roomId))
                .andExpect(jsonPath("$.data.url").value("/chat/" + roomId));
        long otherRoom = id(select(client, second).andExpect(status().isOk()), "$.data.roomId");

        assertThat(otherRoom).isNotEqualTo(roomId);
        assertThat(proposals.findById(first).orElseThrow().getStatus()).isEqualTo(ProposalStatus.SELECTED);
        tx.executeWithoutResult(status -> {
            var room = rooms.findById(roomId).orElseThrow();
            assertThat(room.getClient().getId()).isEqualTo(client.getId());
            assertThat(room.getSeller().getId()).isEqualTo(seller.getId());
            assertThat(room.getRequest().getId()).isEqualTo(requestId);
        });
        assertThat(jdbc.queryForList("select body from message where room_id = ?", String.class, roomId))
                .containsExactly("김민준님이 '헬스장 출석 앱' 요청에서 박지훈님의 제안(₩4,500,000)을 골랐습니다.");
        assertThat(jdbc.queryForList("select concat(user_id, ' ', message, ' ', link) from notification where type = 'PROPOSAL_SELECTED' order by id",
                String.class)).startsWith(seller.getId() + " 김민준님이 '헬스장 출석 앱' 요청에서 제안을 골랐습니다. 채팅에서 견적을 보내 주세요. /chat/" + roomId);
        assertThat(requests.findById(requestId).orElseThrow().getStatus()).isEqualTo(RequestStatus.OPEN);
    }

    @Test
    void onlyTheClientChoosesAndNotFromAWithdrawnSellerOrAClosedRequest() throws Exception {
        long first = proposed(seller);
        User leaving = testUsers.createSeller("leaving@example.com", "떠난 판매자");
        long fromLeaving = proposed(leaving);
        withdrawals.withdraw(leaving.getId(), TestUsers.PASSWORD);

        select(seller, first).andExpect(status().isForbidden()).andExpect(jsonPath("$.message").value("의뢰인만 제안을 고를 수 있습니다."));
        select(testUsers.create("outsider@example.com", "윤서준"), first).andExpect(status().isNotFound());
        select(client, fromLeaving).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("탈퇴한 회원의 제안은 고를 수 없습니다."));
        close(client, requestId).andExpect(status().isOk());
        select(client, first).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("마감된 요청입니다."));
        assertThat(rooms.count()).isZero();
    }

    @Test
    void choosingTheSameProposalAtTheSameMomentOpensOneRoom() throws Exception {
        long first = proposed(seller);

        List<Callable<Integer>> clicks = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            clicks.add(() -> select(client, first).andReturn().getResponse().getStatus());
        }

        assertThat(Races.run(clicks)).containsOnly(200);
        assertThat(rooms.count()).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from message", Long.class)).isEqualTo(1);
    }

    @Test
    void theClientClosesTheRequestAndItLeavesTheBoard() throws Exception {
        close(seller, requestId).andExpect(status().isForbidden());
        close(testUsers.create("outsider@example.com", "윤서준"), requestId).andExpect(status().isForbidden());
        close(client, requestId).andExpect(status().isOk());
        close(client, requestId).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("이미 마감된 요청입니다."));

        assertThat(requests.findById(requestId).orElseThrow().getStatus()).isEqualTo(RequestStatus.CLOSED);
        propose(seller, requestId, 4_500_000L, "늦은 제안").andExpect(status().isConflict());
        assertThat(mvc.perform(get("/outsourcing")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8))
                .doesNotContain("헬스장 출석 앱");

        long designated = requestService.create(client.getId(), new CreateRequest("지정", "내용", Platform.WEB, null, null, null,
                seller.getId(), null), List.of()).id();
        close(testUsers.create("stranger@example.com", "구경꾼"), designated).andExpect(status().isNotFound());
        close(seller, designated).andExpect(status().isForbidden());
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*OutsourcingBoardTest' --tests '*ProposalFlowTest'`

Expected: FAIL. 컴파일은 되고(두 테스트 모두 HTTP로만 부른다) 11개가 모두 실패한다. 게시판(`/outsourcing`), 요청 상세, 제안 API가 아직 없어 `Status expected:<200> but was:<404>`(9개)와 `Status expected:<403> but was:<404>`(2개)가 난다.

- [ ] **Step 3: 구현한다**

리포지토리.

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/OutsourcingRequestRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OutsourcingRequestRepository extends JpaRepository<OutsourcingRequest, Long> {

    List<OutsourcingRequest> findByClientIdAndStatus(Long clientId, RequestStatus status);

    /** 요청 행을 잠근다. 같은 요청의 제안 고르기와 마감이 줄을 서서 방이 둘 생기거나 상태를 덮어쓰지 않게 한다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<OutsourcingRequest> findWithLockById(Long id);

    /**
     * 외주 게시판(O02): 공개 요청만. openOnly면 모집 중(OPEN)만, platforms 중 하나, 최대 예산이 minBudget~maxBudget(null이면 제한 없음).
     * 정렬은 pageable로 받는다.
     */
    @Query(value = """
            select r from OutsourcingRequest r
            where r.targetSeller is null
              and (:openOnly = false or r.status = kr.ac.mjc.codemarket.outsourcing.model.RequestStatus.OPEN)
              and r.platform in :platforms
              and (:minBudget is null or r.budgetMax >= :minBudget)
              and (:maxBudget is null or r.budgetMax <= :maxBudget)
            """, countQuery = """
            select count(r) from OutsourcingRequest r
            where r.targetSeller is null
              and (:openOnly = false or r.status = kr.ac.mjc.codemarket.outsourcing.model.RequestStatus.OPEN)
              and r.platform in :platforms
              and (:minBudget is null or r.budgetMax >= :minBudget)
              and (:maxBudget is null or r.budgetMax <= :maxBudget)
            """)
    Page<OutsourcingRequest> searchBoard(@Param("openOnly") boolean openOnly, @Param("platforms") Collection<Platform> platforms,
            @Param("minBudget") Long minBudget, @Param("maxBudget") Long maxBudget, Pageable pageable);

    /** 게시판 위의 "모집 중 N건". */
    long countByTargetSellerIsNullAndStatus(RequestStatus status);

    /** 내 정보(U01)의 내 외주: 내가 올린 요청 50개를 새것부터. */
    List<OutsourcingRequest> findTop50ByClientIdOrderByIdDesc(Long clientId);

    /**
     * 계약 결제가 끝나면 모집 중인 요청을 MATCHED로 바꾼다(스펙 7.5). 의뢰인이 이미 마감했으면 그대로 둔다(OutsourcingRequest.markMatched와 같은 규칙).
     * 마감과 동시에 일어나도 서로 덮어쓰지 않게 조건을 건 UPDATE 한 줄로 바꾼다.
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            update OutsourcingRequest r set r.status = kr.ac.mjc.codemarket.outsourcing.model.RequestStatus.MATCHED, r.updatedAt = :now
            where r.id = :id and r.status = kr.ac.mjc.codemarket.outsourcing.model.RequestStatus.OPEN
            """)
    int markMatched(@Param("id") Long id, @Param("now") LocalDateTime now);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/ProposalRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.outsourcing.model.Proposal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProposalRepository extends JpaRepository<Proposal, Long> {

    /** 요청별 제안 수. */
    interface RequestProposals {
        Long getRequestId();

        Number getProposals();
    }

    List<Proposal> findByRequestIdOrderByIdDesc(Long requestId);

    long countByRequestId(Long requestId);

    boolean existsByRequestIdAndSellerId(Long requestId, Long sellerId);

    Optional<Proposal> findByRequestIdAndSellerId(Long requestId, Long sellerId);

    /** 제안의 요청 id만 읽는다. 요청 행을 잠근 뒤에 제안을 읽기 위해서다. */
    @Query("select p.request.id from Proposal p where p.id = :id")
    Optional<Long> findRequestIdById(@Param("id") Long id);

    /** 게시판과 내 외주의 "제안 N": 여러 요청의 제안 수를 한 번에 센다. 제안이 없는 요청은 결과에 없다. */
    @Query("select p.request.id as requestId, count(p) as proposals from Proposal p where p.request.id in :requestIds group by p.request.id")
    List<RequestProposals> countByRequestIds(@Param("requestIds") Collection<Long> requestIds);

    /** 내 정보(U01)의 내 외주: 내가 보낸 제안 50개를 새것부터. */
    List<Proposal> findTop50BySellerIdOrderByIdDesc(Long sellerId);
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/ChatRoomRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {

    /** 요청 없이 문의만 하는 방. 같은 의뢰인과 판매자 사이에 하나만 둔다(ChatRoomService가 회원 행을 잠그고 찾는다). */
    Optional<ChatRoom> findFirstByClientIdAndSellerIdAndRequestIsNullOrderByIdAsc(Long clientId, Long sellerId);

    /** 요청에서 열린 방. 공개 요청은 고른 제안마다, 지정 요청은 하나다. */
    List<ChatRoom> findByRequestIdOrderByIdAsc(Long requestId);

    /** 같은 의뢰인·제작자·요청이면 기존 방을 다시 쓴다(스펙 5.2). 요청 행을 잠그고 찾는다. */
    Optional<ChatRoom> findFirstByRequestIdAndSellerIdOrderByIdAsc(Long requestId, Long sellerId);

    /** 방 행을 잠근다. 같은 방의 견적 보내기, 수락, 거절이 줄을 서서 서로 덮어쓰지 않게 한다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ChatRoom> findWithLockById(Long id);

    /** 대화 목록: 내가 의뢰인이거나 판매자인 방을 최근 메시지 순으로. */
    @Query("""
            select r from ChatRoom r
            where r.client.id = :userId or r.seller.id = :userId
            order by coalesce(r.lastMessageAt, r.createdAt) desc, r.id desc
            """)
    List<ChatRoom> findForMember(@Param("userId") Long userId, Pageable pageable);

    /** 마지막 메시지 시각. 두 사람이 동시에 보내도 서로 덮어쓰지 않게 엔티티 대신 UPDATE 한 줄로 바꾼다. */
    @Modifying(flushAutomatically = true)
    @Query("update ChatRoom r set r.lastMessageAt = :now where r.id = :roomId")
    int touch(@Param("roomId") Long roomId, @Param("now") LocalDateTime now);

    /** 읽은 위치는 앞으로만 움직인다. 상대의 읽은 위치와 마지막 메시지 시각을 덮어쓰지 않게 이 칸만 바꾼다. */
    @Modifying(flushAutomatically = true)
    @Query("""
            update ChatRoom r set r.clientLastReadId = :messageId
            where r.id = :roomId and (r.clientLastReadId is null or r.clientLastReadId < :messageId)
            """)
    int markClientRead(@Param("roomId") Long roomId, @Param("messageId") Long messageId);

    @Modifying(flushAutomatically = true)
    @Query("""
            update ChatRoom r set r.sellerLastReadId = :messageId
            where r.id = :roomId and (r.sellerLastReadId is null or r.sellerLastReadId < :messageId)
            """)
    int markSellerRead(@Param("roomId") Long roomId, @Param("messageId") Long messageId);
}
```

DTO.

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/BoardQuery.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.dto;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.StringJoiner;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import org.springframework.data.domain.Sort;

/**
 * 외주 게시판(O02)의 검색 조건. 주소의 값을 너그럽게 읽어 모르는 값은 버리고, 같은 조건의 주소를 다시 만든다.
 * platforms가 비면 모든 플랫폼이다. 기본은 모집 중인 요청만(openOnly) 최신순이다.
 */
public record BoardQuery(List<Platform> platforms, Budget budget, boolean openOnly, SortOption sort, int page) {

    public static final int PAGE_SIZE = 20;
    private static final int MAX_PAGE = 1000;

    /** 예산 범위. 요청의 최대 예산으로 나눈다. 예산이 "협의"인 요청은 "전체"에서만 보인다. */
    public enum Budget {
        ALL("all", "전체", null, null),
        UNDER_1M("under1m", "100만원 미만", null, 999_999L),
        FROM_1M_TO_5M("1m-5m", "100 ~ 500만원", 1_000_000L, 5_000_000L),
        OVER_5M("over5m", "500만원 초과", 5_000_001L, null);

        private final String param;
        private final String label;
        private final Long min;
        private final Long max;

        Budget(String param, String label, Long min, Long max) {
            this.param = param;
            this.label = label;
            this.min = min;
            this.max = max;
        }

        public String getParam() {
            return param;
        }

        public String getLabel() {
            return label;
        }

        public Long getMin() {
            return min;
        }

        public Long getMax() {
            return max;
        }

        static Budget from(String param) {
            return Arrays.stream(values()).filter(b -> b.param.equals(param)).findFirst().orElse(ALL);
        }
    }

    /** 마감 임박순은 마감일이 없는 요청을 뒤로 보낸다. */
    public enum SortOption {
        LATEST("latest", "최신순", Sort.by(Sort.Order.desc("id"))),
        BUDGET("budget", "예산 높은순", Sort.by(Sort.Order.desc("budgetMax"), Sort.Order.desc("id"))),
        DUE("due", "마감 임박순", Sort.by(Sort.Order.asc("dueDate").nullsLast(), Sort.Order.desc("id")));

        private final String param;
        private final String label;
        private final Sort sort;

        SortOption(String param, String label, Sort sort) {
            this.param = param;
            this.label = label;
            this.sort = sort;
        }

        public String getParam() {
            return param;
        }

        public String getLabel() {
            return label;
        }

        public Sort getSort() {
            return sort;
        }

        static SortOption from(String param) {
            return Arrays.stream(values()).filter(s -> s.param.equals(param)).findFirst().orElse(LATEST);
        }
    }

    public static BoardQuery from(List<String> platform, String budget, String status, String sort, String page) {
        List<Platform> platforms = new ArrayList<>();
        if (platform != null) {
            for (String value : platform) {
                Arrays.stream(Platform.values()).filter(p -> p.name().equals(value) && !platforms.contains(p)).forEach(platforms::add);
            }
        }
        int number = 1;
        try {
            number = page == null ? 1 : Math.clamp(Integer.parseInt(page.strip()), 1, MAX_PAGE);
        } catch (NumberFormatException e) {
            number = 1;
        }
        return new BoardQuery(List.copyOf(platforms), Budget.from(budget), !"all".equals(status), SortOption.from(sort), number);
    }

    /** 검색에 넘길 플랫폼. 고르지 않았으면 모두다(빈 IN 목록을 만들지 않는다). */
    public List<Platform> searchPlatforms() {
        return platforms.isEmpty() ? List.of(Platform.values()) : platforms;
    }

    public boolean selected(Platform platform) {
        return platforms.contains(platform);
    }

    /** 같은 조건에서 page만 바꾼 주소. */
    public String url(int pageNumber) {
        StringJoiner query = new StringJoiner("&");
        platforms.forEach(p -> query.add("platform=" + p.name()));
        if (budget != Budget.ALL) {
            query.add("budget=" + budget.param);
        }
        if (!openOnly) {
            query.add("status=all");
        }
        if (sort != SortOption.LATEST) {
            query.add("sort=" + sort.param);
        }
        if (pageNumber > 1) {
            query.add("page=" + pageNumber);
        }
        return query.length() == 0 ? "/outsourcing" : "/outsourcing?" + query;
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/BoardPage.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.dto;

import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;

/**
 * 외주 게시판(O02). rows는 공개 요청만이다(지정 요청은 당사자끼리의 일이라 보이지 않는다). openCount는 모집 중인 공개 요청 수다.
 * 제안 내용은 보이지 않고 수만 보인다(스펙 7.5).
 */
public record BoardPage(BoardQuery query, List<Row> rows, long total, long openCount, List<Platform> platforms,
        List<BoardQuery.Budget> budgets, List<BoardQuery.SortOption> sorts, List<PageLink> pages, String previousUrl, String nextUrl) {

    /**
     * excerpt는 요구사항의 앞부분(120자)이다. due는 "2026.12.31 마감"이나 "D-2"이고 없으면 null이다. ago는 "2시간 전"처럼 보인다.
     * ai는 AI 견적이 붙은 요청인지다.
     */
    public record Row(long id, String title, String excerpt, String platform, String budget, String due, long proposals, String ago,
            String statusLabel, String statusBadge, boolean ai, boolean open) {
    }

    public record PageLink(int number, String url, boolean active) {
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/RequestDetail.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.dto;

import java.util.List;

/**
 * 요청 상세(공개 요청 상세, /outsourcing/{id}). 요청 내용은 누구나 보지만(지정 요청은 당사자만), 제안 내용은 의뢰인과 그 제안을 한 판매자만 본다.
 * 그 밖의 방문자에게는 수(proposalCount)만 보인다(스펙 7.5).
 * <ul>
 *   <li>client: 보는 사람이 의뢰인이다. proposals에 모든 제안이 있다.</li>
 *   <li>ownProposal: 보는 사람이 이 요청에 제안한 판매자면 그 제안이다.</li>
 *   <li>proposeState: 제안 칸에 무엇을 보일지. FORM(제안 작성), LOGIN(로그인 필요), NOT_SELLER(판매자 등록 필요),
 *   OUTSOURCING_OFF(외주 받기 꺼짐), CLOSED(모집이 끝남), NONE(의뢰인이거나 이미 제안함, 지정 요청).</li>
 * </ul>
 * roomId는 지정 요청에서 당사자가 볼 때 그 채팅방이다. aiRange는 AI 견적이 붙었을 때의 예상 금액 범위다.
 */
public record RequestDetail(long id, String title, String body, String platform, String budget, String dueDate, String statusLabel,
        String statusBadge, String createdDate, boolean publicRequest, String clientName, String targetSellerName, String aiRange,
        long proposalCount, boolean client, boolean canClose, Long roomId, String proposeState, ProposalRow ownProposal,
        List<ProposalRow> proposals) {

    /** canSelect는 의뢰인이 아직 고르지 않은 제안이고 고를 수 있는 상태인지다. roomId는 고른 뒤 열린 채팅방이다. */
    public record ProposalRow(long id, long sellerId, String sellerName, String initial, boolean sellerActive, long price, String message,
            String date, boolean selected, boolean canSelect, Long roomId) {
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/dto/ProposalRequests.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 공개 요청의 제안 API(스펙 7.5). 감싼 타입과 @NotNull을 쓴다. */
public final class ProposalRequests {

    private ProposalRequests() {
    }

    public record ProposalRequest(
            @NotNull(message = "제안 금액을 입력해 주세요.") @Min(value = 1000, message = "제안 금액은 1,000원 이상이어야 합니다.")
            @Max(value = 1_000_000_000, message = "제안 금액은 10억 원까지 입력할 수 있습니다.") Long price,
            @NotBlank(message = "메시지를 입력해 주세요.") @Size(max = 2000, message = "메시지는 2,000자까지 쓸 수 있습니다.") String message) {
        public ProposalRequest {
            message = message == null ? null : message.strip();
        }
    }

    public record ProposalSent(long id) {
    }
}
```

서비스와 컨트롤러.

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/BoardQueryService.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.IntStream;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.outsourcing.dto.BoardPage;
import kr.ac.mjc.codemarket.outsourcing.dto.BoardQuery;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingLabels;
import kr.ac.mjc.codemarket.outsourcing.dto.RequestDetail;
import kr.ac.mjc.codemarket.outsourcing.dto.RequestDetail.ProposalRow;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.model.Proposal;
import kr.ac.mjc.codemarket.outsourcing.model.ProposalStatus;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ProposalRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ProposalRepository.RequestProposals;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 외주 게시판(O02)과 요청 상세. 게시판에는 공개 요청만 보인다. 요청 상세는 공개 요청이면 누구나, 지정 요청이면 의뢰인과 그 제작자만 본다(아니면 404).
 * 제안 내용은 의뢰인과 그 제안을 한 판매자만 보고, 다른 사람에게는 수만 보인다(스펙 7.5).
 */
@Service
public class BoardQueryService {

    private static final int EXCERPT = 120;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy.MM.dd");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN);

    private final OutsourcingRequestRepository requests;
    private final ProposalRepository proposals;
    private final ChatRoomRepository rooms;
    private final SellerProfileRepository sellers;
    private final Clock clock;

    public BoardQueryService(OutsourcingRequestRepository requests, ProposalRepository proposals, ChatRoomRepository rooms,
            SellerProfileRepository sellers, Clock clock) {
        this.requests = requests;
        this.proposals = proposals;
        this.rooms = rooms;
        this.sellers = sellers;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public BoardPage board(BoardQuery query) {
        Page<OutsourcingRequest> page = requests.searchBoard(query.openOnly(), query.searchPlatforms(), query.budget().getMin(),
                query.budget().getMax(), PageRequest.of(query.page() - 1, BoardQuery.PAGE_SIZE, query.sort().getSort()));
        Map<Long, Long> counts = new HashMap<>();
        if (!page.isEmpty()) {
            for (RequestProposals row : proposals.countByRequestIds(page.map(OutsourcingRequest::getId).toList())) {
                counts.put(row.getRequestId(), row.getProposals().longValue());
            }
        }
        LocalDateTime now = LocalDateTime.now(clock);
        List<BoardPage.Row> rows = page.map(r -> row(r, counts.getOrDefault(r.getId(), 0L), now)).toList();
        int totalPages = page.getTotalPages();
        int first = Math.max(1, query.page() - 4);
        int last = Math.min(totalPages, first + 9);
        List<BoardPage.PageLink> links = totalPages <= 1 ? List.of()
                : IntStream.rangeClosed(first, last).mapToObj(n -> new BoardPage.PageLink(n, query.url(n), n == query.page())).toList();
        return new BoardPage(query, rows, page.getTotalElements(), requests.countByTargetSellerIsNullAndStatus(RequestStatus.OPEN),
                List.of(Platform.values()), List.of(BoardQuery.Budget.values()), List.of(BoardQuery.SortOption.values()), links,
                query.page() > 1 ? query.url(query.page() - 1) : null, query.page() < totalPages ? query.url(query.page() + 1) : null);
    }

    /** viewerId는 비회원이면 null이다. */
    @Transactional(readOnly = true)
    public RequestDetail detail(long requestId, Long viewerId) {
        OutsourcingRequest request = requests.findById(requestId).orElseThrow(BoardQueryService::notFound);
        boolean client = viewerId != null && request.getClient().getId().equals(viewerId);
        boolean target = viewerId != null && !request.isPublicRequest() && request.getTargetSeller().getId().equals(viewerId);
        if (!request.isPublicRequest() && !client && !target) {
            throw notFound();
        }
        List<Proposal> all = proposals.findByRequestIdOrderByIdDesc(requestId);
        Map<Long, Long> roomBySeller = new HashMap<>();
        for (ChatRoom room : rooms.findByRequestIdOrderByIdAsc(requestId)) {
            roomBySeller.putIfAbsent(room.getSeller().getId(), room.getId());
        }
        boolean closed = request.getStatus() == RequestStatus.CLOSED;
        List<ProposalRow> rows = client
                ? all.stream().map(p -> proposalRow(p, roomBySeller, !closed)).toList()
                : List.of();
        ProposalRow own = viewerId == null || client ? null
                : all.stream().filter(p -> p.getSeller().getId().equals(viewerId)).findFirst()
                        .map(p -> proposalRow(p, roomBySeller, false)).orElse(null);
        Long roomId = request.isPublicRequest() ? null
                : roomBySeller.get(request.getTargetSeller().getId());
        String ai = request.getAiEstimate() == null ? null
                : OutsourcingLabels.won(request.getAiEstimate().getMinPrice()) + " ~ " + OutsourcingLabels.won(request.getAiEstimate().getMaxPrice());
        return new RequestDetail(request.getId(), request.getTitle(), request.getBody(), request.getPlatform().getLabel(),
                OutsourcingLabels.budget(request.getBudgetMin(), request.getBudgetMax()),
                request.getDueDate() == null ? null : request.getDueDate().format(DATE),
                OutsourcingLabels.requestStatus(request.getStatus()), OutsourcingLabels.requestBadge(request.getStatus()),
                request.getCreatedAt().format(DATE), request.isPublicRequest(), request.getClient().getNickname(),
                request.isPublicRequest() ? null : request.getTargetSeller().getNickname(), ai, all.size(), client,
                client && !closed, roomId, proposeState(request, viewerId, client, own != null), own, rows);
    }

    private String proposeState(OutsourcingRequest request, Long viewerId, boolean client, boolean proposed) {
        if (!request.isPublicRequest() || client || proposed) {
            return "NONE";
        }
        if (request.getStatus() != RequestStatus.OPEN) {
            return "CLOSED";
        }
        if (viewerId == null) {
            return "LOGIN";
        }
        SellerProfile profile = sellers.findByUserId(viewerId).orElse(null);
        if (profile == null) {
            return "NOT_SELLER";
        }
        return profile.isOutsourcingAvailable() ? "FORM" : "OUTSOURCING_OFF";
    }

    private static ProposalRow proposalRow(Proposal proposal, Map<Long, Long> roomBySeller, boolean selectable) {
        User seller = proposal.getSeller();
        boolean selected = proposal.getStatus() == ProposalStatus.SELECTED;
        return new ProposalRow(proposal.getId(), seller.getId(), seller.getNickname(), SellerCard.initialOf(seller.getNickname()),
                seller.isActive(), proposal.getPrice(), proposal.getMessage(), proposal.getCreatedAt().format(DATE), selected,
                selectable && !selected && seller.isActive(), selected ? roomBySeller.get(seller.getId()) : null);
    }

    private BoardPage.Row row(OutsourcingRequest r, long proposalCount, LocalDateTime now) {
        String body = r.getBody().replaceAll("\\s+", " ").strip();
        String excerpt = body.codePointCount(0, body.length()) > EXCERPT
                ? body.substring(0, body.offsetByCodePoints(0, EXCERPT)) + "…" : body;
        boolean open = r.getStatus() == RequestStatus.OPEN;
        String due = null;
        boolean soon = false;
        if (r.getDueDate() != null) {
            long days = ChronoUnit.DAYS.between(LocalDate.now(clock), r.getDueDate());
            soon = open && days >= 0 && days <= 3;
            due = soon ? "D-" + days : r.getDueDate().format(DATE) + " 마감";
        }
        String label = soon ? "마감 임박" : OutsourcingLabels.requestStatus(r.getStatus());
        String badge = soon ? "badge-warning" : OutsourcingLabels.requestBadge(r.getStatus());
        return new BoardPage.Row(r.getId(), r.getTitle(), excerpt, r.getPlatform().getLabel(),
                OutsourcingLabels.budget(r.getBudgetMin(), r.getBudgetMax()), due, proposalCount, ago(r.getCreatedAt(), now), label, badge,
                r.getAiEstimate() != null, open);
    }

    private static String ago(LocalDateTime at, LocalDateTime now) {
        Duration duration = Duration.between(at, now);
        if (duration.toMinutes() < 1) {
            return "방금 전";
        }
        if (duration.toHours() < 1) {
            return duration.toMinutes() + "분 전";
        }
        if (duration.toDays() < 1) {
            return duration.toHours() + "시간 전";
        }
        return at.toLocalDate().equals(now.toLocalDate().minusDays(1)) ? "어제" : at.format(DAY);
    }

    private static BusinessException notFound() {
        return BusinessException.notFound("요청을 찾을 수 없습니다.");
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/service/RequestBoardService.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.service;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatRequests.RoomOpened;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingLabels;
import kr.ac.mjc.codemarket.outsourcing.dto.ProposalRequests.ProposalRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.ProposalRequests.ProposalSent;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Proposal;
import kr.ac.mjc.codemarket.outsourcing.model.ProposalStatus;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ProposalRepository;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 공개 요청의 제안, 제안 고르기, 요청 마감(스펙 7.5). 판매자는 요청마다 제안 하나를 보낸다(proposal 유일 키).
 * 의뢰인이 제안을 고르면 그 제작자와의 채팅방이 열린다. 여러 제안을 고를 수 있고, 같은 제안을 다시 고르면 같은 방을 돌려준다.
 * 고르기와 마감은 요청 행을 잠그고 READ COMMITTED로 실행해, 동시에 눌러도 방이 하나만 생기고 상태를 덮어쓰지 않는다.
 * 제안 메시지는 계약 전이라 연락처를 가려 저장한다.
 */
@Service
public class RequestBoardService {

    private final OutsourcingRequestRepository requests;
    private final ProposalRepository proposals;
    private final ChatRoomRepository rooms;
    private final SellerProfileRepository sellers;
    private final ChatLog chatLog;
    private final NotificationService notifications;

    public RequestBoardService(OutsourcingRequestRepository requests, ProposalRepository proposals, ChatRoomRepository rooms,
            SellerProfileRepository sellers, ChatLog chatLog, NotificationService notifications) {
        this.requests = requests;
        this.proposals = proposals;
        this.rooms = rooms;
        this.sellers = sellers;
        this.chatLog = chatLog;
        this.notifications = notifications;
    }

    @Transactional
    public ProposalSent propose(long requestId, long sellerId, ProposalRequest form) {
        OutsourcingRequest request = requests.findById(requestId)
                .filter(r -> r.isPublicRequest() || r.getClient().getId() == sellerId || r.getTargetSeller().getId() == sellerId)
                .orElseThrow(() -> BusinessException.notFound("요청을 찾을 수 없습니다."));
        SellerProfile profile = sellers.findByUserId(sellerId)
                .orElseThrow(() -> BusinessException.forbidden("판매자만 제안할 수 있습니다. 내 정보의 설정에서 판매자로 등록해 주세요."));
        if (!profile.isOutsourcingAvailable()) {
            throw BusinessException.forbidden("외주 받기를 켠 판매자만 제안할 수 있습니다. 내 정보의 설정에서 켜 주세요.");
        }
        if (proposals.existsByRequestIdAndSellerId(requestId, sellerId)) {
            throw BusinessException.conflict("이미 이 요청에 제안했습니다.");
        }
        User seller = profile.getUser();
        // 본인 요청(403), 공개 요청이 아니거나 모집이 끝난 요청(409)은 Proposal이 거절한다.
        Proposal proposal = proposals.saveAndFlush(new Proposal(request, seller, form.price(), ContactMasker.mask(form.message()).text()));
        notifications.notify(request.getClient().getId(), NotificationType.PROPOSAL_RECEIVED,
                "'%s' 요청에 새 제안이 왔습니다. (%s님, %s)".formatted(request.getTitle(), seller.getNickname(),
                        OutsourcingLabels.won(form.price())), "/outsourcing/" + requestId);
        return new ProposalSent(proposal.getId());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RoomOpened select(long proposalId, long clientId) {
        Long requestId = proposals.findRequestIdById(proposalId).orElseThrow(RequestBoardService::proposalNotFound);
        OutsourcingRequest request = requests.findWithLockById(requestId).orElseThrow(RequestBoardService::proposalNotFound);
        Proposal proposal = proposals.findById(proposalId).orElseThrow(RequestBoardService::proposalNotFound);
        User seller = proposal.getSeller();
        if (request.getClient().getId() != clientId) {
            if (seller.getId() == clientId) {
                throw BusinessException.forbidden("의뢰인만 제안을 고를 수 있습니다.");
            }
            throw proposalNotFound();
        }
        ChatRoom room = rooms.findFirstByRequestIdAndSellerIdOrderByIdAsc(requestId, seller.getId()).orElse(null);
        if (proposal.getStatus() == ProposalStatus.SELECTED && room != null) {
            return new RoomOpened(room.getId(), "/chat/" + room.getId());
        }
        if (request.getStatus() == RequestStatus.CLOSED) {
            throw BusinessException.conflict("마감된 요청입니다.");
        }
        if (!seller.isActive()) {
            throw BusinessException.conflict("탈퇴한 회원의 제안은 고를 수 없습니다.");
        }
        proposal.select();
        if (room == null) {
            room = rooms.save(new ChatRoom(request.getClient(), seller, request));
            chatLog.system(room, "%s님이 '%s' 요청에서 %s님의 제안(%s)을 골랐습니다.".formatted(request.getClient().getNickname(),
                    request.getTitle(), seller.getNickname(), OutsourcingLabels.won(proposal.getPrice())), clientId);
        }
        notifications.notify(seller.getId(), NotificationType.PROPOSAL_SELECTED,
                "%s님이 '%s' 요청에서 제안을 골랐습니다. 채팅에서 견적을 보내 주세요.".formatted(request.getClient().getNickname(),
                        request.getTitle()), "/chat/" + room.getId());
        return new RoomOpened(room.getId(), "/chat/" + room.getId());
    }

    /** 의뢰인은 언제든 요청을 마감한다. 진행 중인 대화와 계약에는 영향이 없고, 새 제안과 제안 고르기만 막는다. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void close(long requestId, long clientId) {
        OutsourcingRequest request = requests.findWithLockById(requestId).orElseThrow(() -> BusinessException.notFound("요청을 찾을 수 없습니다."));
        if (request.getClient().getId() != clientId) {
            boolean target = !request.isPublicRequest() && request.getTargetSeller().getId() == clientId;
            if (request.isPublicRequest() || target) {
                throw BusinessException.forbidden("의뢰인만 요청을 마감할 수 있습니다.");
            }
            throw BusinessException.notFound("요청을 찾을 수 없습니다.");
        }
        request.close();
    }

    private static BusinessException proposalNotFound() {
        return BusinessException.notFound("제안을 찾을 수 없습니다.");
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/OutsourcingPageController.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import kr.ac.mjc.codemarket.ai.controller.AiSessionEstimates;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.outsourcing.dto.BoardQuery;
import kr.ac.mjc.codemarket.outsourcing.service.BoardQueryService;
import kr.ac.mjc.codemarket.outsourcing.service.RequestFormService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 외주 화면(O02, 요청 상세). /outsourcing과 /outsourcing/{id}는 누구나 열고(SecurityConfig), /outsourcing/new는 회원만 연다.
 * 요청서는 sellerId가 있으면 그 제작자에게 보내는 지정 요청서, estimateId가 있으면 AI 견적의 설명과 금액을 미리 채운 요청서다.
 */
@Controller
public class OutsourcingPageController {

    private final RequestFormService forms;
    private final BoardQueryService board;

    public OutsourcingPageController(RequestFormService forms, BoardQueryService board) {
        this.forms = forms;
        this.board = board;
    }

    @GetMapping("/outsourcing")
    public String board(@RequestParam(required = false) List<String> platform, @RequestParam(required = false) String budget,
            @RequestParam(required = false) String status, @RequestParam(required = false) String sort,
            @RequestParam(required = false) String page, Model model) {
        model.addAttribute("board", board.board(BoardQuery.from(platform, budget, status, sort, page)));
        return "outsourcing/board";
    }

    @GetMapping("/outsourcing/{id:\\d+}")
    public String detail(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal, Model model) {
        model.addAttribute("detail", board.detail(id, principal == null ? null : principal.getId()));
        return "outsourcing/request";
    }

    @GetMapping("/outsourcing/new")
    public String newRequest(@RequestParam(required = false) Long sellerId, @RequestParam(required = false) Long estimateId,
            @AuthenticationPrincipal UserPrincipal principal, HttpServletRequest http, Model model) {
        model.addAttribute("form", forms.form(principal.getId(), sellerId, estimateId, AiSessionEstimates.ids(http.getSession(false))));
        return "outsourcing/request-form";
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/controller/OutsourcingApiController.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import kr.ac.mjc.codemarket.ai.controller.AiSessionEstimates;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatRequests.RoomOpened;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.CreateRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.Created;
import kr.ac.mjc.codemarket.outsourcing.dto.ProposalRequests.ProposalRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.ProposalRequests.ProposalSent;
import kr.ac.mjc.codemarket.outsourcing.service.OutsourcingRequestService;
import kr.ac.mjc.codemarket.outsourcing.service.RequestBoardService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** 외주 요청 API(스펙 8.2). 로그인은 SecurityConfig가, 누가 무엇을 할 수 있는지는 서비스가 확인한다. */
@RestController
public class OutsourcingApiController {

    private final OutsourcingRequestService requests;
    private final RequestBoardService boardActions;

    public OutsourcingApiController(OutsourcingRequestService requests, RequestBoardService boardActions) {
        this.requests = requests;
        this.boardActions = boardActions;
    }

    @PostMapping("/api/outsourcing/requests")
    public ApiResponse<Created> create(@Valid @RequestBody CreateRequest request, @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest http) {
        return ApiResponse.ok(requests.create(principal.getId(), request, AiSessionEstimates.ids(http.getSession(false))));
    }

    @PostMapping("/api/outsourcing/requests/{id}/close")
    public ApiResponse<Void> close(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        boardActions.close(id, principal.getId());
        return ApiResponse.ok();
    }

    @PostMapping("/api/outsourcing/requests/{id}/proposals")
    public ApiResponse<ProposalSent> propose(@PathVariable long id, @Valid @RequestBody ProposalRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(boardActions.propose(id, principal.getId(), request));
    }

    @PostMapping("/api/proposals/{id}/select")
    public ApiResponse<RoomOpened> select(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(boardActions.select(id, principal.getId()));
    }
}
```

화면. 시안 `design/outsourcing.html`의 목록 탭을 옮겼다("제안 적은순"은 뺐다).

**`codemarket/src/main/resources/templates/outsourcing/board.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head('외주', '/css/outsourcing.css')}"></head>
<body>
<header th:replace="~{layout/fragments :: gnb('outsourcing')}"></header>

<main class="container page" th:with="b=${board}, q=${board.query}">
  <div class="row-between wrap mb-16">
    <div>
      <h1 class="page-title">외주</h1>
      <p class="page-desc board-desc">공개 요청으로 여러 제작자의 제안을 받거나, 원하는 제작자에게 직접 맡기세요.</p>
    </div>
    <div class="row wrap">
      <a th:href="@{/ai/estimate}" class="btn btn-outline"><span class="ai-mark">✦</span> 먼저 AI로 예상 견적 보기</a>
      <a th:href="@{/outsourcing/new}" class="btn btn-primary">요청 작성</a>
    </div>
  </div>

  <div class="layout-sidebar">
    <form class="card card-pad board-filters" th:action="@{/outsourcing}" method="get" aria-label="게시판 조건">
      <fieldset class="board-fieldset">
        <legend class="label mb-8">플랫폼</legend>
        <div class="stack board-options">
          <label class="checkbox" th:each="p : ${b.platforms}"><input type="checkbox" name="platform" th:value="${p.name()}"
                 th:checked="${q.selected(p)}"> <span th:text="${p.label}">웹</span></label>
        </div>
      </fieldset>
      <div class="divider"></div>
      <fieldset class="board-fieldset">
        <legend class="label mb-8">예산</legend>
        <div class="stack board-options">
          <label class="checkbox" th:each="o : ${b.budgets}"><input type="radio" name="budget" th:value="${o.param}"
                 th:checked="${q.budget == o}"> <span th:text="${o.label}">전체</span></label>
        </div>
      </fieldset>
      <div class="divider"></div>
      <label class="checkbox"><input type="checkbox" name="status" value="all" th:checked="${!q.openOnly}"> 마감된 요청도 보기</label>
      <div class="field mt-16">
        <label class="label" for="board-sort">정렬</label>
        <select id="board-sort" name="sort" class="select">
          <option th:each="s : ${b.sorts}" th:value="${s.param}" th:selected="${q.sort == s}" th:text="${s.label}">최신순</option>
        </select>
      </div>
      <button type="submit" class="btn btn-primary btn-block">조건 적용</button>
    </form>

    <section>
      <div class="row-between mb-16">
        <span class="small muted">모집 중 <b th:text="${b.openCount}">86</b>건 · 이 조건 <b th:text="${b.total}">12</b>건</span>
      </div>
      <div class="card" th:if="${!#lists.isEmpty(b.rows)}">
        <a th:each="r : ${b.rows}" th:href="@{/outsourcing/{id}(id=${r.id})}" class="list-item board-row">
          <div class="board-body">
            <div class="row wrap mb-8">
              <span class="badge" th:classappend="${r.statusBadge}" th:text="${r.statusLabel}">모집 중</span>
              <span class="badge badge-gray" th:text="${r.platform}">모바일 앱</span>
              <span th:if="${r.ai}" class="badge badge-ai">✦ AI 견적 첨부</span>
            </div>
            <div class="bold board-title" th:classappend="${!r.open} ? 'muted'" th:text="${r.title}">동네 헬스장 회원 출석·PT 예약 앱</div>
            <p class="small muted mt-8 board-excerpt" th:text="${r.excerpt}">요구사항</p>
            <div class="row wrap small muted mt-8">
              <span th:text="'💰 ' + ${r.budget}">💰 ₩4,000,000 ~ ₩6,000,000</span>
              <span th:if="${r.due != null}" th:text="'· 📅 ' + ${r.due}">· 📅 2027.01.31 마감</span>
              <span th:text="'· 🙋 제안 ' + ${r.proposals}">· 🙋 제안 7</span>
              <span th:text="'· ' + ${r.ago}">· 2시간 전</span>
            </div>
          </div>
        </a>
      </div>
      <div class="card card-pad board-empty" th:if="${#lists.isEmpty(b.rows)}">
        <p class="bold mb-8">조건에 맞는 요청이 없습니다.</p>
        <p class="small muted">조건을 바꾸거나 직접 요청을 올려 보세요.</p>
        <a th:href="@{/outsourcing/new}" class="btn btn-primary btn-sm mt-16">요청 작성</a>
      </div>
      <nav class="pagination" aria-label="페이지" th:if="${!#lists.isEmpty(b.pages)}">
        <a th:if="${b.previousUrl != null}" th:href="@{${b.previousUrl}}" aria-label="이전 페이지">‹</a>
        <a th:each="p : ${b.pages}" th:href="@{${p.url}}" th:classappend="${p.active} ? 'active'" th:aria-current="${p.active} ? 'page'"
           th:text="${p.number}">1</a>
        <a th:if="${b.nextUrl != null}" th:href="@{${b.nextUrl}}" aria-label="다음 페이지">›</a>
      </nav>
    </section>
  </div>
</main>

<footer th:replace="~{layout/fragments :: footer}"></footer>
</body>
</html>
```

**`codemarket/src/main/resources/templates/outsourcing/request.html`**

```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{layout/fragments :: head(${detail.title} + ' — 외주 요청', '/css/outsourcing.css')}"></head>
<body>
<header th:replace="~{layout/fragments :: gnb('outsourcing')}"></header>

<main class="container page" id="request" th:with="r=${detail}" th:data-request-id="${detail.id}">
  <div class="crumbs small muted mb-8"><a th:href="@{/outsourcing}">외주</a> ›
    <span th:text="${r.publicRequest} ? '공개 요청' : '지정 요청'">공개 요청</span></div>
  <div class="row-between wrap mb-24">
    <div class="request-head">
      <div class="row wrap mb-8">
        <h1 class="page-title request-title" th:text="${r.title}">재고 관리 엑셀 자동화</h1>
        <span class="badge" th:classappend="${r.statusBadge}" th:text="${r.statusLabel}">모집 중</span>
      </div>
      <div class="small muted" th:text="${r.clientName} + ' · ' + ${r.createdDate} + ' 등록' + (${r.targetSellerName != null} ? ' · 받는 제작자 ' + ${r.targetSellerName} : '')">김민준 · 2026.11.16 등록</div>
    </div>
    <div class="row wrap">
      <a th:if="${r.roomId != null}" th:href="@{/chat/{id}(id=${r.roomId})}" class="btn btn-outline">💬 채팅</a>
      <button th:if="${r.canClose}" type="button" class="btn btn-ghost" data-close-request>요청 마감</button>
    </div>
  </div>

  <div class="layout-aside">
    <div class="stack">
      <section class="card card-pad" aria-labelledby="body-title">
        <h2 class="request-subhead" id="body-title">요청 내용</h2>
        <p class="request-text" th:text="${r.body}">요구사항</p>
        <dl class="kv small mt-16">
          <dt>플랫폼</dt><dd th:text="${r.platform}">PC 프로그램</dd>
          <dt>예산</dt><dd th:text="${r.budget}">₩800,000 ~ ₩1,500,000</dd>
          <dt>희망 마감일</dt><dd th:text="${r.dueDate} ?: '협의'">2026.11.20</dd>
          <dt th:if="${r.aiRange != null}">AI 예상 견적</dt><dd th:if="${r.aiRange != null}"><span class="badge badge-ai" th:text="'✦ ' + ${r.aiRange}">✦ ₩5,700,000 ~ ₩10,100,000</span></dd>
        </dl>
      </section>

      <section class="card" th:if="${r.client and r.publicRequest}" aria-labelledby="proposals-title">
        <div class="card-head proposals-head"><h3 id="proposals-title" th:text="'받은 제안 ' + ${r.proposalCount}">받은 제안 5</h3>
          <span class="small muted">여러 제안을 고를 수 있습니다. 고르면 그 제작자와의 채팅이 열립니다.</span></div>
        <div class="list-item proposal-row" th:each="p : ${r.proposals}">
          <span class="avatar" th:text="${p.initial}" aria-hidden="true">박</span>
          <div class="proposal-body">
            <div class="row wrap">
              <a th:if="${p.sellerActive}" th:href="@{/creators/{id}(id=${p.sellerId})}" class="bold" th:text="${p.sellerName}">박지훈</a>
              <b th:unless="${p.sellerActive}" th:text="${p.sellerName}">탈퇴한 회원</b>
              <span class="price" th:text="'₩' + ${#numbers.formatInteger(p.price, 1, 'COMMA')}">₩1,200,000</span>
              <span class="xs subtle" th:text="${p.date}">2026.11.16</span>
            </div>
            <p class="small mt-8 request-text" th:text="${p.message}">비슷한 자동화 경험이 있습니다.</p>
          </div>
          <div class="row proposal-actions">
            <span th:if="${p.selected}" class="badge badge-success">선택함</span>
            <a th:if="${p.roomId != null}" th:href="@{/chat/{id}(id=${p.roomId})}" class="btn btn-outline btn-sm">채팅</a>
            <button th:if="${p.canSelect}" type="button" class="btn btn-primary btn-sm" data-select-proposal th:data-proposal-id="${p.id}">선택</button>
          </div>
        </div>
        <p th:if="${#lists.isEmpty(r.proposals)}" class="card-body small muted">아직 받은 제안이 없습니다.</p>
      </section>

      <section class="card card-pad" th:if="${r.ownProposal != null}" th:with="p=${r.ownProposal}" aria-labelledby="own-title">
        <h2 class="request-subhead" id="own-title">내 제안</h2>
        <div class="row wrap"><span class="price" th:text="'₩' + ${#numbers.formatInteger(p.price, 1, 'COMMA')}">₩1,200,000</span>
          <span class="badge" th:classappend="${p.selected} ? 'badge-success' : 'badge-gray'" th:text="${p.selected} ? '선택됨' : '검토 중'">검토 중</span>
          <span class="xs subtle" th:text="${p.date}">2026.11.16</span></div>
        <p class="small mt-8 request-text" th:text="${p.message}">메시지</p>
        <a th:if="${p.roomId != null}" th:href="@{/chat/{id}(id=${p.roomId})}" class="btn btn-primary btn-sm mt-16">채팅으로 가기</a>
      </section>
    </div>

    <aside class="stack sticky">
      <div class="card card-pad" th:if="${r.publicRequest}">
        <h3 class="request-subhead" th:text="'제안 ' + ${r.proposalCount} + '건'">제안 5건</h3>
        <p class="xs muted mb-16">제안 내용은 의뢰인과 그 제안을 보낸 제작자만 봅니다.</p>
        <form th:if="${r.proposeState == 'FORM'}" id="proposal-form" novalidate>
          <div class="field"><label class="label" for="proposal-price">제안 금액(원)<span class="req">*</span></label>
            <input id="proposal-price" type="number" class="input" min="1000" step="10000" inputmode="numeric"></div>
          <div class="field"><label class="label" for="proposal-message">메시지<span class="req">*</span></label>
            <textarea id="proposal-message" class="textarea" maxlength="2000" placeholder="비슷한 작업 경험, 예상 기간, 진행 방식을 적어 주세요."></textarea>
            <span class="hint">계약 전에는 연락처와 계좌번호가 자동으로 가려집니다.</span></div>
          <button type="submit" class="btn btn-primary btn-block">제안 보내기</button>
        </form>
        <a th:if="${r.proposeState == 'LOGIN'}" th:href="@{/login(next=${'/outsourcing/' + r.id})}" class="btn btn-primary btn-block">로그인하고 제안하기</a>
        <p th:if="${r.proposeState == 'NOT_SELLER'}" class="small muted">판매자로 등록하면 제안할 수 있어요. <a th:href="@{/me#settings}" class="underline">내 정보 › 설정</a></p>
        <p th:if="${r.proposeState == 'OUTSOURCING_OFF'}" class="small muted">외주 받기를 켜면 제안할 수 있어요. <a th:href="@{/me#settings}" class="underline">내 정보 › 설정</a></p>
        <p th:if="${r.proposeState == 'CLOSED'}" class="small muted">모집이 끝난 요청이라 제안할 수 없습니다.</p>
      </div>
      <div class="card card-pad" th:unless="${r.publicRequest}">
        <h3 class="request-subhead">지정 요청</h3>
        <p class="small muted">이 요청은 <b th:text="${r.targetSellerName}">이서연</b>님에게만 보낸 요청입니다. 채팅에서 요구사항을 맞추고 견적을 주고받으세요.</p>
      </div>
      <div class="alert alert-info small"><span>🔒</span><div>결제한 대금은 사이트가 보관하고, 승인한 단계만큼만 제작자에게 정산됩니다.</div></div>
    </aside>
  </div>
</main>

<footer th:replace="~{layout/fragments :: footer}"></footer>
<script th:src="@{/js/request-detail.js}"></script>
</body>
</html>
```

**`codemarket/src/main/resources/static/js/request-detail.js`**

```javascript
/* 요청 상세. 판매자의 제안 보내기, 의뢰인의 제안 고르기(채팅방으로 옮겨 감)와 요청 마감. */
document.addEventListener("DOMContentLoaded", () => {
  const root = document.getElementById("request");
  if (!root) return;
  const requestId = root.dataset.requestId;

  async function reload() {
    location.reload();
    await new Promise(() => {});
  }

  const form = document.getElementById("proposal-form");
  form?.addEventListener("submit", (e) => {
    e.preventDefault();
    api.busy(form.querySelector("[type=submit]"), async () => {
      const price = document.getElementById("proposal-price").value.trim();
      await api.post(`/api/outsourcing/requests/${requestId}/proposals`, {
        price: price === "" ? null : Number(price),
        message: document.getElementById("proposal-message").value,
      });
      await reload();
    });
  });

  document.querySelectorAll("[data-select-proposal]").forEach((button) => {
    button.addEventListener("click", () => api.busy(button, async () => {
      const room = await api.post(`/api/proposals/${button.dataset.proposalId}/select`);
      location.href = room.url;
      await new Promise(() => {});
    }));
  });

  document.querySelector("[data-close-request]")?.addEventListener("click", (e) => {
    if (!confirm("요청을 마감할까요? 새 제안을 받지 않습니다. 이미 시작한 대화와 계약은 그대로 이어집니다.")) return;
    api.busy(e.currentTarget, async () => {
      await api.post(`/api/outsourcing/requests/${requestId}/close`);
      await reload();
    });
  });
});
```

**`codemarket/src/main/resources/static/css/outsourcing.css`**

```css
/* 외주(O02 게시판·요청서, 요청 상세). 시안 outsourcing.html을 옮기고, 플랫폼 라디오 칩, 받는 제작자 카드, 요청 상세(시안 없음)를 더했다.
   게시판의 첨부 표시와 "제안 적은순"은 뺐다(스펙 11장). */
.underline { text-decoration: underline; }
.request-body { min-height: 200px; }
/* 플랫폼은 하나만 고른다. 입력은 숨기고 칩 모양 라벨을 누른다(포커스 표시는 style.css의 label:has 규칙). */
.pick-chip { position: relative; }
.pick-chip:has(input:checked) { border-color: var(--primary); color: var(--primary); background: var(--primary-50); }
.budget-range { display: grid; grid-template-columns: minmax(0, 1fr) auto minmax(0, 1fr); gap: 8px; align-items: center; }
.request-target { display: flex; gap: 12px; align-items: center; padding: 14px 16px; border: 1px solid var(--border);
  border-radius: var(--radius); background: var(--bg-subtle); }
.request-target > div { min-width: 0; overflow-wrap: anywhere; }

/* 게시판 */
.board-desc { margin-bottom: 0; }
.board-fieldset { border: 0; padding: 0; margin: 0; }
.board-options { gap: 6px; }
.board-filters .btn { margin-top: 8px; }
.board-row { color: inherit; }
.board-body, .proposal-body, .request-head { flex: 1; min-width: 0; }
.board-title, .board-excerpt, .request-title { overflow-wrap: anywhere; }
.board-empty { text-align: center; }

/* 요청 상세 */
.request-title { margin: 0; }
.request-subhead { font-size: 16px; font-weight: 700; margin-bottom: 12px; }
.request-text { white-space: pre-wrap; overflow-wrap: anywhere; }
.proposals-head { flex-wrap: wrap; gap: 4px 12px; }
.proposals-head h3 { flex-shrink: 0; }
.proposal-row { align-items: flex-start; }
.proposal-actions { flex-shrink: 0; }

/* 좁은 화면에서는 목록을 먼저 보이고 조건은 그 아래에 둔다. */
@media (max-width: 960px) {
  .board-filters { order: 1; }
}

@media (max-width: 720px) {
  .proposal-row { flex-wrap: wrap; }
  .proposal-actions { width: 100%; justify-content: flex-end; }
}
```

- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*OutsourcingBoardTest' --tests '*ProposalFlowTest'`

Expected: `BUILD SUCCESSFUL`, 11개 통과

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 627개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket
git commit -m "feat: 외주 게시판과 공개 요청 상세, 제안 보내기·고르기·요청 마감 추가"
```

---

### Task 9: 샘플 외주 데이터, 탈퇴한 판매자를 지정한 요청 마감, 스펙 반영

시연(스펙 14장)에서 바로 보이도록 `dev` 샘플을 이 단계의 흐름대로 다시 채우고, 탈퇴 처리의 빈틈 하나를 메우고, 이 단계에서 정한 규칙을 스펙에 적는다.

- 샘플(`DevDataLoader`): 김민준·이서연 방은 요청("미용실 예약 앱 MVP") → 대화(가려진 연락처 한 줄) → 견적 → 표준 약관으로 채운 계약서 → 양측 동의와 결제(10일 전) → 1단계 납품(9일 전)과 승인 → 2단계 납품(2일 전)까지의 기록과 시스템 메시지를 남긴다. 계약 시각이 납품보다 앞서게 고친다(1단계 T10 메모). 김민준은 2단계 납품 소식을 아직 읽지 않았다(💬 점). 정하은과의 문의 방, 공개 요청 2건(제안 1건)과 김민준의 제안 받음·납품 알림을 더한다.
- 탈퇴(스펙 6.4): 판매자가 탈퇴하면 그를 지정한 열린 요청도 `CLOSED`로 바꾼다. 지금은 의뢰인 자신이 올린 요청만 마감해, 탈퇴한 판매자를 기다리는 요청이 계속 열려 있다.

**Files:**
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/common/dev/DevDataLoader.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/OutsourcingRequestRepository.java`
- Modify: `codemarket/src/main/java/kr/ac/mjc/codemarket/user/service/WithdrawalService.java`
- Modify: `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/common/dev/DevOutsourcingSampleTest.java`
- Test: `codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/OutsourcingWithdrawalTest.java`

**Interfaces:**
- Consumes: Task 4의 `ContractTerms.render`; 1단계의 엔티티 생성자와 도메인 메서드. 테스트는 Task 3의 `ChatQueryService.page`, Task 5의 `ContractQueryService.page`와 `TestOutsourcing.requestRoom/draftContract`를 쓴다
- Produces: `OutsourcingRequestRepository.findByTargetSellerIdAndStatus(Long, RequestStatus) → List<OutsourcingRequest>`

- [ ] **Step 1: 실패하는 테스트를 작성한다**

**`codemarket/src/test/java/kr/ac/mjc/codemarket/common/dev/DevOutsourcingSampleTest.java`**

```java
package kr.ac.mjc.codemarket.common.dev;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatPage;
import kr.ac.mjc.codemarket.outsourcing.dto.ContractView;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.MessageType;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.MessageRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.outsourcing.service.ChatQueryService;
import kr.ac.mjc.codemarket.outsourcing.service.ContractQueryService;
import kr.ac.mjc.codemarket.support.DatabaseCleaner;
import kr.ac.mjc.codemarket.support.MutableClock;
import kr.ac.mjc.codemarket.support.TestSupportConfig;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

/** dev 샘플의 외주 이야기: 지정 요청에서 계약 진행까지의 채팅 기록, 표준 약관, 가려진 연락처, 문의 방, 공개 요청, 안 읽은 표시(스펙 14장). */
@SpringBootTest
@ActiveProfiles({"test", "dev"})
@Import(TestSupportConfig.class)
class DevOutsourcingSampleTest {

    @Autowired
    private DevDataLoader loader;
    @Autowired
    private DatabaseCleaner cleaner;
    @Autowired
    private MutableClock clock;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private UserRepository users;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private MessageRepository messages;
    @Autowired
    private OutsourcingRequestRepository requests;
    @Autowired
    private ChatQueryService chats;
    @Autowired
    private ContractQueryService contractQueries;
    @Autowired
    private NotificationService notifications;

    private User minjun;
    private User seoyeon;

    @BeforeEach
    void loadFresh() throws Exception {
        cleaner.clean();
        clock.reset();
        loader.run(null);
        minjun = users.findByEmail("minjun@example.com").orElseThrow();
        seoyeon = users.findByEmail("seoyeon@example.com").orElseThrow();
    }

    @Test
    void theSampleContractTellsTheWholeStoryInTheChat() {
        Contract contract = contracts.findAll().getFirst();
        long roomId = tx.execute(status -> contracts.findById(contract.getId()).orElseThrow().getRoom().getId());

        List<MessageType> types = tx.execute(status -> messages.findTop300ByRoomIdOrderByIdDesc(roomId).reversed().stream()
                .map(m -> m.getType()).toList());
        assertThat(types).containsExactly(MessageType.SYSTEM, MessageType.TEXT, MessageType.TEXT, MessageType.TEXT, MessageType.TEXT,
                MessageType.QUOTE, MessageType.CONTRACT, MessageType.SYSTEM, MessageType.SYSTEM, MessageType.SYSTEM, MessageType.DELIVERY,
                MessageType.SYSTEM, MessageType.TEXT, MessageType.DELIVERY);
        List<String> masked = tx.execute(status -> messages.findTop300ByRoomIdOrderByIdDesc(roomId).stream().filter(m -> m.isMasked())
                .map(m -> m.getBody()).toList());
        assertThat(masked).containsExactly("자세한 건 전화로 얘기해도 될까요? 제 번호는 *** 입니다.");

        ContractView view = contractQueries.page(contract.getId(), minjun.getId());
        assertThat(view.termsHtml()).contains("<li>계약명: 미용실 예약 관리 앱</li>", "<li>기획·설계 — ₩600,000 (기한 2026-11-06)</li>");
        assertThat(view.paidDate()).isEqualTo(LocalDateTime.now(clock).minusDays(10).toLocalDate().toString().replace('-', '.'));
        assertThat(view.autoApproval().daysLeft()).isEqualTo(5);
        assertThat(view.milestones().get(1).canApprove()).isTrue();
    }

    @Test
    void minjunHasUnreadNewsInTwoRoomsAndTheSellerHasNone() {
        ChatPage page = chats.page(minjun.getId(), null);

        assertThat(page.rooms()).extracting(ChatPage.RoomRow::counterpart).containsExactlyInAnyOrder("이서연", "정하은");
        assertThat(page.rooms()).extracting(ChatPage.RoomRow::unread).containsExactlyInAnyOrder(2L, 1L);
        assertThat(page.rooms()).extracting(ChatPage.RoomRow::badge)
                .containsExactlyInAnyOrder("미용실 예약 관리 앱 · 진행 중", "문의");
        assertThat(chats.page(seoyeon.getId(), null).unreadTotal()).isZero();
        assertThat(notifications.unreadCount(minjun.getId())).isEqualTo(2);
    }

    @Test
    void theBoardHasTwoOpenPublicRequestsAndTheDesignatedOneIsMatched() {
        tx.executeWithoutResult(status -> {
            assertThat(requests.countByTargetSellerIsNullAndStatus(RequestStatus.OPEN)).isEqualTo(2);
            assertThat(requests.findAll()).filteredOn(r -> !r.isPublicRequest()).extracting(r -> r.getStatus())
                    .containsExactly(RequestStatus.MATCHED);
        });
    }
}
```

**`codemarket/src/test/java/kr/ac/mjc/codemarket/outsourcing/OutsourcingWithdrawalTest.java`**

```java
package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.CreateRequest;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.outsourcing.service.OutsourcingRequestService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.service.WithdrawalService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 판매자가 탈퇴하면 그를 지정한 열린 요청도 마감되고, 결제 전 계약은 취소된다(스펙 6.4). 다른 제작자를 지정한 요청은 그대로다. */
class OutsourcingWithdrawalTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private OutsourcingRequestService requestService;
    @Autowired
    private OutsourcingRequestRepository requests;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private WithdrawalService withdrawals;

    @Test
    void aSellersWithdrawalClosesTheOpenRequestsWaitingForThemAndCancelsUnpaidContracts() {
        User client = testUsers.create("client@example.com", "김민준");
        User seller = testUsers.createSeller("seller@example.com", "이서연");
        long waiting = requestService.create(client.getId(), new CreateRequest("기다리는 요청", "내용", Platform.WEB, null, null, null,
                seller.getId(), null), List.of()).id();
        long draftRoom = outsourcing.requestRoom(client, seller, "계약서까지 간 요청");
        long draft = outsourcing.draftContract(draftRoom);
        long other = requestService.create(client.getId(), new CreateRequest("다른 제작자에게", "내용", Platform.WEB, null, null, null,
                testUsers.createSeller("other@example.com", "박지훈").getId(), null), List.of()).id();

        withdrawals.withdraw(seller.getId(), TestUsers.PASSWORD);

        assertThat(requests.findById(waiting).orElseThrow().getStatus()).isEqualTo(RequestStatus.CLOSED);
        assertThat(contracts.findById(draft).orElseThrow().getStatus()).isEqualTo(ContractStatus.CANCELLED);
        assertThat(requests.findById(other).orElseThrow().getStatus()).isEqualTo(RequestStatus.OPEN);
    }
}
```

- [ ] **Step 2: 테스트가 실패하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*DevOutsourcingSampleTest' --tests '*OutsourcingWithdrawalTest'`

Expected: FAIL. 컴파일은 되고 4개가 모두 실패한다. 예전 샘플이라 `theSampleContractTellsTheWholeStoryInTheChat`은 메시지 종류가 `[SYSTEM, TEXT, TEXT, QUOTE, CONTRACT, DELIVERY, DELIVERY]`뿐이라서, `theBoardHasTwoOpenPublicRequestsAndTheDesignatedOneIsMatched`는 `expected: 2L but was: 1L`, `minjunHasUnreadNewsInTwoRoomsAndTheSellerHasNone`은 안 읽은 방에 "정하은"이 없어 실패한다. `OutsourcingWithdrawalTest`는 탈퇴한 판매자를 지정한 요청이 `expected: CLOSED but was: OPEN`으로 실패한다.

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
import kr.ac.mjc.codemarket.ai.dto.EstimateResult;
import kr.ac.mjc.codemarket.ai.model.AiEstimate;
import kr.ac.mjc.codemarket.ai.repository.AiEstimateRepository;
import kr.ac.mjc.codemarket.ai.service.EstimateCalculator;
import kr.ac.mjc.codemarket.ai.service.SampleEstimate;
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
import kr.ac.mjc.codemarket.outsourcing.service.ContractTerms;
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
    private final EstimateCalculator calculator;
    private final ContractTerms contractTerms;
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
            DeliveryRepository deliveries, AiEstimateRepository estimates, EstimateCalculator calculator, ContractTerms contractTerms,
            NotificationService notifications, PasswordEncoder encoder, JsonMapper jsonMapper, AppProperties properties, Clock clock) {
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
        this.calculator = calculator;
        this.contractTerms = contractTerms;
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

        Contract contract = sampleContract(minjun, seoyeon, now);
        sampleInquiry(minjun, haeun, discordBot);

        OutsourcingRequest open = requests.save(new OutsourcingRequest(minjun, null, "동네 헬스장 회원 출석·PT 예약 앱",
                "회원은 QR로 출석 체크하고 PT를 예약합니다. 트레이너는 일정을 관리합니다.", Platform.MOBILE,
                4_000_000L, 6_000_000L, LocalDate.now(clock).plusDays(60), null));
        proposals.save(new Proposal(open, jihun, 4_500_000, "비슷한 앱을 만든 경험이 있습니다. 8주 안에 끝낼 수 있습니다."));
        requests.save(new OutsourcingRequest(minjun, null, "스마트스토어 주문 → 택배 송장 자동 등록 프로그램",
                "하루 200건 정도 주문을 엑셀로 내려받아 송장을 출력한 뒤 다시 올리는 일을 자동으로 하고 싶어요.", Platform.PC,
                1_500_000L, 2_500_000L, LocalDate.now(clock).plusDays(30), null));

        sampleEstimate(minjun);

        notifications.notify(minjun.getId(), NotificationType.PROPOSAL_RECEIVED,
                "'동네 헬스장 회원 출석·PT 예약 앱' 요청에 새 제안이 왔습니다. (박지훈님, ₩4,500,000)", "/outsourcing/" + open.getId());
        notifications.notify(minjun.getId(), NotificationType.DELIVERY_SUBMITTED,
                "이서연님이 '화면 개발' 단계를 납품했습니다. 7일 안에 승인하거나 수정을 요청해 주세요.", "/contracts/" + contract.getId());
        notifications.notify(jihun.getId(), NotificationType.ORDER_RECEIVED, "ExcelBot Pro 주문이 들어왔습니다.", "/seller");

        log.info("개발용 샘플 데이터를 넣었습니다. 예: minjun@example.com / {}", SAMPLE_PASSWORD);
    }

    /** 김민준의 저장된 AI 견적: 고정 예시(미용실 예약 앱, 공수 24일)와 같은 내용. 서비스가 저장하는 것과 같은 JSON과 계산값을 쓴다. */
    private void sampleEstimate(User owner) {
        EstimateCalculator.Estimate numbers = calculator.calculate(SampleEstimate.ANALYSIS.difficulties());
        estimates.save(new AiEstimate(owner, "sample", SampleEstimate.INPUT, SampleEstimate.PLATFORM.name(),
                jsonMapper.writeValueAsString(EstimateResult.of(SampleEstimate.ANALYSIS)),
                numbers.minPrice(), numbers.maxPrice(), numbers.minWeeks(), numbers.maxWeeks()));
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
        issueComments.save(new IssueComment(csv, seller, IssueCommentKind.STATUS_CHANGE, "상태를 확인됨으로 바꿨습니다."));
        csv.startProgress();
        issueComments.save(new IssueComment(csv, seller, IssueCommentKind.STATUS_CHANGE, "상태를 진행 중으로 바꿨습니다."));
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

    /**
     * 시안의 계약: 3,800,000원, 1단계 승인, 2단계 납품 후 승인 대기(2일 전 납품), 나머지 대기. 지정 요청에서 시작해 대화, 견적, 계약서(표준 약관),
     * 양측 동의, 결제(10일 전)까지의 기록을 채팅에 남긴다. 결제 전에 보낸 연락처는 가려진 채로 남는다. 김민준은 2단계 납품 소식을 아직 읽지 않았다.
     */
    private Contract sampleContract(User client, User seller, LocalDateTime now) {
        LocalDate today = LocalDate.now(clock);
        LocalDateTime paidAt = now.minusDays(10);
        OutsourcingRequest request = requests.save(new OutsourcingRequest(client, seller, "미용실 예약 관리 앱",
                "손님은 앱으로 디자이너·시술·시간을 골라 예약하고, 사장님은 웹에서 예약 현황과 매출을 봅니다.", Platform.MOBILE,
                3_000_000L, 5_000_000L, today.plusDays(60), null));
        ChatRoom room = rooms.save(new ChatRoom(client, seller, request));
        messages.save(Message.system(room, "김민준님이 외주를 요청했습니다: 미용실 예약 관리 앱"));
        messages.save(Message.text(room, client, "안녕하세요! AI 견적 보고 연락드렸어요. 미용실 예약 앱을 만들고 싶어요.", false));
        messages.save(Message.text(room, seller, "안녕하세요 민준님, 이서연입니다. 지점 추가 구조까지 고려해서 견적 드려 볼게요.", false));
        messages.save(Message.text(room, client, "자세한 건 전화로 얘기해도 될까요? 제 번호는 *** 입니다.", true));
        messages.save(Message.text(room, seller, "채팅으로 편하게 말씀 주셔도 돼요. 단계별 견적을 보내 드릴게요.", false));

        List<QuoteMilestone> items = List.of(
                new QuoteMilestone("기획·설계", "화면 구성과 데이터 설계", 600_000, today.minusDays(10)),
                new QuoteMilestone("화면 개발", "예약 화면과 관리자 화면", 1_600_000, today.plusDays(5)),
                new QuoteMilestone("연동", "알림과 결제 연동", 1_100_000, today.plusDays(25)),
                new QuoteMilestone("마무리", "테스트와 배포", 500_000, today.plusDays(40)));
        Quote quote = quotes.save(new Quote(room, seller, 3_800_000, jsonMapper.writeValueAsString(items), 2, "모바일 앱과 관리자 웹"));
        messages.save(Message.quote(room, seller, quote));
        quote.accept();

        String terms = contractTerms.render(request.getTitle(), client.getNickname(), seller.getNickname(), quote.getTotal(),
                quote.getDeliverables(), quote.getRevisionLimit(), items);
        Contract contract = contracts.save(Contract.fromQuote(quote, room, request.getTitle(), terms, items));
        messages.save(Message.contract(room, contract));
        contract.agree(client.getId(), paidAt.minusHours(1));
        messages.save(Message.system(room, "김민준님이 계약서에 동의했습니다."));
        contract.agree(seller.getId(), paidAt.minusMinutes(30));
        messages.save(Message.system(room, "이서연님이 계약서에 동의했습니다. 양측이 동의해 의뢰인이 결제하면 계약이 시작됩니다."));
        contract.markPaid(properties.fee().outsourcing(), paidAt);
        request.markMatched();
        payments.save(Payment.forContract(contract, "MOCK", "mock", "mock-seed-contract-" + contract.getId(), paidAt));
        messages.save(Message.system(room, "결제가 끝나 계약이 시작되었습니다. 대금(₩3,800,000)은 단계를 승인할 때까지 보관됩니다."));

        Milestone first = contract.getMilestones().get(0);
        first.deliver(now.minusDays(7));
        messages.save(Message.delivery(room, seller, deliveries.save(new Delivery(first, "기획서를 올렸습니다.", "https://example.com/plan", null))));
        contract.approveMilestone(first, false, now.minusDays(6));
        Message approved = messages.save(Message.system(room,
                "김민준님이 '기획·설계' 단계를 승인했습니다. 단계 금액(₩600,000)은 제작자 정산으로 넘어갑니다."));

        Milestone second = contract.getMilestones().get(1);
        second.deliver(now.minusDays(2));
        messages.save(Message.text(room, seller, "화면 개발을 납품했습니다. 테스트 링크 같이 올려 두었어요. 확인 부탁드려요!", false));
        Message delivered = messages.save(Message.delivery(room, seller,
                deliveries.save(new Delivery(second, "화면 개발을 마쳤습니다.", "https://example.com/build", null))));
        room.markRead(client.getId(), approved.getId());
        room.markRead(seller.getId(), delivered.getId());
        room.touch(now);
        return contract;
    }

    /** 상품 상세의 "문의하기"로 시작한 요청 없는 방. 정하은의 답을 김민준이 아직 읽지 않았다. */
    private void sampleInquiry(User client, User seller, Product product) {
        ChatRoom room = rooms.save(new ChatRoom(client, seller, null));
        messages.save(Message.system(room, "'%s' 상품 문의로 대화를 시작했습니다.".formatted(product.getTitle())));
        Message question = messages.save(Message.text(room, client, "디스코드 운영 봇에 출석 체크 기능도 넣을 수 있나요?", false));
        Message answer = messages.save(Message.text(room, seller, "네, 디스코드 봇 커스텀 가능합니다 :) 원하시면 견적 보내 드릴게요.", false));
        room.markRead(client.getId(), question.getId());
        room.markRead(seller.getId(), answer.getId());
        room.touch(LocalDateTime.now(clock));
    }
}
```

**`codemarket/src/main/java/kr/ac/mjc/codemarket/outsourcing/repository/OutsourcingRequestRepository.java`**

```java
package kr.ac.mjc.codemarket.outsourcing.repository;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OutsourcingRequestRepository extends JpaRepository<OutsourcingRequest, Long> {

    List<OutsourcingRequest> findByClientIdAndStatus(Long clientId, RequestStatus status);

    /** 탈퇴하는 판매자를 지정한 요청. 탈퇴한 판매자는 요청을 받을 수 없으므로 열린 것은 마감한다(스펙 6.4). */
    List<OutsourcingRequest> findByTargetSellerIdAndStatus(Long targetSellerId, RequestStatus status);

    /** 요청 행을 잠근다. 같은 요청의 제안 고르기와 마감이 줄을 서서 방이 둘 생기거나 상태를 덮어쓰지 않게 한다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<OutsourcingRequest> findWithLockById(Long id);

    /**
     * 외주 게시판(O02): 공개 요청만. openOnly면 모집 중(OPEN)만, platforms 중 하나, 최대 예산이 minBudget~maxBudget(null이면 제한 없음).
     * 정렬은 pageable로 받는다.
     */
    @Query(value = """
            select r from OutsourcingRequest r
            where r.targetSeller is null
              and (:openOnly = false or r.status = kr.ac.mjc.codemarket.outsourcing.model.RequestStatus.OPEN)
              and r.platform in :platforms
              and (:minBudget is null or r.budgetMax >= :minBudget)
              and (:maxBudget is null or r.budgetMax <= :maxBudget)
            """, countQuery = """
            select count(r) from OutsourcingRequest r
            where r.targetSeller is null
              and (:openOnly = false or r.status = kr.ac.mjc.codemarket.outsourcing.model.RequestStatus.OPEN)
              and r.platform in :platforms
              and (:minBudget is null or r.budgetMax >= :minBudget)
              and (:maxBudget is null or r.budgetMax <= :maxBudget)
            """)
    Page<OutsourcingRequest> searchBoard(@Param("openOnly") boolean openOnly, @Param("platforms") Collection<Platform> platforms,
            @Param("minBudget") Long minBudget, @Param("maxBudget") Long maxBudget, Pageable pageable);

    /** 게시판 위의 "모집 중 N건". */
    long countByTargetSellerIsNullAndStatus(RequestStatus status);

    /** 내 정보(U01)의 내 외주: 내가 올린 요청 50개를 새것부터. */
    List<OutsourcingRequest> findTop50ByClientIdOrderByIdDesc(Long clientId);

    /**
     * 계약 결제가 끝나면 모집 중인 요청을 MATCHED로 바꾼다(스펙 7.5). 의뢰인이 이미 마감했으면 그대로 둔다(OutsourcingRequest.markMatched와 같은 규칙).
     * 마감과 동시에 일어나도 서로 덮어쓰지 않게 조건을 건 UPDATE 한 줄로 바꾼다.
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            update OutsourcingRequest r set r.status = kr.ac.mjc.codemarket.outsourcing.model.RequestStatus.MATCHED, r.updatedAt = :now
            where r.id = :id and r.status = kr.ac.mjc.codemarket.outsourcing.model.RequestStatus.OPEN
            """)
    int markMatched(@Param("id") Long id, @Param("now") LocalDateTime now);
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
    private final EmailTokenService emailTokens;
    private final PasswordEncoder encoder;
    private final Clock clock;

    public WithdrawalService(UserRepository users, SellerProfileRepository sellers, ProductRepository products,
            OrderRepository orders, ContractRepository contracts, OutsourcingRequestRepository requests,
            EmailTokenService emailTokens, PasswordEncoder encoder, Clock clock) {
        this.users = users;
        this.sellers = sellers;
        this.products = products;
        this.orders = orders;
        this.contracts = contracts;
        this.requests = requests;
        this.emailTokens = emailTokens;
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
        requests.findByTargetSellerIdAndStatus(userId, RequestStatus.OPEN).forEach(OutsourcingRequest::close);
        sellers.findByUserId(userId).ifPresent(SellerProfile::stopOutsourcing);
        String email = user.getEmail();
        user.withdraw(LocalDateTime.now(clock));
        emailTokens.revokePasswordResets(email);
    }
}
```

문서는 파일 전체를 덮어쓰지 않고 아래 문장만 바꾼다(편집기의 찾아 바꾸기). "찾을 문장"은 각 파일에 정확히 한 번 나온다. 찾지 못하면 그 파일이 이 계획을 쓴 뒤에 바뀐 것이니, 뜻을 살려 가장 가까운 자리에 넣고 보고한다.

**문서 수정 1** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 6.4, 계약과 요청 줄

찾을 문장:

```text
- `DRAFT`, `PENDING_PAYMENT` 계약은 `CANCELLED`로, 열린 외주 요청은 `CLOSED`로 바꾼다. 탈퇴한 상대에게는 메시지를 보낼 수 없다.
```

바꿀 문장:

```text
- `DRAFT`, `PENDING_PAYMENT` 계약은 `CANCELLED`로, 열린 외주 요청(내가 올린 것과 나를 지정한 것)은 `CLOSED`로 바꾼다. 탈퇴한 상대에게는 메시지와 견적을 보낼 수 없고, 탈퇴한 판매자의 제안은 고를 수 없다.
```

**문서 수정 2** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 7.5 요청, 첫 줄

찾을 문장:

```text
- 지정 요청: 프로필의 "외주 요청"에서 요청서를 쓰면 요청과 채팅방을 만든다.
```

바꿀 문장:

```text
- 지정 요청: 프로필의 "외주 요청"에서 요청서를 쓰면 요청과 채팅방을 만들고 제작자에게 알린다. 외주 받기를 켠 활동 중인 판매자만 받는다(판매자가 아니거나 탈퇴했으면 404, 외주를 받지 않으면 409).
```

**문서 수정 3** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 7.5 요청, 둘째 줄

찾을 문장:

```text
- 공개 요청: 게시판에 올리면 판매자가 금액과 메시지로 제안한다. 제안 내용은 의뢰인과 해당 판매자만 보고, 다른 사람에게는 개수만 보인다. 의뢰인이 제안을 고르면 채팅방이 열린다. 여러 제안을 고를 수 있다.
```

바꿀 문장:

```text
- 공개 요청: 게시판에 올리면 판매자가 금액과 메시지로 제안한다. 제안 내용은 의뢰인과 해당 판매자만 보고, 다른 사람에게는 개수만 보인다. 의뢰인이 제안을 고르면 채팅방이 열린다. 여러 제안을 고를 수 있고, 같은 제안을 다시 고르면 같은 방이 열린다. 제안은 외주 받기를 켠 판매자가 요청마다 하나씩 보낸다. 지정 요청은 게시판에 보이지 않고, 요청 상세도 의뢰인과 그 제작자만 본다.
```

**문서 수정 4** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 7.5 요청, 넷째 줄

찾을 문장:

```text
- 상품 상세와 프로필의 "문의하기"는 요청 없이 채팅방만 연다.
```

바꿀 문장:

```text
- 상품 상세와 프로필의 "문의하기"는 요청 없이 채팅방만 연다. 같은 의뢰인과 판매자 사이의 문의 방은 하나만 두고 다시 쓴다. `request_id`가 null이라 유일 키로 막을 수 없으므로 의뢰인의 회원 행을 잠가 동시에 눌러도 하나만 만든다.
- AI 견적에서 넘어온 요청은 견적을 함께 저장한다(`ai_estimate_id`). 그 견적을 읽을 수 있을 때만 붙인다(7.4 외주 연결).
```

**문서 수정 5** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 7.5 채팅, 첫 줄

찾을 문장:

```text
- 3초마다 `GET /api/chat/rooms/{id}/messages?after={lastId}`로 새 메시지를 가져온다. 안 읽은 표시는 `chat_room`의 마지막 읽은 메시지로 계산한다.
```

바꿀 문장:

```text
- 3초마다 `GET /api/chat/rooms/{id}/messages?after={lastId}`로 새 메시지를 가져온다. 방을 처음 열 때는 최근 300개를 보인다. 안 읽은 표시는 `chat_room`의 마지막 읽은 메시지로 계산하고, 자기가 보낸 메시지와 자기가 한 일의 시스템 메시지는 읽은 것으로 남긴다. 읽은 위치와 마지막 메시지 시각은 서로 덮어쓰지 않게 칸마다 UPDATE 한 줄로 바꾼다.
```

**문서 수정 6** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 7.5 채팅, 셋째 줄

찾을 문장:

```text
- 결제가 끝난 계약이 없는 방에서는 저장 전에 전화번호, 이메일, 계좌번호, 외부 메신저 ID를 `***`로 바꾸고 `masked`를 표시한다. 원문은 저장하지 않는다. 패턴은 `ContactMasker` 한곳에 둔다.
```

바꿀 문장:

```text
- 결제가 끝난 계약이 없는 방에서는 저장 전에 전화번호, 이메일, 계좌번호, 외부 메신저 ID를 `***`로 바꾸고 `masked`를 표시한다. 원문은 저장하지 않는다. 패턴은 `ContactMasker` 한곳에 둔다. 요청의 제목과 본문, 제안 메시지, 견적의 글도 계약 전에 오가는 글이라 같은 규칙으로 가린다. 되돌릴 수 없으므로 날짜, 금액, 짧은 번호는 가리지 않고, 메신저 이름 뒤의 낱말은 숫자나 기호가 있거나 "아이디"·":"가 붙었을 때만 ID로 본다.
- 파일은 `POST /api/files`(채팅은 `CHAT`, 납품은 `DELIVERY`)로 먼저 올리고, 본인이 올린 비공개 파일만 보낸다. 받는 쪽은 `GET /api/files/{id}/download`로 내려받는다(올린 사람, 그 파일이 오간 방의 당사자, 그 납품을 받은 계약의 당사자만).
- 탈퇴한 상대에게는 메시지와 견적을 보낼 수 없다(6.4).
```

**문서 수정 7** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 7.5 견적과 계약, 둘째 줄

찾을 문장:

```text
- 의뢰인이 수락하면 `quote`가 `ACCEPTED`가 되고, 표준 약관(`resources/contract/terms.md`)을 채운 `contract`(`DRAFT`)가 생긴다.
```

바꿀 문장:

```text
- 의뢰인이 수락하면 `quote`가 `ACCEPTED`가 되고, 표준 약관(`resources/contract/terms.md`)을 채운 `contract`(`DRAFT`)가 생긴다. 계약명은 요청 제목이고, 요청 없는 문의 방이면 "{제작자}님과의 외주"다. 견적의 제작자가 그 방의 제작자인지, 견적이 검토 중(`SENT`)인지는 서비스가 확인한다.
- 한 방에는 끝나지 않은 계약(`DRAFT`, `PENDING_PAYMENT`, `IN_PROGRESS`)을 하나만 둔다. 그동안은 새 견적을 보내거나 수락할 수 없다. 견적 보내기, 수락, 거절은 방 행을, 계약과 마일스톤 처리는 계약 행을 잠그고 READ COMMITTED로 실행한다.
```

**문서 수정 8** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 7.5 견적과 계약, 넷째 줄

찾을 문장:

```text
- 결제 전에는 어느 쪽이든 `CANCELLED`로 취소할 수 있다.
```

바꿀 문장:

```text
- 결제 전에는 어느 쪽이든 `CANCELLED`로 취소할 수 있다.
- 계약 결제는 상품 결제(7.2)와 같은 규칙을 따른다: 바깥 트랜잭션에 합류하지 않고, 계약 행을 잠그고, 승인 뒤 DB가 롤백되면 승인을 취소한다(`PaymentCompensation`). 결제 기록의 `contract_id`가 유일 키라 두 번 결제되지 않는다. 판매자 탈퇴와 겹치면 둘 중 하나만 성공한다(탈퇴는 결제 전 계약을 취소한다).
```

**문서 수정 9** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 7.6, 마지막 줄

찾을 문장:

```text
- 납품 후 7일이 지난 `DELIVERED` 마일스톤을 `auto_approved = true`로 승인한다.
```

바꿀 문장:

```text
- 납품 후 7일이 지난 `DELIVERED` 마일스톤을 `auto_approved = true`로 승인한다. 승인 시각은 납품 후 7일째로 한다(정산 주가 어긋나지 않게). 수정 요청 중에는 세지 않고, 다시 납품하면 7일을 새로 센다. 수동 승인과 겹쳐도 계약 행을 잠가 한 번만 승인된다.
```

**문서 수정 10** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 7.7, 첫 문단

찾을 문장:

```text
사이트 내 알림만 구현한다. 페이지를 열 때 개수를 보여 주며, 폴링하지 않는다. `NotificationService.notify()`는 기반 단계에 만들어 각 기능이 호출하고, 🔔 목록 화면은 외주 단계에 만든다. 화면을 빼더라도 호출 코드에는 영향이 없다.
```

바꿀 문장:

```text
사이트 내 알림만 구현한다. 페이지를 열 때 개수를 보여 주며, 폴링하지 않는다. `NotificationService.notify()`는 기반 단계에 만들어 각 기능이 호출하고, 🔔 목록 화면(`/notifications`, 최근 50개)은 외주 단계에 만든다. 화면을 빼더라도 호출 코드에는 영향이 없다. 상단 메뉴는 화면을 그릴 때만 안 읽은 알림 수와 💬(안 읽은 대화가 있는 방) 표시를 조회한다.
```

**문서 수정 11** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 7.7, 대상 이벤트

찾을 문장:

```text
대상 이벤트: 판매자의 새 주문, 제안 수신과 선택, 견적 수신, 계약 동의와 결제, 납품, 승인, 수정 요청, 새 이슈(판매자에게), 이슈 상태 변경과 새 댓글, 상품 승인과 반려. 일반 채팅 메시지는 알림을 만들지 않고 💬 표시로만 알린다.
```

바꿀 문장:

```text
대상 이벤트: 판매자의 새 주문, 지정 요청 수신, 제안 수신과 선택, 견적 수신과 수락, 계약 동의와 결제와 취소, 납품, 승인(자동 승인은 양쪽에), 수정 요청, 새 이슈(판매자에게), 이슈 상태 변경과 새 댓글과 공개 여부 변경(작성자에게), 상품 승인과 반려. 일반 채팅 메시지는 알림을 만들지 않고 💬 표시로만 알린다.
```

**문서 수정 12** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 8.1 페이지 표, U01 줄 뒤

찾을 문장:

```text
| U01 내 정보 | `/me` | 회원 | 본인 |
```

바꿀 문장:

```text
| U01 내 정보 | `/me` | 회원 | 본인 |
| 알림 (신규) | `/notifications` | 회원 본인 | 본인 |
```

**문서 수정 13** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 11장 표, O02 줄

찾을 문장:

```text
| O02 | 게시판 행을 공개 요청 상세로 연결, 첨부 제거 |
```

바꿀 문장:

```text
| O02 | 게시판 행을 공개 요청 상세로 연결, 첨부 제거. 요청 작성은 탭 대신 `/outsourcing/new`이고 지정·공개는 주소의 `sellerId`로 정한다. 임시 저장, 직거래 금지 동의 체크박스(저장할 곳이 없어 연락처 가림 안내로 대신), "잘 모르겠어요" 플랫폼, "제안 적은순" 정렬 제거 |
```

**문서 수정 14** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 11장 표, O03 줄

찾을 문장:

```text
| O03 | 분쟁 카드 제거 |
```

바꿀 문장:

```text
| O03 | 분쟁 카드, 인증 배지, 평균 응답 시간, 대화 검색, 공유된 파일 목록 제거. 견적 카드의 "수정 요청" 대신 거절, 납품 카드의 승인·수정 요청은 계약 화면으로 연결. 좁은 화면에서는 `/chat`이 목록, `/chat/{id}`가 방이다 |
```

**문서 수정 15** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 11장 표, O04 줄

찾을 문장:

```text
| O04 | 분쟁 신청 버튼, "해지 시 환불 가능" 제거 |
```

바꿀 문장:

```text
| O04 | 분쟁 신청 버튼, "해지 시 환불 가능", 계약 해지 요청, 활동 기록, 계약서 PDF 제거. 결제 전에는 동의·결제·취소 칸을, 계약서는 요약과 전문(펼치기)을 보인다 |
```

**문서 수정 16** · `docs/superpowers/specs/2026-11-07-codemarket-class-build-design.md` · 스펙 15장, 자동 처리 작업 뒤에 한 줄

찾을 문장:

```text
- [ ] **자동 처리 작업.** 서버를 여러 대로 늘리면 매시 작업이 중복 실행된다. 행 잠금으로 결과는 안전하지만 ShedLock 등을 둔다. `orders(status, paid_at)` 인덱스를 Flyway 전환 때 추가한다.
```

바꿀 문장:

```text
- [ ] **자동 처리 작업.** 서버를 여러 대로 늘리면 매시 작업이 중복 실행된다. 행 잠금으로 결과는 안전하지만 ShedLock 등을 둔다. `orders(status, paid_at)` 인덱스를 Flyway 전환 때 추가한다.
- [ ] **외주 채팅 보완.** 방을 처음 열 때 최근 300개만 보이므로 이전 메시지 불러오기를 둔다. 연락처 가림은 파일 이름과 내용, 한글로 쓴 숫자, 이미지 속 연락처를 막지 못하므로 신고와 운영자 확인을 둔다. 💬 안 읽은 방 수는 화면마다 메시지를 세므로 대화가 많아지면 읽은 위치 기준의 집계를 따로 둔다. `milestone(status, delivered_at)` 인덱스를 Flyway 전환 때 추가한다.
```


- [ ] **Step 4: 테스트가 통과하는지 확인한다**

Run: `cd codemarket && ./gradlew test --tests '*DevOutsourcingSampleTest' --tests '*OutsourcingWithdrawalTest'`

Expected: `BUILD SUCCESSFUL`, 4개 통과

- [ ] **Step 5: 전체 테스트를 돌린다**

Run: `cd codemarket && ./gradlew test`

Expected: `BUILD SUCCESSFUL`, 테스트 631개 통과

- [ ] **Step 6: 커밋한다**

```bash
git add codemarket docs
git commit -m "chore: 샘플 외주 데이터를 새 흐름으로 채우고 탈퇴한 판매자를 지정한 요청 마감, 스펙에 외주 규칙 반영"
```
