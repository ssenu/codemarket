package kr.ac.mjc.codemarket.user.model;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import kr.ac.mjc.codemarket.common.model.BaseEntity;

@Entity
@Table(name = "seller_profile")
public class SellerProfile extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private SellerType sellerType;

    @Column(nullable = false, length = 60)
    private String headline;

    @Column(columnDefinition = "TEXT")
    private String bio;

    @Column(length = 500)
    private String portfolioUrl;

    @Column(nullable = false)
    private boolean outsourcingAvailable = true;

    private Long priceMin;

    private Long priceMax;

    @ElementCollection
    @CollectionTable(name = "seller_tech_stack", joinColumns = @JoinColumn(name = "seller_profile_id"))
    @Column(name = "tech", nullable = false, length = 50)
    private List<String> techStack = new ArrayList<>();

    protected SellerProfile() {
    }

    public SellerProfile(User user, SellerType sellerType, String headline, String bio) {
        this.user = user;
        this.sellerType = sellerType;
        this.headline = headline;
        this.bio = bio;
    }

    public void update(SellerType sellerType, String headline, String bio, String portfolioUrl,
            boolean outsourcingAvailable, Long priceMin, Long priceMax, List<String> techStack) {
        this.sellerType = sellerType;
        this.headline = headline;
        this.bio = bio;
        this.portfolioUrl = portfolioUrl;
        this.outsourcingAvailable = outsourcingAvailable;
        this.priceMin = priceMin;
        this.priceMax = priceMax;
        this.techStack.clear();
        this.techStack.addAll(techStack);
    }

    public void stopOutsourcing() {
        this.outsourcingAvailable = false;
    }

    public User getUser() {
        return user;
    }

    public SellerType getSellerType() {
        return sellerType;
    }

    public String getHeadline() {
        return headline;
    }

    public String getBio() {
        return bio;
    }

    public String getPortfolioUrl() {
        return portfolioUrl;
    }

    public boolean isOutsourcingAvailable() {
        return outsourcingAvailable;
    }

    public Long getPriceMin() {
        return priceMin;
    }

    public Long getPriceMax() {
        return priceMax;
    }

    public List<String> getTechStack() {
        return techStack;
    }
}
