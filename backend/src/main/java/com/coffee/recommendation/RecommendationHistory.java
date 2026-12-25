package com.coffee.recommendation;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** One recommended product of one run. All rows of a run share the same runAt. */
@Entity
@Table(name = "recommendation_history")
public class RecommendationHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "run_at", nullable = false)
    private Instant runAt;

    @Column(name = "rank_no", nullable = false)
    private int rankNo;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(nullable = false)
    private double score;

    @Column(nullable = false, length = 400)
    private String reason;

    protected RecommendationHistory() {
    }

    public RecommendationHistory(Long userId, Instant runAt, int rankNo, Long productId, double score,
                                 String reason) {
        this.userId = userId;
        this.runAt = runAt;
        this.rankNo = rankNo;
        this.productId = productId;
        this.score = score;
        this.reason = reason;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Instant getRunAt() {
        return runAt;
    }

    public int getRankNo() {
        return rankNo;
    }

    public Long getProductId() {
        return productId;
    }

    public double getScore() {
        return score;
    }

    public String getReason() {
        return reason;
    }
}
