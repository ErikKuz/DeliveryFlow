package com.deliveryflow.delivery.analytics;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import com.deliveryflow.delivery.pagination.Pagination;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.deliveryflow.delivery.Driver.DriverDeliveryEntity;
import com.deliveryflow.delivery.Driver.DriverDeliveryRepository;
import com.deliveryflow.delivery.Exception.HubConfigurationException;
import com.deliveryflow.delivery.Exception.NotFoundDeliveryOrderByIdException;
import com.deliveryflow.delivery.Hub.CityCode;
import com.deliveryflow.delivery.Hub.HubRepository;
import com.deliveryflow.delivery.dbForEnter.StaffAccountRepository;
import com.deliveryflow.delivery.dbForEnter.StaffRole;
import com.deliveryflow.delivery.deliveries.DeliveriesEntity;
import com.deliveryflow.delivery.deliveries.DeliveriesRepository;
import com.deliveryflow.delivery.deliveries.DeliveryStatus;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DeliveryHistoryService {
    private final DeliveriesRepository DR;
    private final DriverDeliveryRepository DDR;
    private final DeliveryHistoryRepository DHR;
    private final StaffAccountRepository SACR;
    private final HubRepository HR;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public DeliveryCard card(UUID deliveryId) {
        DeliveriesEntity delivery = delivery(deliveryId);
        DriverDeliveryEntity task = DDR.findById(deliveryId).orElse(null);
        List<Participant> employees = participants(delivery, task);
        Stage stage = stage(delivery, task, employees);
        Event lastEvent = DHR.findFirstByDeliveryIdOrderByOccurredAtDescIdDesc(deliveryId)
            .map(this::toEvent).orElse(null);

        Instant now = Instant.now();
        Long stageMinutes = DHR.findFirstByDeliveryIdAndNewStatusOrderByOccurredAtDescIdDesc(
                deliveryId, delivery.getStatus())
            .map(event -> minutesSince(event.getOccurredAt(), now)).orElse(null);
        return new DeliveryCard(deliveryId, delivery.getOrderId(), delivery.getStatus(),
            delivery.getOriginHubId(), delivery.getDestinationHubId(), city(delivery.getOriginHubId()),
            city(delivery.getDestinationHubId()), delivery.getCreatedAt(), minutesSince(delivery.getCreatedAt(), now),
            stageMinutes, stage.responsible(), stage.nextAction(), lastEvent, employees);
    }

    public HistoryPage history(UUID deliveryId, int page, int size) {
        PageRequest pagination = Pagination.of(page, size);
        if (!DR.existsById(deliveryId)) throw notFound();
        Page<Event> result = DHR.findAllByDeliveryIdOrderByOccurredAtAscIdAsc(deliveryId, pagination)
            .map(this::toEvent);
        return new HistoryPage(result.getNumber(), result.getSize(), result.getTotalElements(),
            result.getTotalPages(), result.getContent());
    }

    public List<Participant> participants(UUID deliveryId) {
        return participants(delivery(deliveryId), DDR.findById(deliveryId).orElse(null));
    }

    private List<Participant> participants(DeliveriesEntity delivery, DriverDeliveryEntity task) {
        Set<UUID> ids = new HashSet<>(DHR.findEmployeeIds(delivery.getId()));
        // У старых назначений может не быть события с точным временем.
        if (delivery.getCourierId() != null) ids.add(delivery.getCourierId());
        if (task != null) ids.add(task.getDriverId());

        return SACR.findAllById(ids).stream()
            .filter(account -> account.isActive() && (account.getAssignedRole() == StaffRole.DRIVER
                || account.getAssignedRole() == StaffRole.COURIER || account.getAssignedRole() == StaffRole.OPERATOR))
            .map(account -> new Participant(account.getId(), account.getAssignedRole(), account.getLogin()))
            .sorted(Comparator.comparing(Participant::login))
            .toList();
    }

    private Stage stage(DeliveriesEntity delivery, DriverDeliveryEntity task, List<Participant> employees) {
        String origin = "Оператор хаба отправления";
        String destination = "Оператор хаба назначения";
        return switch (delivery.getStatus()) {
            case WAITING_FOR_ACCEPTANCE -> new Stage(origin, "Принять посылку у отправителя");
            case ACCEPTED_AT_ORIGIN_HUB -> new Stage(origin, "Начать сортировку");
            case SORTING_AT_ORIGIN_HUB -> new Stage(origin, "Завершить сортировку");
            case WAITING_FOR_TRANSPORT -> {
                if (task == null) yield new Stage(origin, "Ожидается назначение водителя");
                if ("PICKUP_REPORTED".equals(task.getStage())) {
                    yield new Stage(origin, "Подтвердить передачу посылки водителю");
                }
                yield new Stage(origin, employee("Водитель", task.getDriverId(), employees)
                    + " должен сообщить о получении посылки");
            }
            case IN_TRANSIT_TO_DESTINATION_HUB -> {
                String driver = task == null ? "Водитель" : employee("Водитель", task.getDriverId(), employees);
                if (task != null && "ARRIVAL_REPORTED".equals(task.getStage())) {
                    yield new Stage(driver, "Оператор хаба назначения должен подтвердить приём посылки");
                }
                yield new Stage(driver, "Сообщить о прибытии в хаб назначения");
            }
            case ACCEPTED_AT_DESTINATION_HUB, WAITING_FOR_COURIER ->
                new Stage(destination, "Ожидается назначение курьера");
            case COURIER_ASSIGNED -> new Stage(employee("Курьер", delivery.getCourierId(), employees),
                "Выехать к получателю");
            case OUT_FOR_DELIVERY -> new Stage(employee("Курьер", delivery.getCourierId(), employees),
                "Подтвердить вручение посылки");
            case DELIVERED -> new Stage("Получатель", "Доставка завершена");
        };
    }

    private String employee(String role, UUID id, List<Participant> employees) {
        String login = employees.stream().filter(p -> p.employeeId().equals(id))
            .map(Participant::login).findFirst().orElse(id.toString());
        return role + " " + login;
    }

    private DeliveriesEntity delivery(UUID id) {
        return DR.findById(id).orElseThrow(this::notFound);
    }

    private NotFoundDeliveryOrderByIdException notFound() {
        return new NotFoundDeliveryOrderByIdException("Доставка не найдена");
    }

    private CityCode city(UUID hubId) {
        return HR.findById(hubId).orElseThrow(() -> new HubConfigurationException("Хаб недоступен")).getCity();
    }

    private long minutesSince(OffsetDateTime time, Instant now) {
        return Math.max(0, Duration.between(time.toInstant(), now).toMinutes());
    }

    private Event toEvent(DeliveryHistoryEntity event) {
        return new Event(event.getId(), event.getAction().getLabel(), event.getEmployeeId(),
            event.getAction().getRole(), event.getOccurredAt());
    }

    private record Stage(String responsible, String nextAction) {}

    public record Participant(UUID employeeId, StaffRole role, String login) {}

    public record Event(long id, String action, UUID employeeId, StaffRole role, OffsetDateTime occurredAt) {}

    public record HistoryPage(int page, int size, long totalItems, int totalPages, List<Event> items) {}

    public record DeliveryCard(UUID deliveryId, long orderId, DeliveryStatus status, UUID originHubId,
            UUID destinationHubId, CityCode originCity, CityCode destinationCity, OffsetDateTime createdAt,
            long elapsedMinutes, Long stageMinutes, String responsible, String nextAction, Event lastEvent,
            List<Participant> participants) {}
}
