package com.deliveryflow.delivery.Driver;

import java.time.OffsetDateTime;
import java.util.UUID;
import com.deliveryflow.delivery.deliveries.DeliveriesEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "driver_deliveries")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class DriverDeliveryEntity {
    @Id
    @Column(name = "delivery_id")
    private UUID deliveryId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "delivery_id")
    private DeliveriesEntity delivery;

    @Column(name = "driver_id", nullable = false)
    private UUID driverId;

    @Column(name = "stage", nullable = false, length = 32)
    private String stage;

    @Column(name = "pickup_confirmed_by")
    private UUID pickupConfirmedBy;

    @Column(name = "pickup_confirmed_at")
    private OffsetDateTime pickupConfirmedAt;

    @Column(name = "arrival_confirmed_by")
    private UUID arrivalConfirmedBy;

    @Column(name = "arrival_confirmed_at")
    private OffsetDateTime arrivalConfirmedAt;
}
