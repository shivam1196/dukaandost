package com.dukaandost.ticket;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * {@code POST /api/tickets}: turn a customer's message into a ticket.
 * <p>
 * The customer comes from the {@code X-Customer-Id} header (no real auth yet, M2 scope), never from the message.
 * All request checks (body, headers) run before any LLM call.
 */
@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    /** Matches tickets.idempotency_key VARCHAR(100). */
    static final int MAX_IDEMPOTENCY_KEY_LENGTH = 100;

    private final TicketService ticketService;

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @PostMapping
    public ResponseEntity<TicketResponse> create(@RequestHeader("X-Customer-Id") long customerId,
                                                 @RequestHeader("X-Idempotency-Key") String idempotencyKey,
                                                 @Valid @RequestBody CreateTicketRequest request) {
        if (idempotencyKey.isBlank() || idempotencyKey.length() > MAX_IDEMPOTENCY_KEY_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "X-Idempotency-Key must be 1-" + MAX_IDEMPOTENCY_KEY_LENGTH + " characters");
        }
        var result = ticketService.create(customerId, idempotencyKey, request.message());
        var status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(TicketResponse.from(result.ticket()));
    }
}
