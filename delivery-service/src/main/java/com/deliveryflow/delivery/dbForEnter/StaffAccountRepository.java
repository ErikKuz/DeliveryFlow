package com.deliveryflow.delivery.dbForEnter;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;


public interface StaffAccountRepository extends JpaRepository<StaffAccountEntity, UUID> {
    Optional<StaffAccountEntity> findByLogin(String login);


}
