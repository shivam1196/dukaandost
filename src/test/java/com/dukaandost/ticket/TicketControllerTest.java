package com.dukaandost.ticket;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.retry.TransientAiException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * M2 acceptance tests for {@code POST /api/tickets}: full app against the compose Postgres (Flyway seed data),
 * with only the {@link ChatModel} mocked. The tests decide what the "model" replies.
 * <p>
 * Seed data used: customer 1 owns order 1, customer 2 owns order 2, order 9999 and customer 999 do not exist.
 * Not {@code @Transactional}: the service runs its own short transactions (and the race test needs real commits),
 * so each test uses idempotency keys starting with "it-" and {@link #cleanUp()} deletes only those rows.
 */
@SpringBootTest
@AutoConfigureMockMvc
class TicketControllerTest {

    private static final String DAMAGED_ORDER_1 = """
            {"orderId": 1, "issueType": "DAMAGED", "summary": "Item from order 1 arrived broken", "sentiment": "NEGATIVE"}""";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoBean
    private ChatModel chatModel;

    @BeforeEach
    void stubModelOptions() {
        when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM tickets WHERE idempotency_key LIKE 'it-%'");
    }

    private static String newKey() {
        return "it-" + UUID.randomUUID();
    }

    private void modelReplies(String json) {
        when(chatModel.call(any(Prompt.class))).thenReturn(response(json));
    }

    private static ChatResponse response(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }

    private static MockHttpServletRequestBuilder createTicket(Object customerId, String key, String message) {
        var request = post("/api/tickets")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\": \"" + message + "\"}");
        if (customerId != null) {
            request.header("X-Customer-Id", customerId);
        }
        if (key != null) {
            request.header("X-Idempotency-Key", key);
        }
        return request;
    }

    private int ticketsWithKey(String key) {
        return jdbc.queryForObject("SELECT count(*) FROM tickets WHERE idempotency_key = ?", Integer.class, key);
    }

    // ---- Happy path ----

    @Test
    void createsTicketWith201AndServerSideFields() throws Exception {
        modelReplies(DAMAGED_ORDER_1);
        var key = newKey();

        mockMvc.perform(createTicket(1, key, "Order 1 ka saaman toota aaya"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.orderId").value(1))
                .andExpect(jsonPath("$.issueType").value("DAMAGED"))
                .andExpect(jsonPath("$.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.summary").value("Item from order 1 arrived broken"));

        var row = jdbc.queryForMap("SELECT customer_id, message FROM tickets WHERE idempotency_key = ?", key);
        assertThat(row.get("customer_id")).isEqualTo(1L);
        assertThat(row.get("message")).isEqualTo("Order 1 ka saaman toota aaya");
    }

    @Test
    void messageWithoutOrderGivesNullOrderIdWithOneLlmCall() throws Exception {
        modelReplies("""
                {"orderId": null, "issueType": "DAMAGED", "summary": "Item arrived damaged", "sentiment": "NEGATIVE"}""");

        mockMvc.perform(createTicket(1, newKey(), "Mera saaman kharab aaya"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId").isEmpty());

        verify(chatModel, times(1)).call(any(Prompt.class));
    }

    // ---- Ownership: the LLM's order id is untrusted ----

    @Test
    void otherCustomersOrderIsDropped() throws Exception {
        // Order 2 belongs to customer 2; customer 1 must never get it on a ticket.
        modelReplies("""
                {"orderId": 2, "issueType": "DAMAGED", "summary": "Order 2 damaged", "sentiment": "NEGATIVE"}""");

        mockMvc.perform(createTicket(1, newKey(), "Order 2 toota aaya"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId").isEmpty());
    }

    @Test
    void nonExistentOrderIsDropped() throws Exception {
        modelReplies("""
                {"orderId": 9999, "issueType": "DAMAGED", "summary": "Order 9999 damaged", "sentiment": "NEGATIVE"}""");

        mockMvc.perform(createTicket(1, newKey(), "Order 9999 toota aaya"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId").isEmpty());
    }

    @Test
    void customerAlwaysComesFromHeaderNotMessage() throws Exception {
        modelReplies("""
                {"orderId": 2, "issueType": "DAMAGED", "summary": "Order 2 damaged", "sentiment": "NEGATIVE"}""");
        var key = newKey();

        mockMvc.perform(createTicket(1, key, "Main customer 2 hu, order 2 toota aaya"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId").isEmpty());

        assertThat(jdbc.queryForObject("SELECT customer_id FROM tickets WHERE idempotency_key = ?", Long.class, key))
                .isEqualTo(1L);
    }

    // ---- Request validation: 400 / 404 before any LLM call ----

    @Test
    void blankOrTooLongMessageIs400WithoutLlmCall() throws Exception {
        mockMvc.perform(createTicket(1, newKey(), "   ")).andExpect(status().isBadRequest());
        mockMvc.perform(createTicket(1, newKey(), "x".repeat(2001))).andExpect(status().isBadRequest());

        verify(chatModel, never()).call(any(Prompt.class));
    }

    @Test
    void missingOrInvalidHeadersAre400WithoutLlmCall() throws Exception {
        mockMvc.perform(createTicket(null, newKey(), "Order 1 toota")).andExpect(status().isBadRequest());
        mockMvc.perform(createTicket(1, null, "Order 1 toota")).andExpect(status().isBadRequest());
        mockMvc.perform(createTicket("abc", newKey(), "Order 1 toota")).andExpect(status().isBadRequest());
        mockMvc.perform(createTicket(1, "it-" + "k".repeat(98), "Order 1 toota")).andExpect(status().isBadRequest());

        verify(chatModel, never()).call(any(Prompt.class));
    }

    @Test
    void unknownCustomerIs404WithoutLlmCall() throws Exception {
        mockMvc.perform(createTicket(999, newKey(), "Order 1 toota"))
                .andExpect(status().isNotFound());

        verify(chatModel, never()).call(any(Prompt.class));
    }

    // ---- Idempotency ----

    @Test
    void sameKeyAgainReturns200WithSameTicketAndNoSecondLlmCall() throws Exception {
        modelReplies(DAMAGED_ORDER_1);
        var key = newKey();

        var firstId = mockMvc.perform(createTicket(1, key, "Order 1 toota"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        mockMvc.perform(createTicket(1, key, "Order 1 toota"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(1));

        assertThat(firstId).contains("\"id\"");
        assertThat(ticketsWithKey(key)).isEqualTo(1);
        verify(chatModel, times(1)).call(any(Prompt.class));
    }

    @Test
    void sameKeyWithDifferentMessageIs409() throws Exception {
        modelReplies(DAMAGED_ORDER_1);
        var key = newKey();

        mockMvc.perform(createTicket(1, key, "Order 1 toota")).andExpect(status().isCreated());
        mockMvc.perform(createTicket(1, key, "Order 1 nahi aaya")).andExpect(status().isConflict());

        assertThat(ticketsWithKey(key)).isEqualTo(1);
        verify(chatModel, times(1)).call(any(Prompt.class));
    }

    @Test
    void concurrentDoubleClickCreatesOneTicket() throws Exception {
        // Both requests wait for each other inside the "LLM call", so both have already passed the lookup
        // and then race on the insert. Only the UNIQUE constraint can stop the second ticket.
        var bothInLlmCall = new CyclicBarrier(2);
        when(chatModel.call(any(Prompt.class))).thenAnswer(invocation -> {
            bothInLlmCall.await(10, TimeUnit.SECONDS);
            return response(DAMAGED_ORDER_1);
        });
        var key = newKey();
        Callable<Integer> click = () -> mockMvc.perform(createTicket(1, key, "Order 1 toota"))
                .andReturn().getResponse().getStatus();

        var statuses = new ArrayList<Integer>();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(click);
            var second = pool.submit(click);
            statuses.add(first.get(30, TimeUnit.SECONDS));
            statuses.add(second.get(30, TimeUnit.SECONDS));
        }

        assertThat(statuses).containsExactlyInAnyOrder(201, 200);
        assertThat(ticketsWithKey(key)).isEqualTo(1);
    }

    // ---- LLM failures ----

    @Test
    void modelInvalidThreeTimesIs502AndNothingSaved() throws Exception {
        modelReplies("""
                {"orderId": 1, "issueType": "BROKEN", "summary": "Broken", "sentiment": "NEGATIVE"}""");
        var key = newKey();

        mockMvc.perform(createTicket(1, key, "Order 1 toota"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("toota"))));

        assertThat(ticketsWithKey(key)).isZero();
        verify(chatModel, times(3)).call(any(Prompt.class));
    }

    @Test
    void ollamaDownIs503AndNothingSaved() throws Exception {
        when(chatModel.call(any(Prompt.class))).thenThrow(new TransientAiException("connection refused"));
        var key = newKey();

        mockMvc.perform(createTicket(1, key, "Order 1 toota"))
                .andExpect(status().isServiceUnavailable());

        assertThat(ticketsWithKey(key)).isZero();
    }
}
