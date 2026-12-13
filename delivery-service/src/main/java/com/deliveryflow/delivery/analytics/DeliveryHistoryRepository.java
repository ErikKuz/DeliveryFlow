package com.deliveryflow.delivery.analytics;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.deliveryflow.delivery.analytics.DeliveryHistoryEntity.Action;
import com.deliveryflow.delivery.deliveries.DeliveriesEntity;
import com.deliveryflow.delivery.deliveries.DeliveryStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DeliveryHistoryRepository extends JpaRepository<DeliveryHistoryEntity, Long> {
    Page<DeliveryHistoryEntity> findAllByDeliveryIdOrderByOccurredAtAscIdAsc(UUID deliveryId, Pageable pageable);

    Optional<DeliveryHistoryEntity> findFirstByDeliveryIdOrderByOccurredAtDescIdDesc(UUID deliveryId);

    Optional<DeliveryHistoryEntity> findFirstByDeliveryIdAndNewStatusOrderByOccurredAtDescIdDesc(
        UUID deliveryId, DeliveryStatus newStatus);

    @Query("""
        SELECT DISTINCT e.employeeId FROM DeliveryHistoryEntity e
        WHERE e.deliveryId = :deliveryId AND e.employeeId IS NOT NULL
        """)
    List<UUID> findEmployeeIds(@Param("deliveryId") UUID deliveryId);

    default void recordStatus(DeliveriesEntity delivery, Action action, UUID employeeId, OffsetDateTime occurredAt) {
        save(new DeliveryHistoryEntity(delivery.getId(), action, employeeId, delivery.getStatus(), occurredAt));
    }

    default void recordDriverAction(UUID deliveryId, Action action, UUID driverId) {
        save(new DeliveryHistoryEntity(deliveryId, action, driverId, null, OffsetDateTime.now()));
    }
}
