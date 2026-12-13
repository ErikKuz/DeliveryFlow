package com.deliveryflow.delivery.Courier;

import java.util.UUID;
import java.util.List;
import java.time.OffsetDateTime;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import com.deliveryflow.delivery.pagination.Pagination;
import org.springframework.security.access.AccessDeniedException;
import com.deliveryflow.delivery.dbForEnter.StaffRole;
import com.deliveryflow.delivery.analytics.DeliveryHistoryEntity.Action;
import com.deliveryflow.delivery.analytics.DeliveryHistoryRepository;
import org.springframework.stereotype.Service;

import com.deliveryflow.delivery.deliveries.DeliveriesRepository;
import com.deliveryflow.delivery.deliveries.DeliveryMapper;
import com.deliveryflow.delivery.deliveries.DeliveryStatus;
import com.deliveryflow.delivery.dbForEnter.StaffAccountEntity;
import com.deliveryflow.delivery.dbForEnter.StaffAccountRepository;
import com.deliveryflow.delivery.Hub.HubRepository;
import com.deliveryflow.delivery.Hub.HubEntity;
import com.deliveryflow.delivery.deliveries.Address;
import com.deliveryflow.delivery.deliveries.DeliveriesEntity;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CourierService{
    private final DeliveriesRepository DR;
    private final StaffAccountRepository SACR;
    private final HubRepository HR;
    private final DeliveryHistoryRepository DHR;
    public CourierService(DeliveriesRepository DR, StaffAccountRepository SACR, HubRepository HR,
                          DeliveryHistoryRepository DHR)
    {
        this.DR=DR; this.SACR=SACR; this.HR=HR;
        this.DHR=DHR;
    }

    public AvailableDeliveryPage showAllActiveOrderForCourier(UUID courierId, int page, int size){
        PageRequest pagination = Pagination.of(page, size);

        StaffAccountEntity courier = SACR.findById(courierId)
            .filter(a -> a.isActive() && a.getAssignedRole() == StaffRole.COURIER)
            .orElseThrow(() -> new AccessDeniedException("Учётная запись курьера недоступна"));
        Page<AvailableDelivery> result = DR.findAllByStatusAndDestinationHubIdOrderByCreatedAtAscIdAsc(
            DeliveryStatus.WAITING_FOR_COURIER, courier.getAssignedHubId(), pagination)
            .map(DeliveryMapper::EntityTransformInAvailableDelivery);
        return new AvailableDeliveryPage(result.getNumber(), result.getSize(), result.getTotalElements(),
            result.getTotalPages(), result.getContent());
    }

    @Transactional(readOnly = true)
    public List<CourierDelivery> mine(UUID courierId) {
        courier(courierId);
        return DR.findAllByCourierIdAndStatusInOrderByCreatedAtAscIdAsc(courierId,
            List.of(DeliveryStatus.COURIER_ASSIGNED, DeliveryStatus.OUT_FOR_DELIVERY))
            .stream().map(this::toCourierDelivery).toList();
    }

    @Transactional(readOnly = true)
    public CourierDelivery details(UUID courierId, UUID deliveryId) {
        courier(courierId);
        DeliveriesEntity delivery = DR.findById(deliveryId).orElseThrow(this::notFound);
        if (!courierId.equals(delivery.getCourierId())) throw notFound();
        return toCourierDelivery(delivery);
    }

    @Transactional
    public CourierDelivery claim(UUID courierId, UUID deliveryId) {
        StaffAccountEntity account = courier(courierId);
        DeliveriesEntity delivery = DR.findForUpdate(deliveryId).orElseThrow(this::notFound);
        if (!account.getAssignedHubId().equals(delivery.getDestinationHubId())) throw notFound();
        if (delivery.getStatus() == DeliveryStatus.COURIER_ASSIGNED && courierId.equals(delivery.getCourierId()))
            return toCourierDelivery(delivery);
        if (delivery.getStatus() != DeliveryStatus.WAITING_FOR_COURIER || delivery.getCourierId() != null)
            throw conflict();
        delivery.setCourierId(courierId);
        delivery.setStatus(DeliveryStatus.COURIER_ASSIGNED);
        DHR.recordStatus(delivery, Action.COURIER_ASSIGNED, courierId, OffsetDateTime.now());
        return toCourierDelivery(delivery);
    }

    @Transactional
    public CourierDelivery start(UUID courierId, UUID deliveryId) {
        return changeStatus(courierId, deliveryId, DeliveryStatus.COURIER_ASSIGNED, DeliveryStatus.OUT_FOR_DELIVERY);
    }

    @Transactional
    public CourierDelivery complete(UUID courierId, UUID deliveryId) {
        return changeStatus(courierId, deliveryId, DeliveryStatus.OUT_FOR_DELIVERY, DeliveryStatus.DELIVERED);
    }

    private CourierDelivery changeStatus(UUID courierId, UUID deliveryId, DeliveryStatus previous, DeliveryStatus next) {
        courier(courierId);
        DeliveriesEntity delivery = DR.findForUpdate(deliveryId).orElseThrow(this::notFound);
        if (!courierId.equals(delivery.getCourierId())) throw notFound();
        if (delivery.getStatus() == next) return toCourierDelivery(delivery);
        if (delivery.getStatus() != previous) throw conflict();
        delivery.setStatus(next);
        OffsetDateTime now = OffsetDateTime.now();
        if (next == DeliveryStatus.DELIVERED) delivery.setDeliveredAt(now);
        Action action = next == DeliveryStatus.DELIVERED ? Action.DELIVERED : Action.OUT_FOR_DELIVERY;
        DHR.recordStatus(delivery, action, courierId, now);
        return toCourierDelivery(delivery);
    }

    private StaffAccountEntity courier(UUID id) {
        return SACR.findById(id).filter(a -> a.isActive() && a.getAssignedRole() == StaffRole.COURIER)
            .orElseThrow(() -> new AccessDeniedException("Учётная запись курьера недоступна"));
    }

    private CourierDelivery toCourierDelivery(DeliveriesEntity delivery) {
        HubEntity hub = HR.findById(delivery.getDestinationHubId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Хаб недоступен"));
        return new CourierDelivery(delivery.getId(), delivery.getDestinationHubId(), delivery.getStatus(),
            new Address(hub.getCountrycode(), hub.getCity(), hub.getStreet(), hub.getBuilding(), hub.getApartment()),
            new Address(delivery.getDeliveryCountryCode(), delivery.getDeliveryCity(), delivery.getDeliveryStreet(),
                delivery.getDeliveryBuilding(), delivery.getDeliveryApartment()),
            delivery.getRecipientName(), delivery.getRecipientPhone(), delivery.getDeliveredAt());
    }

    private ResponseStatusException notFound() { return new ResponseStatusException(HttpStatus.NOT_FOUND, "Доставка не найдена"); }
    private ResponseStatusException conflict() { return new ResponseStatusException(HttpStatus.CONFLICT, "Недопустимое состояние доставки"); }
}
