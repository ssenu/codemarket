package kr.ac.mjc.codemarket.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import kr.ac.mjc.codemarket.user.service.EmailTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionTemplate;

class MeApiTest extends IntegrationTestBase {

    private static final String EMAIL = "minjun@example.com";
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4};

    @Autowired
    private SellerProfileRepository sellers;
    @Autowired
    private UserRepository users;
    @Autowired
    private StoredFileRepository files;
    @Autowired
    private EmailTokenService emailTokens;
    @Autowired
    private TransactionTemplate tx;

    private MockHttpSession session;

    @BeforeEach
    void logIn() throws Exception {
        testUsers.create(EMAIL, "김민준");
        session = loginSession(EMAIL, TestUsers.PASSWORD);
    }

    private Map<String, Object> sellerRequest() {
        Map<String, Object> body = new HashMap<>();
        body.put("sellerType", "INDIVIDUAL");
        body.put("headline", "업무 자동화 전문");
        body.put("bio", "데스크톱 앱을 만듭니다.");
        body.put("portfolioUrl", "https://github.com/example");
        body.put("outsourcingAvailable", true);
        body.put("priceMin", 500_000);
        body.put("priceMax", 3_000_000);
        body.put("techStack", List.of("Python", "C#"));
        return body;
    }

    @Test
    void anonymousIsRejected() throws Exception {
        mvc.perform(patch("/api/me/profile").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void profileUpdateShowsInHeaderOfSameSession() throws Exception {
        mvc.perform(patch("/api/me/profile").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nickname", "민준이", "bio", "안녕하세요"))))
                .andExpect(status().isOk());

        mvc.perform(get("/home").session(session)).andExpect(content().string(containsString("민준이")));
    }

    @Test
    void nicknameIsValidated() throws Exception {
        mvc.perform(patch("/api/me/profile").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nickname", "가"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void nicknameLengthIsCheckedAfterTrimming() throws Exception {
        mvc.perform(patch("/api/me/profile").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nickname", "가 "))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void nicknameIsStoredTrimmed() throws Exception {
        mvc.perform(patch("/api/me/profile").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nickname", "  민준  "))))
                .andExpect(status().isOk());

        assertThat(users.findByEmail(EMAIL).orElseThrow().getNickname()).isEqualTo("민준");
    }

    @Test
    void avatarMustBeOwnPublicFile() throws Exception {
        testUsers.create("other@example.com", "다른회원");
        MockHttpSession other = loginSession("other@example.com", TestUsers.PASSWORD);
        mvc.perform(multipart("/api/files").file(new MockMultipartFile("file", "a.png", "image/png", PNG))
                .param("purpose", "AVATAR").session(other).with(csrf())).andExpect(status().isOk());
        long othersFile = files.findAll().getFirst().getId();

        mvc.perform(patch("/api/me/profile").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nickname", "민준이", "avatarFileId", othersFile))))
                .andExpect(status().isBadRequest());

        mvc.perform(patch("/api/me/profile").session(other).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("nickname", "다른회원", "avatarFileId", othersFile))))
                .andExpect(status().isOk());
    }

    @Test
    void passwordChangeChecksCurrentAndPolicy() throws Exception {
        mvc.perform(patch("/api/me/password").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("currentPassword", "wrong-password1", "newPassword", "newpassword34"))))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/me/password").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("currentPassword", TestUsers.PASSWORD, "newPassword", "weak"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void passwordChangeEndsOtherSessionsOnly() throws Exception {
        MockHttpSession otherDevice = loginSession(EMAIL, TestUsers.PASSWORD);

        mvc.perform(patch("/api/me/password").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("currentPassword", TestUsers.PASSWORD, "newPassword", "newpassword34"))))
                .andExpect(status().isOk());

        mvc.perform(get("/me").session(otherDevice)).andExpect(redirectedUrl("/login?expired"));
        int current = mvc.perform(get("/me").session(session)).andReturn().getResponse().getStatus();
        assertThat(current).isNotEqualTo(302);

        mvc.perform(post("/login").param("email", EMAIL).param("password", "newpassword34").with(csrf()))
                .andExpect(authenticated());
    }

    @Test
    void passwordChangeRevokesOutstandingResetLink() throws Exception {
        emailTokens.issuePasswordReset(EMAIL, "127.0.0.1");
        Matcher matcher = Pattern.compile("/password/reset\\?token=([\\w-]+)").matcher(mail.lastTo(EMAIL).text());
        assertThat(matcher.find()).isTrue();
        String token = matcher.group(1);

        mvc.perform(patch("/api/me/password").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("currentPassword", TestUsers.PASSWORD, "newPassword", "newpassword34"))))
                .andExpect(status().isOk());

        mvc.perform(post("/api/auth/password/reset").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("token", token, "newPassword", "another1234"))))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/login").param("email", EMAIL).param("password", "newpassword34").with(csrf()))
                .andExpect(authenticated());
    }

    @Test
    void sellerRegistrationOpensSellerAreaInSameSession() throws Exception {
        mvc.perform(get("/seller").session(session)).andExpect(status().isForbidden());

        mvc.perform(post("/api/me/seller-profile").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(sellerRequest())))
                .andExpect(status().isOk());

        int status = mvc.perform(get("/seller").session(session)).andReturn().getResponse().getStatus();
        assertThat(status).isNotEqualTo(403);
        tx.executeWithoutResult(t -> {
            SellerProfile profile = sellers.findAll().getFirst();
            assertThat(profile.getHeadline()).isEqualTo("업무 자동화 전문");
            assertThat(profile.getTechStack()).containsExactly("Python", "C#");
        });
    }

    @Test
    void sellerCannotRegisterTwice() throws Exception {
        mvc.perform(post("/api/me/seller-profile").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(sellerRequest()))).andExpect(status().isOk());
        mvc.perform(post("/api/me/seller-profile").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(sellerRequest()))).andExpect(status().isConflict());
    }

    @Test
    void sellerProfileCanBeUpdatedOnlyAfterRegistration() throws Exception {
        Map<String, Object> changed = sellerRequest();
        changed.put("headline", "웹 개발");
        changed.put("sellerType", "BUSINESS");

        mvc.perform(patch("/api/me/seller-profile").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(changed))).andExpect(status().isNotFound());

        mvc.perform(post("/api/me/seller-profile").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(sellerRequest()))).andExpect(status().isOk());
        mvc.perform(patch("/api/me/seller-profile").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(changed))).andExpect(status().isOk());

        assertThat(sellers.findAll().getFirst().getHeadline()).isEqualTo("웹 개발");
    }

    @Test
    void sellerPriceRangeIsChecked() throws Exception {
        Map<String, Object> bad = sellerRequest();
        bad.put("priceMin", 3_000_000);
        bad.put("priceMax", 500_000);
        mvc.perform(post("/api/me/seller-profile").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(bad))).andExpect(status().isBadRequest());
    }
}
