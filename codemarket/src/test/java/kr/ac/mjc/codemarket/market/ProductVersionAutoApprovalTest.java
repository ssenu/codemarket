package kr.ac.mjc.codemarket.market;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import kr.ac.mjc.codemarket.common.file.FileStorage;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.VersionRequest;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.market.service.SellerProductService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

/** 자동 승인이 켜져 있으면 공개 상품에 올린 새 버전은 바로 승인된다. */
@TestPropertySource(properties = "app.product.auto-approve=true")
class ProductVersionAutoApprovalTest extends IntegrationTestBase {

    @Autowired
    private SellerProductService sellerProducts;
    @Autowired
    private ProductRepository products;
    @Autowired
    private ProductVersionRepository versions;
    @Autowired
    private StoredFileRepository files;
    @Autowired
    private FileStorage storage;

    @Test
    void newVersionIsApprovedAtOnceWhenProductStaysPublished() {
        User seller = testUsers.createSeller("seller@example.com", "박지훈");
        Product product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        byte[] content = "v2".getBytes(StandardCharsets.UTF_8);
        StoredFile file = files.save(new StoredFile(seller, "v2.zip", storage.save(new ByteArrayInputStream(content)), content.length,
                "application/octet-stream", false));

        long id = sellerProducts.addVersion(product.getId(), seller.getId(), new VersionRequest("2.0.0", "새 버전", file.getId())).id();

        assertThat(products.findById(product.getId()).orElseThrow().getStatus()).isEqualTo(ProductStatus.PUBLISHED);
        assertThat(versions.findById(id).orElseThrow().isApproved()).isTrue();
    }
}
