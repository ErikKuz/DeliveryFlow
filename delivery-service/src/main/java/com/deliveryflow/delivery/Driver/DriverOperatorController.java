package com.deliveryflow.delivery.Driver;

import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import com.deliveryflow.delivery.Driver.DriverDtos.DriverDelivery;

@RestController
@RequestMapping("/api/v1/operator/driver-deliveries")
public class DriverOperatorController {
    private final DriverService DS;
    public DriverOperatorController(DriverService DS) { this.DS = DS; }
    private UUID id(Jwt jwt) { return UUID.fromString(jwt.getSubject()); }
    @GetMapping("/pickups")
    public List<DriverDelivery> pickups(@AuthenticationPrincipal Jwt jwt) { return DS.pickups(id(jwt)); }
    @PostMapping("/{deliveryId}/confirm-pickup")
    public DriverDelivery confirmPickup(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID deliveryId) {
        return DS.confirmPickup(id(jwt), deliveryId);
    }
    @GetMapping("/arrivals")
    public List<DriverDelivery> arrivals(@AuthenticationPrincipal Jwt jwt) { return DS.arrivals(id(jwt)); }
    @PostMapping("/{deliveryId}/confirm-arrival")
    public DriverDelivery confirmArrival(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID deliveryId) {
        return DS.confirmArrival(id(jwt), deliveryId);
    }
}
