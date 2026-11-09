package kr.ac.mjc.codemarket.market.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import org.junit.jupiter.api.Test;

class MarketQueryTest {

    @Test
    void unknownValuesAreDroppedInsteadOfFailing() {
        MarketQuery query = MarketQuery.from(" 엑셀 ", List.of("AUTOMATION", "NOPE", "AUTOMATION"), List.of("SOURCE", "BOTH"),
                "1000", "-5", List.of("Windows", "Amiga"), List.of(" Python ", ""), "price", "0");

        assertThat(query.q()).isEqualTo("엑셀");
        assertThat(query.categories()).containsExactly(ProductCategory.AUTOMATION);
        assertThat(query.types()).containsExactly(ProductType.SOURCE);
        assertThat(query.minPrice()).isEqualTo(1000);
        assertThat(query.maxPrice()).isNull();
        assertThat(query.operatingSystems()).containsExactly("Windows");
        assertThat(query.techStack()).containsExactly("Python");
        assertThat(query.sort()).isEqualTo(MarketQuery.SortOption.PRICE);
        assertThat(query.page()).isEqualTo(1);
    }

    @Test
    void missingValuesMeanNoFilter() {
        MarketQuery query = MarketQuery.empty();
        assertThat(query.q()).isNull();
        assertThat(query.categories()).isEmpty();
        assertThat(query.sort()).isEqualTo(MarketQuery.SortOption.POPULAR);
        assertThat(query.url()).isEqualTo("/market");
        assertThat(MarketQuery.from(null, null, null, "abc", null, null, null, "unknown", "x").url()).isEqualTo("/market");
    }

    @Test
    void urlKeepsEveryConditionAndChangesOnlyThePage() {
        MarketQuery query = MarketQuery.from("엑셀", List.of("AUTOMATION"), List.of("SOURCE"), "1000", null, List.of("Windows"),
                List.of("Python"), "price", "3");

        String base = "/market?q=%EC%97%91%EC%85%80&category=AUTOMATION&type=SOURCE&minPrice=1000&os=Windows&tech=Python&sort=price";
        assertThat(query.url()).isEqualTo(base + "&page=3");
        assertThat(query.urlForPage(1)).isEqualTo(base);
        assertThat(query.urlForPage(4)).isEqualTo(base + "&page=4");
    }

    @Test
    void removingOneConditionGoesBackToFirstPage() {
        MarketQuery query = MarketQuery.from(null, List.of("AUTOMATION", "GAME"), null, null, null, null, null, null, "2");
        assertThat(query.urlWithout("category", "AUTOMATION")).isEqualTo("/market?category=GAME");
    }

    @Test
    void specialCharactersAreEncoded() {
        MarketQuery query = MarketQuery.from("C++ & Java", null, null, null, null, null, List.of("C#"), null, null);
        assertThat(query.url()).isEqualTo("/market?q=C%2B%2B+%26+Java&tech=C%23");
    }

    @Test
    void longSearchIsCutAndPageIsCapped() {
        MarketQuery query = MarketQuery.from("가".repeat(150), null, null, null, null, null, null, null, "999999");
        assertThat(query.q()).hasSize(100);
        assertThat(query.page()).isEqualTo(1000);
    }

    @Test
    void freeFilterIsReadFromTheUrlAndKeptInEveryLink() {
        MarketQuery query = MarketQuery.from(null, List.of("GAME"), null, null, null, null, null, "price", "2", "true");
        assertThat(query.free()).isTrue();
        assertThat(query.url()).isEqualTo("/market?category=GAME&free=true&sort=price&page=2");
        assertThat(query.urlForPage(1)).isEqualTo("/market?category=GAME&free=true&sort=price");
        assertThat(query.urlWithout("free", "true")).isEqualTo("/market?category=GAME&sort=price");
        assertThat(query.urlWithout("category", "GAME")).isEqualTo("/market?free=true&sort=price");
        assertThat(MarketQuery.from(null, null, null, null, null, null, null, null, null, "yes").free()).isFalse();
        assertThat(MarketQuery.from(null, null, null, null, null, null, null, null, null, null).free()).isFalse();
    }
}
