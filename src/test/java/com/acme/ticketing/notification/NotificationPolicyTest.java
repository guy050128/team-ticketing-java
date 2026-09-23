package com.acme.ticketing.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class NotificationPolicyTest {
    @Test
    void assignedUserIsNotifiedWhenAnotherPersonActs() {
        assertEquals(7L, NotificationPolicy.recipientId(3L, 7L));
    }

    @Test
    void actorDoesNotReceiveNotificationAboutOwnChange() {
        assertNull(NotificationPolicy.recipientId(3L, 3L));
    }

    @Test
    void unassignedTicketHasNoRecipient() {
        assertNull(NotificationPolicy.recipientId(3L, null));
    }
}
