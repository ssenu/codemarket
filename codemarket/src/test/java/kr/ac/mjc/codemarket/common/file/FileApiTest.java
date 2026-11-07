package kr.ac.mjc.codemarket.common.file;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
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

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.test.web.servlet.ResultActions;

class FileApiTest extends IntegrationTestBase {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4};

    private static final AtomicBoolean TX_ACTIVE_DURING_SAVE = new AtomicBoolean(true);

    @TestConfiguration
    static class RecordingStorageConfig {
        @Bean
        @Primary
        FileStorage recordingStorage(LocalFileStorage real) {
            return new FileStorage() {
                @Override
                public String save(InputStream content) {
                    TX_ACTIVE_DURING_SAVE.set(TransactionSynchronizationManager.isActualTransactionActive());
                    return real.save(content);
                }

                @Override
                public Resource open(String key) {
                    return real.open(key);
                }

                @Override
                public void delete(String key) {
                    real.delete(key);
                }
            };
        }
    }

    @Autowired
    private StoredFileRepository files;

    @Autowired
    private FileService fileService;

    @Autowired
    private FileStorage storage;

    @Value("${app.storage.root}")
    private String storageRoot;

    private long storedFileCount() throws Exception {
        Path root = Path.of(storageRoot);
        if (!Files.exists(root)) {
            return 0;
        }
        try (Stream<Path> paths = Files.list(root)) {
            return paths.count();
        }
    }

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

    @Test
    void missingStoredFileOfPublicRowIsNotFoundAndNotCached() throws Exception {
        User owner = testUsers.create("owner@example.com", "회원");
        upload(owner, "AVATAR", "me.png", "image/png", PNG).andExpect(status().isOk());
        StoredFile stored = files.findAll().getFirst();
        storage.delete(stored.getStorageKey());

        mvc.perform(get("/files/" + stored.getId()))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Cache-Control", not(containsString("public"))));
    }

    @Test
    void failedInsertLeavesNoFileBehind() throws Exception {
        long before = storedFileCount();
        MockMultipartFile file = new MockMultipartFile("file", "a.png", "image/png", PNG);

        assertThatThrownBy(() -> fileService.store(file, FilePurpose.AVATAR, 987654321L)).isInstanceOf(RuntimeException.class);

        assertThat(storedFileCount()).isEqualTo(before);
        assertThat(files.count()).isZero();
    }

    @Test
    void copyRunsOutsideTransaction() throws Exception {
        User owner = testUsers.create("owner@example.com", "회원");
        TX_ACTIVE_DURING_SAVE.set(true);

        upload(owner, "AVATAR", "me.png", "image/png", PNG).andExpect(status().isOk());

        assertThat(TX_ACTIVE_DURING_SAVE.get()).isFalse();
    }

    @Test
    void nonMultipartUploadIsBadRequest() throws Exception {
        User owner = testUsers.create("owner@example.com", "회원");
        mvc.perform(post("/api/files").param("purpose", "AVATAR").with(user(testUsers.principal(owner))).with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    private String storedNameOf(String uploadedName) throws Exception {
        User owner = testUsers.create("owner@example.com", "회원");
        upload(owner, "AVATAR", uploadedName, "image/png", PNG).andExpect(status().isOk());
        return files.findAll().getFirst().getOriginalName();
    }

    @Test
    void displayNameFallsBackWhenNothingRemains() throws Exception {
        assertThat(storedNameOf("dir/")).isEqualTo("file");
    }

    @Test
    void displayNameDropsBidiAndControlCharacters() throws Exception {
        assertThat(storedNameOf("invoice‮gnp.exe")).isEqualTo("invoicegnp.exe");
    }

    @Test
    void displayNameDropsWindowsPath() throws Exception {
        assertThat(storedNameOf("..\\..\\a.png")).isEqualTo("a.png");
    }

    @Test
    void jpegAndWebpScreenshotsAreAccepted() throws Exception {
        User owner = testUsers.create("owner@example.com", "회원");
        byte[] jpeg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F'};
        byte[] webp = {'R', 'I', 'F', 'F', 1, 2, 3, 4, 'W', 'E', 'B', 'P', 'V', 'P', '8', ' '};
        upload(owner, "SCREENSHOT", "a.jpg", "image/jpeg", jpeg).andExpect(status().isOk());
        upload(owner, "SCREENSHOT", "a.webp", "image/webp", webp).andExpect(status().isOk());
        assertThat(files.findAll()).extracting(StoredFile::getContentType).containsExactlyInAnyOrder("image/jpeg", "image/webp");
    }

    @Test
    void riffWithoutWebpAndSvgAreRejected() throws Exception {
        User owner = testUsers.create("owner@example.com", "회원");
        byte[] wav = {'R', 'I', 'F', 'F', 1, 2, 3, 4, 'W', 'A', 'V', 'E', 'f', 'm', 't', ' '};
        upload(owner, "SCREENSHOT", "a.webp", "image/webp", wav).andExpect(status().isBadRequest());
        upload(owner, "SCREENSHOT", "a.svg", "image/svg+xml", "<svg xmlns=\"http://www.w3.org/2000/svg\"/>".getBytes())
                .andExpect(status().isBadRequest());
        assertThat(files.count()).isZero();
    }

    @Test
    void chatUploadWithHtmlClientTypeIsStoredAsBinary() throws Exception {
        User owner = testUsers.create("owner@example.com", "회원");
        upload(owner, "CHAT", "page.html", "text/html", "<script>1</script>".getBytes()).andExpect(status().isOk());
        assertThat(files.findAll().getFirst().getContentType()).isEqualTo("application/octet-stream");
    }

    @Test
    void publicImageResponseIsCachedForOneDay() throws Exception {
        User owner = testUsers.create("owner@example.com", "회원");
        upload(owner, "AVATAR", "me.png", "image/png", PNG).andExpect(status().isOk());
        StoredFile stored = files.findAll().getFirst();
        mvc.perform(get("/files/" + stored.getId()))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "max-age=86400, public"));
    }
}
