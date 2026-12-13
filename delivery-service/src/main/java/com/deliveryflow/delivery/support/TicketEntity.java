package com.deliveryflow.delivery.support;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.*;
import lombok.Getter;

@Entity
@Getter
@Table(name = "delivery_tickets")
public class TicketEntity {
    public enum Status { OPEN, CLOSED }

    @Id
    private UUID id;

    @Column(nullable = false, unique = true)
    private UUID externalId;

    @Column(nullable = false)
    private UUID deliveryId;

    private UUID analystId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 6)
    private Status status;

    @Column(nullable = false)
    private Instant createdAt;

    void assign(UUID analystId) {
        this.analystId = analystId;
    }

    void close() {
        status = Status.CLOSED;
    }
}
