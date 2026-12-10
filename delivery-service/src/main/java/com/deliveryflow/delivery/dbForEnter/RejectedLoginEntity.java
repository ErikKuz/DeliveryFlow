package com.deliveryflow.delivery.dbForEnter;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "rejected_logins")

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RejectedLoginEntity {

    // Логин одновременно является и данными, и первичным ключом.
    // Два одинаковых логина таблица хранить не сможет.
    @Id
    @Column(name = "login", length = 30, nullable = false)
    private String login;
}
