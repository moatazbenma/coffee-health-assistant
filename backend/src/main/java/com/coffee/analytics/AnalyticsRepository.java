package com.coffee.analytics;

import com.coffee.payment.Payment;
import com.coffee.payment.PaymentStatus;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

/** Totals for the admin dashboard. Plain JPQL (no database date functions): per-day grouping is done in Java. */
public interface AnalyticsRepository extends Repository<Payment, Long> {

    @Query("select coalesce(sum(p.amountIdr), 0) from Payment p where p.status = :status")
    long sumAmountByStatus(@Param("status") PaymentStatus status);

    @Query("select new com.coffee.analytics.SaleRow(p.paidAt, p.amountIdr) "
            + "from Payment p where p.status = :status and p.paidAt >= :since")
    List<SaleRow> findSalesSince(@Param("status") PaymentStatus status, @Param("since") Instant since);

    @Query("""
            select new com.coffee.analytics.ProductTotalRow(
                i.productId, sum(i.quantity), sum(i.quantity * i.unitPriceIdr))
            from Payment p join p.order o join o.items i
            where p.status = :status
            group by i.productId
            order by sum(i.quantity) desc, i.productId asc""")
    List<ProductTotalRow> findProductTotals(@Param("status") PaymentStatus status);

    @Query("select new com.coffee.analytics.StatusCountRow(p.status, count(p)) "
            + "from Payment p group by p.status")
    List<StatusCountRow> countPerStatus();

    @Query("""
            select new com.coffee.analytics.ProductCountRow(h.productId, count(h))
            from RecommendationHistory h
            group by h.productId
            order by count(h) desc, h.productId asc""")
    List<ProductCountRow> countRecommendationsPerProduct();
}
