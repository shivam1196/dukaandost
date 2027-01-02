package com.dukaandost.ticket;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    /**
     * Idempotency lookup. Always scoped by customer: a key is only unique per customer.
     */
    Optional<Ticket> findByCustomerIdAndIdempotencyKey(Long customerId, String idempotencyKey);
}
