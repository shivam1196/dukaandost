package com.dukaandost.order;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    /**
     * Loads the order together with its customer and product in a single query,
     * so the lazy associations can be read after the transaction ends (open-in-view is off).
     */
    @EntityGraph(attributePaths = {"customer", "product"})
    Optional<Order> findWithDetailsById(Long id);

    /**
     * Ownership-scoped lookup: empty when the order does not exist or belongs to another customer.
     * Use this (not findById) whenever the order id came from a customer or from the LLM.
     */
    Optional<Order> findByIdAndCustomerId(Long id, Long customerId);
}
