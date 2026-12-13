package com.deliveryflow.delivery.analytics;

import java.time.OffsetDateTime;
import java.util.UUID;

import com.deliveryflow.delivery.dbForEnter.StaffRole;
import com.deliveryflow.delivery.deliveries.DeliveryStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Table(name = "delivery_history")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DeliveryHistoryEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "delivery_id", nullable = false)
    private UUID deliveryId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private Action action;

    @Column(name = "employee_id")
    private UUID employeeId;

    // У назначения водителя и его сообщений о получении и прибытии статус доставки не меняется.
    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", length = 32)
    private DeliveryStatus newStatus;

    @Column(name = "occurred_at", nullable = false)
    private OffsetDateTime occurredAt;

    public DeliveryHistoryEntity(UUID deliveryId, Action action, UUID employeeId, DeliveryStatus newStatus,
                                 OffsetDateTime occurredAt) {
        this.deliveryId = deliveryId;
        this.action = action;
        this.employeeId = employeeId;
        this.newStatus = newStatus;
        this.occurredAt = occurredAt;
    }

    @Getter
    public enum Action {
        CREATED(null, "Создана заявка на доставку"),
        ACCEPTED(StaffRole.OPERATOR, "Оператор принял посылку в хабе отправления"),
        SORTING_STARTED(StaffRole.OPERATOR, "Оператор начал сортировку"),
        SORTING_FINISHED(StaffRole.OPERATOR, "Оператор завершил сортировку"),
        DRIVER_ASSIGNED(StaffRole.DRIVER, "Водитель взял задание"),
        PICKUP_REPORTED(StaffRole.DRIVER, "Водитель сообщил о получении посылки"),
        PICKUP_CONFIRMED(StaffRole.OPERATOR, "Оператор подтвердил передачу посылки водителю"),
        ARRIVAL_REPORTED(StaffRole.DRIVER, "Водитель сообщил о прибытии в хаб назначения"),
        ARRIVAL_CONFIRMED(StaffRole.OPERATOR, "Оператор принял посылку в хабе назначения"),
        COURIER_ASSIGNED(StaffRole.COURIER, "Курьер взял доставку"),
        OUT_FOR_DELIVERY(StaffRole.COURIER, "Курьер выехал к получателю"),
        DELIVERED(StaffRole.COURIER, "Курьер подтвердил вручение посылки");

        private final StaffRole role;
        private final String label;

        Action(StaffRole role, String label) {
            this.role = role;
            this.label = label;
        }
    }
}
