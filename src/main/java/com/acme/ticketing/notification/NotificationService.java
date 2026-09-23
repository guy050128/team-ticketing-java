package com.acme.ticketing.notification;

import com.acme.ticketing.auth.User;
import com.acme.ticketing.ticket.Ticket;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {
    private final NotificationRepository notifications;

    public NotificationService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    public void onAssignment(Ticket ticket, User actor, User assignee) {
        saveForRecipient(ticket, actor, assignee, "ASSIGNED");
    }

    public void onStatusChange(Ticket ticket, User actor) {
        saveForRecipient(ticket, actor, ticket.getAssignee(), "STATUS_CHANGED");
    }

    private void saveForRecipient(Ticket ticket, User actor, User candidate, String eventType) {
        Long candidateId = candidate == null ? null : candidate.getId();
        if (NotificationPolicy.recipientId(actor.getId(), candidateId) != null) {
            notifications.save(new Notification(candidate, ticket, actor, eventType));
        }
    }
}
