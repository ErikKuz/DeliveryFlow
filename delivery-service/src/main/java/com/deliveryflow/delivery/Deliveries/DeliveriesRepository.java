package com.deliveryflow.delivery.deliveries;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;



@Repository
public interface DeliveriesRepository extends JpaRepository<DeliveriesEntity,UUID>{

    java.util.Optional<DeliveriesEntity> findBySellerOrderId(Long sellerOrderId);
    List<DeliveriesEntity> findAllByOrderIdOrderBySellerOrderIdAsc(Long orderId);
    List<DeliveriesEntity> findAllByStatusAndDestinationHubId(DeliveryStatus status,UUID hubid);
    List<DeliveriesEntity> findAllByStatusAndOriginHubId(DeliveryStatus status, UUID hubId);
    List<DeliveriesEntity> findAllByCourierIdAndStatusInOrderByCreatedAtAscIdAsc(UUID courierId, List<DeliveryStatus> statuses);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select d from DeliveriesEntity d where d.id = :id")
    java.util.Optional<DeliveriesEntity> findForUpdate(@org.springframework.data.repository.query.Param("id") UUID id);
    org.springframework.data.domain.Page<DeliveriesEntity> findAllByStatusAndDestinationHubIdOrderByCreatedAtAscIdAsc(
            DeliveryStatus status,
            UUID destinationHubId,
            org.springframework.data.domain.Pageable pageable
    );
    @org.springframework.data.jpa.repository.Query(
        "SELECT d FROM DeliveriesEntity d WHERE d.status = :status AND d.originHubId = :hubId " +
        "AND d.destinationHubId <> d.originHubId AND NOT EXISTS " +
        "(SELECT t.deliveryId FROM DriverDeliveryEntity t WHERE t.deliveryId = d.id) ORDER BY d.createdAt, d.id")
    org.springframework.data.domain.Page<DeliveriesEntity> findAvailableForDriver(
        @org.springframework.data.repository.query.Param("status") DeliveryStatus status,
        @org.springframework.data.repository.query.Param("hubId") UUID hubId,
        org.springframework.data.domain.Pageable pageable);
    Page<DeliveriesEntity> findAllByStatusNotOrderByCreatedAtAscIdAsc(DeliveryStatus status, Pageable pageable);
    //void ChangeStatusById(DeliveryStatus status,UUID deliveryId);

}
