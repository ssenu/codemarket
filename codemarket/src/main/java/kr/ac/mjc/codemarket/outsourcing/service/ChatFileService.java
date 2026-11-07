package kr.ac.mjc.codemarket.outsourcing.service;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.order.dto.DownloadFile;
import kr.ac.mjc.codemarket.outsourcing.repository.DeliveryRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.MessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 채팅·납품 파일 다운로드(GET /api/files/{id}/download, 스펙 8.2, 10장)의 권한. 올린 사람 본인, 그 파일이 오간 방의 당사자,
 * 그 파일을 납품받은 계약의 당사자만 받는다. 관리자도 아니다. 그 밖에는 파일이 있는지 알리지 않는다(404).
 * 공개 이미지는 /files/{id}로 받으므로 여기서는 내주지 않는다. 상품 파일은 상품 다운로드 API로만 받는다(채팅에 붙이지 않은 한).
 */
@Service
public class ChatFileService {

    private final StoredFileRepository files;
    private final MessageRepository messages;
    private final DeliveryRepository deliveries;

    public ChatFileService(StoredFileRepository files, MessageRepository messages, DeliveryRepository deliveries) {
        this.files = files;
        this.messages = messages;
        this.deliveries = deliveries;
    }

    @Transactional(readOnly = true)
    public DownloadFile prepare(long fileId, long viewerId) {
        return files.findById(fileId)
                .filter(file -> !file.isPublicFile())
                .filter(file -> file.getOwner().getId() == viewerId
                        || messages.existsFileForMember(fileId, viewerId)
                        || deliveries.existsFileForParty(fileId, viewerId))
                .map(file -> new DownloadFile(file.getStorageKey(), file.getOriginalName()))
                .orElseThrow(() -> BusinessException.notFound("파일을 찾을 수 없습니다."));
    }
}
