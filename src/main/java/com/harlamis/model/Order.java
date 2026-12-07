package com.harlamis.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Getter
@Setter
@Table(name = "orders")
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, name = "owner_id", length = 100)
    private String ownerId;

    @Column(name = "description", length = 255, nullable = false)
    private String description;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    public Order(String ownerId, String description, BigDecimal amount) {
        this.ownerId = ownerId;
        this.description = description;
        this.amount = amount;
    }
}
