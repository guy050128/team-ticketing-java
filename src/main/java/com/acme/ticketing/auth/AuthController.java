package com.acme.ticketing.auth;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import com.acme.ticketing.team.TeamService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final UserRepository users; private final PasswordEncoder passwords; private final JwtEncoder jwtEncoder; private final TeamService teams;
    private final String issuer; private final long ttlSeconds;
    public AuthController(UserRepository users, PasswordEncoder passwords, JwtEncoder jwtEncoder, TeamService teams,
        @Value("${security.jwt.issuer}") String issuer, @Value("${security.jwt.ttl:PT2H}") java.time.Duration ttl) {
        this.users=users; this.passwords=passwords; this.jwtEncoder=jwtEncoder; this.teams=teams; this.issuer=issuer; this.ttlSeconds=ttl.toSeconds();
    }
    public record RegisterRequest(@Email @NotBlank String email, @NotBlank @Size(min=10,max=72) String password, @NotBlank @Size(max=80) String displayName) {}
    public record LoginRequest(@Email @NotBlank String email, @NotBlank String password) {}
    @PostMapping("/register") @ResponseStatus(HttpStatus.CREATED)
    Map<String,Object> register(@Valid @RequestBody RegisterRequest req) {
        if (req.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"password_too_long_for_bcrypt");
        String email=req.email().trim().toLowerCase(java.util.Locale.ROOT);
        if (users.existsByEmail(email)) throw new ResponseStatusException(HttpStatus.CONFLICT,"email_already_registered");
        User user=users.save(new User(email,passwords.encode(req.password()),req.displayName().trim(),AccountRole.CUSTOMER,null));
        Long teamId=teams.createPersonalTeam(user);
        return tokenResponse(user,teamId);
    }
    @PostMapping("/login")
    Map<String,Object> login(@Valid @RequestBody LoginRequest req) {
        User user=users.findByEmail(req.email().trim().toLowerCase(java.util.Locale.ROOT)).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"invalid_credentials"));
        if (!passwords.matches(req.password(),user.getPasswordHash())) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"invalid_credentials");
        return tokenResponse(user,null);
    }
    private Map<String,Object> tokenResponse(User user, Long teamId) {
        Instant now=Instant.now();
        JwtClaimsSet claims=JwtClaimsSet.builder().issuer(issuer).subject(user.getId().toString()).issuedAt(now).expiresAt(now.plus(ttlSeconds,ChronoUnit.SECONDS)).claim("email",user.getEmail()).claim("role",user.getRole().name()).build();
        String token=jwtEncoder.encode(JwtEncoderParameters.from(org.springframework.security.oauth2.jwt.JwsHeader.with(MacAlgorithm.HS256).build(),claims)).getTokenValue();
        return teamId==null?Map.of("accessToken",token,"tokenType","Bearer","expiresIn",ttlSeconds,"role",user.getRole().name()):Map.of("accessToken",token,"tokenType","Bearer","expiresIn",ttlSeconds,"teamId",teamId,"role",user.getRole().name());
    }
}
