package com.deliveryflow.delivery.analytics;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.deliveryflow.delivery.analytics.AnalyticsService.ActiveDeliveryPage;
import com.deliveryflow.delivery.analytics.DeliveryHistoryService.DeliveryCard;
import com.deliveryflow.delivery.analytics.DeliveryHistoryService.HistoryPage;

@RestController
@RequestMapping("/api/v1/analytics/deliveries")
public class AnalyticsController {
    private final AnalyticsService AS;
    private final DeliveryHistoryService DHS;

    public AnalyticsController(AnalyticsService AS, DeliveryHistoryService DHS) {
        this.AS = AS;
        this.DHS = DHS;
    }

    @GetMapping("/active")
    public ActiveDeliveryPage active(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return AS.active(page, size);
    }

    @GetMapping("/{deliveryId}")
    public ResponseEntity<DeliveryCard> card(@PathVariable UUID deliveryId) {
        return ResponseEntity.ok(DHS.card(deliveryId));
    }

    @GetMapping("/{deliveryId}/history")
    public HistoryPage history(@PathVariable UUID deliveryId, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return DHS.history(deliveryId, page, size);
    }
}
