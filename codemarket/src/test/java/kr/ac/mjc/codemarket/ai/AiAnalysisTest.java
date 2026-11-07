package kr.ac.mjc.codemarket.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import kr.ac.mjc.codemarket.ai.model.Difficulty;
import kr.ac.mjc.codemarket.ai.service.AiAnalysis;
import kr.ac.mjc.codemarket.ai.service.AiAnalysis.Factor;
import kr.ac.mjc.codemarket.ai.service.AiAnalysis.Feature;
import kr.ac.mjc.codemarket.ai.service.AiAnalysis.Kind;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import org.junit.jupiter.api.Test;

/** AI가 돌려준 값을 다듬는 규칙. 화면과 DB에 들어가기 전에 길이와 개수를 자른다. */
class AiAnalysisTest {

    @Test
    void featuresAreTrimmedEmptyOnesDroppedAndLongTextCutWithoutBreakingEmoji() {
        String longName = "😀".repeat(AiAnalysis.NAME_LENGTH + 5);
        List<Feature> raw = new ArrayList<>(Arrays.asList(
                new Feature("  예약하기  ", "  시간 선택  ", Difficulty.HIGH),
                new Feature("   ", "이름 없음", Difficulty.LOW),
                new Feature("난이도 없음", "", null),
                null,
                new Feature(longName, null, Difficulty.MEDIUM)));

        AiAnalysis analysis = AiAnalysis.estimated(raw, List.of(), ProductCategory.MOBILE, List.of());

        assertThat(analysis.features()).hasSize(2);
        assertThat(analysis.features().get(0)).isEqualTo(new Feature("예약하기", "시간 선택", Difficulty.HIGH));
        Feature cut = analysis.features().get(1);
        assertThat(cut.name()).isEqualTo("😀".repeat(AiAnalysis.NAME_LENGTH));
        assertThat(cut.description()).isEmpty();
        assertThat(analysis.difficulties()).containsExactly(Difficulty.HIGH, Difficulty.MEDIUM);
    }

    @Test
    void countsAreCappedTagsDedupedAndMissingCategoryIsEtc() {
        List<Feature> many = IntStream.range(0, 30).mapToObj(i -> new Feature("기능 " + i, "", Difficulty.LOW)).toList();
        List<Factor> factors = IntStream.range(0, 10).mapToObj(i -> new Factor("요인 " + i, "설명")).toList();
        List<String> tags = List.of(" Flutter ", "flutter", "", "MySQL", "Next.js", "a", "b", "c", "d", "e", "f");

        AiAnalysis analysis = AiAnalysis.estimated(many, factors, null, tags);

        assertThat(analysis.features()).hasSize(AiAnalysis.MAX_FEATURES);
        assertThat(analysis.factors()).hasSize(AiAnalysis.MAX_FACTORS);
        assertThat(analysis.tags()).containsExactly("Flutter", "MySQL", "Next.js", "a", "b", "c", "d", "e");
        assertThat(analysis.category()).isEqualTo(ProductCategory.ETC);
    }

    @Test
    void notRelevantAndRefusedCarryNoEstimate() {
        AiAnalysis notRelevant = AiAnalysis.notRelevant("  오늘 저녁 메뉴는 견적 대상이 아닙니다.  ");
        AiAnalysis blankReason = AiAnalysis.notRelevant("   ");
        AiAnalysis refused = AiAnalysis.refused();

        assertThat(notRelevant.kind()).isEqualTo(Kind.NOT_RELEVANT);
        assertThat(notRelevant.rejectReason()).isEqualTo("오늘 저녁 메뉴는 견적 대상이 아닙니다.");
        assertThat(notRelevant.features()).isEmpty();
        assertThat(blankReason.rejectReason()).isNull();
        assertThat(refused.kind()).isEqualTo(Kind.REFUSED);
        assertThat(refused.rejectReason()).isNull();
        assertThat(refused.features()).isEmpty();
        assertThat(refused.tags()).isEmpty();
    }
}
