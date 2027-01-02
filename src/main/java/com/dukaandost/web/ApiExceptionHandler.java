package com.dukaandost.web;

import com.dukaandost.customer.CustomerNotFoundException;
import com.dukaandost.ticket.IdempotencyKeyConflictException;
import com.dukaandost.ticket.TicketExtractionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.ai.retry.TransientAiException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns exceptions from any controller into RFC 9457 ProblemDetail responses.
 * <p>
 * Extends {@link ResponseEntityExceptionHandler} so Spring MVC's own exceptions (validation 400,
 * missing parameter, 404, ...) keep their proper status. Spring Boot's built-in problem-details
 * handler backs off when this bean exists. Within one advice the closest matching exception type
 * wins, so the catch-all {@link Exception} handler below does not swallow those.
 * <p>
 * Response bodies never carry exception messages or stack traces; those go to the log only.
 * Streaming chat errors do not come here: they are sent as an SSE {@code error} event by the controller.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private static final String ASSISTANT_UNAVAILABLE =
            "Assistant is temporarily unavailable. Please try again in a moment.";

    /**
     * The LLM server (Ollama) could not be reached, after Spring AI's retries.
     */
    @ExceptionHandler(ResourceAccessException.class)
    public ProblemDetail llmUnreachable(ResourceAccessException e) {
        log.warn("LLM unreachable: {}", e.getMessage());
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "Assistant unavailable", ASSISTANT_UNAVAILABLE);
    }

    /**
     * The LLM failed in a way that may succeed later (overloaded, rate limited, 5xx), after retries.
     */
    @ExceptionHandler(TransientAiException.class)
    public ProblemDetail llmTemporarilyFailing(TransientAiException e) {
        log.warn("LLM transient failure: {}", e.getMessage());
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "Assistant unavailable", ASSISTANT_UNAVAILABLE);
    }

    /**
     * The LLM rejected the request and retrying will not help (e.g. model not found, bad request).
     * 502: our upstream failed, not the customer's request. Needs a fix on our side.
     */
    @ExceptionHandler(NonTransientAiException.class)
    public ProblemDetail llmRejected(NonTransientAiException e) {
        log.error("LLM rejected the request: {}", e.getMessage());
        return problem(HttpStatus.BAD_GATEWAY, "Assistant error", ASSISTANT_UNAVAILABLE);
    }

    /**
     * The model kept returning invalid ticket JSON until the retry cap. 502: our upstream failed, nothing was saved,
     * and the client may retry with the same idempotency key.
     */
    @ExceptionHandler(TicketExtractionException.class)
    public ProblemDetail ticketExtractionFailed(TicketExtractionException e) {
        log.warn(e.getMessage()); // field names only, no customer text
        return problem(HttpStatus.BAD_GATEWAY, "Could not process message",
                "We could not turn your message into a ticket right now. Please try again.");
    }

    @ExceptionHandler(IdempotencyKeyConflictException.class)
    public ProblemDetail idempotencyKeyConflict(IdempotencyKeyConflictException e) {
        return problem(HttpStatus.CONFLICT, "Idempotency key conflict",
                "This X-Idempotency-Key was already used with a different message. Use a new key for a new message.");
    }

    @ExceptionHandler(CustomerNotFoundException.class)
    public ProblemDetail customerNotFound(CustomerNotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, "Customer not found", "No customer with this X-Customer-Id.");
    }

    /**
     * Anything else is a bug on our side. Full stack trace in the log, a generic message to the client.
     */
    @ExceptionHandler(Exception.class)
    public ProblemDetail unexpected(Exception e) {
        log.error("Unhandled exception", e);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Internal error",
                "Something went wrong on our side. Please try again later.");
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }
}
