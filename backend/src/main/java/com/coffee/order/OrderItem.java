package com.coffee.order;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * One line of an order. Product name, unit price and caffeine are copied at order time,
 * so editing the product later does not change this order.
 */
@Entity
@Table(name = "order_items")
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "product_name", nullable = false, length = 80)
    private String productName;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "unit_price_idr", nullable = false)
    private long unitPriceIdr;

    /** Caffeine of ONE unit, in mg. */
    @Column(name = "caffeine_mg", nullable = false)
    private int caffeineMg;

    protected OrderItem() {
    }

    public OrderItem(Long productId, String productName, int quantity, long unitPriceIdr, int caffeineMg) {
        this.productId = productId;
        this.productName = productName;
        this.quantity = quantity;
        this.unitPriceIdr = unitPriceIdr;
        this.caffeineMg = caffeineMg;
    }

    void setOrder(Order order) {
        this.order = order;
    }

    public long getLineTotalIdr() {
        return unitPriceIdr * quantity;
    }

    public Long getId() {
        return id;
    }

    public Order getOrder() {
        return order;
    }

    public Long getProductId() {
        return productId;
    }

    public String getProductName() {
        return productName;
    }

    public int getQuantity() {
        return quantity;
    }

    public long getUnitPriceIdr() {
        return unitPriceIdr;
    }

    public int getCaffeineMg() {
        return caffeineMg;
    }
}
