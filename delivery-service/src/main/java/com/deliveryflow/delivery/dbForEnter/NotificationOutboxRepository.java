package com.deliveryflow.delivery.dbForEnter;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface NotificationOutboxRepository extends JpaRepository<NotificationOutboxEntity,UUID>{

}
