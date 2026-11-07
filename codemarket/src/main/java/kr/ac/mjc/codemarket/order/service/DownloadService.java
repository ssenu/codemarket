package kr.ac.mjc.codemarket.order.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.file.FileStorage;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.dto.DownloadFile;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 상품 파일 다운로드 권한. 결제한 구매자(PAID, CONFIRMED), 판매자, 관리자만 받는다.
 * 상품이 숨겨지거나 재심사 중이어도, 판매자가 탈퇴해도 이미 산 사람은 계속 받는다.
 * 단 구매자는 관리자가 승인한 버전만 받는다. 판매자와 관리자는 승인 전 버전도 받는다.
 */
@Service
public class DownloadService {

    private static final List<OrderStatus> PURCHASED = List.of(OrderStatus.PAID, OrderStatus.CONFIRMED);

    private final ProductVersionRepository versions;
    private final OrderRepository orders;
    private final FileStorage storage;
    private final Clock clock;

    public DownloadService(ProductVersionRepository versions, OrderRepository orders, FileStorage storage, Clock clock) {
        this.versions = versions;
        this.orders = orders;
        this.storage = storage;
        this.clock = clock;
    }

    @Transactional
    public DownloadFile prepare(long productId, long versionId, long viewerId, boolean admin) {
        ProductVersion version = versions.findById(versionId)
                .filter(v -> v.getProduct().getId() == productId)
                .orElseThrow(() -> BusinessException.notFound("파일을 찾을 수 없습니다."));
        Product product = version.getProduct();
        // 구매한 적이 있으면 판매자나 관리자여도 다운로드로 확정한다.
        // 환불·결제와 같은 순서(주문 행 기본 키)로 잠그고, 잠근 뒤 상태를 다시 확인한다.
        List<Order> owned = orders.findIdsByBuyerIdAndProductIdAndStatusIn(viewerId, productId, PURCHASED).stream()
                .map(id -> orders.findWithLockById(id).orElse(null))
                .filter(order -> order != null && PURCHASED.contains(order.getStatus()))
                .toList();
        if (owned.isEmpty() && !product.isOwnedBy(viewerId) && !admin) {
            // 공개되지 않은 상품은 있는지조차 알리지 않는다.
            if (product.getStatus() != ProductStatus.PUBLISHED) {
                throw BusinessException.notFound("파일을 찾을 수 없습니다.");
            }
            throw BusinessException.forbidden("구매한 회원만 내려받을 수 있습니다.");
        }
        // 심사 전 버전은 판매자와 관리자만 받는다. 받지 못한 다운로드로 구매가 확정되면 안 되므로 확정보다 먼저 막는다.
        if (!version.isApproved() && !product.isOwnedBy(viewerId) && !admin) {
            throw BusinessException.notFound("파일을 찾을 수 없습니다.");
        }
        StoredFile file = version.getFile();
        if (!storage.open(file.getStorageKey()).isReadable()) {
            throw BusinessException.notFound("파일을 찾을 수 없습니다.");
        }
        // 첫 다운로드에서 구매가 확정된다. 이후로는 환불할 수 없다.
        LocalDateTime now = LocalDateTime.now(clock);
        owned.forEach(order -> {
            LocalDateTime mark = order.getPaidAt().plus(PurchaseService.CONFIRM_AFTER);
            order.confirm(now.isBefore(mark) ? now : mark);
        });
        return new DownloadFile(file.getStorageKey(), file.getOriginalName());
    }
}
