package com.deliveryflow.delivery.support;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketMessageRepository extends JpaRepository<TicketMessageEntity, Long> {
    List<TicketMessageEntity> findByTicketIdOrderById(UUID ticketId);
    List<TicketMessageEntity> findByTicketIdAndEmployeeIdIsNullOrderById(UUID ticketId);
    List<TicketMessageEntity> findByTicketIdAndEmployeeIdOrderById(UUID ticketId, UUID employeeId);
    boolean existsByTicketIdAndEmployeeId(UUID ticketId, UUID employeeId);
}
