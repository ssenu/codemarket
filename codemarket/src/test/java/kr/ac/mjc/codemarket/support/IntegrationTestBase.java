package kr.ac.mjc.codemarket.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import kr.ac.mjc.codemarket.ai.service.AiCallGuard;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

/** 실제 MySQL과 Security 필터를 쓰는 통합 테스트의 기본 클래스. 테스트마다 DB를 비운다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestSupportConfig.class)
public abstract class IntegrationTestBase {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected MutableClock clock;

    @Autowired
    protected TestUsers testUsers;

    @Autowired
    protected TestProducts testProducts;

    @Autowired
    protected TestIssues testIssues;

    @Autowired
    protected FakeMailGateway mail;

    @Autowired
    protected FakePaymentGateway paymentGateway;

    @Autowired
    protected FakeAiEstimator ai;

    @Autowired
    private AiCallGuard aiCallGuard;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @BeforeEach
    void resetState() {
        databaseCleaner.clean();
        clock.reset();
        mail.clear();
        paymentGateway.clear();
        ai.reset();
        aiCallGuard.clear();
    }

    protected String json(Object value) {
        return jsonMapper.writeValueAsString(value);
    }

    /** 실제 로그인 폼으로 로그인하고 세션을 돌려준다. 세션을 끊는 동작을 시험할 때 쓴다. */
    protected MockHttpSession loginSession(String email, String password) throws Exception {
        return (MockHttpSession) mvc.perform(post("/login").param("email", email).param("password", password).with(csrf()))
                .andReturn().getRequest().getSession(false);
    }
}
