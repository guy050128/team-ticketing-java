package com.acme.ticketing.service;

import com.acme.ticketing.auth.AccountRole;
import com.acme.ticketing.auth.User;
import com.acme.ticketing.auth.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.time.ZoneId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/service")
@Transactional
public class ServiceTicketController {
    private final ServiceAccess access;
    private final UserRepository users;
    private final EmployeeProfileRepository employees;
    private final ServiceCategoryRepository categories;
    private final ServiceTicketRepository tickets;
    private final TicketDailySequenceRepository sequences;
    private final ServiceTicketEventRepository events;
    private final ServiceNotificationService notificationService;

    public ServiceTicketController(ServiceAccess access, UserRepository users, EmployeeProfileRepository employees,
                                   ServiceCategoryRepository categories, ServiceTicketRepository tickets,
                                   TicketDailySequenceRepository sequences, ServiceTicketEventRepository events,
                                   ServiceNotificationService notificationService) {
        this.access = access; this.users = users; this.employees = employees; this.categories = categories;
        this.tickets = tickets; this.sequences = sequences; this.events = events; this.notificationService = notificationService;
    }

    public record CreateTicketRequest(@NotBlank @Size(max = 200) String title,
                                      @NotBlank @Size(max = 10000) String description,
                                      @NotNull Long categoryId, @NotNull TicketDifficulty difficulty,
                                      @NotNull TicketUrgency urgency) {}
    public record ResolutionRequest(@NotBlank @Size(max = 10000) String resolution) {}

    @GetMapping("/categories")
    List<Map<String, Object>> categories() {
        return categories.findByActiveTrueOrderByNameAsc().stream()
                .map(category -> Map.<String, Object>of("id", category.getId(), "code", category.getCode(), "name", category.getName())).toList();
    }

    @PostMapping("/tickets")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateTicketRequest request) {
        access.requireRole(jwt, AccountRole.CUSTOMER);
        User customer = users.findById(access.userId(jwt))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "customer_not_found"));
        ServiceCategory category = categories.findById(request.categoryId())
                .filter(ServiceCategory::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "category_not_found"));
        String number = sequences.nextNumber(java.time.LocalDate.now(ZoneId.of("Asia/Shanghai")));
        ServiceTicket ticket = tickets.saveAndFlush(new ServiceTicket(number, customer, category,
                request.title().trim(), request.description().trim(), request.difficulty(), request.urgency()));
        events.save(new ServiceTicketEvent(ticket, customer, "CREATED", null,
                category.getName() + " / " + request.difficulty() + " / " + request.urgency()));
        employees.findByType(EmployeeType.SUPPORT).forEach(profile -> notificationService.send(profile.getUser(), ticket,
                "新工单待受理", customer.getDisplayName() + " 提交了工单「" + ticket.getTitle() + "」。"));
        employees.findByType(EmployeeType.ADMIN).forEach(profile -> notificationService.send(profile.getUser(), ticket,
                "新工单待受理", customer.getDisplayName() + " 提交了工单「" + ticket.getTitle() + "」。"));
        return ticketView(ticket);
    }

    @GetMapping("/tickets")
    Map<String, Object> list(@AuthenticationPrincipal Jwt jwt,
                             @RequestParam(defaultValue = "0") int page,
                             @RequestParam(defaultValue = "20") int size,
                             @RequestParam(required = false) ServiceTicketStatus status,
                             @RequestParam(required = false) String query) {
        AccountRole role = access.requireRole(jwt, AccountRole.CUSTOMER, AccountRole.SUPPORT, AccountRole.WORKER, AccountRole.ADMIN);
        if (page < 0 || size < 1 || size > 100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid_pagination");
        Long customerId = role == AccountRole.CUSTOMER ? access.userId(jwt) : null;
        Long workerId = null;
        if (role == AccountRole.WORKER) workerId = employee(access.userId(jwt)).getId();
        Page<ServiceTicket> result = tickets.searchVisible(customerId, workerId, status,
                query == null || query.isBlank() ? null : query.trim(),
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
        return Map.of("items", result.getContent().stream().map(this::ticketView).toList(),
                "page", page, "size", size, "total", result.getTotalElements());
    }

    @GetMapping("/tickets/{ticketId}")
    Map<String, Object> detail(@AuthenticationPrincipal Jwt jwt, @PathVariable Long ticketId) {
        ServiceTicket ticket = accessible(jwt, ticketId);
        return ticketView(ticket);
    }

    @GetMapping("/tickets/{ticketId}/events")
    List<Map<String, Object>> history(@AuthenticationPrincipal Jwt jwt, @PathVariable Long ticketId) {
        ServiceTicket ticket = accessible(jwt, ticketId);
        return events.findByTicket_IdOrderByIdAsc(ticket.getId()).stream().map(event -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", event.getId()); item.put("type", event.getType());
            item.put("actorId", event.getActor().getId()); item.put("actorName", event.getActor().getDisplayName());
            item.put("oldValue", event.getOldValue()); item.put("newValue", event.getNewValue());
            item.put("createdAt", event.getCreatedAt()); return item;
        }).toList();
    }

    @GetMapping("/customers/{customerId}/history")
    List<Map<String, Object>> customerHistory(@AuthenticationPrincipal Jwt jwt, @PathVariable Long customerId) {
        access.requireRole(jwt, AccountRole.SUPPORT, AccountRole.ADMIN);
        return tickets.findTop20ByCustomer_IdOrderByCreatedAtDesc(customerId).stream().map(this::ticketView).toList();
    }

    @GetMapping("/tickets/{ticketId}/customer-context")
    Map<String, Object> customerContext(@AuthenticationPrincipal Jwt jwt, @PathVariable Long ticketId) {
        access.requireRole(jwt, AccountRole.SUPPORT, AccountRole.ADMIN);
        ServiceTicket ticket = ticket(ticketId);
        List<Map<String, Object>> history = tickets.findTop20ByCustomer_IdOrderByCreatedAtDesc(ticket.getCustomer().getId())
                .stream().filter(previous -> !previous.getId().equals(ticketId)).map(this::ticketView).toList();
        Map<String, Object> customer = new LinkedHashMap<>();
        customer.put("id", ticket.getCustomer().getId()); customer.put("displayName", ticket.getCustomer().getDisplayName());
        customer.put("email", ticket.getCustomer().getEmail()); customer.put("phone", ticket.getCustomer().getPhone());
        customer.put("matchType", "EXACT_ACCOUNT");
        return Map.of("currentTicket", ticketView(ticket), "customer", customer, "history", history);
    }

    @PostMapping("/tickets/{ticketId}/accept")
    Map<String, Object> accept(@AuthenticationPrincipal Jwt jwt, @PathVariable Long ticketId) {
        access.requireRole(jwt, AccountRole.SUPPORT, AccountRole.ADMIN);
        ServiceTicket ticket = ticket(ticketId);
        if (ticket.getStatus() != ServiceTicketStatus.NEW) throw new ResponseStatusException(HttpStatus.CONFLICT, "ticket_not_new");
        EmployeeProfile support = employees.findByUser_Id(access.userId(jwt))
                .filter(profile -> profile.getType() == EmployeeType.SUPPORT || profile.getType() == EmployeeType.ADMIN)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "support_profile_required"));
        ServiceTicketStatus old = ticket.getStatus(); ticket.accept(support);
        events.save(new ServiceTicketEvent(ticket, support.getUser(), "ACCEPTED", old.name(), support.getEmployeeNo()));
        notificationService.send(ticket.getCustomer(), ticket, "工单已受理", "客服 " + support.getEmployeeNo() + " 已受理，正在安排处理。 ");
        return ticketView(ticket);
    }

    @PostMapping("/tickets/{ticketId}/start")
    Map<String, Object> startWork(@AuthenticationPrincipal Jwt jwt, @PathVariable Long ticketId) {
        access.requireRole(jwt, AccountRole.WORKER);
        ServiceTicket ticket = accessible(jwt, ticketId);
        if (ticket.getStatus() != ServiceTicketStatus.ASSIGNED) throw new ResponseStatusException(HttpStatus.CONFLICT, "ticket_not_assigned");
        ticket.startWork();
        events.save(new ServiceTicketEvent(ticket, ticket.getWorker().getUser(), "WORK_STARTED", "ASSIGNED", "IN_PROGRESS"));
        notificationService.send(ticket.getCustomer(), ticket, "工单开始处理", "工作人员已开始处理您的工单。 ");
        return ticketView(ticket);
    }

    @PostMapping("/tickets/{ticketId}/resolve")
    Map<String, Object> resolve(@AuthenticationPrincipal Jwt jwt, @PathVariable Long ticketId,
                                @Valid @RequestBody ResolutionRequest request) {
        access.requireRole(jwt, AccountRole.WORKER);
        ServiceTicket ticket = accessible(jwt, ticketId);
        if (ticket.getStatus() != ServiceTicketStatus.IN_PROGRESS) throw new ResponseStatusException(HttpStatus.CONFLICT, "ticket_not_in_progress");
        ticket.submitResolution(request.resolution().trim());
        String eventDetail = request.resolution().trim();
        if (eventDetail.length() > 1000) eventDetail = eventDetail.substring(0, 997) + "...";
        events.save(new ServiceTicketEvent(ticket, ticket.getWorker().getUser(), "RESOLUTION_SUBMITTED", "IN_PROGRESS", eventDetail));
        notificationService.send(ticket.getCustomer(), ticket, "处理结果待确认", "工作人员已提交处理结果，请登录系统确认交付并评价。 ");
        return ticketView(ticket);
    }

    @PostMapping("/tickets/{ticketId}/confirm-delivery")
    Map<String, Object> confirmDelivery(@AuthenticationPrincipal Jwt jwt, @PathVariable Long ticketId) {
        access.requireRole(jwt, AccountRole.CUSTOMER);
        ServiceTicket ticket = accessible(jwt, ticketId);
        if (ticket.getStatus() != ServiceTicketStatus.WAITING_ACCEPTANCE) throw new ResponseStatusException(HttpStatus.CONFLICT, "ticket_not_waiting_acceptance");
        ticket.setStatus(ServiceTicketStatus.WAITING_RATING);
        events.save(new ServiceTicketEvent(ticket, ticket.getCustomer(), "DELIVERY_CONFIRMED", "WAITING_ACCEPTANCE", "WAITING_RATING"));
        notificationService.send(ticket.getCustomer(), ticket, "请评价本次服务", "工单已交付，请为服务态度、处理速度和解决效果评分。 ");
        return ticketView(ticket);
    }

    @PostMapping("/tickets/{ticketId}/cancel")
    Map<String, Object> cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable Long ticketId) {
        access.requireRole(jwt, AccountRole.CUSTOMER);
        ServiceTicket ticket = accessible(jwt, ticketId);
        if (ticket.getStatus() != ServiceTicketStatus.NEW && ticket.getStatus() != ServiceTicketStatus.ACCEPTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ticket_cannot_be_cancelled");
        }
        ServiceTicketStatus old = ticket.getStatus();
        ticket.setStatus(ServiceTicketStatus.CANCELLED);
        events.save(new ServiceTicketEvent(ticket, ticket.getCustomer(), "CANCELLED", old.name(), "CANCELLED"));
        notificationService.send(ticket.getCustomer(), ticket, "工单已取消", "您的工单已取消。 ");
        return ticketView(ticket);
    }

    private ServiceTicket accessible(Jwt jwt, Long ticketId) {
        AccountRole role = access.requireRole(jwt, AccountRole.CUSTOMER, AccountRole.SUPPORT, AccountRole.WORKER, AccountRole.ADMIN);
        ServiceTicket ticket = ticket(ticketId);
        if (role == AccountRole.CUSTOMER && !ticket.getCustomer().getId().equals(access.userId(jwt))) deny();
        if (role == AccountRole.WORKER && (ticket.getWorker() == null || !ticket.getWorker().getUser().getId().equals(access.userId(jwt)))) deny();
        return ticket;
    }

    private ServiceTicket ticket(Long id) {
        return tickets.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ticket_not_found"));
    }
    private EmployeeProfile employee(Long userId) {
        return employees.findByUser_Id(userId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "employee_profile_not_found"));
    }
    private void deny() { throw new ResponseStatusException(HttpStatus.NOT_FOUND, "ticket_not_found"); }

    private Map<String, Object> ticketView(ServiceTicket ticket) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", ticket.getId()); view.put("ticketNumber", ticket.getTicketNumber());
        view.put("customerId", ticket.getCustomer().getId()); view.put("customerName", ticket.getCustomer().getDisplayName());
        view.put("customerEmail", ticket.getCustomer().getEmail()); view.put("customerPhone", ticket.getCustomer().getPhone());
        view.put("categoryId", ticket.getCategory().getId()); view.put("category", ticket.getCategory().getName());
        view.put("title", ticket.getTitle()); view.put("description", ticket.getDescription());
        view.put("difficulty", ticket.getDifficulty()); view.put("urgency", ticket.getUrgency());
        view.put("status", ticket.getStatus()); view.put("supportId", ticket.getSupport() == null ? null : ticket.getSupport().getId());
        view.put("supportEmployeeNo", ticket.getSupport() == null ? null : ticket.getSupport().getEmployeeNo());
        view.put("workerId", ticket.getWorker() == null ? null : ticket.getWorker().getId());
        view.put("workerEmployeeNo", ticket.getWorker() == null ? null : ticket.getWorker().getEmployeeNo());
        view.put("resolution", ticket.getResolution()); view.put("createdAt", ticket.getCreatedAt());
        view.put("updatedAt", ticket.getUpdatedAt()); view.put("version", ticket.getVersion());
        return view;
    }
}
