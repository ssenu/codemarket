package kr.ac.mjc.codemarket.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import kr.ac.mjc.codemarket.ai.dto.EstimateView;
import kr.ac.mjc.codemarket.ai.model.DeveloperLevel;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import org.junit.jupiter.api.Test;

class EstimateViewTest {

    private static EstimateView view(int workDays) {
        return new EstimateView(null, true, "입력", null, workDays * 8, workDays, List.of(), DeveloperLevel.BEGINNER, List.of(),
                List.of(), ProductCategory.ETC, List.of(), null);
    }

    @Test
    void durationIsInDaysBelowTenDaysAndInWeeksFromThenOn() {
        assertThat(view(1).durationText()).isEqualTo("약 1일");
        assertThat(view(9).durationText()).isEqualTo("약 9일");
        assertThat(view(10).durationText()).isEqualTo("약 2주 (10일)");
        assertThat(view(11).durationText()).isEqualTo("약 3주 (11일)");
        assertThat(view(40).durationText()).isEqualTo("약 8주 (40일)");
    }

    @Test
    void recommendationLineComesFromTheRecommendedLevel() {
        assertThat(view(1).recommendation()).isEqualTo("대학생·초급 개발자도 충분히 만들 수 있어요");
    }
}
