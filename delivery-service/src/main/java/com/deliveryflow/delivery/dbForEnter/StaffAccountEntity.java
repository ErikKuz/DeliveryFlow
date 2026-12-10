package com.deliveryflow.delivery.dbForEnter;

import java.util.UUID;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "staff_accounts")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StaffAccountEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "staffapplications_id", unique = true)
    private UUID staffapplicationsId;

    @Column(nullable = false, unique = true, length = 30)
    private String login;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "assigned_role", nullable = false, length = 16)
    private StaffRole assignedRole;

    @Column(name = "assigned_hub_id", nullable = false)
    private UUID assignedHubId;

    @Column(nullable = false)
    private boolean active;
}
