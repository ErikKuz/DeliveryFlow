package com.deliveryflow.delivery.security;

import static org.junit.jupiter.api.Assertions.*;

import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import com.deliveryflow.delivery.dbForEnter.StaffAccountEntity;
import com.deliveryflow.delivery.dbForEnter.StaffAccountRepository;
import com.deliveryflow.delivery.dbForEnter.StaffRole;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;

class JwtSecurityTest {
    @Test
    void tokenRequiresCorrectSignatureIssuerAndExpiry() throws Exception {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var pair = generator.generateKeyPair();
        var config = new SecurityConfig();
        var encoder = config.jwtEncoder((RSAPublicKey) pair.getPublic(), (RSAPrivateKey) pair.getPrivate());
        var decoder = config.jwtDecoder((RSAPublicKey) pair.getPublic(), "deliveryflow");
        Instant now = Instant.now();
        String valid = encode(encoder, "deliveryflow", now.plusSeconds(900));
        assertEquals("employee", decoder.decode(valid).getSubject());
        assertThrows(JwtException.class, () -> decoder.decode(encode(encoder, "other", now.plusSeconds(900))));
        assertThrows(JwtException.class, () -> decoder.decode(encode(encoder, "deliveryflow", now.minusSeconds(120))));
        var other = generator.generateKeyPair();
        var otherEncoder = config.jwtEncoder((RSAPublicKey) other.getPublic(), (RSAPrivateKey) other.getPrivate());
        assertThrows(JwtException.class, () -> decoder.decode(encode(otherEncoder, "deliveryflow", now.plusSeconds(900))));
    }

    private String encode(JwtEncoder encoder, String issuer, Instant expiry) {
        var claims = JwtClaimsSet.builder().issuer(issuer).subject("employee").issuedAt(expiry.minusSeconds(900))
            .expiresAt(expiry).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims)).getTokenValue();
    }

    @Test
    void loginIssuesTokenForActiveEmployeeAndRejectsBadCredentials() throws Exception {
        var generator = KeyPairGenerator.getInstance("RSA"); generator.initialize(2048);
        var pair = generator.generateKeyPair();
        var config = new SecurityConfig();
        var encoder = config.jwtEncoder((RSAPublicKey) pair.getPublic(), (RSAPrivateKey) pair.getPrivate());
        var decoder = config.jwtDecoder((RSAPublicKey) pair.getPublic(), "deliveryflow");
        UUID id = UUID.randomUUID(); UUID hub = UUID.randomUUID();
        var account = StaffAccountEntity.builder().id(id).login("ivan.operator").active(true)
            .assignedRole(StaffRole.OPERATOR).assignedHubId(hub).build();
        AuthenticationManager manager = auth -> auth;
        var accounts = accounts(account);
        var controller = new AuthController(manager, accounts, encoder, "deliveryflow");
        var response = controller.login(new AuthController.LoginRequest("ivan.operator", "correct-password"));
        assertEquals(200, response.getStatusCode().value());
        var body = (AuthController.LoginResponse) response.getBody();
        assertNotNull(body);
        assertEquals(id.toString(), decoder.decode(body.accessToken()).getSubject());
        assertEquals(hub.toString(), decoder.decode(body.accessToken()).getClaimAsString("hubId"));
        AuthenticationManager rejectingManager = auth -> { throw new BadCredentialsException("bad"); };
        var rejectingController = new AuthController(rejectingManager, accounts, encoder, "deliveryflow");
        assertEquals(401, rejectingController.login(new AuthController.LoginRequest("ivan.operator", "wrong-password")).getStatusCode().value());
    }

    @Test
    void disabledEmployeeCannotAuthenticate() {
        var accounts = accounts(StaffAccountEntity.builder()
            .login("ivan.operator").passwordHash("hash").assignedRole(StaffRole.OPERATOR).active(false).build());
        assertFalse(new StaffUserDetailsService(accounts).loadUserByUsername("ivan.operator").isEnabled());
    }

    private StaffAccountRepository accounts(StaffAccountEntity account) {
        return (StaffAccountRepository) java.lang.reflect.Proxy.newProxyInstance(
            StaffAccountRepository.class.getClassLoader(), new Class<?>[] { StaffAccountRepository.class },
            (proxy, method, args) -> {
                if (method.getName().equals("findByLogin")) return Optional.of(account);
                throw new UnsupportedOperationException(method.getName());
            });
    }
}
