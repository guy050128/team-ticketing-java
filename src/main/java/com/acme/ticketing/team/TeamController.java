package com.acme.ticketing.team;

import com.acme.ticketing.auth.User;
import com.acme.ticketing.auth.UserRepository;
import com.acme.ticketing.project.Project;
import com.acme.ticketing.project.ProjectContentService;
import com.acme.ticketing.project.ProjectRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/teams")
@Transactional
public class TeamController {
    private final TeamRepository teams;
    private final TeamMemberRepository members;
    private final TeamService service;
    private final ProjectRepository projects;
    private final ProjectContentService projectContent;
    private final UserRepository users;

    public TeamController(TeamRepository teams, TeamMemberRepository members, TeamService service,
                          ProjectRepository projects, ProjectContentService projectContent, UserRepository users) {
        this.teams = teams;
        this.members = members;
        this.service = service;
        this.projects = projects;
        this.projectContent = projectContent;
        this.users = users;
    }

    record ProjectRequest(@NotBlank @Size(max = 140) String name, @Size(max = 1000) String description) {}
    record MemberRequest(@Email @NotBlank String email, @NotBlank String role) {}

    @GetMapping
    List<?> list(@AuthenticationPrincipal Jwt jwt) {
        return members.findByUser_Id(userId(jwt)).stream()
                .map(member -> Map.of("id", member.getTeam().getId(), "name", member.getTeam().getName(),
                        "role", member.getRole())).toList();
    }

    @GetMapping("/{teamId}/members")
    List<?> listMembers(@PathVariable Long teamId, @AuthenticationPrincipal Jwt jwt) {
        service.requireMember(teamId, userId(jwt));
        return members.findByTeam_IdOrderByUser_Id(teamId).stream()
                .map(member -> Map.of("userId", member.getUser().getId(),
                        "displayName", member.getUser().getDisplayName(), "email", member.getUser().getEmail(),
                        "role", member.getRole())).toList();
    }

    @PostMapping("/{teamId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    Object addMember(@PathVariable Long teamId, @AuthenticationPrincipal Jwt jwt,
                     @Valid @RequestBody MemberRequest request) {
        service.requireManager(teamId, userId(jwt));
        String role = request.role().trim().toUpperCase();
        if (!Set.of("ADMIN", "MEMBER").contains(role)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid_member_role");
        }
        User target = users.findByEmail(request.email().trim().toLowerCase())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "user_not_found"));
        if (members.existsByTeam_IdAndUser_Id(teamId, target.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "user_already_in_team");
        }
        Team team = teams.findById(teamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "team_not_found"));
        members.save(new TeamMember(team, target, role));
        return Map.of("teamId", teamId, "userId", target.getId(), "role", role);
    }

    @DeleteMapping("/{teamId}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeMember(@PathVariable Long teamId, @PathVariable Long userId, @AuthenticationPrincipal Jwt jwt) {
        service.requireManager(teamId, userId(jwt));
        TeamMember member = members.findByTeam_IdAndUser_Id(teamId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "team_member_not_found"));
        if (member.getRole().equals("OWNER")) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "cannot_remove_owner");
        }
        members.deleteById(new TeamMemberId(teamId, userId));
    }

    @PostMapping("/{teamId}/projects")
    @ResponseStatus(HttpStatus.CREATED)
    Object createProject(@PathVariable Long teamId, @AuthenticationPrincipal Jwt jwt,
                         @Valid @RequestBody ProjectRequest request) {
        Long actorId = userId(jwt);
        service.requireManager(teamId, actorId);
        User actor = users.findById(actorId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "user_not_found"));
        Team team = teams.findById(teamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "team_not_found"));
        return projectView(projects.save(new Project(team, request.name().trim(), request.description(), actor)));
    }

    @GetMapping("/{teamId}/projects")
    List<?> listProjects(@PathVariable Long teamId, @AuthenticationPrincipal Jwt jwt) {
        service.requireMember(teamId, userId(jwt));
        return projects.findByTeam_IdOrderByIdDesc(teamId).stream().map(this::projectView).toList();
    }

    @GetMapping("/{teamId}/projects/{projectId}")
    Object getProject(@PathVariable Long teamId, @PathVariable Long projectId, @AuthenticationPrincipal Jwt jwt) {
        service.requireMember(teamId, userId(jwt));
        return projectView(project(teamId, projectId));
    }

    @PutMapping("/{teamId}/projects/{projectId}")
    Object updateProject(@PathVariable Long teamId, @PathVariable Long projectId,
                         @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ProjectRequest request) {
        service.requireManager(teamId, userId(jwt));
        Project project = project(teamId, projectId);
        project.updateDetails(request.name().trim(), request.description());
        return projectView(project);
    }

    @DeleteMapping("/{teamId}/projects/{projectId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteProject(@PathVariable Long teamId, @PathVariable Long projectId, @AuthenticationPrincipal Jwt jwt) {
        service.requireManager(teamId, userId(jwt));
        Project project = project(teamId, projectId);
        projectContent.deleteProject(projectId);
        projects.delete(project);
    }

    private Project project(Long teamId, Long projectId) {
        return projects.findByIdAndTeam_Id(projectId, teamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "project_not_found"));
    }

    private Map<String, Object> projectView(Project project) {
        return Map.of("id", project.getId(), "teamId", project.getTeam().getId(), "name", project.getName(),
                "description", project.getDescription() == null ? "" : project.getDescription());
    }

    private Long userId(Jwt jwt) { return Long.valueOf(jwt.getSubject()); }
}
