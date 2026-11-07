package kr.ac.mjc.codemarket.common.file;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class FileService {

    private static final String BINARY = "application/octet-stream";

    private final FileStorage storage;
    private final StoredFileRepository files;
    private final UserRepository users;
    private final SellerProfileRepository sellers;

    public FileService(FileStorage storage, StoredFileRepository files, UserRepository users, SellerProfileRepository sellers) {
        this.storage = storage;
        this.files = files;
        this.users = users;
        this.sellers = sellers;
    }

    public StoredFile store(MultipartFile file, FilePurpose purpose, long ownerId) {
        if (file.isEmpty()) {
            throw BusinessException.badRequest("파일을 선택해 주세요.");
        }
        if (file.getSize() > purpose.getMaxBytes()) {
            throw BusinessException.badRequest("파일이 너무 큽니다. 최대 %dMB까지 올릴 수 있습니다.".formatted(purpose.getMaxMegabytes()));
        }
        if (purpose.isSellerOnly() && !sellers.existsByUserId(ownerId)) {
            throw BusinessException.forbidden("판매자만 올릴 수 있습니다.");
        }

        String contentType = BINARY;
        if (purpose.isImageOnly()) {
            contentType = detectImageType(file).orElseThrow(() -> BusinessException.badRequest("PNG, JPEG, WebP 이미지만 올릴 수 있습니다."));
        }

        String name = displayName(file.getOriginalFilename());
        // 큰 파일을 복사하는 동안 DB 연결을 잡지 않도록 트랜잭션 밖에서 저장한다.
        String key;
        try (InputStream content = file.getInputStream()) {
            key = storage.save(content);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        try {
            return files.save(new StoredFile(users.getReferenceById(ownerId), name, key, file.getSize(), contentType, purpose.isPublicFile()));
        } catch (RuntimeException e) {
            try {
                storage.delete(key);
            } catch (RuntimeException cleanup) {
                e.addSuppressed(cleanup);
            }
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public StoredFile getPublic(long id) {
        return files.findById(id)
                .filter(StoredFile::isPublicFile)
                .orElseThrow(() -> BusinessException.notFound("파일을 찾을 수 없습니다."));
    }

    /** 사용자가 보낸 Content-Type을 믿지 않고 파일 앞부분으로 판단한다. SVG는 스크립트를 담을 수 있어 받지 않는다. */
    private Optional<String> detectImageType(MultipartFile file) {
        byte[] head = new byte[12];
        int read;
        try (InputStream in = file.getInputStream()) {
            read = in.readNBytes(head, 0, head.length);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (read >= 8 && Arrays.equals(Arrays.copyOf(head, 8), new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A})) {
            return Optional.of("image/png");
        }
        if (read >= 3 && head[0] == (byte) 0xFF && head[1] == (byte) 0xD8 && head[2] == (byte) 0xFF) {
            return Optional.of("image/jpeg");
        }
        if (read >= 12 && new String(head, 0, 4, StandardCharsets.US_ASCII).equals("RIFF")
                && new String(head, 8, 4, StandardCharsets.US_ASCII).equals("WEBP")) {
            return Optional.of("image/webp");
        }
        return Optional.empty();
    }

    private String displayName(String original) {
        String name = original == null ? "" : original.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1);
        // 제어 문자와 방향 전환 같은 서식 문자는 확장자를 속이는 데 쓰이므로 지운다.
        name = name.replaceAll("[\\p{Cc}\\p{Cf}]", "").strip();
        if (name.isEmpty()) {
            return "file";
        }
        return name.length() > 255 ? name.substring(name.length() - 255) : name;
    }
}
