package com.deliveryflow.delivery.operator;

import static org.junit.jupiter.api.Assertions.*;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import com.deliveryflow.delivery.Hub.HubRepository;
import com.deliveryflow.delivery.Exception.NotFoundDeliveryOrderByIdException;
import com.deliveryflow.delivery.dbForEnter.*;
import com.deliveryflow.delivery.deliveries.*;

class OperatorServiceTest {
    @Test
    void operatorCanAccessOnlyCurrentHubAndAcceptanceIsNotOverwritten() {
        UUID operator = UUID.randomUUID(), origin = UUID.randomUUID(), destination = UUID.randomUUID(), id = UUID.randomUUID();
        var account = StaffAccountEntity.builder().id(operator).active(true).assignedRole(StaffRole.OPERATOR).assignedHubId(destination).build();
        var delivery = DeliveriesEntity.builder().id(id).originHubId(origin).destinationHubId(destination)
            .status(DeliveryStatus.WAITING_FOR_ACCEPTANCE).build();
        AtomicReference<String> query = new AtomicReference<>();
        StaffAccountRepository accounts = proxy(StaffAccountRepository.class, (method, args) ->
            method.equals("findById") ? Optional.of(account) : null);
        DeliveriesRepository deliveries = proxy(DeliveriesRepository.class, (method, args) -> {
            if (method.equals("findById")) return Optional.of(delivery);
            if (method.startsWith("findAllByStatusAnd")) { query.set(method); return List.of(); }
            return null;
        });
        HubRepository hubs = proxy(HubRepository.class, (method, args) -> null);
        OperatorService service = new OperatorService(deliveries, hubs, accounts);

        assertThrows(NotFoundDeliveryOrderByIdException.class, () -> service.showInfoAboutOrder(id, operator));
        assertThrows(NotFoundDeliveryOrderByIdException.class, () -> service.changeStatusOnOrder(id, DeliveryStatus.ACCEPTED_AT_ORIGIN_HUB, operator));
        assertEquals(DeliveryStatus.WAITING_FOR_ACCEPTANCE, delivery.getStatus());
        account.setAssignedHubId(origin);
        service.showAllOrderForSomeoneOperation(DeliveryStatus.WAITING_FOR_ACCEPTANCE, operator);
        assertEquals("findAllByStatusAndOriginHubId", query.get());
        service.changeStatusOnOrder(id, DeliveryStatus.ACCEPTED_AT_ORIGIN_HUB, operator);
        var acceptedAt = delivery.getAcceptedAt();
        assertNotNull(acceptedAt);
        assertEquals(operator.toString(), delivery.getAcceptedBy());
        service.changeStatusOnOrder(id, DeliveryStatus.ACCEPTED_AT_ORIGIN_HUB, operator);
        assertEquals(acceptedAt, delivery.getAcceptedAt());
        account.setAssignedHubId(destination);
        service.showAllOrderForSomeoneOperation(DeliveryStatus.WAITING_FOR_COURIER, operator);
        assertEquals("findAllByStatusAndDestinationHubId", query.get());
        assertTrue(service.showAllOrderForSomeoneOperation(DeliveryStatus.IN_TRANSIT_TO_DESTINATION_HUB, operator).isEmpty());
    }

    private interface Call { Object apply(String name, Object[] args); }
    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, Call call) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
            (p, method, args) -> call.apply(method.getName(), args));
    }
}
