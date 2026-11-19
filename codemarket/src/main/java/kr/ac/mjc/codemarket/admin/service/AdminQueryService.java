package kr.ac.mjc.codemarket.admin.service;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import kr.ac.mjc.codemarket.admin.dto.AdminSummary;
import kr.ac.mjc.codemarket.admin.dto.MemberPage;
import kr.ac.mjc.codemarket.admin.dto.MemberRow;
import kr.ac.mjc.codemarket.admin.dto.PageLink;
import kr.ac.mjc.codemarket.admin.dto.ReviewItem;
import kr.ac.mjc.codemarket.admin.repository.AdminOrderRepository;
import kr.ac.mjc.codemarket.admin.repository.AdminProductRepository;
import kr.ac.mjc.codemarket.admin.repository.AdminUserRepository;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 관리자 화면(X01)의 조회. 요약 숫자, 상품 심사 대기열, 회원 목록. */
@Service
@Transactional(readOnly = true)
public class AdminQueryService {

    static final int MEMBERS_PER_PAGE = 20;
    private static final int PAGE_WINDOW = 5;

    private final AdminProductRepository products;
    private final AdminUserRepository users;
    private final AdminOrderRepository orders;
    private final Clock clock;

    public AdminQueryService(AdminProductRepository products, AdminUserRepository users, AdminOrderRepository orders, Clock clock) {
        this.products = products;
        this.users = users;
        this.orders = orders;
        this.clock = clock;
    }

    /** 이번 주는 월요일 0시부터다. */
    public AdminSummary summary() {
        LocalDateTime weekStart = LocalDate.now(clock).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay();
        return new AdminSummary(products.countByStatus(ProductStatus.IN_REVIEW), users.countAll(), orders.countPaidSince(weekStart));
    }

    public List<ReviewItem> reviewQueue() {
        LocalDateTime now = LocalDateTime.now(clock);
        return products.findReviewQueue().stream().map(p -> reviewItem(p, now)).toList();
    }

    private static ReviewItem reviewItem(Product product, LocalDateTime now) {
        return new ReviewItem(product.getId(), product.getTitle(), product.getType() == ProductType.EXECUTABLE,
                product.getSeller().getNickname(), product.getPublishedAt() != null, product.getUpdatedAt(),
                waiting(Duration.between(product.getUpdatedAt(), now)));
    }

    /** 1시간 미만, N시간(48시간 미만), N일. */
    static String waiting(Duration duration) {
        long hours = duration.toHours();
        if (hours < 1) {
            return "1시간 미만";
        }
        if (hours < 48) {
            return hours + "시간";
        }
        return duration.toDays() + "일";
    }

    /** page는 1부터 센다. 범위를 벗어나면 가까운 끝 페이지로 맞춘다. */
    public MemberPage members(int page) {
        long total = users.countAll();
        int totalPages = (int) Math.max(1, (total + MEMBERS_PER_PAGE - 1) / MEMBERS_PER_PAGE);
        int current = Math.clamp(page, 1, totalPages);
        Page<User> result = users.findPage(PageRequest.of(current - 1, MEMBERS_PER_PAGE));
        List<MemberRow> rows = result.getContent().stream().map(AdminQueryService::memberRow).toList();

        List<PageLink> pages = new ArrayList<>();
        if (totalPages > 1) {
            int start = Math.max(1, Math.min(current - PAGE_WINDOW / 2, totalPages - PAGE_WINDOW + 1));
            int end = Math.min(totalPages, start + PAGE_WINDOW - 1);
            for (int n = start; n <= end; n++) {
                pages.add(new PageLink(n, memberUrl(n), n == current));
            }
        }
        return new MemberPage(rows, result.getTotalElements(), pages, current > 1 ? memberUrl(current - 1) : null,
                current < totalPages ? memberUrl(current + 1) : null);
    }

    private static String memberUrl(int page) {
        return "/admin?page=" + page + "#members";
    }

    private static MemberRow memberRow(User user) {
        return new MemberRow(user.getId(), user.getNickname(), maskEmail(user.getEmail()), user.isAdmin(), user.isActive(),
                user.getCreatedAt().toLocalDate());
    }

    /** kim@example.com은 k***@example.com이다. 탈퇴 회원은 이메일이 없어 빈 문자열이다. */
    static String maskEmail(String email) {
        if (email == null || email.isEmpty()) {
            return "";
        }
        int at = email.indexOf('@');
        String first = new String(Character.toChars(email.codePointAt(0)));
        return at <= 0 ? first + "***" : first + "***" + email.substring(at);
    }
}
