package com.acme.ticketing.service;

import com.acme.ticketing.auth.AccountRole;
import com.acme.ticketing.auth.User;
import com.acme.ticketing.auth.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/service")
@Transactional
public class CustomerProfileController {
    private final ServiceAccess access;
    private final UserRepository users;
    private final EmployeeProfileRepository employees;

    public CustomerProfileController(ServiceAccess access, UserRepository users, EmployeeProfileRepository employees) {
        this.access = access; this.users = users; this.employees = employees;
    }

    public record ContactRequest(@Pattern(regexp = "^$|^[+0-9() -]{6,32}$") String phone) {}

    @GetMapping("/me")
    Object me(@AuthenticationPrincipal Jwt jwt) {
        User user = current(jwt);
        java.util.Map<String, Object> view = new java.util.LinkedHashMap<>();
        view.put("id", user.getId()); view.put("email", user.getEmail()); view.put("displayName", user.getDisplayName());
        view.put("role", user.getRole()); view.put("phone", user.getPhone() == null ? "" : user.getPhone());
        employees.findByUser_Id(user.getId()).ifPresent(profile -> {
            view.put("employeeNo", profile.getEmployeeNo());
            view.put("employeeType", profile.getType());
            view.put("workStatus", profile.getWorkStatus());
        });
        return view;
    }

    @PutMapping("/me/contact")
    Object updateContact(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ContactRequest request) {
        User user = current(jwt);
        user.setPhone(request.phone() == null || request.phone().isBlank() ? null : request.phone().trim());
        return java.util.Map.of("phone", user.getPhone() == null ? "" : user.getPhone(), "verified", false);
    }

    @GetMapping("/customers/search")
    Object searchCustomer(@AuthenticationPrincipal Jwt jwt, @RequestParam(required = false) String email,
                          @RequestParam(required = false) String phone) {
        access.requireRole(jwt, AccountRole.SUPPORT, AccountRole.ADMIN);
        if ((email == null || email.isBlank()) == (phone == null || phone.isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "provide_exactly_one_contact");
        }
        java.util.List<User> matches = email != null && !email.isBlank()
                ? users.findByEmail(email.trim().toLowerCase(java.util.Locale.ROOT)).stream().toList()
                : users.findTop20ByPhone(phone.trim());
        return matches.stream().filter(user -> user.getRole() == AccountRole.CUSTOMER).map(user -> java.util.Map.of(
                "id", user.getId(), "displayName", user.getDisplayName(), "email", user.getEmail(),
                "phone", user.getPhone() == null ? "" : user.getPhone(), "matchType", "UNVERIFIED_CONTACT"))
                .toList();
    }

    private User current(Jwt jwt) {
        return users.findById(access.userId(jwt))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "account_not_found"));
    }
}
