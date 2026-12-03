package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.Signatures;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

/** 계약서 서명(POST /api/contracts/{id}/agree)은 서명을 확인해 계약에 남긴다. */
class ContractSignatureTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private JdbcTemplate jdbc;

    private User client;
    private User seller;
    private long contractId;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "이서연");
        contractId = outsourcing.draftContract(outsourcing.requestRoom(client, seller, "미용실 예약 앱"));
    }

    private ResultActions sign(User as, String body) throws Exception {
        return mvc.perform(post("/api/contracts/" + contractId + "/agree").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private Map<String, Object> row() {
        return jdbc.queryForMap("select status, client_agreed_at, client_signature_type, client_signature, seller_agreed_at,"
                + " seller_signature_type, seller_signature from contract where id = ?", contractId);
    }

    @Test
    void aDrawnSignatureIsStoredAsAnSvgPath() throws Exception {
        sign(client, Signatures.JSON).andExpect(status().isOk());

        Map<String, Object> row = row();
        assertThat(row.get("client_signature_type")).isEqualTo("DRAWN");
        assertThat(row.get("client_signature")).isEqualTo(Signatures.PATH);
        assertThat(row.get("client_agreed_at")).isNotNull();
        assertThat(row.get("seller_signature")).isNull();
        assertThat(row.get("status")).isEqualTo("DRAFT");
    }

    @Test
    void aTypedSignatureKeepsTheNameWithoutSurroundingSpaces() throws Exception {
        sign(seller, "{\"typedName\":\"  이서연 \"}").andExpect(status().isOk());

        Map<String, Object> row = row();
        assertThat(row.get("seller_signature_type")).isEqualTo("TYPED");
        assertThat(row.get("seller_signature")).isEqualTo("이서연");
        assertThat(row.get("seller_agreed_at")).isNotNull();
    }

    @Test
    void bothSignaturesMakeTheContractWaitForPayment() throws Exception {
        sign(client, Signatures.JSON).andExpect(status().isOk());
        sign(seller, "{\"typedName\":\"이서연\"}").andExpect(status().isOk());

        assertThat(row().get("status")).isEqualTo("PENDING_PAYMENT");
    }

    @Test
    void anUnusableSignatureIsRefusedAndNothingIsSigned() throws Exception {
        sign(client, "").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("입력값을 확인해 주세요."));
        sign(client, "{}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("서명을 써 주세요."));
        sign(client, "{\"strokes\":[]}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("서명을 써 주세요."));
        sign(client, "{\"strokes\":[[0,0,30,0]]}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("서명을 조금 더 크게 써 주세요."));
        sign(client, "{\"strokes\":[[0,0,700,0]]}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("서명 좌표가 올바르지 않습니다."));
        sign(client, "{\"typedName\":\"이서연\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("계약서에 적힌 이름(김민준)을 그대로 입력해 주세요."));

        Map<String, Object> row = row();
        assertThat(row.get("client_agreed_at")).isNull();
        assertThat(row.get("client_signature")).isNull();
        assertThat(row.get("client_signature_type")).isNull();
    }

    @Test
    void someoneOutsideTheContractCannotSign() throws Exception {
        sign(testUsers.create("outsider@example.com", "윤서준"), Signatures.JSON).andExpect(status().isNotFound());
    }
}
