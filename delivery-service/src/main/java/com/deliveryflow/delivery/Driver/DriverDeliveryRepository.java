package com.deliveryflow.delivery.Driver;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DriverDeliveryRepository extends JpaRepository<DriverDeliveryEntity, UUID> {
    @Query("SELECT t FROM DriverDeliveryEntity t JOIN FETCH t.delivery d WHERE t.driverId = :driverId AND t.stage <> 'RECEIVED_AT_DESTINATION' ORDER BY d.createdAt, d.id")
    List<DriverDeliveryEntity> findActiveByDriverId(@Param("driverId") UUID driverId);

    @Query("SELECT t FROM DriverDeliveryEntity t JOIN FETCH t.delivery d WHERE t.stage = 'PICKUP_REPORTED' AND d.originHubId = :hubId ORDER BY d.createdAt, d.id")
    List<DriverDeliveryEntity> findPickupsByHubId(@Param("hubId") UUID hubId);

    @Query("SELECT t FROM DriverDeliveryEntity t JOIN FETCH t.delivery d WHERE t.stage = 'ARRIVAL_REPORTED' AND d.destinationHubId = :hubId ORDER BY d.createdAt, d.id")
    List<DriverDeliveryEntity> findArrivalsByHubId(@Param("hubId") UUID hubId);
}
