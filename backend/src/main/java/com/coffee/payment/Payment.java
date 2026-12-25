package com.coffee.payment;

import com.coffee.order.Order;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

/** The simulated QRIS payment of one order. Only the signed webhook changes its status. */
@Entity
@Table(name = "payments")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, unique = true)
    private Order order;

    @Column(nullable = false, unique = true, length = 40)
    private String reference;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private PaymentStatus status;

    @Column(name = "amount_idr", nullable = false)
    private long amountIdr;

    @Column(name = "qr_payload", nullable = false, length = 300)
    private String qrPayload;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    protected Payment() {
    }

    public Payment(Order order, String reference, long amountIdr, String qrPayload,
                   Instant createdAt, Instant expiresAt) {
        this.order = order;
        this.reference = reference;
        this.status = PaymentStatus.PENDING;
        this.amountIdr = amountIdr;
        this.qrPayload = qrPayload;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    /** Lazy expiry: a PENDING payment past its expiry time becomes EXPIRED. Returns true if it changed. */
    public boolean expireIfDue(Instant now) {
        if (status == PaymentStatus.PENDING && now.isAfter(expiresAt)) {
            status = PaymentStatus.EXPIRED;
            return true;
        }
        return false;
    }

    public void markPaid(Instant now) {
        this.status = PaymentStatus.PAID;
        this.paidAt = now;
    }

    public void markFailed() {
        this.status = PaymentStatus.FAILED;
    }

    public Long getId() {
        return id;
    }

    public Order getOrder() {
        return order;
    }

    public String getReference() {
        return reference;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public long getAmountIdr() {
        return amountIdr;
    }

    public String getQrPayload() {
        return qrPayload;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getPaidAt() {
        return paidAt;
    }
}
