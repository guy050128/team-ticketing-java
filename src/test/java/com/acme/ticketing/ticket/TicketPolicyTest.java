package com.acme.ticketing.ticket;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TicketPolicyTest {
    @Test
    void openTicketCanStartOrBeCancelled() {
        assertTrue(TicketPolicy.canTransition(Status.OPEN, Status.IN_PROGRESS));
        assertTrue(TicketPolicy.canTransition(Status.OPEN, Status.CANCELLED));
        assertFalse(TicketPolicy.canTransition(Status.OPEN, Status.DONE));
    }

    @Test
    void completedTicketIsTerminal() {
        assertFalse(TicketPolicy.canTransition(Status.DONE, Status.OPEN));
        assertFalse(TicketPolicy.canTransition(Status.DONE, Status.IN_PROGRESS));
    }

    @Test
    void repeatingTheSameStatusIsNotAChange() {
        assertFalse(TicketPolicy.canTransition(Status.IN_PROGRESS, Status.IN_PROGRESS));
    }
}
