package com.deliveryflow.delivery.support;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "ticket_messages")
public class TicketMessageEntity {
    public enum Author { BUYER, ANALYST, EMPLOYEE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private UUID ticketId;

    // Для сообщений покупателя и ответов ему поле остаётся пустым.
    private UUID employeeId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 8)
    private Author author;

    @Column(nullable = false, length = 2000)
    private String text;

    @CreationTimestamp
    private Instant createdAt;

    public TicketMessageEntity(UUID ticketId, UUID employeeId, Author author, String text) {
        this.ticketId = ticketId;
        this.employeeId = employeeId;
        this.author = author;
        this.text = text;
    }
}
