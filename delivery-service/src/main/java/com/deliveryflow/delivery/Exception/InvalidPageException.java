package com.deliveryflow.delivery.Exception;

public class InvalidPageException extends RuntimeException {
    public InvalidPageException() {
        super("page должен быть не меньше 0, size — от 1 до 100, page × size — не больше 2147483647.");
    }
}
