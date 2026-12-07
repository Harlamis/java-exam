package com.harlamis.dto;

import com.harlamis.model.Order;

import java.math.BigDecimal;

public record OrderResponse(Long id, String ownerId, String description, BigDecimal amount) {
    public static OrderResponse from(Order order) {
        return new OrderResponse(order.getId(), order.getOwnerId(), order.getDescription(), order.getAmount());
    }
}
