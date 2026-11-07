package kr.ac.mjc.codemarket.support;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import kr.ac.mjc.codemarket.common.file.FileStorage;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.user.model.User;

/** 테스트용 상품을 DB에 바로 만든다. 만든 상품은 공개 상태이고, 등급 하나와 실제 파일이 있는 버전 1.0.0을 가진다. */
public class TestProducts {

    private final ProductRepository products;
    private final LicenseTierRepository tiers;
    private final ProductVersionRepository versions;
    private final StoredFileRepository files;
    private final FileStorage storage;
    private final Clock clock;

    public TestProducts(ProductRepository products, LicenseTierRepository tiers, ProductVersionRepository versions,
            StoredFileRepository files, FileStorage storage, Clock clock) {
        this.products = products;
        this.tiers = tiers;
        this.versions = versions;
        this.files = files;
        this.storage = storage;
        this.clock = clock;
    }

    /** 업무 자동화 카테고리의 소스코드 상품. 개인용 등급 하나를 판다. */
    public Product published(User seller, String title, long price) {
        return published(seller, ProductType.SOURCE, ProductCategory.AUTOMATION, title, price, product -> {
        });
    }

    /** customize는 저장 전에 실행된다. updateDetails, updateRating, increaseSales 같은 값을 바꿀 때 쓴다. */
    public Product published(User seller, ProductType type, ProductCategory category, String title, long price, Consumer<Product> customize) {
        Product product = new Product(seller, type, category, title, title + " 요약", "**" + title + "** 소개");
        product.updateDetails(category, title, title + " 요약", "**" + title + "** 소개", null, List.of(), List.of("Windows"), List.of("Python"));
        product.updateMinPrice(price);
        product.submit(true, LocalDateTime.now(clock));
        customize.accept(product);
        products.save(product);
        boolean executable = type == ProductType.EXECUTABLE;
        tiers.save(new LicenseTier(product, executable ? LicenseTierType.KEY : LicenseTierType.PERSONAL, price, executable ? 1 : null));
        version(product, "1.0.0");
        return product;
    }

    public LicenseTier tier(Product product, LicenseTierType type, long price, Integer deviceLimit) {
        return tiers.save(new LicenseTier(product, type, price, deviceLimit));
    }

    public LicenseTier firstTier(Product product) {
        return tiers.findByProductId(product.getId()).getFirst();
    }

    /** 내용이 "<제목> <버전>"인 실제 파일을 저장소에 쓰고 버전을 만든다. */
    public ProductVersion version(Product product, String version) {
        byte[] content = (product.getTitle() + " " + version).getBytes(StandardCharsets.UTF_8);
        String key = storage.save(new ByteArrayInputStream(content));
        StoredFile file = files.save(new StoredFile(product.getSeller(), product.getTitle() + "-" + version + ".zip", key,
                content.length, "application/octet-stream", false));
        ProductVersion created = new ProductVersion(product, version, version + " 변경 내용", file);
        if (product.getStatus() == ProductStatus.PUBLISHED) {
            created.approve(LocalDateTime.now(clock));
        }
        return versions.save(created);
    }

    public StoredFile image(User owner) {
        return files.save(new StoredFile(owner, "shot.png", UUID.randomUUID().toString(), 10, "image/png", true));
    }
}
