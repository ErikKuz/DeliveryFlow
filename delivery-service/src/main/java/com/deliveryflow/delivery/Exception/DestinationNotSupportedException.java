package com.deliveryflow.delivery.Exception;

import com.deliveryflow.delivery.Hub.CityCode;

public class DestinationNotSupportedException extends RuntimeException {
    public DestinationNotSupportedException(CityCode city) {
        super("Для города «" + city + "» нет обслуживаемого пункта.");
    }
}
