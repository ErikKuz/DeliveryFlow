package com.deliveryflow.delivery.operator;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.deliveryflow.delivery.Order.InfoAboutDeliveryOrder;
import com.deliveryflow.delivery.deliveries.DeliveryResponse;
import com.deliveryflow.delivery.deliveries.DeliveryStatus;


@RequestMapping("/api/v1/operator/deliveries")
@RestController
public class OperatorController {

    private final OperatorService OS;

    public OperatorController(OperatorService OperatorService){
        this.OS=OperatorService;
    }

    @GetMapping
    public ResponseEntity<List<DeliveryResponse>> showAllOrderFromSeller(
        @RequestParam DeliveryStatus status,@AuthenticationPrincipal Jwt jwt){
        return ResponseEntity.ok().body(OS.showAllOrderForSomeoneOperation(status,
            UUID.fromString(jwt.getSubject())));
    }

    @GetMapping("/{deliveryId}")
    public ResponseEntity<InfoAboutDeliveryOrder> showInfoAboutOrder(
            @PathVariable UUID deliveryId,@AuthenticationPrincipal Jwt jwt){
        return ResponseEntity.ok().body(OS.showInfoAboutOrder(deliveryId, UUID.fromString(jwt.getSubject())));
    }

    @PostMapping("/{deliveryId}/acceptance")//////////////////////
    public ResponseEntity<Void> changeStatusOnOrder(@PathVariable UUID deliveryId,
            String operatorId,DeliveryStatus status, @AuthenticationPrincipal Jwt jwt
    ){
        OS.changeStatusOnOrder(deliveryId,status,UUID.fromString(jwt.getSubject()));
        return ResponseEntity.ok().build();
    }

    // @GetMapping("/forsortedInOriginHub")
    // public ResponseEntity<List<DeliveryResponse>> showAllOrderForSorted(){
    //     return ResponseEntity.ok().body(OS.showAllOrderForSomeoneOperation(DeliveryStatus.ACCEPTED_AT_ORIGIN_HUB));
    // }

    // @GetMapping("/forSendToRecipient")
    // public ResponseEntity<List<DeliveryResponse>> showAllOrderForSend(){
    //     return ResponseEntity.ok().body(OS.showAllOrderForSomeoneOperation(DeliveryStatus.SORTING_AT_ORIGIN_HUB));
    // }



    //Нужно реализовать возможность использовать данный контроллер в других хабах и все .




}
