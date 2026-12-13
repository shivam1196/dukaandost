package com.dukaandost.order;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * API view of an order. Entities are never returned directly from controllers.
 */
public record OrderResponse(
        Long id,
        OrderStatus status,
        int quantity,
        BigDecimal amount,
        Instant createdAt,
        CustomerSummary customer,
        ProductSummary product) {

    public record CustomerSummary(Long id, String name) {
    }

    public record ProductSummary(Long id, String sku, String name) {
    }

    public static OrderResponse from(Order order) {
        var customer = order.getCustomer();
        var product = order.getProduct();
        return new OrderResponse(
                order.getId(),
                order.getStatus(),
                order.getQuantity(),
                order.getAmount(),
                order.getCreatedAt(),
                new CustomerSummary(customer.getId(), customer.getName()),
                new ProductSummary(product.getId(), product.getSku(), product.getName()));
    }
}
