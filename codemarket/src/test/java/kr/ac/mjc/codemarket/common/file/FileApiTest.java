package kr.ac.mjc.codemarket.common.file;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Arrays;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

class FileApiTest extends IntegrationTestBase {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4};

    @Autowired
    private StoredFileRepository files;

    private ResultActions upload(User owner, String purpose, String name, String type, byte[] bytes) throws Exception {
        return mvc.perform(multipart("/api/files")
                .file(new MockMultipartFile("file", name, type, bytes))
                .param("purpose", purpose)
                .with(user(testUsers.principal(owner)))
                .with(csrf()));
    }

    @Test
    void anonymousCannotUpload() throws Exception {
        mvc.perform(multipart("/api/files").file(new MockMultipartFile("file", "a.png", "image/png", PNG)).param("purpose", "AVATAR").with(csrf()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void publicImageCanBeReadByAnyone() throws Exception {
        User owner = testUsers.create("owner@example.com", "회원");
        upload(owner, "AVATAR", "me.png", "image/png", PNG)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.originalName").value("me.png"))
                .andExpect(jsonPath("$.data.url", startsWith("/files/")));

        StoredFile stored = files.findAll().getFirst();
        assertThat(stored.isPublicFile()).isTrue();
        assertThat(stored.getStorageKey()).doesNotContain("me");

        mvc.perform(get("/files/" + stored.getId()))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().bytes(PNG));
    }

    @Test
    void contentTypeComesFromFileNotClient() throws Exception {
        User owner = testUsers.create("owner@example.com", "회원");
        upload(owner, "AVATAR", "page.html", "text/html", "<script>alert(1)</script>".getBytes()).andExpect(status().isBadRequest());
        upload(owner, "AVATAR", "fake.png", "image/png", "not an image".getBytes()).andExpect(status().isBadRequest());
        upload(owner, "AVATAR", "real.txt", "text/plain", PNG).andExpect(status().isOk());
        assertThat(files.findAll().getFirst().getContentType()).isEqualTo("image/png");
    }

    @Test
    void imagesOverFiveMegabytesAreRejected() throws Exception {
        User owner = testUsers.create("owner@example.com", "회원");
        byte[] big = Arrays.copyOf(PNG, 5 * 1024 * 1024 + 1);
        upload(owner, "SCREENSHOT", "big.png", "image/png", big)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("파일이 너무 큽니다. 최대 5MB까지 올릴 수 있습니다."));
    }

    @Test
    void privateFileIsNotServedPublicly() throws Exception {
        User owner = testUsers.create("owner@example.com", "회원");
        upload(owner, "CHAT", "notes.txt", "text/plain", "hello".getBytes())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.url").doesNotExist());

        StoredFile stored = files.findAll().getFirst();
        assertThat(stored.isPublicFile()).isFalse();
        mvc.perform(get("/files/" + stored.getId())).andExpect(status().isNotFound());
    }

    @Test
    void productFilesAreForSellersOnly() throws Exception {
        User buyer = testUsers.create("buyer@example.com", "구매자");
        upload(buyer, "PRODUCT", "app.zip", "application/zip", "zip".getBytes()).andExpect(status().isForbidden());

        User seller = testUsers.createSeller("seller@example.com", "판매자");
        upload(seller, "PRODUCT", "app.zip", "application/zip", "zip".getBytes()).andExpect(status().isOk());
    }

    @Test
    void missingFileIsNotFound() throws Exception {
        mvc.perform(get("/files/999")).andExpect(status().isNotFound());
    }
}
