package com.deliveryflow.delivery.dbForEnter;

public enum NotificationStatus {

    // Письмо ожидает отправки.
    PENDING,

    // Письмо успешно отправлено.
    SENT,

    // Попытка отправки завершилась ошибкой.
    FAILED
}
