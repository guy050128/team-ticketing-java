package com.acme.ticketing.service;

import com.acme.ticketing.auth.User;
import com.acme.ticketing.auth.AccountRole;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ServiceNotificationService {
    private final ServiceNotificationRepository notifications;
    private final ExternalDeliveryRepository deliveries;
    private final SimpMessagingTemplate messaging;

    public ServiceNotificationService(ServiceNotificationRepository notifications,
                                      ExternalDeliveryRepository deliveries,
                                      SimpMessagingTemplate messaging) {
        this.notifications = notifications; this.deliveries = deliveries; this.messaging = messaging;
    }

    @Transactional
    public ServiceNotification send(User recipient, ServiceTicket ticket, String title, String body) {
        String safeBody = body == null ? "" : body.trim();
        if (safeBody.length() > 1000) safeBody = safeBody.substring(0, 997) + "...";
        ServiceNotification notification = notifications.save(new ServiceNotification(recipient, ticket, title, safeBody));
        if (ticket != null && recipient.getRole() == AccountRole.CUSTOMER) {
            String content = "工单 " + ticket.getTicketNumber() + "：" + safeBody;
            if (content.length() > 1000) content = content.substring(0, 997) + "...";
            if (recipient.getEmail() != null && !recipient.getEmail().isBlank())
                deliveries.save(new ExternalDelivery(recipient, ticket, ExternalDelivery.Channel.EMAIL, content));
            if (recipient.getPhone() != null && !recipient.getPhone().isBlank())
                deliveries.save(new ExternalDelivery(recipient, ticket, ExternalDelivery.Channel.SMS, content));
        }
        messaging.convertAndSendToUser(recipient.getId().toString(), "/queue/notifications", view(notification));
        return notification;
    }

    public static java.util.Map<String, Object> view(ServiceNotification notification) {
        java.util.Map<String, Object> view = new java.util.LinkedHashMap<>();
        view.put("id", notification.getId()); view.put("ticketId", notification.getTicket() == null ? null : notification.getTicket().getId());
        view.put("title", notification.getTitle()); view.put("body", notification.getBody());
        view.put("createdAt", notification.getCreatedAt()); view.put("readAt", notification.getReadAt());
        return view;
    }
}
