package com.deliveryflow.delivery.dbForEnter;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "notification_outbox")

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationOutboxEntity {

    // Уникальный ID записи о письме.
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    // ID заявки, по которой принято решение.
    @Column(name = "staffapplications_id", nullable = false)
    private UUID staffapplicationsId;

    // Почта кандидата.
    @Column(name = "email", length = 254, nullable = false)
    private String email;

    // Тип письма: приняли кандидата или отказали.
    @Enumerated(EnumType.STRING)
    @Column(name = "message_type", length = 16, nullable = false)
    private NotificationType messageType;

    // Состояние отправки письма.
    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 16, nullable = false)
    private NotificationStatus status = NotificationStatus.PENDING;

    // Сколько раз предпринималась попытка отправить письмо.
    @Builder.Default
    @Column(name = "attempt_count", nullable = false)
    private int attemptCount = 0;

    // Текст последней ошибки отправки, если она произошла.
    @Column(name = "last_error", length = 1000)
    private String lastError;

    // Время создания записи.
    @Column(name = "created_at", nullable = false)
    private Timestamp createdAt;

    // Время успешной отправки письма.
    @Column(name = "sent_at")
    private Timestamp sentAt;

    // Перед первым сохранением задаём время,
    // если оно ещё не было передано.
    @PrePersist
    public void beforeSave() {
        if (createdAt == null) {
            createdAt = Timestamp.from(Instant.now());
        }
    }
}
