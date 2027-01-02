package com.dukaandost.ticket;

/**
 * Business rule: a ticket's priority comes from its issue type only.
 * The LLM never chooses priority, and tone or sentiment never changes it (DESIGN Rule 2).
 */
public final class TicketPriorityPolicy {

    private TicketPriorityPolicy() {
    }

    public static Priority priorityFor(IssueType issueType) {
        // Exhaustive switch without default: adding a new IssueType fails compilation here,
        // so a new type can never silently get a priority.
        return switch (issueType) {
            case NOT_DELIVERED -> Priority.HIGH;
            case DAMAGED, WRONG_ITEM, REFUND_REQUEST -> Priority.MEDIUM;
            case OTHER -> Priority.LOW;
        };
    }
}
