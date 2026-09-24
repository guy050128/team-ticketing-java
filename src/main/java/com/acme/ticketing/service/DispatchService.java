package com.acme.ticketing.service;

import com.acme.ticketing.auth.User;
import com.acme.ticketing.auth.UserRepository;
import java.time.Duration;
import java.util.List;
import java.util.OptionalDouble;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DispatchService {
    private static final List<ServiceTicketStatus> ACTIVE_WORK = List.of(
            ServiceTicketStatus.ASSIGNED, ServiceTicketStatus.IN_PROGRESS, ServiceTicketStatus.WAITING_CUSTOMER);
    private static final List<ServiceTicketStatus> RESOLVED = List.of(
            ServiceTicketStatus.WAITING_ACCEPTANCE, ServiceTicketStatus.WAITING_RATING, ServiceTicketStatus.CLOSED);

    private final ServiceTicketRepository tickets;
    private final EmployeeProfileRepository employees;
    private final EmployeeSkillRepository skills;
    private final UserRepository users;
    private final TicketAssignmentRepository assignments;
    private final TicketTransferRepository transfers;
    private final ServiceTicketEventRepository events;
    private final ServiceNotificationService notifications;

    public DispatchService(ServiceTicketRepository tickets, EmployeeProfileRepository employees,
                           EmployeeSkillRepository skills, UserRepository users,
                           TicketAssignmentRepository assignments, TicketTransferRepository transfers,
                           ServiceTicketEventRepository events, ServiceNotificationService notifications) {
        this.tickets = tickets; this.employees = employees; this.skills = skills; this.users = users;
        this.assignments = assignments; this.transfers = transfers; this.events = events; this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public List<Candidate> recommend(Long ticketId) {
        ServiceTicket ticket = ticket(ticketId);
        int requiredLevel = requiredLevel(ticket.getDifficulty());
        return employees.findByTypeAndWorkStatus(EmployeeType.WORKER, WorkStatus.ON_DUTY).stream()
                .map(employee -> candidate(employee, ticket, requiredLevel))
                .filter(candidate -> candidate.skillLevel() >= requiredLevel)
                .sorted(java.util.Comparator.comparingInt(Candidate::score).reversed()
                        .thenComparingInt(Candidate::workloadUnits).thenComparing(Candidate::employeeNo))
                .toList();
    }

    @Transactional
    public TicketAssignment assign(Long ticketId, Long supportUserId, Long workerProfileId, String overrideReason) {
        ServiceTicket ticket = ticket(ticketId);
        if (ticket.getStatus() != ServiceTicketStatus.ACCEPTED
                && ticket.getStatus() != ServiceTicketStatus.WAITING_ASSIGNMENT
                && ticket.getStatus() != ServiceTicketStatus.ASSIGNED
                && ticket.getStatus() != ServiceTicketStatus.IN_PROGRESS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ticket_not_assignable");
        }
        EmployeeProfile support = employees.findByUser_Id(supportUserId)
                .filter(profile -> profile.getType() == EmployeeType.SUPPORT || profile.getType() == EmployeeType.ADMIN)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "support_profile_required"));
        EmployeeProfile worker = employees.findById(workerProfileId)
                .filter(profile -> profile.getType() == EmployeeType.WORKER)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "worker_not_found"));
        User actor = users.findById(supportUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "account_not_found"));

        Candidate candidate = candidate(worker, ticket, requiredLevel(ticket.getDifficulty()));
        boolean eligible = worker.getWorkStatus() == WorkStatus.ON_DUTY
                && candidate.skillLevel() >= requiredLevel(ticket.getDifficulty());
        String reason = overrideReason == null ? "" : overrideReason.trim();
        if (!eligible && reason.length() < 10) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "manual_override_reason_required");
        }
        ServiceTicketStatus old = ticket.getStatus();
        String oldWorker = ticket.getWorker() == null ? "none" : ticket.getWorker().getEmployeeNo();
        ticket.assign(support, worker);
        TicketAssignment assignment = assignments.save(new TicketAssignment(ticket, support, worker, actor,
                candidate.score(), candidate.workloadUnits(), reason.isEmpty() ? null : reason));
        events.save(new ServiceTicketEvent(ticket, actor, "ASSIGNED", old.name(),
                oldWorker + " -> " + worker.getEmployeeNo() + (reason.isEmpty() ? "" : " / override: " + reason)));
        notifications.send(worker.getUser(), ticket, "收到新派单", "工单「" + ticket.getTitle() + "」已派给您，请查看处理要求。 ");
        notifications.send(ticket.getCustomer(), ticket, "工单已派发", "工单已派给工作人员 " + worker.getEmployeeNo() + " 处理。 ");
        return assignment;
    }

    @Transactional
    public TicketTransferRequest requestTransfer(Long ticketId, Long workerUserId, String reason) {
        ServiceTicket ticket = ticket(ticketId);
        EmployeeProfile requester = employees.findByUser_Id(workerUserId)
                .filter(profile -> profile.getType() == EmployeeType.WORKER)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "worker_profile_required"));
        if (ticket.getWorker() == null || !ticket.getWorker().getId().equals(requester.getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "ticket_not_assigned_to_worker");
        }
        if (ticket.getStatus() != ServiceTicketStatus.ASSIGNED && ticket.getStatus() != ServiceTicketStatus.IN_PROGRESS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ticket_cannot_be_transferred");
        }
        if (transfers.existsByTicket_IdAndStatus(ticketId, TransferStatus.REQUESTED)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "transfer_request_already_pending");
        }
        TicketTransferRequest transfer = transfers.save(new TicketTransferRequest(ticket, requester, reason.trim()));
        events.save(new ServiceTicketEvent(ticket, requester.getUser(), "TRANSFER_REQUESTED", requester.getEmployeeNo(), reason.trim()));
        employees.findByType(EmployeeType.SUPPORT).forEach(profile -> notifications.send(profile.getUser(), ticket,
                "待审核转派申请", requester.getEmployeeNo() + " 申请转派工单，原因：「" + reason.trim() + "」。"));
        employees.findByType(EmployeeType.ADMIN).forEach(profile -> notifications.send(profile.getUser(), ticket,
                "待审核转派申请", requester.getEmployeeNo() + " 申请转派工单，原因：「" + reason.trim() + "」。"));
        return transfer;
    }

    @Transactional
    public TicketTransferRequest reviewTransfer(Long transferId, Long reviewerId, boolean approve,
                                                 Long targetWorkerId, String note) {
        TicketTransferRequest transfer = transfers.findByIdAndStatus(transferId, TransferStatus.REQUESTED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "pending_transfer_not_found"));
        User reviewer = users.findById(reviewerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "reviewer_not_found"));
        ServiceTicket ticket = transfer.getTicket();
        String reviewNote = note == null ? "" : note.trim();
        if (approve) {
            if (targetWorkerId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "target_worker_required");
            if (reviewNote.length() < 10) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "review_note_required");
            transfer.review(reviewer, TransferStatus.APPROVED, reviewNote);
            if (ticket.getWorker() != null && ticket.getWorker().getId().equals(targetWorkerId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "target_worker_is_current_assignee");
            }
            assign(ticket.getId(), reviewerId, targetWorkerId, "转派：" + reviewNote.substring(0, Math.min(reviewNote.length(), 494)));
            events.save(new ServiceTicketEvent(ticket, reviewer, "TRANSFER_APPROVED", transfer.getRequester().getEmployeeNo(), reviewNote));
            notifications.send(ticket.getCustomer(), ticket, "工单已转派", "客服已审核转派申请，工单已重新安排处理人员。 ");
        } else {
            if (reviewNote.length() < 3) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "review_note_required");
            transfer.review(reviewer, TransferStatus.REJECTED, reviewNote);
            events.save(new ServiceTicketEvent(ticket, reviewer, "TRANSFER_REJECTED", transfer.getRequester().getEmployeeNo(), reviewNote));
            notifications.send(transfer.getRequester().getUser(), ticket, "转派申请未通过", "客服审核意见：「" + reviewNote + "」。");
        }
        return transfer;
    }

    @Transactional(readOnly = true)
    public List<TicketTransferRequest> transferRequests(TransferStatus status) {
        return transfers.findByStatusOrderByCreatedAtAsc(status);
    }

    @Transactional(readOnly = true)
    public List<TicketAssignment> assignmentHistory(Long ticketId) {
        return assignments.findByTicket_IdOrderByIdAsc(ticketId);
    }

    private Candidate candidate(EmployeeProfile employee, ServiceTicket ticket, int requiredLevel) {
        int skillLevel = skills.findByEmployee_IdAndCategory_Id(employee.getId(), ticket.getCategory().getId())
                .map(EmployeeSkill::getSkillLevel).orElse(0);
        List<ServiceTicket> active = tickets.findByWorker_IdAndStatusIn(employee.getId(), ACTIVE_WORK);
        int workload = active.stream().mapToInt(item -> difficultyUnits(item.getDifficulty())).sum();
        List<ServiceTicket> completed = tickets.findTop50ByWorker_IdAndCategory_IdAndStatusInOrderByResolutionSubmittedAtDesc(
                employee.getId(), ticket.getCategory().getId(), RESOLVED);
        OptionalDouble avgMinutes = completed.stream()
                .filter(item -> item.getWorkStartedAt() != null && item.getResolutionSubmittedAt() != null)
                .mapToLong(item -> Duration.between(item.getWorkStartedAt(), item.getResolutionSubmittedAt()).toMinutes())
                .filter(minutes -> minutes >= 0).average();
        int efficiency = avgMinutes.isEmpty() ? 5 : avgMinutes.getAsDouble() <= 60 ? 10
                : avgMinutes.getAsDouble() <= 240 ? 7 : avgMinutes.getAsDouble() <= 480 ? 4 : 2;
        int score = skillLevel * 8 + Math.max(0, skillLevel - requiredLevel) * 3
                + Math.max(0, 30 - workload * 5) + efficiency;
        return new Candidate(employee.getId(), employee.getEmployeeNo(), employee.getUser().getDisplayName(),
                employee.getWorkStatus(), skillLevel, requiredLevel, active.size(), workload,
                avgMinutes.isEmpty() ? null : Math.round(avgMinutes.getAsDouble()), score,
                skillLevel < requiredLevel ? "技能等级不足" : employee.getWorkStatus() != WorkStatus.ON_DUTY ? "当前不在岗" : "符合派单条件");
    }

    private int requiredLevel(TicketDifficulty difficulty) {
        return switch (difficulty) { case EASY -> 1; case MEDIUM -> 2; case HARD -> 4; };
    }
    private int difficultyUnits(TicketDifficulty difficulty) {
        return switch (difficulty) { case EASY -> 1; case MEDIUM -> 2; case HARD -> 3; };
    }
    private ServiceTicket ticket(Long id) {
        return tickets.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ticket_not_found"));
    }

    public record Candidate(Long employeeId, String employeeNo, String displayName, WorkStatus workStatus,
                            int skillLevel, int requiredLevel, int activeTicketCount, int workloadUnits,
                            Long averageResolutionMinutes, int score, String reason) {}
}
