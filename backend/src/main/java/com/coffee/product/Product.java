package com.coffee.product;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** A drink on the menu. Orders copy name, price and caffeine, so editing a product never changes old orders. */
@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(nullable = false, length = 300)
    private String description;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private Category category;

    @Column(name = "price_idr", nullable = false)
    private long priceIdr;

    @Column(name = "caffeine_mg", nullable = false)
    private int caffeineMg;

    @Column(name = "sugar_g", nullable = false)
    private int sugarG;

    @Column(name = "contains_lactose", nullable = false)
    private boolean containsLactose;

    @Column(nullable = false)
    private int sweetness;

    @Column(nullable = false)
    private int bitterness;

    @Column(nullable = false)
    private int acidity;

    @Column(nullable = false)
    private int milkiness;

    @Column(nullable = false)
    private boolean available;

    protected Product() {
    }

    public Product(ProductDtos.ProductRequest r) {
        update(r);
    }

    /** Copies all editable values from an admin request (already validated). */
    public void update(ProductDtos.ProductRequest r) {
        this.name = r.name().trim();
        this.description = r.description() == null ? "" : r.description().trim();
        this.category = r.category();
        this.priceIdr = r.priceIdr();
        this.caffeineMg = r.caffeineMg();
        this.sugarG = r.sugarG();
        this.containsLactose = r.containsLactose();
        this.sweetness = r.sweetness();
        this.bitterness = r.bitterness();
        this.acidity = r.acidity();
        this.milkiness = r.milkiness();
        this.available = r.available();
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public Category getCategory() {
        return category;
    }

    public long getPriceIdr() {
        return priceIdr;
    }

    public int getCaffeineMg() {
        return caffeineMg;
    }

    public int getSugarG() {
        return sugarG;
    }

    public boolean isContainsLactose() {
        return containsLactose;
    }

    public int getSweetness() {
        return sweetness;
    }

    public int getBitterness() {
        return bitterness;
    }

    public int getAcidity() {
        return acidity;
    }

    public int getMilkiness() {
        return milkiness;
    }

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }
}
