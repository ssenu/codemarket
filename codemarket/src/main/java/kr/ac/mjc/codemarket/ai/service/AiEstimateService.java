package kr.ac.mjc.codemarket.ai.service;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import kr.ac.mjc.codemarket.ai.dto.AiRequests.EstimateRequest;
import kr.ac.mjc.codemarket.ai.dto.EstimateResult;
import kr.ac.mjc.codemarket.ai.model.AiEstimate;
import kr.ac.mjc.codemarket.ai.repository.AiEstimateRepository;
import kr.ac.mjc.codemarket.ai.service.EstimateCalculator.Estimate;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.security.Hashes;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * AI 견적 만들기(스펙 7.4). 하루 횟수 확인 → AI 분석 → 서버 계산 → 저장 순서다.
 * <ul>
 *   <li>하루 횟수는 오늘(Asia/Seoul 0시부터) 저장된 견적 수로 센다. 비회원은 IP 해시 기준 3회, 회원은 20회(app.ai.daily-limit).</li>
 *   <li>관련 없는 설명(NOT_RELEVANT)과 AI의 거절(REFUSED)은 저장하지 않고 안내 문구만 돌려준다.</li>
 *   <li>AI를 쓸 수 없으면(AiUnavailableException) 고정 예시(SAMPLE)를 보여 준다. 저장하지 않고 횟수에도 넣지 않는다.</li>
 *   <li>AI 호출(최대 60초 × 2회)은 트랜잭션 밖에서 하고, 저장만 짧은 트랜잭션으로 한다. DB 연결을 붙잡고 기다리지 않는다.</li>
 *   <li>동시 요청과 저장되지 않는 호출의 반복은 AiCallGuard가 막는다.</li>
 * </ul>
 */
@Service
public class AiEstimateService {

    public enum Kind {
        SAVED, SAMPLE, REJECTED, REFUSED
    }

    /** estimateId는 SAVED일 때만, notice는 REJECTED·REFUSED일 때만 있다. */
    public record Outcome(Kind kind, Long estimateId, String notice) {
    }

    /** 오늘 쓴 횟수. 화면의 "오늘 N회 남음"에 쓴다. */
    public record Usage(boolean member, int limit, int used) {
        public int remaining() {
            return Math.max(0, limit - used);
        }
    }

    private static final Logger log = LoggerFactory.getLogger(AiEstimateService.class);

    static final String REFUSED_NOTICE = "이 설명으로는 견적을 낼 수 없어요. 만들고 싶은 프로그램의 기능을 중심으로 다시 적어 주세요.";
    static final String REJECTED_PREFIX = "견적을 낼 수 있는 설명이 아니에요. ";
    static final String REJECTED_DEFAULT = "만들고 싶은 프로그램이 무엇을 하는지 적어 주세요.";

    private final AiEstimator estimator;
    private final EstimateCalculator calculator;
    private final AiEstimateRepository estimates;
    private final UserRepository users;
    private final AiCallGuard guard;
    private final AppProperties properties;
    private final JsonMapper jsonMapper;
    private final TransactionTemplate tx;
    private final Clock clock;

    public AiEstimateService(AiEstimator estimator, EstimateCalculator calculator, AiEstimateRepository estimates,
            UserRepository users, AiCallGuard guard, AppProperties properties, JsonMapper jsonMapper, TransactionTemplate tx,
            Clock clock) {
        this.estimator = estimator;
        this.calculator = calculator;
        this.estimates = estimates;
        this.users = users;
        this.guard = guard;
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        this.tx = tx;
        this.clock = clock;
    }

    /** userId는 비회원이면 null, clientIp는 요청의 원격 주소다(IP는 해시로만 저장한다). */
    public Outcome estimate(EstimateRequest request, Long userId, String clientIp) {
        String input = request.input().strip();
        String ipHash = ipHash(clientIp);
        boolean member = userId != null;
        String subject = member ? "user:" + userId : "ip:" + ipHash;
        LocalDate today = LocalDate.now(clock);
        int limit = limit(member);

        try (AiCallGuard.Permit permit = guard.enter(subject, today, limit)) {
            if (used(userId, ipHash, today) >= limit) {
                throw BusinessException.tooManyRequests(limitMessage(member));
            }
            AiAnalysis analysis;
            try {
                analysis = estimator.analyze(input, request.platform());
                guard.recordCall(today);
            } catch (AiUnavailableException e) {
                if (e.callAttempted()) {
                    guard.recordCall(today);
                    guard.recordUnsaved(subject, today);
                    // 요금이 나갔을 수 있는 실패. 메시지에는 안전한 사실(예외 이름, 상태 코드, 요청 id)만 있다. 예외 객체는 남기지 않는다.
                    log.warn("AI 견적 실패, 고정 예시로 대신함: {}", e.getMessage());
                }
                return new Outcome(Kind.SAMPLE, null, null);
            }
            return switch (analysis.kind()) {
                case NOT_RELEVANT -> {
                    guard.recordUnsaved(subject, today);
                    String reason = analysis.rejectReason() == null ? REJECTED_DEFAULT : analysis.rejectReason();
                    yield new Outcome(Kind.REJECTED, null, REJECTED_PREFIX + reason);
                }
                case REFUSED -> {
                    guard.recordUnsaved(subject, today);
                    yield new Outcome(Kind.REFUSED, null, REFUSED_NOTICE);
                }
                case ESTIMATED -> {
                    if (analysis.features().isEmpty()) {
                        // 형식은 맞지만 기능이 하나도 없는 응답. 계산할 수 없으니 실패와 같이 다룬다.
                        guard.recordUnsaved(subject, today);
                        log.warn("AI 견적 응답에 기능이 없어 고정 예시로 대신함");
                        yield new Outcome(Kind.SAMPLE, null, null);
                    }
                    yield new Outcome(Kind.SAVED, saveCounted(subject, today, userId, ipHash, input, request.platform(), analysis), null);
                }
            };
        }
    }

    public Usage usage(Long userId, String clientIp) {
        boolean member = userId != null;
        long used = used(userId, ipHash(clientIp), LocalDate.now(clock));
        return new Usage(member, limit(member), (int) Math.min(used, Integer.MAX_VALUE));
    }

    /** 저장이 실패해도 요금은 이미 나갔으므로 저장되지 않은 호출로 센 뒤 예외를 그대로 던진다. */
    private long saveCounted(String subject, LocalDate today, Long userId, String ipHash, String input, Platform platform,
            AiAnalysis analysis) {
        try {
            return save(userId, ipHash, input, platform, analysis);
        } catch (RuntimeException e) {
            guard.recordUnsaved(subject, today);
            throw e;
        }
    }

    private long save(Long userId, String ipHash, String input, Platform platform, AiAnalysis analysis) {
        Estimate numbers = calculator.calculate(analysis.difficulties());
        String result = jsonMapper.writeValueAsString(EstimateResult.of(analysis));
        Long id = tx.execute(status -> {
            User user = userId == null ? null : users.getReferenceById(userId);
            return estimates.save(new AiEstimate(user, ipHash, input, platform == null ? null : platform.name(), result,
                    numbers.minPrice(), numbers.maxPrice(), numbers.minWeeks(), numbers.maxWeeks())).getId();
        });
        return id;
    }

    private long used(Long userId, String ipHash, LocalDate today) {
        LocalDateTime from = today.atStartOfDay();
        return userId != null
                ? estimates.countByUserIdAndCreatedAtGreaterThanEqual(userId, from)
                : estimates.countByUserIsNullAndIpHashAndCreatedAtGreaterThanEqual(ipHash, from);
    }

    private int limit(boolean member) {
        return member ? properties.ai().dailyLimit().member() : properties.ai().dailyLimit().guest();
    }

    private String limitMessage(boolean member) {
        AppProperties.Ai.DailyLimit limits = properties.ai().dailyLimit();
        return member
                ? "AI 견적은 하루 " + limits.member() + "회까지 쓸 수 있습니다. 내일 다시 이용해 주세요."
                : "비회원은 AI 견적을 하루 " + limits.guest() + "회까지 쓸 수 있습니다. 로그인하면 하루 " + limits.member() + "회까지 쓸 수 있어요.";
    }

    /**
     * 이메일 발송 제한(EmailTokenService)과 같은 방식: 설정의 hash-salt를 앞에 붙인 SHA-256.
     * IPv6는 한 사용자가 /64 대역 전체를 쓸 수 있어 주소마다 따로 세면 한도가 의미가 없으므로 앞 64비트만 남기고 센다.
     * IPv4와 IPv4-mapped IPv6(::ffff:1.2.3.4)는 주소 하나씩 센다. getRemoteAddr()은 숫자 주소만 주므로 DNS 조회는 일어나지 않는다.
     */
    private String ipHash(String clientIp) {
        return Hashes.sha256Hex(properties.security().hashSalt() + budgetKey(clientIp));
    }

    static String budgetKey(String clientIp) {
        if (clientIp == null || clientIp.indexOf(':') < 0) {
            return clientIp;
        }
        int zone = clientIp.indexOf('%');
        String literal = zone < 0 ? clientIp : clientIp.substring(0, zone);
        if (!isNumericIpv6(literal)) {
            // 숫자 주소가 아니면 InetAddress.getByName이 이름 조회를 할 수 있으므로 부르지 않는다.
            return clientIp;
        }
        try {
            InetAddress address = InetAddress.getByName(literal);
            if (address instanceof Inet6Address) {
                byte[] bytes = address.getAddress();
                Arrays.fill(bytes, 8, 16, (byte) 0);
                return InetAddress.getByAddress(bytes).getHostAddress() + "/64";
            }
            return address.getHostAddress();
        } catch (UnknownHostException | RuntimeException e) {
            return clientIp;
        }
    }

    private static boolean isNumericIpv6(String s) {
        if (s.isEmpty() || !(Character.digit(s.charAt(0), 16) >= 0 || s.charAt(0) == ':')) {
            return false;
        }
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.digit(c, 16) < 0 && c != ':' && c != '.') {
                return false;
            }
        }
        return true;
    }
}
