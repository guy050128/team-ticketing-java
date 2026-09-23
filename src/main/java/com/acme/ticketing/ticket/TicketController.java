package com.acme.ticketing.ticket;

import com.acme.ticketing.auth.User;
import com.acme.ticketing.auth.UserRepository;
import com.acme.ticketing.notification.NotificationService;
import com.acme.ticketing.project.Project;
import com.acme.ticketing.project.ProjectRepository;
import com.acme.ticketing.project.ProjectContentService;
import com.acme.ticketing.team.TeamService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/tickets")
public class TicketController {
    private final ProjectRepository projects;
    private final TicketRepository tickets;
    private final TicketEventRepository events;
    private final UserRepository users;
    private final TeamService teams;
    private final NotificationService notifications;
    private final ProjectContentService projectContent;

    public TicketController(ProjectRepository projects, TicketRepository tickets, TicketEventRepository events,
                            UserRepository users, TeamService teams, NotificationService notifications,
                            ProjectContentService projectContent) {
        this.projects = projects;
        this.tickets = tickets;
        this.events = events;
        this.users = users;
        this.teams = teams;
        this.notifications = notifications;
        this.projectContent = projectContent;
    }

    public record CreateRequest(@NotBlank @Size(max = 200) String title,
                                @Size(max = 10000) String description,
                                Priority priority, Instant dueAt) {}

    public record UpdateRequest(@NotBlank @Size(max = 200) String title,
                                @Size(max = 10000) String description,
                                @NotNull Priority priority, Instant dueAt) {}

    public record ChangeRequest(@NotNull Status status) {}
    public record AssignRequest(Long assigneeId) {}

    @GetMapping
    @Transactional(readOnly = true)
    public Map<String, Object> list(@PathVariable Long projectId, @AuthenticationPrincipal Jwt jwt,
                                    @RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "20") int size,
                                    @RequestParam(required = false) Status status) {
        project(projectId, userId(jwt));
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid_pagination");
        }
        Pageable paging = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "updatedAt"));
        Page<Ticket> result = status == null
                ? tickets.findByProject_Id(projectId, paging)
                : tickets.findByProject_IdAndStatus(projectId, status, paging);
        return Map.of("items", result.getContent().stream().map(this::view).toList(),
                "page", page, "size", size, "total", result.getTotalElements());
    }

    @GetMapping("/{ticketId}")
    @Transactional(readOnly = true)
    public Map<String, Object> detail(@PathVariable Long projectId, @PathVariable Long ticketId,
                                      @AuthenticationPrincipal Jwt jwt) {
        return view(ticket(projectId, ticketId, userId(jwt)));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> create(@PathVariable Long projectId, @AuthenticationPrincipal Jwt jwt,
                                      @Valid @RequestBody CreateRequest request) {
        Long actorId = userId(jwt);
        Project project = project(projectId, actorId);
        User actor = user(actorId);
        Ticket ticket = tickets.save(new Ticket(project, request.title().trim(), request.description(),
                request.priority() == null ? Priority.NORMAL : request.priority(), actor, request.dueAt()));
        events.save(new TicketEvent(ticket, actor, "CREATED", null, ticket.getTitle()));
        return view(ticket);
    }

    @PutMapping("/{ticketId}")
    @Transactional
    public Map<String, Object> update(@PathVariable Long projectId, @PathVariable Long ticketId,
                                      @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UpdateRequest request) {
        Long actorId = userId(jwt);
        Ticket ticket = ticket(projectId, ticketId, actorId);
        List<String> changed = new ArrayList<>();
        String title = request.title().trim();
        if (!Objects.equals(ticket.getTitle(), title)) changed.add("title");
        if (!Objects.equals(ticket.getDescription(), request.description())) changed.add("description");
        if (ticket.getPriority() != request.priority()) changed.add("priority");
        if (!Objects.equals(ticket.getDueAt(), request.dueAt())) changed.add("dueAt");
        if (!changed.isEmpty()) {
            ticket.updateDetails(title, request.description(), request.priority(), request.dueAt());
            events.save(new TicketEvent(ticket, user(actorId), "DETAILS_UPDATED", null,
                    String.join(",", changed)));
        }
        return view(ticket);
    }

    @DeleteMapping("/{ticketId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void delete(@PathVariable Long projectId, @PathVariable Long ticketId,
                       @AuthenticationPrincipal Jwt jwt) {
        ticket(projectId, ticketId, userId(jwt));
        projectContent.deleteTicket(ticketId);
    }

    @PatchMapping("/{ticketId}/status")
    @Transactional
    public Map<String, Object> status(@PathVariable Long projectId, @PathVariable Long ticketId,
                                      @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ChangeRequest request) {
        Long actorId = userId(jwt);
        Ticket ticket = ticket(projectId, ticketId, actorId);
        Status old = ticket.getStatus();
        if (old == request.status()) return view(ticket);
        if (!TicketPolicy.canTransition(old, request.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "invalid_status_transition");
        }
        ticket.setStatus(request.status());
        User actor = user(actorId);
        events.save(new TicketEvent(ticket, actor, "STATUS_CHANGED", old.name(), request.status().name()));
        notifications.onStatusChange(ticket, actor);
        return view(ticket);
    }

    @PatchMapping("/{ticketId}/assignee")
    @Transactional
    public Map<String, Object> assign(@PathVariable Long projectId, @PathVariable Long ticketId,
                                      @AuthenticationPrincipal Jwt jwt, @RequestBody AssignRequest request) {
        Long actorId = userId(jwt);
        Ticket ticket = ticket(projectId, ticketId, actorId);
        User target = request.assigneeId() == null ? null : user(request.assigneeId());
        if (target != null) teams.requireMember(ticket.getProject().getTeam().getId(), target.getId());
        String old = ticket.getAssignee() == null ? null : ticket.getAssignee().getId().toString();
        String next = target == null ? null : target.getId().toString();
        if (!Objects.equals(old, next)) {
            ticket.setAssignee(target);
            User actor = user(actorId);
            events.save(new TicketEvent(ticket, actor, "ASSIGNEE_CHANGED", old, next));
            notifications.onAssignment(ticket, actor, target);
        }
        return view(ticket);
    }

    @GetMapping("/{ticketId}/events")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> history(@PathVariable Long projectId, @PathVariable Long ticketId,
                                             @AuthenticationPrincipal Jwt jwt) {
        ticket(projectId, ticketId, userId(jwt));
        return events.findByTicket_IdOrderByIdAsc(ticketId).stream().map(event -> {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("id", event.getId());
            result.put("actorId", event.getActorId());
            result.put("actorName", event.getActorName());
            result.put("type", event.getEventType());
            result.put("oldValue", event.getOldValue());
            result.put("newValue", event.getNewValue());
            result.put("createdAt", event.getCreatedAt());
            return result;
        }).toList();
    }

    private Project project(Long id, Long actorId) {
        Project project = projects.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "project_not_found"));
        teams.requireMember(project.getTeam().getId(), actorId);
        return project;
    }

    private Ticket ticket(Long projectId, Long ticketId, Long actorId) {
        project(projectId, actorId);
        return tickets.findById(ticketId)
                .filter(ticket -> ticket.getProject().getId().equals(projectId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ticket_not_found"));
    }

    private User user(Long id) {
        return users.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "user_not_found"));
    }

    private Long userId(Jwt jwt) { return Long.valueOf(jwt.getSubject()); }

    private Map<String, Object> view(Ticket ticket) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", ticket.getId());
        result.put("projectId", ticket.getProject().getId());
        result.put("title", ticket.getTitle());
        result.put("description", ticket.getDescription());
        result.put("status", ticket.getStatus());
        result.put("priority", ticket.getPriority());
        result.put("assigneeId", ticket.getAssignee() == null ? null : ticket.getAssignee().getId());
        result.put("dueAt", ticket.getDueAt());
        result.put("version", ticket.getVersion());
        result.put("createdAt", ticket.getCreatedAt());
        result.put("updatedAt", ticket.getUpdatedAt());
        return result;
    }
}
