package com.coffeeshop.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "menu_items")
public class MenuItemEntity {
    @Id
    private String id;
    @Column(name = "category_id", nullable = false)
    private String categoryId;
    @Column(nullable = false)
    private String name;
    @Column(name = "price_minor", nullable = false)
    private long priceMinor;
    @Column(nullable = false, length = 3)
    private String currency;
    @Column(name = "available_stock", nullable = false)
    private int availableStock;
    @Column(nullable = false)
    private boolean available;

    public String getId() { return id; }
    public String getCategoryId() { return categoryId; }
    public String getName() { return name; }
    public long getPriceMinor() { return priceMinor; }
    public String getCurrency() { return currency; }
    public int getAvailableStock() { return availableStock; }
    public boolean isAvailable() { return available; }
}
