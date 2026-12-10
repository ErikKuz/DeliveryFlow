package com.deliveryflow.delivery.security;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import com.deliveryflow.delivery.Hub.HubRepository;
import com.deliveryflow.delivery.dbForEnter.StaffAccountEntity;
import com.deliveryflow.delivery.dbForEnter.StaffAccountRepository;
import com.deliveryflow.delivery.dbForEnter.StaffRole;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration
public class FirstAdminConfig {
    @Bean
    @ConditionalOnProperty(name = "app.bootstrap-admin.enabled", havingValue = "true")
    CommandLineRunner createFirstAdmin(StaffAccountRepository accounts, HubRepository hubs,
            PasswordEncoder encoder, TransactionTemplate transaction,
            @Value("${app.bootstrap-admin.login}") String login,
            @Value("${app.bootstrap-admin.password}") String password,
            @Value("${app.bootstrap-admin.hub-id}") UUID hubId) {
        return args -> transaction.executeWithoutResult(status -> {
            if (accounts.count() != 0) throw new IllegalStateException("Первый администратор создаётся только при пустой таблице сотрудников");
            if (!login.matches("^[a-z][a-z0-9._-]{3,29}$") || password.isBlank()
                    || password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
                throw new IllegalStateException("Некорректный логин или пароль первого администратора");
            }
            if (!hubs.existsById(hubId)) throw new IllegalStateException("Хаб первого администратора не найден");
            accounts.save(StaffAccountEntity.builder().login(login).passwordHash(encoder.encode(password))
                .assignedRole(StaffRole.ADMIN).assignedHubId(hubId).active(true).build());
        });
    }
}
