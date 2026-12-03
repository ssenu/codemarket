package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.Signatures;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

/** 잘못된 수수료율(설정 오류)이면 승인 전에 거절한다. 승인도 취소도 일어나지 않는다. */
@TestPropertySource(properties = {"app.fee.outsourcing=10", "app.fee.market=15"})
class InvalidFeeRateTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void anInvalidOutsourcingFeeRateIsRefusedBeforeTheGatewayIsCalled() throws Exception {
        User client = testUsers.create("client@example.com", "김민준");
        User seller = testUsers.createSeller("seller@example.com", "이서연");
        long contractId = outsourcing.draftContract(outsourcing.requestRoom(client, seller, "미용실 예약 앱"));
        for (User party : new User[] {client, seller}) {
            mvc.perform(post("/api/contracts/" + contractId + "/agree").with(user(testUsers.principal(party))).with(csrf())
                            .contentType(MediaType.APPLICATION_JSON).content(Signatures.JSON))
                    .andExpect(status().isOk());
        }

        mvc.perform(post("/api/contracts/" + contractId + "/pay").with(user(testUsers.principal(client))).with(csrf()))
                .andExpect(status().is5xxServerError());

        assertThat(paymentGateway.confirms()).isEmpty();
        assertThat(paymentGateway.refunds()).isEmpty();
        assertThat(jdbc.queryForObject("select status from contract where id = ?", String.class, contractId))
                .isEqualTo(ContractStatus.PENDING_PAYMENT.name());
    }
}
