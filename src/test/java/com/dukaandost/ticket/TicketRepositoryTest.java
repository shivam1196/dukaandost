package com.dukaandost.ticket;

import com.dukaandost.customer.CustomerRepository;
import com.dukaandost.order.OrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Runs against the compose Postgres with Flyway migrations applied, so it also checks V3 and the entity match.
 * Each test rolls back, so no tickets are left behind in the dev database.
 */
@SpringBootTest
@Transactional
class TicketRepositoryTest {

    @Autowired
    private TicketRepository tickets;

    @Autowired
    private CustomerRepository customers;

    @Autowired
    private OrderRepository orders;

    private Ticket newTicket(long customerId, Long orderId, String key) {
        var order = orderId == null ? null : orders.getReferenceById(orderId);
        return new Ticket(customers.getReferenceById(customerId), order, key,
                "Order 1 ka saaman toota aaya", IssueType.DAMAGED, "Item arrived damaged", Sentiment.NEGATIVE);
    }

    @Test
    void savesTicketAndFindsItByCustomerAndKey() {
        var saved = tickets.saveAndFlush(newTicket(1, 1L, "key-abc"));

        var found = tickets.findByCustomerIdAndIdempotencyKey(1L, "key-abc");

        assertThat(found).get().satisfies(t -> {
            assertThat(t.getId()).isEqualTo(saved.getId());
            assertThat(t.getStatus()).isEqualTo(TicketStatus.OPEN);
            assertThat(t.getPriority()).isEqualTo(Priority.MEDIUM);
            assertThat(t.getOrder().getId()).isEqualTo(1L);
        });
    }

    @Test
    void savesTicketWithoutOrder() {
        var saved = tickets.saveAndFlush(newTicket(1, null, "key-no-order"));

        assertThat(saved.getOrder()).isNull();
    }

    @Test
    void idempotencyKeyLookupIsScopedToCustomer() {
        tickets.saveAndFlush(newTicket(1, null, "shared-key"));

        assertThat(tickets.findByCustomerIdAndIdempotencyKey(2L, "shared-key")).isEmpty();
    }

    @Test
    void sameKeyForDifferentCustomersIsAllowed() {
        tickets.saveAndFlush(newTicket(1, null, "shared-key"));
        tickets.saveAndFlush(newTicket(2, null, "shared-key"));

        assertThat(tickets.findByCustomerIdAndIdempotencyKey(2L, "shared-key")).isPresent();
    }

    @Test
    void databaseRejectsDuplicateKeyForSameCustomer() {
        tickets.saveAndFlush(newTicket(1, null, "dup-key"));

        assertThatThrownBy(() -> tickets.saveAndFlush(newTicket(1, null, "dup-key")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
