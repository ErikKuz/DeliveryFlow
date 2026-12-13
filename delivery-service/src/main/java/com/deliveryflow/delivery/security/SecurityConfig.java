package com.deliveryflow.delivery.security;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import com.deliveryflow.delivery.dbForEnter.StaffAccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.dao.DataAccessException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    AuthenticationManager authenticationManager(UserDetailsService UDS, PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(UDS);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }

    @Bean
    RSAPrivateKey jwtPrivateKey(@Value("${app.jwt.private-key-path}") String path) throws Exception {
        return (RSAPrivateKey) KeyFactory.getInstance("RSA").generatePrivate(
            new PKCS8EncodedKeySpec(readPem(path, "PRIVATE KEY")));
    }

    @Bean
    RSAPublicKey jwtPublicKey(@Value("${app.jwt.public-key-path}") String path) throws Exception {
        return (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(
            new X509EncodedKeySpec(readPem(path, "PUBLIC KEY")));
    }

    private byte[] readPem(String path, String type) throws Exception {
        String pem = Files.readString(Path.of(path))
            .replace("-----BEGIN " + type + "-----", "")
            .replace("-----END " + type + "-----", "")
            .replaceAll("\\s", "");
        return Base64.getDecoder().decode(pem);
    }

    @Bean
    JwtEncoder jwtEncoder(RSAPublicKey publicKey, RSAPrivateKey privateKey) {
        if (publicKey.getModulus().bitLength() < 2048 || !publicKey.getModulus().equals(privateKey.getModulus())) {
            throw new IllegalStateException("JWT RSA keys must match and be at least 2048 bits");
        }
        return NimbusJwtEncoder.withKeyPair(publicKey, privateKey).build();
    }

    @Bean
    JwtDecoder jwtDecoder(RSAPublicKey publicKey, @Value("${app.jwt.issuer}") String issuer) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(publicKey).build();
        decoder.setJwtValidator(new org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator<>(
            JwtValidators.createDefaultWithIssuer(issuer), jwt -> jwt.getExpiresAt() != null
                ? org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.success()
                : org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.failure(
                    new org.springframework.security.oauth2.core.OAuth2Error("invalid_token", "Missing expiration", null))));
        return decoder;
    }

    @Bean
    @Order(1)
    SecurityFilterChain marketSecurity(HttpSecurity http, SecurityErrorHandler errors,
            @Value("${DELIVERYFLOW_MARKET_KEY:}") String key) throws Exception {
        byte[] expected = key.getBytes(StandardCharsets.UTF_8);
        return http.securityMatcher("/api/v1/market/**")
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(ex -> ex.authenticationEntryPoint((request, response, cause) ->
                errors.marketAccess(request, response, key.isBlank())))
            .authorizeHttpRequests(rules -> rules.anyRequest().access((auth, context) -> {
                String provided = context.getRequest().getHeader("X-Market-Key");
                return new AuthorizationDecision(!key.isBlank() && provided != null
                    && MessageDigest.isEqual(expected, provided.getBytes(StandardCharsets.UTF_8)));
            }))
            .build();
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, StaffAccountRepository SACR, SecurityErrorHandler errors) throws Exception {
        http.csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(ex -> ex.authenticationEntryPoint(errors).accessDeniedHandler(errors))
            .authorizeHttpRequests(rules -> rules
                .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/staff/applications", "/api/v1/staff/application-status").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/staff/employment-conditions").permitAll()
                .requestMatchers(HttpMethod.GET, "/", "/index.html", "/app.css", "/app.js", "/favicon.ico").permitAll()
                .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/v1/analytics/**").hasRole("ANALYST")
                .requestMatchers("/api/v1/staff/dialogs/**").hasAnyRole("DRIVER", "COURIER", "OPERATOR")
                .requestMatchers("/api/v1/courier/**").hasRole("COURIER")
                .requestMatchers("/api/v1/driver/**").hasRole("DRIVER")
                .requestMatchers("/api/v1/operator/**").hasRole("OPERATOR")
                // Сохраняем текущий публичный контракт DeliveryController.
                .requestMatchers("/api/v1/deliveries/**", "/api/v1/hubs", "/api/v1/orders/**").permitAll()
                .anyRequest().denyAll())
            .oauth2ResourceServer(resource -> resource.authenticationEntryPoint(errors).accessDeniedHandler(errors)
              .jwt(jwt -> jwt.jwtAuthenticationConverter(token -> {
                UUID id;
                try { id = UUID.fromString(token.getSubject()); }
                catch (RuntimeException ex) { throw new OAuth2AuthenticationException("invalid_token"); }
                com.deliveryflow.delivery.dbForEnter.StaffAccountEntity account;
                try {
                    account = SACR.findById(id).orElseThrow(() -> new OAuth2AuthenticationException("invalid_token"));
                } catch (DataAccessException ex) {
                    throw new OAuth2AuthenticationException(new OAuth2Error("temporarily_unavailable"), ex);
                }
                return new JwtAuthenticationToken(token,
                    account.isActive() ? List.of(new SimpleGrantedAuthority("ROLE_" + account.getAssignedRole().name())) : List.of(), id.toString());
            })));
        return http.build();
    }
}
