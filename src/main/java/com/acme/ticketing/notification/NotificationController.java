package com.acme.ticketing.notification;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {
    private final NotificationRepository notifications;

    public NotificationController(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public Map<String, Object> list(@AuthenticationPrincipal Jwt jwt,
                                    @RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "20") int size) {
        if (page < 0 || size < 1 || size > 50) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid_pagination");
        }
        Long userId = Long.valueOf(jwt.getSubject());
        Page<Notification> result = notifications.findByRecipient_Id(userId,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")));
        return Map.of("items", result.getContent().stream().map(this::view).toList(),
                "page", page, "size", size, "total", result.getTotalElements(),
                "unread", notifications.countByRecipient_IdAndReadAtIsNull(userId));
    }

    @PatchMapping("/{notificationId}/read")
    @Transactional
    public Map<String, Object> markRead(@PathVariable Long notificationId, @AuthenticationPrincipal Jwt jwt) {
        Notification notification = notifications.findByIdAndRecipient_Id(notificationId,
                Long.valueOf(jwt.getSubject()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "notification_not_found"));
        notification.markRead();
        return view(notification);
    }

    private Map<String, Object> view(Notification notification) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", notification.getId());
        result.put("ticketId", notification.getTicket().getId());
        result.put("projectId", notification.getTicket().getProject().getId());
        result.put("ticketTitle", notification.getTicket().getTitle());
        result.put("actorId", notification.getActor().getId());
        result.put("actorName", notification.getActor().getDisplayName());
        result.put("type", notification.getEventType());
        result.put("createdAt", notification.getCreatedAt());
        result.put("readAt", notification.getReadAt());
        return result;
    }
}
