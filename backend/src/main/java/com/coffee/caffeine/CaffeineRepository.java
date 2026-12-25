package com.coffee.caffeine;

import com.coffee.payment.Payment;
import com.coffee.payment.PaymentStatus;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

/**
 * Reads caffeine from the SAVED order items (no second copy is stored).
 * Plain JPQL without database date functions, so it works the same on MySQL and H2;
 * the grouping by Jakarta date happens in Java.
 */
public interface CaffeineRepository extends Repository<Payment, Long> {

    @Query("""
            select new com.coffee.caffeine.PaidCaffeineRow(p.paidAt, i.quantity, i.caffeineMg)
            from Payment p join p.order o join o.items i
            where o.user.id = :userId and p.status = :status and p.paidAt >= :since""")
    List<PaidCaffeineRow> findItemsPaidSince(@Param("userId") long userId, @Param("status") PaymentStatus status,
                                            @Param("since") Instant since);
}
