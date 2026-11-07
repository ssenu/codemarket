package kr.ac.mjc.codemarket.ai.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.user.model.User;

@Entity
@Table(name = "ai_estimate", indexes = {
        @Index(columnList = "user_id, createdAt"),
        @Index(columnList = "ipHash, createdAt")
})
public class AiEstimate extends BaseEntity {

    /** 비회원이면 null이다. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(nullable = false, length = 64)
    private String ipHash;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String input;

    @Column(length = 20)
    private String platform;

    /** 기능 목록, 변동 요인, 카테고리, 태그를 담은 JSON. 서비스에서 변환한다. */
    @Column(nullable = false, columnDefinition = "json")
    private String result;

    @Column(nullable = false)
    private long minPrice;

    @Column(nullable = false)
    private long maxPrice;

    @Column(nullable = false)
    private int minWeeks;

    @Column(nullable = false)
    private int maxWeeks;

    protected AiEstimate() {
    }

    public AiEstimate(User user, String ipHash, String input, String platform, String result,
            long minPrice, long maxPrice, int minWeeks, int maxWeeks) {
        this.user = user;
        this.ipHash = ipHash;
        this.input = input;
        this.platform = platform;
        this.result = result;
        this.minPrice = minPrice;
        this.maxPrice = maxPrice;
        this.minWeeks = minWeeks;
        this.maxWeeks = maxWeeks;
    }

    public User getUser() {
        return user;
    }

    public String getIpHash() {
        return ipHash;
    }

    public String getInput() {
        return input;
    }

    public String getPlatform() {
        return platform;
    }

    public String getResult() {
        return result;
    }

    public long getMinPrice() {
        return minPrice;
    }

    public long getMaxPrice() {
        return maxPrice;
    }

    public int getMinWeeks() {
        return minWeeks;
    }

    public int getMaxWeeks() {
        return maxWeeks;
    }
}
