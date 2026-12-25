package com.coffee.profile;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Health and flavor data of one customer. The primary key is the user id (one profile per user).
 * Contains health data: never log it and never add a toString() that prints it.
 */
@Entity
@Table(name = "profiles")
public class Profile {

    @Id
    @Column(name = "user_id")
    private Long userId;

    private Integer age;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "caffeine_sensitivity", nullable = false, length = 10)
    private CaffeineSensitivity caffeineSensitivity;

    @Column(nullable = false)
    private boolean pregnant;

    @Column(name = "lactose_intolerant", nullable = false)
    private boolean lactoseIntolerant;

    @Column(name = "limits_sugar", nullable = false)
    private boolean limitsSugar;

    @Column(name = "daily_caffeine_limit_mg")
    private Integer dailyCaffeineLimitMg;

    @Column(nullable = false)
    private int sweetness;

    @Column(nullable = false)
    private int bitterness;

    @Column(nullable = false)
    private int acidity;

    @Column(nullable = false)
    private int milkiness;

    protected Profile() {
    }

    /** Default profile for a new customer (API contract section 2). */
    public static Profile defaults(Long userId) {
        Profile p = new Profile();
        p.userId = userId;
        p.age = null;
        p.caffeineSensitivity = CaffeineSensitivity.MEDIUM;
        p.pregnant = false;
        p.lactoseIntolerant = false;
        p.limitsSugar = false;
        p.dailyCaffeineLimitMg = null;
        p.sweetness = 3;
        p.bitterness = 3;
        p.acidity = 3;
        p.milkiness = 3;
        return p;
    }

    public void update(Integer age, CaffeineSensitivity caffeineSensitivity, boolean pregnant,
                       boolean lactoseIntolerant, boolean limitsSugar, Integer dailyCaffeineLimitMg,
                       int sweetness, int bitterness, int acidity, int milkiness) {
        this.age = age;
        this.caffeineSensitivity = caffeineSensitivity;
        this.pregnant = pregnant;
        this.lactoseIntolerant = lactoseIntolerant;
        this.limitsSugar = limitsSugar;
        this.dailyCaffeineLimitMg = dailyCaffeineLimitMg;
        this.sweetness = sweetness;
        this.bitterness = bitterness;
        this.acidity = acidity;
        this.milkiness = milkiness;
    }

    public Long getUserId() {
        return userId;
    }

    public Integer getAge() {
        return age;
    }

    public CaffeineSensitivity getCaffeineSensitivity() {
        return caffeineSensitivity;
    }

    public boolean isPregnant() {
        return pregnant;
    }

    public boolean isLactoseIntolerant() {
        return lactoseIntolerant;
    }

    public boolean isLimitsSugar() {
        return limitsSugar;
    }

    public Integer getDailyCaffeineLimitMg() {
        return dailyCaffeineLimitMg;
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

    public boolean isComplete() {
        return age != null;
    }
}
