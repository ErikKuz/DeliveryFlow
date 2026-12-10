package com.deliveryflow.delivery.Courier;

import java.time.OffsetDateTime;
import java.util.UUID;

import com.deliveryflow.delivery.Hub.CityCode;
import com.deliveryflow.delivery.deliveries.DeliveryStatus;

import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AvailableDelivery{

    @NotNull
    private UUID deliveryId;

    @NotNull
    private UUID hubId;

    @NotNull
    private CityCode city;

    @NotNull
    private DeliveryStatus status;

    @NotNull
    private OffsetDateTime createdAt;
}
