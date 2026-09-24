package com.acme.ticketing.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.acme.ticketing.service.EmployeeProfile;
import com.acme.ticketing.service.EmployeeProfileRepository;
import com.acme.ticketing.service.EmployeeType;

@Component
public class AdminBootstrap implements ApplicationRunner {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final EmployeeProfileRepository employees;
    private final String email;
    private final String password;

    public AdminBootstrap(UserRepository users, PasswordEncoder passwords, EmployeeProfileRepository employees,
                          @Value("${BOOTSTRAP_ADMIN_EMAIL:}") String email,
                          @Value("${BOOTSTRAP_ADMIN_PASSWORD:}") String password) {
        this.users = users;
        this.passwords = passwords;
        this.employees = employees;
        this.email = email;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email.isBlank() && password.isBlank()) return;
        int passwordBytes = password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
        if (email.isBlank() || passwordBytes < 12 || passwordBytes > 72) {
            throw new IllegalStateException("Set BOOTSTRAP_ADMIN_EMAIL and a BOOTSTRAP_ADMIN_PASSWORD between 12 and 72 bytes");
        }
        String normalizedEmail = email.trim().toLowerCase();
        var existing = users.findByEmail(normalizedEmail);
        if (existing.isPresent()) {
            if (existing.get().getRole() != AccountRole.ADMIN) {
                throw new IllegalStateException("Bootstrap email already belongs to a non-admin account");
            }
            ensureAdminProfile(existing.get());
            return;
        }
        ensureAdminProfile(users.saveAndFlush(new User(normalizedEmail, passwords.encode(password), "系统管理员", AccountRole.ADMIN, null)));
    }

    private void ensureAdminProfile(User admin) {
        if (employees.findByUser_Id(admin.getId()).isPresent()) return;
        EmployeeProfile profile = new EmployeeProfile(admin, EmployeeType.ADMIN);
        profile.setEmployeeNo("AD" + String.format(java.util.Locale.ROOT, "%06d", admin.getId()));
        employees.save(profile);
    }
}
