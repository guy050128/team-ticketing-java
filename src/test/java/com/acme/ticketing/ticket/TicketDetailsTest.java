package com.acme.ticketing.ticket;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class TicketDetailsTest {
    @Test
    void updateReplacesEditableFieldsAndKeepsStatus() {
        Instant originalDueAt = Instant.parse("2026-10-01T10:00:00Z");
        Ticket ticket = new Ticket(null, "Original", "Original description", Priority.NORMAL, null, originalDueAt);

        Instant newDueAt = Instant.parse("2026-10-05T10:00:00Z");
        ticket.updateDetails("Revised", "Revised description", Priority.HIGH, newDueAt);

        assertEquals("Revised", ticket.getTitle());
        assertEquals("Revised description", ticket.getDescription());
        assertEquals(Priority.HIGH, ticket.getPriority());
        assertEquals(newDueAt, ticket.getDueAt());
        assertEquals(Status.OPEN, ticket.getStatus());
    }
}
