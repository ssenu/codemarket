package kr.ac.mjc.codemarket.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** U01 설정의 포트폴리오 주소는 비우거나 http(s) 주소만 저장한다. O01은 http(s) 주소만 링크로 그리므로, 잘못 쓰면 저장할 때 알려 준다. */
class SellerPortfolioUrlTest extends IntegrationTestBase {

    @Autowired
    private SellerProfileRepository sellers;

    private Map<String, Object> sellerRequest(String portfolioUrl) {
        Map<String, Object> body = new HashMap<>();
        body.put("sellerType", "INDIVIDUAL");
        body.put("headline", "업무 자동화 전문");
        body.put("bio", "데스크톱 앱을 만듭니다.");
        body.put("portfolioUrl", portfolioUrl);
        body.put("outsourcingAvailable", true);
        body.put("techStack", List.of("Python"));
        return body;
    }

    private ResultActions update(User seller, String portfolioUrl) throws Exception {
        return mvc.perform(patch("/api/me/seller-profile").with(user(testUsers.principal(seller))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(sellerRequest(portfolioUrl))));
    }

    private String storedUrl(User seller) {
        return sellers.findByUserId(seller.getId()).orElseThrow().getPortfolioUrl();
    }

    @ParameterizedTest
    @ValueSource(strings = {"javascript:alert(document.cookie)", "github.com/jihun", "https://", "ftp://example.com/a", "https://exa mple.com"})
    void anAddressThatIsNotAWebLinkIsRefusedWhenSaving(String portfolioUrl) throws Exception {
        User seller = testUsers.createSeller("seller@example.com", "박지훈");

        update(seller, portfolioUrl)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("포트폴리오 주소는 http:// 또는 https://로 시작하는 주소로 써 주세요."));
        assertThat(storedUrl(seller)).isNull();
    }

    @Test
    void registeringAsASellerChecksTheAddressToo() throws Exception {
        User member = testUsers.create("member@example.com", "김민준");

        mvc.perform(post("/api/me/seller-profile").with(user(testUsers.principal(member))).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json(sellerRequest("javascript:alert(1)"))))
                .andExpect(status().isBadRequest());
        assertThat(sellers.existsByUserId(member.getId())).isFalse();
    }

    @Test
    void aWebAddressIsStoredTrimmedAndABlankOneClearsIt() throws Exception {
        User seller = testUsers.createSeller("seller@example.com", "박지훈");

        update(seller, "  HTTPS://github.com/jihun  ").andExpect(status().isOk());
        assertThat(storedUrl(seller)).isEqualTo("HTTPS://github.com/jihun");

        update(seller, "   ").andExpect(status().isOk());
        assertThat(storedUrl(seller)).isNull();
    }
}
