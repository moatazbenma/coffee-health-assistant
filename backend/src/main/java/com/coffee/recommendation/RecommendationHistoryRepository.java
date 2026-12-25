package com.coffee.recommendation;

import com.coffee.payment.PaymentStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface RecommendationHistoryRepository extends JpaRepository<RecommendationHistory, Long> {

    boolean existsByProductId(Long productId);

    /** The newest run times of a user (use a Pageable to take only the last N runs). */
    @Query("select distinct h.runAt from RecommendationHistory h where h.userId = :userId order by h.runAt desc")
    List<Instant> findRunTimes(@Param("userId") long userId, Pageable pageable);

    List<RecommendationHistory> findByUserIdAndRunAtInOrderByRunAtDescRankNoAsc(long userId,
                                                                               Collection<Instant> runAt);

    /** Items of the user's PAID orders paid on or after "since" (for the past-order features). */
    @Query("""
            select new com.coffee.recommendation.PastOrderRow(i.productId, i.quantity)
            from Payment p join p.order o join o.items i
            where o.user.id = :userId and p.status = :status and p.paidAt >= :since""")
    List<PastOrderRow> findPaidItemsSince(@Param("userId") long userId, @Param("status") PaymentStatus status,
                                          @Param("since") Instant since);
}
