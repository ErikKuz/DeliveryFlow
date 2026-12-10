package com.deliveryflow.delivery.deliveries;

public enum DeliveryStatus {
    WAITING_FOR_ACCEPTANCE,           // ждем приема в main hub
    ACCEPTED_AT_ORIGIN_HUB,           // Принято московским хабом
    SORTING_AT_ORIGIN_HUB,            // Сортируется в московском хабе

    WAITING_FOR_TRANSPORT,            // Ждёт междугородней перевозки
    IN_TRANSIT_TO_DESTINATION_HUB,    // Едет в региональный хаб
    ACCEPTED_AT_DESTINATION_HUB,      // Принято региональным хабом

    WAITING_FOR_COURIER,              // Ждёт местного курьера
    COURIER_ASSIGNED,                 // Курьер взял доставку
    OUT_FOR_DELIVERY,                 // Курьер везёт посылку покупателю
    DELIVERED,                        // Покупатель получил посылку
}
