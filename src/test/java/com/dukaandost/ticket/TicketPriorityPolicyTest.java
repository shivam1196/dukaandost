package com.dukaandost.ticket;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class TicketPriorityPolicyTest {

    @ParameterizedTest
    @CsvSource({
            "NOT_DELIVERED, HIGH",
            "DAMAGED, MEDIUM",
            "WRONG_ITEM, MEDIUM",
            "REFUND_REQUEST, MEDIUM",
            "OTHER, LOW"
    })
    void mapsIssueTypeToPriority(IssueType issueType, Priority expected) {
        assertThat(TicketPriorityPolicy.priorityFor(issueType)).isEqualTo(expected);
    }

    @ParameterizedTest
    @EnumSource(IssueType.class)
    void everyIssueTypeHasAPriority(IssueType issueType) {
        assertThat(TicketPriorityPolicy.priorityFor(issueType)).isNotNull();
    }

    @Test
    void sentimentDoesNotChangePriority() {
        var calm = new Ticket(null, null, "key-1", "Order 1 damaged", IssueType.DAMAGED, "Damaged item", Sentiment.NEUTRAL);
        var angry = new Ticket(null, null, "key-2", "ORDER 1 DAMAGED!!!", IssueType.DAMAGED, "Damaged item", Sentiment.NEGATIVE);

        assertThat(angry.getPriority()).isEqualTo(calm.getPriority()).isEqualTo(Priority.MEDIUM);
    }
}
