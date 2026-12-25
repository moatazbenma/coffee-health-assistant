package com.coffee.payment;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByOrderId(Long orderId);

    List<Payment> findByOrderIdIn(Collection<Long> orderIds);

    /** Own payment only: another customer's payment is simply "not found". */
    Optional<Payment> findByIdAndOrderUserId(Long id, Long userId);

    boolean existsByReference(String reference);

    /** Locks the row so two webhooks for the same payment are applied one after the other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.reference = :reference")
    Optional<Payment> findByReferenceForUpdate(@Param("reference") String reference);

    /** Bulk version of the lazy expiry rule (same condition as Payment.expireIfDue). */
    @Modifying
    @Query("update Payment p set p.status = :expired where p.status = :pending and p.expiresAt < :now")
    int expireAllDue(@Param("expired") PaymentStatus expired, @Param("pending") PaymentStatus pending,
                     @Param("now") Instant now);
}
