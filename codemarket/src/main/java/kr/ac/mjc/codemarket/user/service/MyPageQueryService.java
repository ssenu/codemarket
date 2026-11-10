package kr.ac.mjc.codemarket.user.service;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.user.dto.MyPageView;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MyPageQueryService {

    private final UserRepository users;
    private final SellerProfileRepository sellers;

    public MyPageQueryService(UserRepository users, SellerProfileRepository sellers) {
        this.users = users;
        this.sellers = sellers;
    }

    @Transactional(readOnly = true)
    public MyPageView profile(long userId) {
        User user = users.findById(userId)
                .filter(User::isActive)
                .orElseThrow(() -> BusinessException.notFound("회원을 찾을 수 없습니다."));
        String avatarUrl = user.getAvatarFile() == null ? null : "/files/" + user.getAvatarFile().getId();
        MyPageView.SellerForm form = sellers.findByUserId(userId)
                .map(p -> new MyPageView.SellerForm(p.getSellerType().name(), p.getHeadline(), p.getBio(), p.getPortfolioUrl(),
                        p.isOutsourcingAvailable(), p.getPriceMin(), p.getPriceMax(), String.join(", ", p.getTechStack())))
                .orElse(null);
        return new MyPageView(user.getNickname(), SellerCard.initialOf(user.getNickname()), user.getEmail(), user.getBio(), avatarUrl, form,
                user.hasPassword());
    }
}
