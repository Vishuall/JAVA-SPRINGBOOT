package com.trading.backend.portfolio;

import java.math.BigDecimal;
import java.math.RoundingMode;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Shares a user holds in one symbol, with the average cost paid per share. */
@Entity
@Table(name = "positions")
public class Position {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 10)
    private String symbol;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "avg_cost", nullable = false, precision = 19, scale = 4)
    private BigDecimal avgCost;

    protected Position() {
    }

    public Position(Long userId, String symbol) {
        this.userId = userId;
        this.symbol = symbol;
        this.quantity = 0;
        this.avgCost = BigDecimal.ZERO.setScale(4);
    }

    public Long getUserId() { return userId; }
    public String getSymbol() { return symbol; }
    public int getQuantity() { return quantity; }
    public BigDecimal getAvgCost() { return avgCost; }

    /** Adds shares and recomputes the weighted-average cost per share. */
    public void buy(int shares, BigDecimal price) {
        BigDecimal oldTotal = avgCost.multiply(BigDecimal.valueOf(quantity));
        BigDecimal newTotal = price.multiply(BigDecimal.valueOf(shares));
        this.quantity += shares;
        this.avgCost = oldTotal.add(newTotal)
            .divide(BigDecimal.valueOf(quantity), 4, RoundingMode.HALF_UP);
    }

    /** Removes shares. The average cost of the remaining shares does not change. */
    public void sell(int shares) {
        this.quantity -= shares;
    }
}
