package com.deliveryflow.delivery.analytics;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import com.deliveryflow.delivery.pagination.Pagination;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.deliveryflow.delivery.deliveries.DeliveriesEntity;
import com.deliveryflow.delivery.deliveries.DeliveriesRepository;
import com.deliveryflow.delivery.deliveries.DeliveryStatus;

@Service
public class AnalyticsService {
    private final DeliveriesRepository DR;
    private final long delayThresholdMinutes;

    public AnalyticsService(DeliveriesRepository DR,
            @Value("${app.analytics.delay-threshold-minutes:1440}") long delayThresholdMinutes) {
        if (delayThresholdMinutes < 1) {
            throw new IllegalArgumentException("Порог задержки должен быть положительным");
        }

        this.DR = DR;
        this.delayThresholdMinutes = delayThresholdMinutes;
    }

    @Transactional(readOnly = true)
    public ActiveDeliveryPage active(int page, int size) {
        PageRequest pagination = Pagination.of(page, size);
        Instant now = Instant.now();
        Page<ActiveDelivery> result = DR
            .findAllByStatusNotOrderByCreatedAtAscIdAsc(DeliveryStatus.DELIVERED, pagination)
            .map(delivery -> toActiveDelivery(delivery, now));

        return new ActiveDeliveryPage(result.getNumber(), result.getSize(), result.getTotalElements(),
            result.getTotalPages(), delayThresholdMinutes, result.getContent());
    }

    private ActiveDelivery toActiveDelivery(DeliveriesEntity delivery, Instant now) {
        long elapsedMinutes = Math.max(0, Duration.between(delivery.getCreatedAt().toInstant(), now).toMinutes());
        return new ActiveDelivery(delivery.getId(), delivery.getStatus(),
            delivery.getOriginHubId(), delivery.getDestinationHubId(), delivery.getCreatedAt(), delivery.getUpdatedAt(),
            elapsedMinutes, elapsedMinutes >= delayThresholdMinutes);
    }

    public record ActiveDelivery(UUID deliveryId, DeliveryStatus status, UUID originHubId, UUID destinationHubId,
            OffsetDateTime createdAt, OffsetDateTime updatedAt, long elapsedMinutes, boolean delayed) {}

    public record ActiveDeliveryPage(int page, int size, long totalItems, int totalPages, long delayThresholdMinutes,
            List<ActiveDelivery> items) {}
}
