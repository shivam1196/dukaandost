package com.dukaandost.ticket;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

/**
 * Turns a customer's free-text message into a {@link TicketDraft} with one LLM call (structured output).
 * <p>
 * Not done here (M2 step 3): Bean Validation of the draft and retrying with the error. Until then a draft
 * may break {@code TicketDraft}'s constraints, and a malformed reply throws a Jackson exception.
 */
@Component
public class TicketExtractor {

    private final ChatClient chatClient;

    public TicketExtractor(ChatClient.Builder chatClientBuilder,
                           @Value("classpath:prompts/ticket-extraction.st") Resource systemPrompt) {
        // A client of its own: the shared ChatClient bean carries the support-bot system prompt.
        // ChatClient.Builder is a prototype bean, so this builder is not shared with the chat client.
        // Temperature 0 for consistent extraction; the support chat keeps its own 0.2 (ADR-008).
        this.chatClient = chatClientBuilder
                .defaultSystem(systemPrompt)
                .defaultOptions(ChatOptions.builder().temperature(0.0))
                .build();
    }

    public TicketDraft extract(String customerMessage) {
        // entity() appends JSON format instructions + the TicketDraft JSON schema to the user message,
        // then parses the reply with Jackson (BeanOutputConverter). It does not run Bean Validation.
        return chatClient.prompt()
                .user(customerMessage)
                .call()
                .entity(TicketDraft.class);
    }
}
