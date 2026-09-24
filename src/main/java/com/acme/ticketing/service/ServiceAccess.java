package com.acme.ticketing.service;

import com.acme.ticketing.auth.AccountRole;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class ServiceAccess {
    public Long userId(Jwt jwt) { return Long.valueOf(jwt.getSubject()); }

    public AccountRole requireRole(Jwt jwt, AccountRole... allowed) {
        String roleName = jwt.getClaimAsString("role");
        AccountRole role;
        try {
            role = AccountRole.valueOf(roleName == null ? "" : roleName);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "service_role_required");
        }
        for (AccountRole candidate : allowed) if (candidate == role) return role;
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "service_role_required");
    }
}
