package kr.ac.mjc.codemarket.common.dev;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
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
import kr.ac.mjc.codemarket.outsourcing.model.Signature;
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
        LicenseTier excelOne = tier(excelBot, LicenseTierType.KEY, 29_000, 1);
        tier(excelBot, LicenseTierType.KEY, 59_000, 3);
        excelBot.updateMinPrice(29_000);
        ProductVersion excelOld = version(excelBot, jihun, "2.3.0", "CSV로 저장하는 기능을 넣었습니다.", now);
        ProductVersion excelVersion = version(excelBot, jihun, "2.3.1", "매크로 실행 오류와 CSV 한글 깨짐을 고쳤습니다.", now);

        Product shop = product(seoyeon, ProductType.SOURCE, ProductCategory.WEB_TEMPLATE, "Next.js 쇼핑몰 스타터",
                "결제 연동까지 끝낸 쇼핑몰 템플릿", "상품, 장바구니, 결제가 연결된 쇼핑몰 소스코드입니다.", List.of("Next.js", "TypeScript"), now);
        LicenseTier shopPersonal = tier(shop, LicenseTierType.PERSONAL, 89_000, null);
        tier(shop, LicenseTierType.COMMERCIAL, 190_000, null);
        tier(shop, LicenseTierType.EXTENDED, 390_000, null);
        shop.updateMinPrice(89_000);
        version(shop, seoyeon, "1.0.0", "첫 공개 버전입니다.", now);

        Product discordBot = product(haeun, ProductType.SOURCE, ProductCategory.AI_DATA, "디스코드 운영 봇",
                "Python으로 만든 서버 운영 봇", "입장 안내, 경고, 로그를 자동으로 처리합니다.", List.of("Python"), now);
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

    /** 김민준의 저장된 AI 견적: 고정 예시(미용실 예약 앱, 26시간)와 같은 내용. 서비스가 저장하는 것과 같은 JSON과 계산값을 쓴다. */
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
     * 양측 서명(김민준은 손글씨, 이서연은 이름 입력), 결제(10일 전)까지의 기록을 채팅에 남긴다. 결제 전에 보낸 연락처는 가려진 채로 남는다. 김민준은 2단계 납품 소식을 아직 읽지 않았다.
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
        contract.agree(client.getId(), Signature.drawn(sampleSignatureStrokes()), paidAt.minusHours(1));
        messages.save(Message.system(room, "김민준님이 계약서에 서명했습니다."));
        contract.agree(seller.getId(), Signature.typed(seller.getNickname(), seller.getNickname()), paidAt.minusMinutes(30));
        messages.save(Message.system(room, "이서연님이 계약서에 서명했습니다. 양측이 서명해 의뢰인이 결제하면 계약이 시작됩니다."));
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

    /** 샘플 계약의 손글씨 서명. 고리를 그리며 오른쪽으로 나아가는 획 하나와 밑줄 획 하나로, 서명 칸(600×200) 안의 정수 좌표다. */
    private static List<List<Integer>> sampleSignatureStrokes() {
        List<Integer> loops = new ArrayList<>();
        for (double t = 0; t <= 9 * Math.PI; t += 0.12) {
            double radius = 30 + 12 * Math.sin(t * 0.45);
            loops.add((int) Math.round(70 + 14 * t - radius * Math.sin(t)));
            loops.add((int) Math.round(110 - radius * Math.cos(t) * 0.9 + 6 * Math.sin(t * 0.3)));
        }
        List<Integer> underline = new ArrayList<>();
        for (int x = 80; x <= 520; x += 8) {
            underline.add(x);
            underline.add((int) Math.round(168 - 10 * Math.sin((x - 80) / 440.0 * Math.PI)));
        }
        return List.of(loops, underline);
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
