package com.deliveryflow.delivery.security;

import java.time.Instant;
import java.util.UUID;
import com.deliveryflow.delivery.dbForEnter.StaffAccountRepository;
import com.deliveryflow.delivery.dbForEnter.StaffRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthenticationManager authenticationManager;
    private final StaffAccountRepository accounts;
    private final JwtEncoder encoder;
    private final String issuer;

    public AuthController(AuthenticationManager authenticationManager, StaffAccountRepository accounts,
                          JwtEncoder encoder, @Value("${app.jwt.issuer}") String issuer) {
        this.authenticationManager = authenticationManager;
        this.accounts = accounts;
        this.encoder = encoder;
        this.issuer = issuer;
    }

    public record LoginRequest(@NotBlank @Size(max = 30) String login,
                               @NotBlank @Size(max = 128) String password) {}
    public record LoginResponse(String accessToken, String tokenType, long expiresInSeconds,
                                UUID employeeId, StaffRole role, UUID hubId) {}

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        if (request.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(java.util.Map.of("message", "Неверный логин или пароль"));
        }
        try {
            authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
                request.login(), request.password()));
        } catch (AuthenticationException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(java.util.Map.of("message", "Неверный логин или пароль"));
        }
        var account = accounts.findByLogin(request.login()).filter(a -> a.isActive())
            .orElse(null);
        if (account == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(java.util.Map.of("message", "Неверный логин или пароль"));
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(issuer).subject(account.getId().toString())
            .issuedAt(now).expiresAt(now.plusSeconds(900))
            .claim("role", account.getAssignedRole().name()).claim("hubId", account.getAssignedHubId().toString()).build();
        String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims)).getTokenValue();
        return ResponseEntity.ok(new LoginResponse(token, "Bearer", 900, account.getId(), account.getAssignedRole(), account.getAssignedHubId()));
    }
}
