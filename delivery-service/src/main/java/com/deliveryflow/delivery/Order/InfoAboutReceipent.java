package com.deliveryflow.delivery.Order;

import com.deliveryflow.delivery.deliveries.Address;
import com.deliveryflow.delivery.deliveries.Contact;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

@Builder
public record InfoAboutReceipent(
    @NotNull @Valid Address address,
    @NotNull @Valid Contact contact
) {
}
