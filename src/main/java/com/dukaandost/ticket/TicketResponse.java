package com.dukaandost.ticket;

import java.time.Instant;

/**
 * API view of a ticket. Entities are never returned directly from controllers.
 */
public record TicketResponse(
        Long id,
        Long orderId,
        IssueType issueType,
        Priority priority,
        String summary,
        Sentiment sentiment,
        TicketStatus status,
        Instant createdAt) {

    public static TicketResponse from(Ticket ticket) {
        var order = ticket.getOrder();
        return new TicketResponse(
                ticket.getId(),
                order == null ? null : order.getId(),
                ticket.getIssueType(),
                ticket.getPriority(),
                ticket.getSummary(),
                ticket.getSentiment(),
                ticket.getStatus(),
                ticket.getCreatedAt());
    }
}
