package com.acme.ticketing.project;

import com.acme.ticketing.team.TeamService;
import com.acme.ticketing.ticket.Status;
import com.acme.ticketing.ticket.TicketRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/stats")
public class ProjectStatsController {
    private final ProjectRepository projects;
    private final TicketRepository tickets;
    private final TeamService teams;

    public ProjectStatsController(ProjectRepository projects, TicketRepository tickets, TeamService teams) {
        this.projects = projects;
        this.tickets = tickets;
        this.teams = teams;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public ProjectStats get(@PathVariable Long projectId, @AuthenticationPrincipal Jwt jwt) {
        Project project = projects.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "project_not_found"));
        teams.requireMember(project.getTeam().getId(), Long.valueOf(jwt.getSubject()));
        return ProjectStats.fromCounts(tickets.countByStatus(projectId), tickets.countByPriority(projectId),
                tickets.countOverdue(projectId, Instant.now(), List.of(Status.DONE, Status.CANCELLED)));
    }
}
