package kr.ac.mjc.codemarket.outsourcing;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.Delivery;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.DeliveryRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/** 채팅·납품 파일(스펙 8.2, 10장): 내가 올린 비공개 파일만 보내고, 대화·계약 당사자만 첨부 파일로 내려받는다. */
class ChatFileTest extends IntegrationTestBase {

    private static final byte[] CONTENT = "요구사항 문서".getBytes(StandardCharsets.UTF_8);

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private DeliveryRepository deliveries;
    @Autowired
    private StoredFileRepository files;
    @Autowired
    private TransactionTemplate tx;

    private User client;
    private User seller;
    private User outsider;
    private long roomId;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "이서연");
        outsider = testUsers.create("outsider@example.com", "윤서준");
        roomId = outsourcing.inquiryRoom(client, seller);
    }

    private long upload(User as, String purpose) throws Exception {
        String body = mvc.perform(multipart("/api/files").file(new MockMultipartFile("file", "요구사항.pdf", "application/pdf", CONTENT))
                        .param("purpose", purpose).with(user(testUsers.principal(as))).with(csrf()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return ((Number) JsonPath.read(body, "$.data.id")).longValue();
    }

    private ResultActions sendFile(User as, long fileId) throws Exception {
        return mvc.perform(post("/api/chat/rooms/" + roomId + "/messages").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("fileId", fileId))));
    }

    private ResultActions download(User as, long fileId) throws Exception {
        return mvc.perform(get("/api/files/" + fileId + "/download").with(user(testUsers.principal(as))));
    }

    @Test
    void aFileSentInChatIsDownloadedByBothPartiesOnly() throws Exception {
        long fileId = upload(client, "CHAT");
        download(seller, fileId).andExpect(status().isNotFound());

        sendFile(client, fileId).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.type").value("FILE"))
                .andExpect(jsonPath("$.data.file.name").value("요구사항.pdf"))
                .andExpect(jsonPath("$.data.file.url").value("/api/files/" + fileId + "/download"));

        for (User party : new User[] {client, seller}) {
            download(party, fileId).andExpect(status().isOk())
                    .andExpect(header().string("Content-Disposition", startsWith("attachment;")))
                    .andExpect(header().string("Content-Disposition", containsString("UTF-8''")))
                    .andExpect(content().bytes(CONTENT));
        }
        download(outsider, fileId).andExpect(status().isNotFound());
        download(testUsers.createAdmin("admin@example.com", "운영자"), fileId).andExpect(status().isNotFound());
        mvc.perform(get("/api/files/" + fileId + "/download")).andExpect(status().isUnauthorized());
    }

    @Test
    void onlyYourOwnPrivateUploadCanBeSent() throws Exception {
        long sellersFile = upload(seller, "CHAT");
        StoredFile publicImage = testProducts.image(client);

        sendFile(client, sellersFile).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("보낼 수 없는 파일입니다. 다시 올려 주세요."));
        sendFile(client, publicImage.getId()).andExpect(status().isBadRequest());
        sendFile(client, 999_999).andExpect(status().isBadRequest());
        download(client, publicImage.getId()).andExpect(status().isNotFound());
    }

    @Test
    void deliveredFilesAreForThePartiesOfThatContract() throws Exception {
        long contractId = outsourcing.paidContract(roomId);
        long fileId = upload(seller, "DELIVERY");
        tx.executeWithoutResult(status -> {
            Contract contract = contracts.findById(contractId).orElseThrow();
            deliveries.save(new Delivery(contract.getMilestones().getFirst(), "설계 문서입니다", null, files.findById(fileId).orElseThrow()));
        });

        download(client, fileId).andExpect(status().isOk()).andExpect(content().bytes(CONTENT));
        download(outsider, fileId).andExpect(status().isNotFound());
    }
}
