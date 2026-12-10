package com.deliveryflow.delivery.Courier;

import java.time.OffsetDateTime;
import java.util.UUID;
import com.deliveryflow.delivery.deliveries.Address;
import com.deliveryflow.delivery.deliveries.DeliveryStatus;

public record CourierDelivery(UUID deliveryId, UUID hubId, DeliveryStatus status,
    Address pickupAddress, Address destinationAddress, String recipientName,
    String recipientPhone, OffsetDateTime deliveredAt) {}
