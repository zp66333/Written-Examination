package com.coffeeshop.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "categories")
public class CategoryEntity {
    @Id
    private String id;
    @Column(nullable = false)
    private String name;

    public String getId() { return id; }
    public String getName() { return name; }
}
