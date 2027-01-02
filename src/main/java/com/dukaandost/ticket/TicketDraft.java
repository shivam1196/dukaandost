package com.dukaandost.ticket;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * What the LLM extracts from the customer's message. Only fields that can be read from the text live here:
 * id, customer, priority, status and timestamps are set by the server.
 *
 * @param orderId   null when the message does not mention an order (the model must not invent one)
 */
public record TicketDraft(
        Long orderId,
        @NotNull IssueType issueType,
        @NotBlank @Size(max = 200) String summary,
        @NotNull Sentiment sentiment) {
}
