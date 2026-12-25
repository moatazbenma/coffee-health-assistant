package com.coffee.recommendation;

import com.coffee.product.Category;

import java.time.Instant;
import java.util.List;

/** Response bodies of the recommendation endpoints (API contract section 7). */
public final class RecommendationDtos {

    public static final String NOTHING_PASSES = "No product passes your health rules right now.";

    private RecommendationDtos() {
    }

    public record RecommendationItem(
            Long productId,
            String productName,
            Category category,
            long priceIdr,
            int caffeineMg,
            int sugarG,
            boolean containsLactose,
            double score,
            String reason) {
    }

    public record RemovedByRules(int lactose, int caffeine, int sugar) {
    }

    public record RecommendationResponse(
            Instant generatedAt,
            List<RecommendationItem> recommendations,
            RemovedByRules removedByRules,
            String message,
            String disclaimer) {
    }

    public record HistoryItem(int rank, Long productId, String productName, double score, String reason) {
    }

    public record HistoryRun(Instant createdAt, List<HistoryItem> items) {
    }
}
