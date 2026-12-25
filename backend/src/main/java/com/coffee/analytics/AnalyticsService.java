package com.coffee.analytics;

import com.coffee.analytics.AnalyticsDtos.AnalyticsDto;
import com.coffee.analytics.AnalyticsDtos.DaySales;
import com.coffee.analytics.AnalyticsDtos.RecommendationCount;
import com.coffee.analytics.AnalyticsDtos.TopProduct;
import com.coffee.payment.PaymentService;
import com.coffee.payment.PaymentStatus;
import com.coffee.product.Product;
import com.coffee.product.ProductRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Admin dashboard totals. Not one transaction on purpose: the expiry update runs (and commits) first in its
 * own transaction, then every total is read with a plain query.
 */
@Service
public class AnalyticsService {

    private static final int TOP_PRODUCTS = 5;

    private final AnalyticsRepository repository;
    private final PaymentService paymentService;
    private final ProductRepository products;
    private final Clock clock;
    private final ZoneId zone;

    public AnalyticsService(AnalyticsRepository repository, PaymentService paymentService,
                            ProductRepository products, Clock clock,
                            @Value("${app.caffeine.timezone}") String timezone) {
        this.repository = repository;
        this.paymentService = paymentService;
        this.products = products;
        this.clock = clock;
        this.zone = ZoneId.of(timezone);
    }

    public AnalyticsDto get() {
        // Old PENDING payments count as EXPIRED in paymentsByStatus.
        paymentService.expireAllDue();

        Map<PaymentStatus, Long> byStatus = new EnumMap<>(PaymentStatus.class);
        for (PaymentStatus s : PaymentStatus.values()) {
            byStatus.put(s, 0L);
        }
        for (StatusCountRow row : repository.countPerStatus()) {
            byStatus.put(row.status(), row.count());
        }

        List<ProductTotalRow> productTotals = repository.findProductTotals(PaymentStatus.PAID).stream()
                .limit(TOP_PRODUCTS).toList();
        List<ProductCountRow> recommendationRows = repository.countRecommendationsPerProduct();
        Map<Long, String> names = productNames(Stream.concat(
                productTotals.stream().map(ProductTotalRow::productId),
                recommendationRows.stream().map(ProductCountRow::productId)).distinct().toList());

        return new AnalyticsDto(
                repository.sumAmountByStatus(PaymentStatus.PAID),
                byStatus.get(PaymentStatus.PAID), // one payment per order
                salesPerDay(),
                productTotals.stream()
                        .map(r -> new TopProduct(r.productId(), names.get(r.productId()), r.quantity(), r.revenueIdr()))
                        .toList(),
                byStatus,
                recommendationRows.stream()
                        .map(r -> new RecommendationCount(r.productId(), names.get(r.productId()), r.count()))
                        .toList());
    }

    /** 7 Asia/Jakarta days, oldest first, last = today, days without sales included as 0. */
    private List<DaySales> salesPerDay() {
        LocalDate today = Instant.now(clock).atZone(zone).toLocalDate();
        LocalDate first = today.minusDays(6);
        Map<LocalDate, Long> perDay = new HashMap<>();
        for (SaleRow row : repository.findSalesSince(PaymentStatus.PAID, first.atStartOfDay(zone).toInstant())) {
            perDay.merge(row.paidAt().atZone(zone).toLocalDate(), row.amountIdr(), Long::sum);
        }
        List<DaySales> days = new ArrayList<>();
        for (LocalDate day = first; !day.isAfter(today); day = day.plusDays(1)) {
            days.add(new DaySales(day, perDay.getOrDefault(day, 0L)));
        }
        return days;
    }

    private Map<Long, String> productNames(List<Long> ids) {
        return products.findAllById(ids).stream().collect(Collectors.toMap(Product::getId, Product::getName));
    }
}
