package com.deliveryflow.delivery.operator;

import static org.junit.jupiter.api.Assertions.*;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import com.deliveryflow.delivery.analytics.DeliveryHistoryEntity.Action;
import com.deliveryflow.delivery.analytics.DeliveryHistoryRepository;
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
        StaffAccountRepository SACR = proxy(StaffAccountRepository.class, (method, args) ->
            method.equals("findById") ? Optional.of(account) : null);
        DeliveriesRepository DR = proxy(DeliveriesRepository.class, (method, args) -> {
            if (method.equals("findById") || method.equals("findForUpdate")) return Optional.of(delivery);
            if (method.startsWith("findAllByStatusAnd")) { query.set(method); return List.of(); }
            return null;
        });
        HubRepository HR = proxy(HubRepository.class, (method, args) -> null);
        List<Action> actions = new ArrayList<>();
        DeliveryHistoryRepository DHR = proxy(DeliveryHistoryRepository.class, (method, args) -> {
            if (method.equals("recordStatus")) {
                assertEquals(operator, args[2]);
                actions.add((Action) args[1]);
            }
            return null;
        });
        OperatorService OS = new OperatorService(DR, HR, SACR, DHR);

        assertThrows(NotFoundDeliveryOrderByIdException.class, () -> OS.showInfoAboutOrder(id, operator));
        assertThrows(NotFoundDeliveryOrderByIdException.class, () -> OS.changeStatusOnOrder(id, DeliveryStatus.ACCEPTED_AT_ORIGIN_HUB, operator));
        assertEquals(DeliveryStatus.WAITING_FOR_ACCEPTANCE, delivery.getStatus());
        account.setAssignedHubId(origin);
        OS.showAllOrderForSomeoneOperation(DeliveryStatus.WAITING_FOR_ACCEPTANCE, operator);
        assertEquals("findAllByStatusAndOriginHubId", query.get());
        OS.changeStatusOnOrder(id, DeliveryStatus.ACCEPTED_AT_ORIGIN_HUB, operator);
        var acceptedAt = delivery.getAcceptedAt();
        assertNotNull(acceptedAt);
        assertEquals(operator.toString(), delivery.getAcceptedBy());
        OS.changeStatusOnOrder(id, DeliveryStatus.ACCEPTED_AT_ORIGIN_HUB, operator);
        assertEquals(acceptedAt, delivery.getAcceptedAt());
        assertEquals(List.of(Action.ACCEPTED), actions);
        account.setAssignedHubId(destination);
        OS.showAllOrderForSomeoneOperation(DeliveryStatus.WAITING_FOR_COURIER, operator);
        assertEquals("findAllByStatusAndDestinationHubId", query.get());
        assertTrue(OS.showAllOrderForSomeoneOperation(DeliveryStatus.IN_TRANSIT_TO_DESTINATION_HUB, operator).isEmpty());
    }

    private interface Call { Object apply(String name, Object[] args); }
    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, Call call) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
            (p, method, args) -> call.apply(method.getName(), args));
    }
}
