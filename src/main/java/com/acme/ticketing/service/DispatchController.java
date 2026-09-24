package com.acme.ticketing.service;

import com.acme.ticketing.auth.AccountRole;
import jakarta.validation.Valid;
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
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/service")
@Transactional
public class DispatchController {
    private final ServiceAccess access;
    private final EmployeeProfileRepository employees;
    private final EmployeeSkillRepository skills;
    private final ServiceTicketRepository tickets;
    private final DispatchService dispatch;

    public DispatchController(ServiceAccess access, EmployeeProfileRepository employees,
                              EmployeeSkillRepository skills, ServiceTicketRepository tickets, DispatchService dispatch) {
        this.access = access; this.employees = employees; this.skills = skills; this.tickets = tickets; this.dispatch = dispatch;
    }

    public record AssignRequest(@NotNull Long workerProfileId, @Size(max = 500) String overrideReason) {}
    public record TransferRequest(@NotBlank @Size(min = 10, max = 1000) String reason) {}
    public record ReviewRequest(Long targetWorkerId, @NotBlank @Size(min = 3, max = 1000) String note) {}

    @GetMapping("/workers")
    List<Map<String, Object>> workers(@AuthenticationPrincipal Jwt jwt) {
        requireSupport(jwt);
        return employees.findByType(EmployeeType.WORKER).stream().map(employee -> {
            Map<String, Object> view = new LinkedHashMap<>();
            view.put("id", employee.getId()); view.put("employeeNo", employee.getEmployeeNo());
            view.put("displayName", employee.getUser().getDisplayName()); view.put("workStatus", employee.getWorkStatus());
            view.put("skills", skills.findByEmployee_Id(employee.getId()).stream()
                    .map(skill -> Map.<String, Object>of("categoryId", skill.getCategory().getId(),
                            "category", skill.getCategory().getName(), "level", skill.getSkillLevel())).toList());
            return view;
        }).toList();
    }

    @GetMapping("/tickets/{ticketId}/recommendations")
    List<DispatchService.Candidate> recommendations(@AuthenticationPrincipal Jwt jwt, @PathVariable Long ticketId) {
        requireSupport(jwt); requireVisible(jwt, ticketId);
        return dispatch.recommend(ticketId);
    }

    @PostMapping("/tickets/{ticketId}/assign")
    Map<String, Object> assign(@AuthenticationPrincipal Jwt jwt, @PathVariable Long ticketId,
                               @Valid @RequestBody AssignRequest request) {
        requireSupport(jwt); requireVisible(jwt, ticketId);
        TicketAssignment assignment = dispatch.assign(ticketId, access.userId(jwt), request.workerProfileId(), request.overrideReason());
        return assignmentView(assignment);
    }

    @GetMapping("/tickets/{ticketId}/assignments")
    List<Map<String, Object>> assignments(@AuthenticationPrincipal Jwt jwt, @PathVariable Long ticketId) {
        requireVisible(jwt, ticketId);
        return dispatch.assignmentHistory(ticketId).stream().map(this::assignmentView).toList();
    }

    @PostMapping("/tickets/{ticketId}/transfer-requests")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> requestTransfer(@AuthenticationPrincipal Jwt jwt, @PathVariable Long ticketId,
                                        @Valid @RequestBody TransferRequest request) {
        access.requireRole(jwt, AccountRole.WORKER);
        TicketTransferRequest saved = dispatch.requestTransfer(ticketId, access.userId(jwt), request.reason().trim());
        return transferView(saved);
    }

    @GetMapping("/transfer-requests")
    List<Map<String, Object>> transfers(@AuthenticationPrincipal Jwt jwt,
                                        @RequestParam(defaultValue = "REQUESTED") TransferStatus status) {
        requireSupport(jwt);
        return dispatch.transferRequests(status).stream().map(this::transferView).toList();
    }

    @PostMapping("/transfer-requests/{transferId}/approve")
    Map<String, Object> approve(@AuthenticationPrincipal Jwt jwt, @PathVariable Long transferId,
                                @Valid @RequestBody ReviewRequest request) {
        requireSupport(jwt); requireEmployeeProfile(jwt);
        return transferView(dispatch.reviewTransfer(transferId, access.userId(jwt), true, request.targetWorkerId(), request.note()));
    }

    @PostMapping("/transfer-requests/{transferId}/reject")
    Map<String, Object> reject(@AuthenticationPrincipal Jwt jwt, @PathVariable Long transferId,
                               @Valid @RequestBody ReviewRequest request) {
        requireSupport(jwt); requireEmployeeProfile(jwt);
        return transferView(dispatch.reviewTransfer(transferId, access.userId(jwt), false, null, request.note()));
    }

    private void requireSupport(Jwt jwt) { access.requireRole(jwt, AccountRole.SUPPORT, AccountRole.ADMIN); requireEmployeeProfile(jwt); }
    private EmployeeProfile requireEmployeeProfile(Jwt jwt) {
        return employees.findByUser_Id(access.userId(jwt))
                .filter(profile -> profile.getType() == EmployeeType.SUPPORT || profile.getType() == EmployeeType.ADMIN)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "support_profile_required"));
    }
    private ServiceTicket requireVisible(Jwt jwt, Long id) {
        AccountRole role = access.requireRole(jwt, AccountRole.SUPPORT, AccountRole.ADMIN, AccountRole.WORKER, AccountRole.CUSTOMER);
        ServiceTicket ticket = tickets.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ticket_not_found"));
        if (role == AccountRole.CUSTOMER && !ticket.getCustomer().getId().equals(access.userId(jwt))) hidden();
        if (role == AccountRole.WORKER && (ticket.getWorker() == null || !ticket.getWorker().getUser().getId().equals(access.userId(jwt)))) hidden();
        return ticket;
    }
    private void hidden() { throw new ResponseStatusException(HttpStatus.NOT_FOUND, "ticket_not_found"); }
    private Map<String, Object> assignmentView(TicketAssignment item) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", item.getId()); row.put("ticketId", item.getTicket().getId());
        row.put("supportEmployeeNo", item.getSupport().getEmployeeNo()); row.put("workerEmployeeNo", item.getWorker().getEmployeeNo());
        row.put("workerName", item.getWorker().getUser().getDisplayName()); row.put("assignedBy", item.getAssignedBy().getDisplayName());
        row.put("score", item.getRecommendationScore()); row.put("workloadUnits", item.getWorkloadUnits());
        row.put("reason", item.getReason()); row.put("assignedAt", item.getAssignedAt()); return row;
    }
    private Map<String, Object> transferView(TicketTransferRequest item) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", item.getId()); row.put("ticketId", item.getTicket().getId());
        row.put("ticketNumber", item.getTicket().getTicketNumber()); row.put("ticketTitle", item.getTicket().getTitle());
        row.put("requesterEmployeeNo", item.getRequester().getEmployeeNo()); row.put("requesterName", item.getRequester().getUser().getDisplayName());
        row.put("status", item.getStatus()); row.put("reason", item.getReason()); row.put("reviewNote", item.getReviewNote());
        row.put("createdAt", item.getCreatedAt()); row.put("reviewedAt", item.getReviewedAt());
        return row;
    }
}
