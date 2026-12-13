package com.deliveryflow.delivery.operator;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;
import com.deliveryflow.delivery.dbForEnter.StaffAccountRepository;
import com.deliveryflow.delivery.dbForEnter.StaffAccountEntity;
import com.deliveryflow.delivery.dbForEnter.StaffRole;
import org.springframework.transaction.annotation.Transactional;

import com.deliveryflow.delivery.Exception.NotFoundDeliveryOrderByIdException;
import com.deliveryflow.delivery.analytics.DeliveryHistoryEntity.Action;
import com.deliveryflow.delivery.analytics.DeliveryHistoryRepository;
import com.deliveryflow.delivery.Hub.CountryCodeType;
import com.deliveryflow.delivery.Hub.HubEntity;
import com.deliveryflow.delivery.Hub.HubRepository;
import com.deliveryflow.delivery.Hub.HubType;
import com.deliveryflow.delivery.Order.InfoAboutDeliveryOrder;
import com.deliveryflow.delivery.Order.OrderMapper;
import com.deliveryflow.delivery.deliveries.DeliveriesEntity;
import com.deliveryflow.delivery.deliveries.DeliveriesRepository;
import com.deliveryflow.delivery.deliveries.DeliveryMapper;
import com.deliveryflow.delivery.deliveries.DeliveryResponse;
import com.deliveryflow.delivery.deliveries.DeliveryStatus;

@Service
public class OperatorService {
    private final DeliveriesRepository DR;
    private final HubRepository HR;
    private final StaffAccountRepository SACR;
    private final DeliveryHistoryRepository DHR;
    private final String message="Delivery Order with this id not found";

    public OperatorService(DeliveriesRepository DR,HubRepository HR, StaffAccountRepository SACR,
                           DeliveryHistoryRepository DHR){
        this.DR=DR;
        this.HR=HR;
        this.SACR=SACR;
        this.DHR=DHR;
    }

    public List<DeliveryResponse> showAllOrderForSomeoneOperation(DeliveryStatus status, UUID operatorId){
        UUID hubId = operatorHub(operatorId);
        if (status == DeliveryStatus.IN_TRANSIT_TO_DESTINATION_HUB) return List.of();
        List<DeliveriesEntity> deliveries = isOriginStatus(status)
            ? DR.findAllByStatusAndOriginHubId(status, hubId)
            : DR.findAllByStatusAndDestinationHubId(status, hubId);
        return deliveries.stream().map(DeliveryMapper::EntityTransformInResponse).toList();
    }

    public InfoAboutDeliveryOrder showInfoAboutOrder(UUID deliveryId, UUID operatorId){
        UUID hubId = operatorHub(operatorId);
        DeliveriesEntity entity = DR.findById(deliveryId).orElseThrow(() -> new NotFoundDeliveryOrderByIdException(message));
        checkHub(entity, hubId);
        HubEntity mainHub=HR.findByType(HubType.MAIN_MOSCOW).orElseThrow();
        HubEntity destinationHub = HR.findByServedCity(entity.getDeliveryCountryCode(), entity.getDeliveryCity()).orElseThrow();
        return OrderMapper.toDto(entity, mainHub, destinationHub);
    }

    private UUID operatorHub(UUID operatorId) {
        return SACR.findById(operatorId).filter(a -> a.isActive() && a.getAssignedRole() == StaffRole.OPERATOR)
            .map(StaffAccountEntity::getAssignedHubId)
            .orElseThrow(() -> new AccessDeniedException("Учётная запись оператора недоступна"));
    }

    private boolean isOriginStatus(DeliveryStatus status) {
        return status == DeliveryStatus.WAITING_FOR_ACCEPTANCE || status == DeliveryStatus.ACCEPTED_AT_ORIGIN_HUB
            || status == DeliveryStatus.SORTING_AT_ORIGIN_HUB || status == DeliveryStatus.WAITING_FOR_TRANSPORT;
    }

    private void checkHub(DeliveriesEntity delivery, UUID hubId) {
        if (delivery.getStatus() == DeliveryStatus.IN_TRANSIT_TO_DESTINATION_HUB
                || !hubId.equals(isOriginStatus(delivery.getStatus()) ? delivery.getOriginHubId() : delivery.getDestinationHubId())) {
            throw new NotFoundDeliveryOrderByIdException(message);
        }
    }

    @Transactional
    public void changeStatusOnOrder(
            UUID deliveryId,
            DeliveryStatus status,
            UUID operatorId
    ) {
        DeliveriesEntity entity = DR.findForUpdate(deliveryId)
            .orElseThrow(() -> new NotFoundDeliveryOrderByIdException(
                message
            ));

        checkHub(entity, operatorHub(operatorId));
        DeliveryStatus currentStatus = entity.getStatus();

        // Повтор подтверждения приёма.
        if (status == DeliveryStatus.ACCEPTED_AT_ORIGIN_HUB
                && currentStatus == DeliveryStatus.ACCEPTED_AT_ORIGIN_HUB) {
            return;
        }

        // Какой статус должен быть у доставки перед изменением.
        DeliveryStatus requiredStatus = switch (status) {
            case ACCEPTED_AT_ORIGIN_HUB -> DeliveryStatus.WAITING_FOR_ACCEPTANCE;
            case SORTING_AT_ORIGIN_HUB -> DeliveryStatus.ACCEPTED_AT_ORIGIN_HUB;
            case WAITING_FOR_TRANSPORT -> DeliveryStatus.SORTING_AT_ORIGIN_HUB;
            default -> throw new IllegalArgumentException(
                "Оператор не может установить статус: " + status
            );
        };

        if (currentStatus != requiredStatus) {
            throw new IllegalStateException(
                "Нельзя изменить статус с " + currentStatus + " на " + status
            );
        }

        OffsetDateTime now = OffsetDateTime.now();
        Action action;
        if (status == DeliveryStatus.ACCEPTED_AT_ORIGIN_HUB) {
            if (operatorId == null) {
                throw new IllegalArgumentException("Не указан оператор");
            }

            entity.setAcceptedAt(now);
            entity.setAcceptedBy(operatorId.toString());
            action = Action.ACCEPTED;
        } else {
            action = status == DeliveryStatus.SORTING_AT_ORIGIN_HUB ? Action.SORTING_STARTED : Action.SORTING_FINISHED;
        }

        // После сортировки выбираем следующий статус по хабу назначения.
        if (status == DeliveryStatus.WAITING_FOR_TRANSPORT
                && entity.getDestinationHubId().equals(entity.getOriginHubId())) {
            entity.setStatus(DeliveryStatus.WAITING_FOR_COURIER);
        } else {
            entity.setStatus(status);
        }
        DHR.recordStatus(entity, action, operatorId, now);
    }



}
