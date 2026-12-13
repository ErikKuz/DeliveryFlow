package com.deliveryflow.delivery.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.deliveryflow.delivery.Hub.CityCode;
import com.deliveryflow.delivery.Hub.CountryCodeType;
import com.deliveryflow.delivery.analytics.DeliveryHistoryRepository;
import com.deliveryflow.delivery.dbForEnter.StaffAccountEntity;
import com.deliveryflow.delivery.dbForEnter.StaffAccountRepository;
import com.deliveryflow.delivery.dbForEnter.StaffRole;
import com.deliveryflow.delivery.deliveries.*;
import com.deliveryflow.delivery.operator.OperatorService;

@SpringBootTest(properties = {"DELIVERYFLOW_MARKET_KEY=ticket-test", "app.jwt.issuer=test-delivery"})
@Transactional
class TicketHttpTest {
    private static final String MARKET = "/api/v1/market/tickets";
    private static final String ANALYST = "/api/v1/analytics/tickets/";
    private static final String STAFF = "/api/v1/staff/dialogs/";

    @Autowired WebApplicationContext context;
    @Autowired JwtEncoder encoder;
    @Autowired StaffAccountRepository SACR;
    @Autowired DeliveryService DS;
    @Autowired OperatorService OS;
    @Autowired TicketRepository TR;
    @Autowired DeliveryHistoryRepository DHR;
    @Autowired DeliveriesRepository DR;

    private MockMvc mvc;
    private DeliveryResponse delivery;
    private UUID operator;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        long order = ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);
        Contact contact = new Contact("Тест", "+70000000000");
        Address hub = new Address(CountryCodeType.RU, CityCode.MOSCOW, "Тверская", "1", null);
        delivery = DS.CreateDeliveryOrder(new CreateDeliveryRequest(order, order, 1L, contact, hub, contact, hub)).response();
        operator = account(StaffRole.OPERATOR);
        OS.changeStatusOnOrder(delivery.deliveryId(), DeliveryStatus.ACCEPTED_AT_ORIGIN_HUB, operator);
    }

    @Test
    void rollbackRemovesDeliveryAndRecordedActions() {
        UUID id = delivery.deliveryId();
        DR.flush();
        assertEquals(2, DHR.findAllByDeliveryIdOrderByOccurredAtAscIdAsc(id, PageRequest.of(0, 10)).getTotalElements());
        TestTransaction.flagForRollback();
        TestTransaction.end();
        assertFalse(DR.existsById(id));
        assertEquals(0, DHR.findAllByDeliveryIdOrderByOccurredAtAscIdAsc(id, PageRequest.of(0, 10)).getTotalElements());
    }

    @Test
    void buyerAndEmployeesOnlySeeTheirOwnMessages() throws Exception {
        String analyst = token(account(StaffRole.ANALYST));
        UUID stranger = account(StaffRole.OPERATOR);
        UUID external = UUID.randomUUID();
        String request = """
            {"externalId":"%s","deliveryId":"%s","text":"Где заказ?"}
            """.formatted(external, delivery.deliveryId());
        mvc.perform(post(MARKET).contentType(MediaType.APPLICATION_JSON).content(request))
            .andExpect(status().isUnauthorized());
        mvc.perform(post(MARKET).header("X-Market-Key", "ticket-test").contentType(MediaType.APPLICATION_JSON).content(request))
            .andExpect(status().isCreated());
        mvc.perform(post(MARKET).header("X-Market-Key", "ticket-test").contentType(MediaType.APPLICATION_JSON).content(request))
            .andExpect(status().isOk()).andExpect(jsonPath("$.messages.length()").value(1));
        UUID id = TR.findByExternalId(external).orElseThrow().getId();
        mvc.perform(post(ANALYST + id + "/claim").header("Authorization", analyst))
            .andExpect(status().isOk());
        mvc.perform(post(ANALYST + id + "/dialogs/" + operator + "/messages")
                .header("Authorization", analyst).contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\":\"Когда приняли?\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.dialogs.length()").value(1));
        mvc.perform(get(STAFF + id).header("Authorization", token(stranger))).andExpect(status().isNotFound());
        mvc.perform(post(STAFF + id + "/messages").header("Authorization", token(operator))
                .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"В 10:15\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.messages.length()").value(2))
            .andExpect(jsonPath("$.ticket.question").value("Когда приняли?"));
        mvc.perform(post(ANALYST + id + "/messages").header("Authorization", analyst)
                .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"Посылка в хабе\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.dialogs[0].messages.length()").value(2));
        mvc.perform(post(ANALYST + id + "/close").header("Authorization", analyst)).andExpect(status().isOk());
        mvc.perform(get(MARKET + "/" + external).header("X-Market-Key", "ticket-test"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CLOSED"))
            .andExpect(jsonPath("$.messages.length()").value(2)).andExpect(jsonPath("$.dialogs").doesNotExist())
            .andExpect(jsonPath("$.messages[1].text").value("Посылка в хабе"));
        mvc.perform(post(STAFF + id + "/messages").header("Authorization", token(operator))
                .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"Ещё ответ\"}"))
            .andExpect(status().isConflict());
    }

    private UUID account(StaffRole role) {
        return SACR.saveAndFlush(StaffAccountEntity.builder()
            .login("test." + UUID.randomUUID().toString().substring(0, 16))
            .assignedHubId(delivery.originHubId()).assignedRole(role).passwordHash("unused").active(true)
            .build()).getId();
    }

    private String token(UUID employeeId) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer("test-delivery").subject(employeeId.toString())
            .issuedAt(now).expiresAt(now.plusSeconds(60)).build();
        return "Bearer " + encoder.encode(JwtEncoderParameters.from(
            JwsHeader.with(SignatureAlgorithm.RS256).build(), claims)).getTokenValue();
    }
}
