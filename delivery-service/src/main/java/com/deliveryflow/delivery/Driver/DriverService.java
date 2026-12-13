package com.deliveryflow.delivery.Driver;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import com.deliveryflow.delivery.pagination.Pagination;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.deliveryflow.delivery.Driver.DriverDtos.*;
import com.deliveryflow.delivery.analytics.DeliveryHistoryEntity.Action;
import com.deliveryflow.delivery.analytics.DeliveryHistoryRepository;
import com.deliveryflow.delivery.Hub.HubEntity;
import com.deliveryflow.delivery.Hub.HubRepository;
import com.deliveryflow.delivery.Hub.HubType;
import com.deliveryflow.delivery.dbForEnter.StaffAccountEntity;
import com.deliveryflow.delivery.dbForEnter.StaffAccountRepository;
import com.deliveryflow.delivery.dbForEnter.StaffRole;
import com.deliveryflow.delivery.deliveries.DeliveriesEntity;
import com.deliveryflow.delivery.deliveries.DeliveriesRepository;
import com.deliveryflow.delivery.deliveries.DeliveryStatus;

@Service
public class DriverService {
    private final DeliveriesRepository DR;
    private final DriverDeliveryRepository DDR;
    private final StaffAccountRepository SACR;
    private final HubRepository HR;
    private final DeliveryHistoryRepository DHR;

    public DriverService(DeliveriesRepository DR, DriverDeliveryRepository DDR,
                         StaffAccountRepository SACR, HubRepository HR, DeliveryHistoryRepository DHR) {
        this.DR = DR; this.DDR = DDR; this.SACR = SACR; this.HR = HR;
        this.DHR = DHR;
    }

    @Transactional(readOnly = true)
    public AvailableDeliveryPage available(UUID driverId, int page, int size) {
        PageRequest pagination = Pagination.of(page, size);
        UUID main = mainHub();
        if (!account(driverId, StaffRole.DRIVER).getAssignedHubId().equals(main)) throw denied();
        Page<AvailableDelivery> result = DR.findAvailableForDriver(
            DeliveryStatus.WAITING_FOR_TRANSPORT, main, pagination)
            .map(d -> new AvailableDelivery(d.getId(), d.getOriginHubId(), d.getDestinationHubId(),
                city(d.getDestinationHubId()), d.getCreatedAt()));
        return new AvailableDeliveryPage(result.getNumber(), result.getSize(), result.getTotalElements(),
            result.getTotalPages(), result.getContent());
    }

    @Transactional(readOnly = true)
    public List<DriverDelivery> mine(UUID driverId) {
        account(driverId, StaffRole.DRIVER);
        return DDR.findActiveByDriverId(driverId).stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public DriverDelivery details(UUID driverId, UUID deliveryId) {
        account(driverId, StaffRole.DRIVER);
        DriverDeliveryEntity task = task(deliveryId);
        if (!driverId.equals(task.getDriverId())) throw notFound();
        return toDto(task);
    }

    @Transactional
    public DriverDelivery claim(UUID driverId, UUID deliveryId) {
        UUID main = mainHub();
        if (!account(driverId, StaffRole.DRIVER).getAssignedHubId().equals(main)) throw denied();
        DeliveriesEntity delivery = lock(deliveryId);
        if (!main.equals(delivery.getOriginHubId()) || main.equals(delivery.getDestinationHubId())) throw notFound();
        var existing = DDR.findById(deliveryId);
        if (existing.isPresent()) {
            DriverDeliveryEntity task = existing.get();
            if (driverId.equals(task.getDriverId()) && task.getStage().equals("DRIVER_ASSIGNED")) return toDto(task);
            throw conflict();
        }
        if (delivery.getStatus() != DeliveryStatus.WAITING_FOR_TRANSPORT) throw conflict();
        DriverDeliveryEntity task = DDR.save(DriverDeliveryEntity.builder()
            .delivery(delivery).driverId(driverId).stage("DRIVER_ASSIGNED").build());
        DHR.recordDriverAction(deliveryId, Action.DRIVER_ASSIGNED, driverId);
        return toDto(task);
    }

    @Transactional
    public DriverDelivery pickup(UUID driverId, UUID deliveryId) {
        return driverTransition(driverId, deliveryId, "DRIVER_ASSIGNED", Action.PICKUP_REPORTED);
    }
    @Transactional
    public DriverDelivery arrive(UUID driverId, UUID deliveryId) {
        return driverTransition(driverId, deliveryId, "IN_TRANSIT", Action.ARRIVAL_REPORTED);
    }
    private DriverDelivery driverTransition(UUID driverId, UUID deliveryId, String previous, Action next) {
        account(driverId, StaffRole.DRIVER);
        lock(deliveryId);
        DriverDeliveryEntity current = task(deliveryId);
        if (!driverId.equals(current.getDriverId())) throw notFound();
        if (next.name().equals(current.getStage())) return toDto(current);
        if (!previous.equals(current.getStage())) throw conflict();
        current.setStage(next.name());
        DHR.recordDriverAction(deliveryId, next, driverId);
        return toDto(current);
    }

    @Transactional(readOnly = true)
    public List<DriverDelivery> pickups(UUID operatorId) {
        UUID hub = account(operatorId, StaffRole.OPERATOR).getAssignedHubId();
        if (!hub.equals(mainHub())) throw denied();
        return DDR.findPickupsByHubId(hub).stream().map(this::toDto).toList();
    }
    @Transactional(readOnly = true)
    public List<DriverDelivery> arrivals(UUID operatorId) {
        UUID hub = account(operatorId, StaffRole.OPERATOR).getAssignedHubId();
        return DDR.findArrivalsByHubId(hub).stream().map(this::toDto).toList();
    }
    @Transactional
    public DriverDelivery confirmPickup(UUID operatorId, UUID deliveryId) {
        UUID hub = account(operatorId, StaffRole.OPERATOR).getAssignedHubId();
        DeliveriesEntity delivery = lock(deliveryId);
        DriverDeliveryEntity current = task(deliveryId);
        if (!hub.equals(delivery.getOriginHubId()) || !hub.equals(mainHub())) throw notFound();
        if ("IN_TRANSIT".equals(current.getStage())) return toDto(current);
        if (!"PICKUP_REPORTED".equals(current.getStage()) || delivery.getStatus() != DeliveryStatus.WAITING_FOR_TRANSPORT) throw conflict();
        current.setStage("IN_TRANSIT");
        current.setPickupConfirmedBy(operatorId);
        current.setPickupConfirmedAt(OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS));
        delivery.setStatus(DeliveryStatus.IN_TRANSIT_TO_DESTINATION_HUB);
        DHR.recordStatus(delivery, Action.PICKUP_CONFIRMED, operatorId, current.getPickupConfirmedAt());
        return toDto(current);
    }
    @Transactional
    public DriverDelivery confirmArrival(UUID operatorId, UUID deliveryId) {
        UUID hub = account(operatorId, StaffRole.OPERATOR).getAssignedHubId();
        DeliveriesEntity delivery = lock(deliveryId);
        DriverDeliveryEntity current = task(deliveryId);
        if (!hub.equals(delivery.getDestinationHubId())) throw notFound();
        if ("RECEIVED_AT_DESTINATION".equals(current.getStage())) return toDto(current);
        if (!"ARRIVAL_REPORTED".equals(current.getStage()) || delivery.getStatus() != DeliveryStatus.IN_TRANSIT_TO_DESTINATION_HUB) throw conflict();
        current.setStage("RECEIVED_AT_DESTINATION");
        current.setArrivalConfirmedBy(operatorId);
        current.setArrivalConfirmedAt(OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS));
        delivery.setStatus(DeliveryStatus.WAITING_FOR_COURIER);
        DHR.recordStatus(delivery, Action.ARRIVAL_CONFIRMED, operatorId, current.getArrivalConfirmedAt());
        return toDto(current);
    }
    private DeliveriesEntity lock(UUID deliveryId) {
        return DR.findForUpdate(deliveryId).orElseThrow(this::notFound);
    }
    private DriverDeliveryEntity task(UUID deliveryId) {
        return DDR.findById(deliveryId).orElseThrow(this::notFound);
    }
    private DriverDelivery toDto(DriverDeliveryEntity task) {
        DeliveriesEntity d = task.getDelivery();
        return new DriverDelivery(d.getId(), task.getDriverId(), d.getOriginHubId(), d.getDestinationHubId(),
            city(d.getDestinationHubId()), task.getStage(), d.getStatus().name(), task.getPickupConfirmedBy(),
            task.getPickupConfirmedAt(), task.getArrivalConfirmedBy(), task.getArrivalConfirmedAt());
    }
    private String city(UUID hubId) {
        HubEntity hub = HR.findById(hubId).orElseThrow(this::notFound);
        return hub.getCity().name();
    }
    private StaffAccountEntity account(UUID id, StaffRole role) {
        return SACR.findById(id).filter(a -> a.isActive() && a.getAssignedRole() == role).orElseThrow(this::denied);
    }
    private UUID mainHub() {
        return HR.findByType(HubType.MAIN_MOSCOW).orElseThrow(() -> new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Главный хаб недоступен")).getId();
    }
    private AccessDeniedException denied() { return new AccessDeniedException("Доступ запрещён"); }
    private ResponseStatusException notFound() { return new ResponseStatusException(HttpStatus.NOT_FOUND, "Доставка не найдена"); }
    private ResponseStatusException conflict() { return new ResponseStatusException(HttpStatus.CONFLICT, "Недопустимый этап доставки"); }
}
