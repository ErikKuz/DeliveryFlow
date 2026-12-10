package com.deliveryflow.delivery.Courier;

import static org.junit.jupiter.api.Assertions.*;
import java.lang.reflect.Proxy;
import java.util.Optional;
import java.util.UUID;
import com.deliveryflow.delivery.Hub.*;
import com.deliveryflow.delivery.dbForEnter.*;
import com.deliveryflow.delivery.deliveries.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class CourierServiceTest {
    @Test
    void courierCanClaimStartAndCompleteOnlyOnce() throws Exception {
        UUID courierId = UUID.randomUUID(), hubId = UUID.randomUUID(), deliveryId = UUID.randomUUID();
        var courier = StaffAccountEntity.builder().id(courierId).active(true).assignedRole(StaffRole.COURIER).assignedHubId(hubId).build();
        var delivery = DeliveriesEntity.builder().id(deliveryId).destinationHubId(hubId)
            .status(DeliveryStatus.WAITING_FOR_COURIER).deliveryCountryCode(CountryCodeType.RU)
            .deliveryCity(CityCode.MOSCOW).deliveryStreet("Улица").deliveryBuilding("1")
            .recipientName("Получатель").recipientPhone("+79990000000").build();
        HubEntity hub = new HubEntity();
        field(hub, "countrycode", CountryCodeType.RU); field(hub, "city", CityCode.MOSCOW);
        field(hub, "street", "Склад"); field(hub, "building", "1");
        StaffAccountRepository accounts = proxy(StaffAccountRepository.class, (method, args) ->
            method.equals("findById") ? Optional.of(courier) : null);
        HubRepository hubs = proxy(HubRepository.class, (method, args) ->
            method.equals("findById") ? Optional.of(hub) : null);
        DeliveriesRepository deliveries = proxy(DeliveriesRepository.class, (method, args) ->
            method.equals("findForUpdate") || method.equals("findById") ? Optional.of(delivery) : null);
        CourierService service = new CourierService(deliveries, accounts, hubs);

        assertEquals(DeliveryStatus.COURIER_ASSIGNED, service.claim(courierId, deliveryId).status());
        assertEquals(courierId, delivery.getCourierId());
        assertEquals(DeliveryStatus.COURIER_ASSIGNED, service.claim(courierId, deliveryId).status());
        assertEquals(409, assertThrows(ResponseStatusException.class,
            () -> service.claim(UUID.randomUUID(), deliveryId)).getStatusCode().value());
        courier.setAssignedHubId(UUID.randomUUID());
        assertEquals(404, assertThrows(ResponseStatusException.class,
            () -> service.claim(courierId, deliveryId)).getStatusCode().value());
        courier.setAssignedHubId(hubId);
        assertEquals(DeliveryStatus.OUT_FOR_DELIVERY, service.start(courierId, deliveryId).status());
        assertEquals(409, assertThrows(ResponseStatusException.class, () -> service.claim(courierId, deliveryId)).getStatusCode().value());
        var completed = service.complete(courierId, deliveryId);
        assertEquals(DeliveryStatus.DELIVERED, completed.status());
        assertNotNull(completed.deliveredAt());
        assertEquals(completed.deliveredAt(), service.complete(courierId, deliveryId).deliveredAt());
        assertEquals(404, assertThrows(ResponseStatusException.class, () -> service.details(UUID.randomUUID(), deliveryId)).getStatusCode().value());
    }

    private static void field(Object target, String name, Object value) throws Exception {
        var f = target.getClass().getDeclaredField(name); f.setAccessible(true); f.set(target, value);
    }
    private interface Call { Object apply(String name, Object[] args); }
    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, Call call) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
            (p, method, args) -> call.apply(method.getName(), args));
    }
}
