package com.deliveryflow.delivery.deliveries;

import lombok.Builder;

@Builder
public record CreateDeliveryResponse(DeliveryResponse response,Boolean chois){

}
