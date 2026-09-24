package com.acme.ticketing.service;

import com.acme.ticketing.auth.AccountRole;
import com.acme.ticketing.auth.User;
import com.acme.ticketing.auth.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/service")
@Transactional
public class ServiceCollaborationController {
    private final ServiceAccess access;
    private final UserRepository users;
    private final EmployeeProfileRepository employees;
    private final ServiceTicketRepository tickets;
    private final ServiceMessageRepository messages;
    private final ServiceNotificationRepository notifications;
    private final ServiceRatingRepository ratings;
    private final ServiceTicketEventRepository events;
    private final ServiceNotificationService notificationService;

    public ServiceCollaborationController(ServiceAccess access, UserRepository users, EmployeeProfileRepository employees,
            ServiceTicketRepository tickets, ServiceMessageRepository messages, ServiceNotificationRepository notifications,
            ServiceRatingRepository ratings, ServiceTicketEventRepository events, ServiceNotificationService notificationService) {
        this.access = access; this.users = users; this.employees = employees; this.tickets = tickets; this.messages = messages;
        this.notifications = notifications; this.ratings = ratings; this.events = events; this.notificationService = notificationService;
    }

    public record MessageRequest(@NotBlank @Size(max = 4000) String content) {}
    public record RatingRequest(@Min(1) @Max(5) int attitude, @Min(1) @Max(5) int speed,
                                @Min(1) @Max(5) int result, @Size(max = 2000) String comment) {}

    @GetMapping("/tickets/{ticketId}/messages")
    List<Map<String, Object>> messageList(@AuthenticationPrincipal Jwt jwt, @PathVariable Long ticketId) {
        ServiceTicket ticket = accessible(jwt, ticketId);
        return messages.findTop200ByTicket_IdOrderByIdAsc(ticket.getId()).stream().map(this::messageView).toList();
    }

    @PostMapping("/tickets/{ticketId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> sendMessage(@AuthenticationPrincipal Jwt jwt, @PathVariable Long ticketId, @Valid @RequestBody MessageRequest request) {
        ServiceTicket ticket = accessible(jwt, ticketId);
        AccountRole role = access.requireRole(jwt, AccountRole.CUSTOMER, AccountRole.SUPPORT, AccountRole.WORKER, AccountRole.ADMIN);
        if (ticket.getStatus() == ServiceTicketStatus.CLOSED || ticket.getStatus() == ServiceTicketStatus.CANCELLED)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ticket_conversation_closed");
        User sender = currentUser(jwt);
        ServiceMessage saved = messages.save(new ServiceMessage(ticket, sender, request.content().trim()));
        String body = sender.getDisplayName() + "：" + request.content().trim();
        if (role == AccountRole.CUSTOMER) {
            if (ticket.getSupport() != null) notificationService.send(ticket.getSupport().getUser(), ticket, "工单新消息", body);
            if (ticket.getWorker() != null) notificationService.send(ticket.getWorker().getUser(), ticket, "工单新消息", body);
        } else {
            notificationService.send(ticket.getCustomer(), ticket, "工单新消息", body);
            if (ticket.getSupport() != null && !ticket.getSupport().getUser().getId().equals(sender.getId()))
                notificationService.send(ticket.getSupport().getUser(), ticket, "工单新消息", body);
        }
        return messageView(saved);
    }

    @PostMapping("/tickets/{ticketId}/rating")
    Map<String, Object> rate(@AuthenticationPrincipal Jwt jwt, @PathVariable Long ticketId, @Valid @RequestBody RatingRequest request) {
        access.requireRole(jwt, AccountRole.CUSTOMER);
        ServiceTicket ticket = accessible(jwt, ticketId);
        if (ticket.getStatus() != ServiceTicketStatus.WAITING_RATING)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ticket_not_waiting_for_rating");
        User customer = currentUser(jwt);
        ratings.save(new ServiceRating(ticket, customer, request.attitude(), request.speed(), request.result(), request.comment()));
        ticket.setStatus(ServiceTicketStatus.CLOSED);
        events.save(new ServiceTicketEvent(ticket, customer, "RATED", "WAITING_RATING", "CLOSED"));
        if (ticket.getSupport() != null) notificationService.send(ticket.getSupport().getUser(), ticket, "客户已评价", "客户已提交服务评价。");
        if (ticket.getWorker() != null) notificationService.send(ticket.getWorker().getUser(), ticket, "工单已评价", "客户已提交服务评价。");
        return Map.of("ticketId", ticket.getId(), "status", ticket.getStatus(), "message", "感谢评价");
    }

    @GetMapping("/notifications")
    Map<String, Object> notificationList(@AuthenticationPrincipal Jwt jwt) {
        Long userId = access.userId(jwt);
        List<ServiceNotification> items = notifications.findTop100ByUser_IdOrderByIdDesc(userId);
        return Map.of("items", items.stream().map(ServiceNotificationService::view).toList(),
                "unread", notifications.countByUser_IdAndReadAtIsNull(userId));
    }

    @PostMapping("/notifications/{notificationId}/read")
    Map<String, Object> markRead(@AuthenticationPrincipal Jwt jwt, @PathVariable Long notificationId) {
        ServiceNotification notification = notifications.findByIdAndUser_Id(notificationId, access.userId(jwt))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "notification_not_found"));
        notification.markRead(); return ServiceNotificationService.view(notification);
    }

    private ServiceTicket accessible(Jwt jwt, Long ticketId) {
        AccountRole role = access.requireRole(jwt, AccountRole.CUSTOMER, AccountRole.SUPPORT, AccountRole.WORKER, AccountRole.ADMIN);
        ServiceTicket ticket = tickets.findById(ticketId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ticket_not_found"));
        Long userId = access.userId(jwt);
        if (role == AccountRole.CUSTOMER && !ticket.getCustomer().getId().equals(userId)) notFound();
        if (role == AccountRole.WORKER && (ticket.getWorker() == null || !ticket.getWorker().getUser().getId().equals(userId))) notFound();
        return ticket;
    }
    private User currentUser(Jwt jwt) { return users.findById(access.userId(jwt)).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "account_not_found")); }
    private void notFound() { throw new ResponseStatusException(HttpStatus.NOT_FOUND, "ticket_not_found"); }
    private Map<String, Object> messageView(ServiceMessage message) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", message.getId()); view.put("ticketId", message.getTicket().getId());
        view.put("senderId", message.getSender().getId()); view.put("senderName", message.getSender().getDisplayName());
        view.put("senderRole", message.getSender().getRole()); view.put("content", message.getContent()); view.put("createdAt", message.getCreatedAt());
        return view;
    }
}
