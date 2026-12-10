package com.deliveryflow.delivery.Exception;


public class NotFoundStaffApplicationException extends RuntimeException{

    public NotFoundStaffApplicationException(String message){
        super(message);
    }
}
