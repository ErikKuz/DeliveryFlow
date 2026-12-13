package com.deliveryflow.delivery.security;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import java.nio.file.Files;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.List;
import com.deliveryflow.delivery.Courier.CourierController;
import com.deliveryflow.delivery.Courier.CourierExceptionHandler;
import com.deliveryflow.delivery.Courier.CourierService;
import com.deliveryflow.delivery.analytics.DeliveryHistoryRepository;
import com.deliveryflow.delivery.analytics.AnalyticsController;
import com.deliveryflow.delivery.Exception.GlobalRestExceptionHandler;
import com.deliveryflow.delivery.deliveries.DeliveriesRepository;
import com.deliveryflow.delivery.Hub.HubRepository;
import com.deliveryflow.delivery.Hub.HubEntity;
import com.deliveryflow.delivery.Hub.CityCode;
import com.deliveryflow.delivery.Hub.CountryCodeType;
import com.deliveryflow.delivery.deliveries.DeliveriesEntity;
import com.deliveryflow.delivery.deliveries.DeliveryStatus;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import com.deliveryflow.delivery.dbForEnter.StaffAccountEntity;
import com.deliveryflow.delivery.dbForEnter.StaffAccountRepository;
import com.deliveryflow.delivery.dbForEnter.StaffRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import org.springframework.test.context.web.ServletTestExecutionListener;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

@SpringJUnitConfig(SecurityFilterChainTest.TestConfig.class)
@WebAppConfiguration
@TestExecutionListeners({ServletTestExecutionListener.class, DependencyInjectionTestExecutionListener.class})
class SecurityFilterChainTest {
    static final UUID ID = UUID.randomUUID();
    static final AtomicBoolean ACTIVE = new AtomicBoolean(true);
    static final AtomicBoolean DB_DOWN = new AtomicBoolean(false);
    static final AtomicReference<StaffRole> ROLE = new AtomicReference<>(StaffRole.ADMIN);
    static final UUID HUB_ID = UUID.randomUUID();
    static final UUID DELIVERY_ID = UUID.randomUUID();
    static final AtomicReference<DeliveriesEntity> DELIVERY = new AtomicReference<>();
    static final AtomicReference<Pageable> PAGE = new AtomicReference<>();
    @Autowired WebApplicationContext context;
    @Autowired JwtEncoder encoder;
    MockMvc mvc;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) throws Exception {
        var generator = KeyPairGenerator.getInstance("RSA"); generator.initialize(2048);
        var keys = generator.generateKeyPair();
        var privateFile = Files.createTempFile("delivery-private-test", ".pem");
        var publicFile = Files.createTempFile("delivery-public-test", ".pem");
        Files.writeString(privateFile, "-----BEGIN PRIVATE KEY-----\n" + Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(keys.getPrivate().getEncoded()) + "\n-----END PRIVATE KEY-----");
        Files.writeString(publicFile, "-----BEGIN PUBLIC KEY-----\n" + Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(keys.getPublic().getEncoded()) + "\n-----END PUBLIC KEY-----");
        privateFile.toFile().deleteOnExit(); publicFile.toFile().deleteOnExit();
        registry.add("app.jwt.private-key-path", privateFile::toString);
        registry.add("app.jwt.public-key-path", publicFile::toString);
        registry.add("app.jwt.issuer", () -> "deliveryflow");
        registry.add("DELIVERYFLOW_MARKET_KEY", () -> "");
    }

    @BeforeEach
    void setup() { ACTIVE.set(true); DB_DOWN.set(false); ROLE.set(StaffRole.ADMIN); PAGE.set(null); mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build(); }

    @Test
    void marketRoutesAreDisabledWithoutConfiguration() throws Exception {
        mvc.perform(post("/api/v1/market/tickets").header("X-Market-Key", "test"))
            .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"));
    }

    @Test
    void filtersCheckBearerRoleAndActiveAccount() throws Exception {
        mvc.perform(get("/api/v1/admin/test")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401)).andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mvc.perform(get("/api/v1/admin/test").header("Authorization", "Bearer invalid"))
            .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        String token = token();
        mvc.perform(get("/api/v1/admin/test").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/courier/test").header("Authorization", "Bearer " + token)).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(get("/api/v1/driver/test").header("Authorization", "Bearer " + token)).andExpect(status().isForbidden());
        ROLE.set(StaffRole.DRIVER);
        mvc.perform(get("/api/v1/driver/test").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        ROLE.set(StaffRole.ADMIN);
        ACTIVE.set(false);
        mvc.perform(get("/api/v1/admin/test").header("Authorization", "Bearer " + token)).andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
        ACTIVE.set(true);
        DB_DOWN.set(true);
        mvc.perform(get("/api/v1/admin/test").header("Authorization", "Bearer " + token))
            .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"));
    }

    @Test
    void availableValidatesAndReturnsPage() throws Exception {
        ROLE.set(StaffRole.COURIER);
        String bearer = "Bearer " + token();
        mvc.perform(get("/api/v1/courier/deliveries/available").header("Authorization", bearer))
            .andExpect(status().isOk()).andExpect(jsonPath("$.page").value(0))
            .andExpect(jsonPath("$.size").value(20)).andExpect(jsonPath("$.items").isArray());
        mvc.perform(get("/api/v1/courier/deliveries/available").param("page", "2").param("size", "5").header("Authorization", bearer))
            .andExpect(status().isOk()).andExpect(jsonPath("$.page").value(2)).andExpect(jsonPath("$.size").value(5));
        org.junit.jupiter.api.Assertions.assertEquals(2, PAGE.get().getPageNumber());
        for (String[] params : new String[][]{{"page", "-1"}, {"page", "abc"}, {"page", ""}, {"size", "0"},
                {"size", "101"}, {"size", "abc"}, {"page", "2147483648"}, {"page", "2147483647"}}) {
            mvc.perform(get("/api/v1/courier/deliveries/available").param(params[0], params[1]).header("Authorization", bearer))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_PAGE"));
        }
    }

    @Test
    void paginationTypeMismatchUsesTheSameErrorCode() throws Exception {
        MockMvc analytics = MockMvcBuilders.standaloneSetup(new AnalyticsController(null, null))
            .setControllerAdvice(new GlobalRestExceptionHandler()).build();
        analytics.perform(get("/api/v1/analytics/deliveries/active").param("page", "abc"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_PAGE"));
        analytics.perform(get("/api/v1/analytics/deliveries/active").param("size", "2147483648"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_PAGE"));
    }

    @Test
    void courierEndpointsReturnContractAndEnforceTransitions() throws Exception {
        ROLE.set(StaffRole.COURIER);
        DELIVERY.set(DeliveriesEntity.builder().id(DELIVERY_ID).destinationHubId(HUB_ID)
            .status(DeliveryStatus.WAITING_FOR_COURIER).deliveryCountryCode(CountryCodeType.RU)
            .deliveryCity(CityCode.MOSCOW).deliveryStreet("Улица").deliveryBuilding("1")
            .recipientName("Получатель").recipientPhone("+79990000000").build());
        String base = "/api/v1/courier/deliveries/" + DELIVERY_ID;
        String bearer = "Bearer " + token();
        mvc.perform(post(base + "/claim").header("Authorization", bearer)).andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("COURIER_ASSIGNED"))
            .andExpect(jsonPath("$.pickupAddress.city").value("MOSCOW"));
        mvc.perform(post(base + "/claim").header("Authorization", bearer)).andExpect(status().isOk());
        mvc.perform(post(base + "/complete").header("Authorization", bearer)).andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("CONFLICT"));
        mvc.perform(post(base + "/start").header("Authorization", bearer)).andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("OUT_FOR_DELIVERY"));
        mvc.perform(post(base + "/complete").header("Authorization", bearer)).andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DELIVERED")).andExpect(jsonPath("$.deliveredAt").isNotEmpty());
        mvc.perform(get("/api/v1/courier/deliveries/" + UUID.randomUUID()).header("Authorization", bearer))
            .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    String token() {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer("deliveryflow").subject(ID.toString()).issuedAt(now).expiresAt(now.plusSeconds(900)).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims)).getTokenValue();
    }

    @Configuration
    @EnableWebMvc
    @EnableWebSecurity
    @Import({SecurityConfig.class, SecurityErrorHandler.class, Endpoints.class, CourierController.class,
        CourierExceptionHandler.class, CourierService.class, GlobalRestExceptionHandler.class})
    static class TestConfig {
        @Bean
        DeliveryHistoryRepository history() {
            return (DeliveryHistoryRepository) java.lang.reflect.Proxy.newProxyInstance(
                DeliveryHistoryRepository.class.getClassLoader(), new Class<?>[]{DeliveryHistoryRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "toString" -> "test history repository";
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    case "recordStatus" -> null;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
        }

        @Bean HubRepository hubs() {
            return (HubRepository) java.lang.reflect.Proxy.newProxyInstance(HubRepository.class.getClassLoader(),
                new Class<?>[]{HubRepository.class}, (proxy, method, args) -> {
                    if (method.getDeclaringClass() == Object.class) return switch (method.getName()) {
                        case "toString" -> "test hub repository";
                        case "hashCode" -> System.identityHashCode(proxy);
                        case "equals" -> proxy == args[0];
                        default -> null;
                    };
                    if (method.getName().equals("findById")) {
                        HubEntity hub = new HubEntity();
                        for (var entry : java.util.Map.of("countrycode", CountryCodeType.RU, "city", CityCode.MOSCOW,
                                "street", "Склад", "building", "1").entrySet()) {
                            var field = HubEntity.class.getDeclaredField(entry.getKey()); field.setAccessible(true); field.set(hub, entry.getValue());
                        }
                        return Optional.of(hub);
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
        }
        @Bean UserDetailsService users() { return username -> { throw new UsernameNotFoundException(username); }; }
        @Bean StaffAccountRepository accounts() {
            return (StaffAccountRepository) java.lang.reflect.Proxy.newProxyInstance(
                StaffAccountRepository.class.getClassLoader(), new Class<?>[]{StaffAccountRepository.class}, (proxy, method, args) -> {
                    if (method.getDeclaringClass() == Object.class) {
                        return switch (method.getName()) {
                            case "toString" -> "test account repository";
                            case "hashCode" -> System.identityHashCode(proxy);
                            case "equals" -> proxy == args[0];
                            default -> null;
                        };
                    }
                    if (method.getName().equals("findById")) {
                        if (DB_DOWN.get()) throw new org.springframework.dao.DataAccessResourceFailureException("database unavailable");
                        if (!ID.equals(args[0])) return Optional.empty();
                        return Optional.of(StaffAccountEntity.builder().id(ID).active(ACTIVE.get()).assignedRole(ROLE.get()).assignedHubId(HUB_ID).build());
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
        }
        @Bean DeliveriesRepository deliveries() {
            return (DeliveriesRepository) java.lang.reflect.Proxy.newProxyInstance(
                DeliveriesRepository.class.getClassLoader(), new Class<?>[]{DeliveriesRepository.class}, (proxy, method, args) -> {
                    if (method.getDeclaringClass() == Object.class) {
                        return switch (method.getName()) {
                            case "toString" -> "test deliveries repository";
                            case "hashCode" -> System.identityHashCode(proxy);
                            case "equals" -> proxy == args[0];
                            default -> null;
                        };
                    }
                    if (method.getName().equals("findAllByStatusAndDestinationHubIdOrderByCreatedAtAscIdAsc")) {
                        org.junit.jupiter.api.Assertions.assertEquals(HUB_ID, args[1]);
                        PAGE.set((Pageable) args[2]);
                        return new PageImpl<>(List.of(), (Pageable) args[2], 0);
                    }
                    if (method.getName().equals("findForUpdate") || method.getName().equals("findById")) {
                        return DELIVERY_ID.equals(args[0]) ? Optional.ofNullable(DELIVERY.get()) : Optional.empty();
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
        }
    }
    @RestController
    static class Endpoints {
        @GetMapping({"/api/v1/admin/test", "/api/v1/courier/test", "/api/v1/driver/test"}) String test() { return "ok"; }
    }
}
