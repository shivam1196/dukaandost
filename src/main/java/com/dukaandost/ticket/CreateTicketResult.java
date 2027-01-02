package com.dukaandost.ticket;

/**
 * @param created true if this request created the ticket (201); false if it returned an existing one
 *                for the same idempotency key (200)
 */
public record CreateTicketResult(Ticket ticket, boolean created) {

    static CreateTicketResult created(Ticket ticket) {
        return new CreateTicketResult(ticket, true);
    }

    static CreateTicketResult replayed(Ticket ticket) {
        return new CreateTicketResult(ticket, false);
    }
}
