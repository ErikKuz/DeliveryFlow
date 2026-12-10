package com.deliveryflow.delivery.Order;

import java.util.UUID;

import com.deliveryflow.delivery.Hub.InfoAboutHub;
import com.deliveryflow.delivery.deliveries.DeliveryStatus;

import lombok.Builder;

@Builder
public record InfoAboutDeliveryOrder(
    UUID deliveryId,
    Long orderId,
    Long sellerOrderId,
    DeliveryStatus status,
    InfoAboutHub AddressMainHub,
    InfoAboutHub AddressdestinationHub,
    InfoAboutReceipent receipent

) {

}
