package com.deliveryflow.delivery.Exception;


public class NotFoundDeliveryWaitApplicationException extends RuntimeException{
    public NotFoundDeliveryWaitApplicationException(String message){
        super(message);
    }
}
