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
 * 사용자가 쓴 값은 한 번에 채워 넣으므로 값 안의 {{...}}는 다시 바뀌지 않는다. 줄바꿈은 목록 모양을 깨지 않게 공백으로 바꾸고, 마크다운 기호는 \로 이스케이프해 링크·이미지·제목·마스킹 표시(***)가 글자 그대로 보이게 한다.
 */
@Component
public class ContractTerms {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{(\\w+)}}");

    /** CommonMark가 \ 뒤에서 글자로만 읽는 ASCII 기호. &는 엔티티(&#35; 등)를 막는다. */
    private static final Pattern MARKDOWN_PUNCTUATION = Pattern.compile("([\\\\`*_{}\\[\\]()<>#+\\-.!|~&])");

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
        return value == null ? "" : MARKDOWN_PUNCTUATION.matcher(value.replaceAll("\\s+", " ").strip()).replaceAll("\\\\$1");
    }
}
