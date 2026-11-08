package kr.ac.mjc.codemarket.common.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import kr.ac.mjc.codemarket.issue.dto.IssueLabels;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.market.dto.ProductOptions;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.Delivery;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.DeliveryRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.LocalDateTime;

/** SVG 아이콘 세트: 화면에 이모지가 남지 않았고, 코드가 쓰는 아이콘 이름이 모두 icons.svg에 있다. */
class IconUsageTest extends IntegrationTestBase {

    /** 이모지와 장식 기호(→ ← ★ ✓ ⚠ ● ○ ✕ ℹ ⌕ ⏳ ⏰ ⓘ 등)가 든 글자 범위. */
    private static final Pattern SYMBOLS = Pattern.compile("[\\x{1F000}-\\x{1FAFF}\\x{2100}-\\x{214F}\\x{2190}-\\x{21FF}\\x{2300}-\\x{23FF}\\x{2460}-\\x{24FF}\\x{25A0}-\\x{25FF}\\x{2600}-\\x{27BF}\\x{2B00}-\\x{2BFF}\\x{FE0F}]");

    private static final Path MAIN = Path.of("src/main");

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private DeliveryRepository deliveries;
    @Autowired
    private TransactionTemplate tx;

    private String html(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private static void assertNoSymbols(String path, String html) {
        Matcher m = SYMBOLS.matcher(html);
        if (m.find()) {
            int at = m.start();
            throw new AssertionError(path + "에 이모지·기호가 남아 있습니다: U+" + Integer.toHexString(html.codePointAt(at)).toUpperCase() + " 근처 \""
                    + html.substring(Math.max(0, at - 30), Math.min(html.length(), at + 30)).replace('\n', ' ') + "\"");
        }
    }

    @Test
    void publicAndSignedInPagesHaveNoEmojiLeft() throws Exception {
        User client = testUsers.create("client@example.com", "김민준");
        User seller = testUsers.createSeller("seller@example.com", "이서연");
        Product product = testProducts.published(seller, "자동화 도구", 10_000);
        long roomId = outsourcing.requestRoom(client, seller, "미용실 예약 앱");
        long contractId = outsourcing.draftContract(roomId);

        for (String path : List.of("/", "/home", "/market", "/products/" + product.getId(), "/products/" + product.getId() + "/issues", "/outsourcing", "/creators/" + seller.getId(), "/ai/estimate", "/ai/estimate?sample")) {
            String page = html(get(path));
            assertNoSymbols(path, page);
            assertThat(page).contains("/images/icons.svg#i-");
        }
        for (String path : List.of("/me", "/chat", "/chat/" + roomId, "/contracts/" + contractId, "/notifications", "/outsourcing/new")) {
            String page = html(get(path).with(user(testUsers.principal(client))));
            assertNoSymbols(path, page);
            assertThat(page).contains("/images/icons.svg#i-");
        }
    }

    @Test
    void sellerFormAndAnInProgressContractHaveNoEmojiLeft() throws Exception {
        User client = testUsers.create("client@example.com", "김민준");
        User seller = testUsers.createSeller("seller@example.com", "이서연");
        long roomId = outsourcing.requestRoom(client, seller, "미용실 예약 앱");
        long contractId = outsourcing.startedContract(roomId);
        tx.executeWithoutResult(status -> {
            Contract contract = contracts.findById(contractId).orElseThrow();
            Milestone first = contract.getMilestones().getFirst();
            first.deliver(LocalDateTime.now(clock));
            deliveries.save(new Delivery(first, "설계 문서를 올렸습니다.", "https://example.com/plan", null));
        });

        String form = html(get("/seller/products/new").with(user(testUsers.principal(seller))));
        assertNoSymbols("/seller/products/new", form);
        String contract = html(get("/contracts/" + contractId).with(user(testUsers.principal(client))));
        assertThat(contract).contains("자동");
        assertNoSymbols("/contracts/" + contractId, contract);
    }

    @Test
    void theIconFileIsPublicAndHasEveryNameTheCodeUses() throws Exception {
        String svg = mvc.perform(get("/images/icons.svg")).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        Set<String> used = new TreeSet<>(List.of(
                "bell", "chat", "ai", "menu", "theme", "x", "arrow-right", "arrow-left", "check", "star", "alert", "lock", "state-open", "box", "download",
                "file", "file-text", "clipboard", "paperclip", "link", "cart", "coins", "calendar", "send", "inbox", "refresh", "tag", "flask", "bug",
                "bulb", "help"));
        for (IssueStatus status : IssueStatus.values()) {
            used.add(IssueLabels.stateIcon(status));
        }
        for (IssueType type : IssueType.values()) {
            used.add(IssueLabels.typeIcon(type));
        }
        for (ProductCategory category : ProductCategory.values()) {
            used.add(ProductOptions.categoryIcon(category));
        }
        used.addAll(literalNamesIn("templates", Pattern.compile("icon[c]?\\('([a-z-]+)'")));
        used.addAll(literalNamesIn("static/js", Pattern.compile("icon\\(\"([a-z-]+)\"")));

        List<String> missing = new ArrayList<>();
        for (String name : used) {
            if (!svg.contains("id=\"i-" + name + "\"")) {
                missing.add(name);
            }
        }
        assertThat(missing).as("icons.svg에 없는 아이콘 이름").isEmpty();
        assertThat(used).hasSizeGreaterThanOrEqualTo(30);
    }

    private static Set<String> literalNamesIn(String folder, Pattern pattern) throws IOException {
        Set<String> names = new TreeSet<>();
        try (Stream<Path> files = Files.walk(MAIN.resolve("resources").resolve(folder))) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                Matcher m = pattern.matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (m.find()) {
                    names.add(m.group(1));
                }
            }
        }
        return names;
    }
}
