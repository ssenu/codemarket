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
import kr.ac.mjc.codemarket.market.dto.ProductRequests.VersionRequest;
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
import kr.ac.mjc.codemarket.market.service.SellerProductService;
import kr.ac.mjc.codemarket.user.model.User;

/** 테스트용 상품을 DB에 바로 만든다. 만든 상품은 공개 상태이고, 등급 하나와 실제 파일이 있는 버전 1.0.0을 가진다. */
public class TestProducts {

    private final ProductRepository products;
    private final LicenseTierRepository tiers;
    private final ProductVersionRepository versions;
    private final StoredFileRepository files;
    private final FileStorage storage;
    private final SellerProductService sellerProducts;
    private final Clock clock;

    public TestProducts(ProductRepository products, LicenseTierRepository tiers, ProductVersionRepository versions,
            StoredFileRepository files, FileStorage storage, SellerProductService sellerProducts, Clock clock) {
        this.products = products;
        this.tiers = tiers;
        this.versions = versions;
        this.files = files;
        this.storage = storage;
        this.sellerProducts = sellerProducts;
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

    /** 내용이 "<제목> <버전>"인 실제 파일을 저장소에 쓰고 버전을 만든다. 공개 상품의 버전은 승인된 상태로 만든다. */
    public ProductVersion version(Product product, String version) {
        StoredFile file = productFile(product.getSeller(), product.getTitle() + "-" + version + ".zip", product.getTitle() + " " + version);
        ProductVersion created = new ProductVersion(product, version, version + " 변경 내용", file);
        if (product.getStatus() == ProductStatus.PUBLISHED) {
            created.approve(LocalDateTime.now(clock));
        }
        return versions.save(created);
    }

    /**
     * 판매자가 새 버전을 올리는 것과 똑같이 SellerProductService.addVersion을 거친다. 테스트 기본값(자동 승인 꺼짐)이면
     * 이 버전은 심사 대기이고, 공개 상품은 재심사(IN_REVIEW)로 돌아간다. 자동 승인을 켠 테스트에서는 바로 승인된다.
     * product는 testProducts.published가 돌려준 객체를 넘긴다(판매자를 트랜잭션 밖에서 읽는다).
     */
    public ProductVersion pendingVersion(Product product, String version) {
        StoredFile file = productFile(product.getSeller(), product.getTitle() + "-" + version + ".zip", product.getTitle() + " " + version);
        long id = sellerProducts.addVersion(product.getId(), product.getSeller().getId(),
                new VersionRequest(version, version + " 변경 내용", file.getId())).id();
        return versions.findById(id).orElseThrow();
    }

    /** 실제 내용이 있는 비공개 상품 파일. 버전 등록 API에 넘길 파일 id가 필요할 때 쓴다. */
    public StoredFile productFile(User owner, String name, String content) {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        String key = storage.save(new ByteArrayInputStream(bytes));
        return files.save(new StoredFile(owner, name, key, bytes.length, "application/octet-stream", false));
    }

    public StoredFile image(User owner) {
        return files.save(new StoredFile(owner, "shot.png", UUID.randomUUID().toString(), 10, "image/png", true));
    }
}
