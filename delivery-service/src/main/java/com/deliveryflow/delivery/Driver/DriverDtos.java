package com.deliveryflow.delivery.Driver;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public class DriverDtos {
    public record AvailableDelivery(UUID deliveryId, UUID originHubId, UUID destinationHubId,
                                    String destinationCity, OffsetDateTime createdAt) {}
    public record AvailableDeliveryPage(int page, int size, long totalItems, int totalPages,
                                        List<AvailableDelivery> items) {}
    public record DriverDelivery(UUID deliveryId, UUID driverId, UUID originHubId, UUID destinationHubId,
                                 String destinationCity, String stage, String deliveryStatus,
                                 UUID pickupConfirmedBy, OffsetDateTime pickupConfirmedAt,
                                 UUID arrivalConfirmedBy, OffsetDateTime arrivalConfirmedAt) {}
}
