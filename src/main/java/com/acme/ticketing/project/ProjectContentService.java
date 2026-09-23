package com.acme.ticketing.project;

import com.acme.ticketing.notification.NotificationRepository;
import com.acme.ticketing.ticket.TicketEventRepository;
import com.acme.ticketing.ticket.TicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProjectContentService {
    private final NotificationRepository notifications;
    private final TicketEventRepository events;
    private final TicketRepository tickets;

    public ProjectContentService(NotificationRepository notifications, TicketEventRepository events,
                                 TicketRepository tickets) {
        this.notifications = notifications;
        this.events = events;
        this.tickets = tickets;
    }

    @Transactional
    public void deleteTicket(Long ticketId) {
        notifications.deleteForTicket(ticketId);
        events.deleteForTicket(ticketId);
        tickets.deleteById(ticketId);
    }

    @Transactional
    public void deleteProject(Long projectId) {
        notifications.deleteForProject(projectId);
        events.deleteForProject(projectId);
        tickets.deleteForProject(projectId);
    }
}
