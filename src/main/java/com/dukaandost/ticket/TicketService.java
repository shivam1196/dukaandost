package com.dukaandost.ticket;

import com.dukaandost.customer.CustomerNotFoundException;
import com.dukaandost.customer.CustomerRepository;
import com.dukaandost.order.Order;
import com.dukaandost.order.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * Creates a ticket from a customer's message, idempotently.
 * <p>
 * Transactions: this class is deliberately NOT {@code @Transactional}. The LLM call takes seconds, and holding
 * a DB transaction (and a pooled connection) open during it would starve the pool under load. Each repository
 * call runs in its own short transaction instead.
 * <p>
 * Idempotency, in two layers:
 * <ol>
 *   <li>Lookup by (customer, key) before the LLM call: a repeated request gets the stored ticket, no LLM call.</li>
 *   <li>The UNIQUE (customer_id, idempotency_key) constraint: if two requests race past the lookup (double click),
 *       only one insert wins. The loser catches the violation and returns the winner's ticket. Trade-off: in that
 *       race both requests pay for an LLM call, but only one ticket is ever stored.</li>
 * </ol>
 */
@Service
public class TicketService {

    private static final Logger log = LoggerFactory.getLogger(TicketService.class);

    private final TicketExtractor extractor;
    private final TicketRepository tickets;
    private final CustomerRepository customers;
    private final OrderRepository orders;

    public TicketService(TicketExtractor extractor, TicketRepository tickets,
                         CustomerRepository customers, OrderRepository orders) {
        this.extractor = extractor;
        this.tickets = tickets;
        this.customers = customers;
        this.orders = orders;
    }

    public CreateTicketResult create(long customerId, String idempotencyKey, String message) {
        var customer = customers.findById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException(customerId));

        var existing = tickets.findByCustomerIdAndIdempotencyKey(customerId, idempotencyKey);
        if (existing.isPresent()) {
            return replay(existing.get(), message);
        }

        // Slow part, outside any transaction. May throw TicketExtractionException (502) or a transport error (503).
        TicketDraft draft = extractor.extract(message);
        Order order = ownedOrderOrNull(draft.orderId(), customerId);

        var ticket = new Ticket(customer, order, idempotencyKey, message,
                draft.issueType(), draft.summary(), draft.sentiment());
        try {
            var saved = tickets.saveAndFlush(ticket);
            log.info("Ticket {} created for customer {} (issueType={}, priority={})",
                    saved.getId(), customerId, saved.getIssueType(), saved.getPriority());
            return CreateTicketResult.created(saved);
        } catch (DataIntegrityViolationException e) {
            // Most likely a concurrent request with the same key inserted first. If no such ticket exists,
            // it was some other constraint: rethrow, it is a bug.
            var winner = tickets.findByCustomerIdAndIdempotencyKey(customerId, idempotencyKey)
                    .orElseThrow(() -> e);
            log.info("Idempotency race for customer {}: returning ticket {}", customerId, winner.getId());
            return replay(winner, message);
        }
    }

    private static CreateTicketResult replay(Ticket existing, String message) {
        if (!existing.getMessage().equals(message)) {
            throw new IdempotencyKeyConflictException();
        }
        return CreateTicketResult.replayed(existing);
    }

    /**
     * The LLM read the order id from free text, so it is untrusted input: keep it only if this customer owns it.
     * Otherwise store no order. Not an error: the complaint is still real, and a distinct error would let a
     * caller probe which order ids exist.
     */
    private Order ownedOrderOrNull(Long orderId, long customerId) {
        if (orderId == null) {
            return null;
        }
        var order = orders.findByIdAndCustomerId(orderId, customerId);
        if (order.isEmpty()) {
            log.info("Extracted order id is not owned by customer {} or does not exist; ticket stored without order",
                    customerId);
        }
        return order.orElse(null);
    }
}
