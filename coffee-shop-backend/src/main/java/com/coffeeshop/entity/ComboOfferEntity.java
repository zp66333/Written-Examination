package com.coffeeshop.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "combo_offers")
public class ComboOfferEntity {
    @Id
    private String id;
    @Column(nullable = false)
    private String name;
    @Column(name = "first_item_id", nullable = false)
    private String firstItemId;
    @Column(name = "second_item_id", nullable = false)
    private String secondItemId;
    @Column(name = "bundle_price_minor", nullable = false)
    private long bundlePriceMinor;
    @Column(nullable = false)
    private boolean active;

    public String getId() { return id; }
    public String getName() { return name; }
    public String getFirstItemId() { return firstItemId; }
    public String getSecondItemId() { return secondItemId; }
    public long getBundlePriceMinor() { return bundlePriceMinor; }
    public boolean isActive() { return active; }
}
