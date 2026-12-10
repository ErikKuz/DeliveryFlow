package com.deliveryflow.delivery.Courier;

import java.util.List;

public record AvailableDeliveryPage(
    int page, int size, long totalItems,//сколько всего найдено элементов
    int totalPages,//сколько всего страниц
    List<AvailableDelivery> items
) {}
