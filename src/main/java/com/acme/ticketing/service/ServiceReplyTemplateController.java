package com.acme.ticketing.service;

import com.acme.ticketing.auth.AccountRole;
import com.acme.ticketing.auth.User;
import com.acme.ticketing.auth.UserRepository;
import jakarta.validation.Valid;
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
public class ServiceReplyTemplateController {
    private final ServiceAccess access;
    private final ServiceReplyTemplateRepository templates;
    private final ServiceCategoryRepository categories;
    private final UserRepository users;

    public ServiceReplyTemplateController(ServiceAccess access, ServiceReplyTemplateRepository templates,
                                          ServiceCategoryRepository categories, UserRepository users) {
        this.access = access; this.templates = templates; this.categories = categories; this.users = users;
    }

    public record TemplateRequest(@NotBlank @Size(max = 100) String name,
                                  @NotBlank @Size(max = 4000) String content,
                                  Long categoryId, Boolean active) {}

    @GetMapping("/reply-templates")
    List<Map<String, Object>> list(@AuthenticationPrincipal Jwt jwt, @RequestParam(required = false) Long categoryId) {
        access.requireRole(jwt, AccountRole.SUPPORT, AccountRole.ADMIN);
        return templates.findAvailable(categoryId).stream().map(this::view).toList();
    }

    @GetMapping("/admin/reply-templates")
    List<Map<String, Object>> adminList(@AuthenticationPrincipal Jwt jwt) {
        access.requireRole(jwt, AccountRole.ADMIN);
        return templates.findAll().stream().map(this::view).toList();
    }

    @PostMapping("/admin/reply-templates")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TemplateRequest request) {
        access.requireRole(jwt, AccountRole.ADMIN);
        User admin = users.findById(access.userId(jwt)).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "account_not_found"));
        ServiceReplyTemplate template = templates.save(new ServiceReplyTemplate(request.name().trim(), request.content().trim(),
                category(request.categoryId()), admin));
        return view(template);
    }

    @PutMapping("/admin/reply-templates/{templateId}")
    Map<String, Object> update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long templateId,
                               @Valid @RequestBody TemplateRequest request) {
        access.requireRole(jwt, AccountRole.ADMIN);
        ServiceReplyTemplate template = templates.findById(templateId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "reply_template_not_found"));
        template.update(request.name().trim(), request.content().trim(), category(request.categoryId()),
                request.active() == null || request.active());
        return view(template);
    }

    @DeleteMapping("/admin/reply-templates/{templateId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deactivate(@AuthenticationPrincipal Jwt jwt, @PathVariable Long templateId) {
        access.requireRole(jwt, AccountRole.ADMIN);
        ServiceReplyTemplate template = templates.findById(templateId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "reply_template_not_found"));
        template.deactivate();
    }

    private ServiceCategory category(Long categoryId) {
        if (categoryId == null) return null;
        return categories.findById(categoryId).filter(ServiceCategory::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "category_not_found"));
    }
    private Map<String, Object> view(ServiceReplyTemplate template) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", template.getId()); view.put("name", template.getName()); view.put("content", template.getContent());
        view.put("categoryId", template.getCategory() == null ? null : template.getCategory().getId());
        view.put("category", template.getCategory() == null ? null : template.getCategory().getName());
        view.put("active", template.isActive()); view.put("createdBy", template.getCreatedBy().getDisplayName());
        view.put("createdAt", template.getCreatedAt());
        return view;
    }
}
