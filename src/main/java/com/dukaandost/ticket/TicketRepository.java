package com.dukaandost.ticket;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    /**
     * Idempotency lookup. Always scoped by customer: a key is only unique per customer.
     * Fetches the order too, so the response can read it after the transaction ends (open-in-view is off).
     */
    @EntityGraph(attributePaths = "order")
    Optional<Ticket> findByCustomerIdAndIdempotencyKey(Long customerId, String idempotencyKey);
}
