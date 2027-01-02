package com.dukaandost.ticket;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns a customer's free-text message into a valid {@link TicketDraft} (structured output + validation-retry).
 * <p>
 * Each attempt's reply is parsed (Jackson) and then checked with Bean Validation. If either fails, the model gets
 * its own previous reply plus the list of problems and is asked again, up to {@link #MAX_ATTEMPTS} calls in total.
 * Retrying helps only because the prompt changes: at temperature 0 the same prompt would give the same answer.
 * <p>
 * Only parse and validation problems are retried. Transport failures (Ollama down, timeout) are not caught here:
 * Spring AI's own retry handles them (ADR-006), and retrying them again would multiply the wait.
 * A null {@code orderId} is valid (the message may name no order), so it never causes a retry.
 */
@Component
public class TicketExtractor {

    private static final Logger log = LoggerFactory.getLogger(TicketExtractor.class);

    /** First call + 2 retries (M2 spec). */
    static final int MAX_ATTEMPTS = 3;

    private final ChatClient chatClient;
    private final Validator validator;
    private final BeanOutputConverter<TicketDraft> converter = new BeanOutputConverter<>(TicketDraft.class);

    public TicketExtractor(ChatClient.Builder chatClientBuilder,
                           @Value("classpath:prompts/ticket-extraction.st") Resource systemPrompt,
                           Validator validator) {
        // A client of its own: the shared ChatClient bean carries the support-bot system prompt.
        // ChatClient.Builder is a prototype bean, so this builder is not shared with the chat client.
        // Temperature 0 for consistent extraction; the support chat keeps its own 0.2 (ADR-008).
        this.chatClient = chatClientBuilder
                .defaultSystem(systemPrompt)
                .defaultOptions(ChatOptions.builder().temperature(0.0))
                .build();
        this.validator = validator;
    }

    public TicketDraft extract(String customerMessage) {
        // We call the converter ourselves instead of entity(): entity() throws on a bad reply and loses the raw
        // text, but the retry must show the model what it sent. So the format instructions (JSON schema) that
        // entity() used to append are appended here. Messages passed this way are not treated as templates,
        // so braces in the customer's text or in the schema are safe.
        List<Message> conversation = new ArrayList<>();
        conversation.add(new UserMessage(customerMessage + "\n\n" + converter.getFormat()));

        Attempt attempt = null;
        for (int n = 1; n <= MAX_ATTEMPTS; n++) {
            // Transport exceptions propagate from here on purpose.
            String reply = chatClient.prompt()
                    .messages(List.copyOf(conversation))
                    .call()
                    .content();

            attempt = check(reply);
            if (attempt.isValid()) {
                if (n > 1) {
                    log.info("Ticket extraction succeeded on attempt {}/{}", n, MAX_ATTEMPTS);
                }
                return attempt.draft();
            }

            // Log field names only: the reply and the customer's message may contain personal data.
            log.warn("Ticket extraction attempt {}/{} invalid, fields: {}", n, MAX_ATTEMPTS, attempt.failedFields());
            conversation.add(new AssistantMessage(reply == null ? "" : reply));
            conversation.add(new UserMessage(feedback(attempt.problems())));
        }
        throw new TicketExtractionException(MAX_ATTEMPTS, attempt.failedFields());
    }

    /** Parse, then validate. Returns either a valid draft or the problems to send back to the model. */
    private Attempt check(String reply) {
        if (reply == null || reply.isBlank()) {
            return Attempt.invalid(List.of("The reply was empty."), List.of("<empty>"));
        }

        TicketDraft draft;
        try {
            draft = converter.convert(reply);
        } catch (JacksonException e) {
            // e.g. not JSON at all, or "BROKEN" for an enum. The Jackson message names the bad value and the
            // allowed values, which is exactly what the model needs to fix it.
            return Attempt.invalid(List.of("The reply is not valid JSON for the schema: " + e.getOriginalMessage()),
                    List.of("<parse>"));
        }
        if (draft == null) {
            return Attempt.invalid(List.of("The reply was JSON null instead of an object."), List.of("<null>"));
        }

        var violations = validator.validate(draft);
        if (violations.isEmpty()) {
            return Attempt.valid(draft);
        }
        var problems = violations.stream()
                .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                .sorted()
                .toList();
        var fields = violations.stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .distinct()
                .sorted()
                .toList();
        return Attempt.invalid(problems, fields);
    }

    private static String feedback(List<String> problems) {
        return "Your previous reply was not valid:\n- "
                + String.join("\n- ", problems)
                + "\nReply again with only the corrected JSON object, following the same JSON Schema."
                + " Use null for orderId if the message has no order number; never invent one.";
    }

    /**
     * Outcome of one attempt. {@code problems} go back to the model; {@code failedFields} are safe to log.
     */
    private record Attempt(TicketDraft draft, List<String> problems, List<String> failedFields) {

        static Attempt valid(TicketDraft draft) {
            return new Attempt(draft, List.of(), List.of());
        }

        static Attempt invalid(List<String> problems, List<String> failedFields) {
            return new Attempt(null, problems, failedFields);
        }

        boolean isValid() {
            return draft != null;
        }
    }
}
