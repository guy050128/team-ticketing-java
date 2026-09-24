package com.acme.ticketing.service;

import com.acme.ticketing.auth.AccountRole;
import com.acme.ticketing.auth.User;
import com.acme.ticketing.auth.UserRepository;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EmployeeAdminService {
    private final UserRepository users;
    private final EmployeeProfileRepository employees;
    private final EmployeeSkillRepository skills;
    private final ServiceCategoryRepository categories;
    private final PasswordEncoder passwords;

    public EmployeeAdminService(UserRepository users, EmployeeProfileRepository employees,
                                EmployeeSkillRepository skills, ServiceCategoryRepository categories,
                                PasswordEncoder passwords) {
        this.users = users;
        this.employees = employees;
        this.skills = skills;
        this.categories = categories;
        this.passwords = passwords;
    }

    @Transactional
    public EmployeeProfile create(String email, String password, String displayName, String phone, EmployeeType type) {
        if (type == EmployeeType.ADMIN) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "admin_accounts_use_bootstrap");
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmail(normalizedEmail)) throw new ResponseStatusException(HttpStatus.CONFLICT, "email_already_registered");
        if (password.getBytes(StandardCharsets.UTF_8).length < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "password_length_must_be_12_to_72_bytes");
        }
        AccountRole role = type == EmployeeType.SUPPORT ? AccountRole.SUPPORT : AccountRole.WORKER;
        User user = users.saveAndFlush(new User(normalizedEmail, passwords.encode(password), displayName.trim(), role,
                phone == null || phone.isBlank() ? null : phone.trim()));
        EmployeeProfile profile = new EmployeeProfile(user, type);
        String prefix = type == EmployeeType.SUPPORT ? "KF" : "GZ";
        profile.setEmployeeNo(prefix + String.format(Locale.ROOT, "%06d", user.getId()));
        return employees.save(profile);
    }

    @Transactional
    public EmployeeProfile setWorkStatus(Long employeeId, WorkStatus status) {
        EmployeeProfile employee = employees.findById(employeeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "employee_not_found"));
        employee.setWorkStatus(status);
        return employee;
    }

    @Transactional
    public List<EmployeeSkill> replaceSkills(Long employeeId, List<SkillSpec> requested) {
        EmployeeProfile employee = employees.findById(employeeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "employee_not_found"));
        if (requested.stream().anyMatch(skill -> skill.level() < 1 || skill.level() > 5)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "skill_level_must_be_1_to_5");
        }
        if (requested.stream().map(SkillSpec::categoryId).distinct().count() != requested.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "duplicate_skill_category");
        }
        List<EmployeeSkill> replacements = requested.stream().map(spec -> {
            ServiceCategory category = categories.findById(spec.categoryId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "category_not_found"));
            if (!category.isActive()) throw new ResponseStatusException(HttpStatus.CONFLICT, "category_inactive");
            return new EmployeeSkill(employee, category, spec.level());
        }).toList();
        skills.deleteByEmployee_Id(employeeId);
        return skills.saveAll(replacements);
    }

    public record SkillSpec(Long categoryId, int level) {}
}
