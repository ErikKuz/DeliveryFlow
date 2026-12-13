package com.deliveryflow.delivery.Courier;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import java.util.List;

import java.util.UUID;
import com.deliveryflow.delivery.pagination.Pagination;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

@RequestMapping("/api/v1/courier/deliveries/")
@RestController
public class CourierController{
    private CourierService CS;
    public CourierController(CourierService CS){this.CS=CS;}



    @GetMapping("available")
    public ResponseEntity<AvailableDeliveryPage> showAllActiveOrderForCourier(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(name = "page", required = false) String page,
            @RequestParam(name = "size", required = false) String size){
        return ResponseEntity.ok().body(CS.showAllActiveOrderForCourier(UUID.fromString(jwt.getSubject()),
            Pagination.parse(page, 0), Pagination.parse(size, 20)));
    }

    @GetMapping("mine")//Свои активные доставки
    public List<CourierDelivery> mine(@AuthenticationPrincipal Jwt jwt) {
        return CS.mine(UUID.fromString(jwt.getSubject()));
    }

    @GetMapping("{deliveryId}")
    public CourierDelivery details(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID deliveryId) {
        return CS.details(UUID.fromString(jwt.getSubject()), deliveryId);
    }

    @PostMapping("{deliveryId}/claim")//взять доступную доставку
    public CourierDelivery claim(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID deliveryId) {
        return CS.claim(UUID.fromString(jwt.getSubject()), deliveryId);
    }

    @PostMapping("{deliveryId}/start")//Начать доставку
    public CourierDelivery start(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID deliveryId) {
        return CS.start(UUID.fromString(jwt.getSubject()), deliveryId);
    }

    @PostMapping("{deliveryId}/complete")//Подтвердить получение клиентом
    public CourierDelivery complete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID deliveryId) {
        return CS.complete(UUID.fromString(jwt.getSubject()), deliveryId);
    }


}
