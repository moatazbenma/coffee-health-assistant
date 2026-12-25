package com.coffee.analytics;

import com.coffee.payment.PaymentStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Response body of GET /api/admin/analytics (API contract section 10). Totals only: no customer data. */
public final class AnalyticsDtos {

    private AnalyticsDtos() {
    }

    public record DaySales(LocalDate date, long totalIdr) {
    }

    public record TopProduct(Long productId, String productName, long quantity, long revenueIdr) {
    }

    public record RecommendationCount(Long productId, String productName, long count) {
    }

    public record AnalyticsDto(
            long totalPaidSalesIdr,
            long paidOrderCount,
            List<DaySales> salesPerDay,
            List<TopProduct> topProducts,
            Map<PaymentStatus, Long> paymentsByStatus,
            List<RecommendationCount> recommendationCounts) {
    }
}
