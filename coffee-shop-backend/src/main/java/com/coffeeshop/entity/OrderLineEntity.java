package com.coffeeshop.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "order_lines")
public class OrderLineEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private OrderEntity order;

    @Column(name = "item_id", nullable = false)
    private String itemId;
    @Column(nullable = false)
    private String name;
    @Column(name = "unit_price_minor", nullable = false)
    private long unitPriceMinor;
    @Column(nullable = false)
    private int quantity;
    @Column(name = "line_total_minor", nullable = false)
    private long lineTotalMinor;

    public OrderLineEntity() {}

    public OrderLineEntity(OrderEntity order, String itemId, String name, long unitPriceMinor, int quantity) {
        this.order = order;
        this.itemId = itemId;
        this.name = name;
        this.unitPriceMinor = unitPriceMinor;
        this.quantity = quantity;
        this.lineTotalMinor = unitPriceMinor * quantity;
    }

    public String getItemId() { return itemId; }
    public String getName() { return name; }
    public long getUnitPriceMinor() { return unitPriceMinor; }
    public int getQuantity() { return quantity; }
    public long getLineTotalMinor() { return lineTotalMinor; }
}
