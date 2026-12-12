package com.deliveryflow.delivery.Driver;

import java.util.UUID;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import com.deliveryflow.delivery.Driver.DriverDtos.*;

@RestController
@RequestMapping("/api/v1/driver/deliveries")
public class DriverController {
    private final DriverService DS;
    public DriverController(DriverService DS) { this.DS = DS; }
    private UUID id(Jwt jwt) { return UUID.fromString(jwt.getSubject()); }

    @GetMapping("/available")
    public AvailableDeliveryPage available(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        if (page < 0 || size < 1 || size > 100) throw new IllegalArgumentException("Неверные параметры страницы");
        return DS.available(id(jwt), page, size);
    }
    @GetMapping("/mine")
    public List<DriverDelivery> mine(@AuthenticationPrincipal Jwt jwt) { return DS.mine(id(jwt)); }
    @GetMapping("/{deliveryId}")
    public DriverDelivery details(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID deliveryId) {
        return DS.details(id(jwt), deliveryId);
    }
    @PostMapping("/{deliveryId}/claim")
    public DriverDelivery claim(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID deliveryId) {
        return DS.claim(id(jwt), deliveryId);
    }
    @PostMapping("/{deliveryId}/pickup")
    public DriverDelivery pickup(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID deliveryId) {
        return DS.pickup(id(jwt), deliveryId);
    }
    @PostMapping("/{deliveryId}/arrive")
    public DriverDelivery arrive(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID deliveryId) {
        return DS.arrive(id(jwt), deliveryId);
    }
}
