package com.deliveryflow.delivery.deliveries;

import com.deliveryflow.delivery.Courier.AvailableDelivery;

public class DeliveryMapper {
    public static AvailableDelivery EntityTransformInAvailableDelivery(DeliveriesEntity entity){
        return AvailableDelivery.builder()
            .deliveryId(entity.getId())
            .hubId(entity.getDestinationHubId())
            .city(entity.getDeliveryCity())
            .status(entity.getStatus())
            .createdAt(entity.getCreatedAt())
            .build();
    }

    public static DeliveryResponse EntityTransformInResponse(DeliveriesEntity entity){
        return DeliveryResponse.builder()
            .deliveryId(entity.getId())
            .orderId(entity.getOrderId())
            .sellerOrderId(entity.getSellerOrderId())
            .sellerId(entity.getSellerId())
            .status(entity.getStatus())
            .originHubId(entity.getOriginHubId())
            .destinationHubId(entity.getDestinationHubId())
            .acceptedAt(entity.getAcceptedAt())
            .acceptedBy(entity.getAcceptedBy())
            .createdAt(entity.getCreatedAt())
            .updatedAt(entity.getUpdatedAt())
            .build();

    }

    public static DeliveriesEntity RequestTransformInEntity(CreateDeliveryRequest request){
        return DeliveriesEntity.builder()
            .orderId(request.orderId())
            .sellerOrderId(request.sellerOrderId())
            .sellerId(request.sellerId())
            .pickupContactName(request.pickupContact().name())
            .pickupContactPhone(request.pickupContact().phone())
            .pickupCountryCode(request.pickupAddress().countryCode())
            .pickupCity(request.pickupAddress().city())
            .pickupStreet(request.pickupAddress().street())
            .pickupBuilding(request.pickupAddress().building())
            .pickupApartment(request.pickupAddress().apartment())
            .recipientName(request.recipient().name())
            .recipientPhone(request.recipient().phone())
            .deliveryCountryCode(request.deliveryAddress().countryCode())
            .deliveryCity(request.deliveryAddress().city())
            .deliveryStreet(request.deliveryAddress().street())
            .deliveryBuilding(request.deliveryAddress().building())
            .deliveryApartment(request.deliveryAddress().apartment())
            .status(DeliveryStatus.WAITING_FOR_ACCEPTANCE)
            .build();

    }
}
