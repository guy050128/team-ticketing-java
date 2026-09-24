package com.acme.ticketing.service;

import com.acme.ticketing.auth.AccountRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/service/admin")
@Transactional
public class ServiceAdminController {
    private final ServiceAccess access;
    private final EmployeeAdminService employeeAdmin;
    private final EmployeeProfileRepository employees;
    private final EmployeeSkillRepository skills;
    private final ServiceCategoryRepository categories;
    private final ExternalDeliveryRepository externalDeliveries;
    private final ServiceTicketRepository tickets;
    private final ServiceRatingRepository ratings;

    public ServiceAdminController(ServiceAccess access, EmployeeAdminService employeeAdmin,
                                  EmployeeProfileRepository employees, EmployeeSkillRepository skills,
                                  ServiceCategoryRepository categories, ExternalDeliveryRepository externalDeliveries,
                                  ServiceTicketRepository tickets, ServiceRatingRepository ratings) {
        this.access = access;
        this.employeeAdmin = employeeAdmin;
        this.employees = employees;
        this.skills = skills;
        this.categories = categories;
        this.externalDeliveries = externalDeliveries;
        this.tickets = tickets;
        this.ratings = ratings;
    }

    public record EmployeeRequest(@Email @NotBlank String email, @NotBlank @Size(min = 12, max = 72) String password,
                                  @NotBlank @Size(max = 80) String displayName, @Size(max = 32) String phone,
                                  @NotNull EmployeeType type) {}
    public record WorkStatusRequest(@NotNull WorkStatus status) {}
    public record SkillRequest(@NotNull Long categoryId, int level) {}
    public record CategoryRequest(@NotBlank @Size(max = 40) String code, @NotBlank @Size(max = 80) String name) {}

    @GetMapping("/employees")
    @Transactional(readOnly = true)
    List<Map<String, Object>> employees(@AuthenticationPrincipal Jwt jwt) {
        access.requireRole(jwt, AccountRole.ADMIN);
        return employees.findAll().stream().map(this::employeeView).toList();
    }

    @PostMapping("/employees")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> createEmployee(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody EmployeeRequest request) {
        access.requireRole(jwt, AccountRole.ADMIN);
        return employeeView(employeeAdmin.create(request.email(), request.password(), request.displayName(),
                request.phone(), request.type()));
    }

    @PutMapping("/employees/{employeeId}/work-status")
    Map<String, Object> workStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable Long employeeId,
                                   @Valid @RequestBody WorkStatusRequest request) {
        access.requireRole(jwt, AccountRole.ADMIN);
        return employeeView(employeeAdmin.setWorkStatus(employeeId, request.status()));
    }

    @PutMapping("/employees/{employeeId}/skills")
    @Transactional
    List<Map<String, Object>> replaceSkills(@AuthenticationPrincipal Jwt jwt, @PathVariable Long employeeId,
                                            @RequestBody List<@Valid SkillRequest> request) {
        access.requireRole(jwt, AccountRole.ADMIN);
        return employeeAdmin.replaceSkills(employeeId, request.stream()
                .map(skill -> new EmployeeAdminService.SkillSpec(skill.categoryId(), skill.level())).toList())
                .stream().map(skill -> Map.<String, Object>of("categoryId", skill.getCategory().getId(),
                        "category", skill.getCategory().getName(), "level", skill.getSkillLevel())).toList();
    }

    @GetMapping("/categories")
    List<Map<String, Object>> categories(@AuthenticationPrincipal Jwt jwt) {
        access.requireRole(jwt, AccountRole.ADMIN, AccountRole.SUPPORT, AccountRole.WORKER);
        return categories.findAll().stream().map(this::categoryView).toList();
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> createCategory(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CategoryRequest request) {
        access.requireRole(jwt, AccountRole.ADMIN);
        String code = request.code().trim().toUpperCase(java.util.Locale.ROOT);
        if (categories.findByCode(code).isPresent()) throw new org.springframework.web.server.ResponseStatusException(HttpStatus.CONFLICT, "category_code_exists");
        return categoryView(categories.save(new ServiceCategory(code, request.name().trim())));
    }

    @GetMapping("/external-deliveries")
    List<Map<String, Object>> externalDeliveries(@AuthenticationPrincipal Jwt jwt) {
        access.requireRole(jwt, AccountRole.ADMIN);
        return externalDeliveries.findTop100ByOrderByIdDesc().stream().map(item -> {
            Map<String, Object> view = new LinkedHashMap<>();
            view.put("id", item.getId()); view.put("userId", item.getUser().getId());
            view.put("ticketId", item.getTicket() == null ? null : item.getTicket().getId());
            view.put("channel", item.getChannel()); view.put("status", item.getStatus());
            view.put("message", item.getMessage()); view.put("createdAt", item.getCreatedAt());
            return view;
        }).toList();
    }

    @GetMapping("/metrics")
    Map<String, Object> metrics(@AuthenticationPrincipal Jwt jwt) {
        access.requireRole(jwt, AccountRole.ADMIN);
        long total = tickets.count();
        long closed = tickets.countByStatus(ServiceTicketStatus.CLOSED);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalTickets", total);
        result.put("newTickets", tickets.countByStatus(ServiceTicketStatus.NEW));
        result.put("inProgressTickets", tickets.countByStatus(ServiceTicketStatus.IN_PROGRESS));
        result.put("waitingAssignmentTickets", tickets.countByStatus(ServiceTicketStatus.WAITING_ASSIGNMENT)
                + tickets.countByStatus(ServiceTicketStatus.ACCEPTED));
        result.put("closedTickets", closed);
        result.put("closureRatePercent", total == 0 ? 0.0 : Math.round(closed * 1000.0 / total) / 10.0);
        result.put("averageAttitude", round(ratings.averageAttitude()));
        result.put("averageSpeed", round(ratings.averageSpeed()));
        result.put("averageResult", round(ratings.averageResult()));
        result.put("averageWorkMinutes", Math.round(tickets.averageWorkMinutes()));
        result.put("ratingCount", ratings.count());
        return result;
    }

    private Map<String, Object> employeeView(EmployeeProfile employee) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", employee.getId()); view.put("employeeNo", employee.getEmployeeNo());
        view.put("type", employee.getType()); view.put("workStatus", employee.getWorkStatus());
        view.put("userId", employee.getUser().getId()); view.put("displayName", employee.getUser().getDisplayName());
        view.put("email", employee.getUser().getEmail()); view.put("phone", employee.getUser().getPhone());
        view.put("skills", skills.findByEmployee_Id(employee.getId()).stream()
                .map(skill -> Map.of("categoryId", skill.getCategory().getId(), "category", skill.getCategory().getName(),
                        "level", skill.getSkillLevel())).toList());
        return view;
    }

    private Map<String, Object> categoryView(ServiceCategory category) {
        return Map.of("id", category.getId(), "code", category.getCode(), "name", category.getName(), "active", category.isActive());
    }
    private double round(Double value) { return Math.round((value == null ? 0 : value) * 10.0) / 10.0; }
}
