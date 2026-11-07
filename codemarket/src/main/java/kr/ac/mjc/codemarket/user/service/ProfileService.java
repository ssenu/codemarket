package kr.ac.mjc.codemarket.user.service;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.user.dto.MeRequests.ProfileRequest;
import kr.ac.mjc.codemarket.user.dto.MeRequests.SellerProfileRequest;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProfileService {

    private final UserRepository users;
    private final SellerProfileRepository sellers;
    private final StoredFileRepository files;

    public ProfileService(UserRepository users, SellerProfileRepository sellers, StoredFileRepository files) {
        this.users = users;
        this.sellers = sellers;
        this.files = files;
    }

    @Transactional
    public void updateProfile(long userId, ProfileRequest request) {
        User user = getUser(userId);
        user.updateProfile(request.nickname(), request.bio());
        if (request.avatarFileId() != null) {
            user.changeAvatar(ownPublicFile(request.avatarFileId(), userId));
        }
    }

    @Transactional
    public void registerSeller(long userId, SellerProfileRequest request) {
        if (sellers.existsByUserId(userId)) {
            throw BusinessException.conflict("이미 판매자로 등록되어 있습니다.");
        }
        validatePriceRange(request);
        SellerProfile profile = new SellerProfile(getUser(userId), request.sellerType(), request.headline(), request.bio());
        apply(profile, request);
        sellers.save(profile);
    }

    @Transactional
    public void updateSeller(long userId, SellerProfileRequest request) {
        getUser(userId);
        validatePriceRange(request);
        SellerProfile profile = sellers.findByUserId(userId)
                .orElseThrow(() -> BusinessException.notFound("판매자로 등록되어 있지 않습니다."));
        apply(profile, request);
    }

    private void apply(SellerProfile profile, SellerProfileRequest request) {
        profile.update(request.sellerType(), request.headline(), request.bio(), request.portfolioUrl(),
                request.outsourcingAvailable(), request.priceMin(), request.priceMax(), request.techStack());
    }

    private void validatePriceRange(SellerProfileRequest request) {
        if (request.priceMin() != null && request.priceMax() != null && request.priceMin() > request.priceMax()) {
            throw BusinessException.badRequest("희망 단가의 최소 금액이 최대 금액보다 큽니다.");
        }
    }

    private StoredFile ownPublicFile(long fileId, long userId) {
        return files.findById(fileId)
                .filter(StoredFile::isPublicFile)
                .filter(file -> file.getOwner().getId() == userId)
                .orElseThrow(() -> BusinessException.badRequest("프로필 이미지를 다시 올려 주세요."));
    }

    private User getUser(long userId) {
        return users.findById(userId)
                .filter(User::isActive)
                .orElseThrow(() -> BusinessException.notFound("회원을 찾을 수 없습니다."));
    }
}
