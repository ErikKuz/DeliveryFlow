package com.deliveryflow.delivery.dbForEnter;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StaffApplicationsRepository extends JpaRepository<StaffApplicationsEntity, UUID> {

    public List<StaffApplicationsEntity> findAllByStatus(StatusApprove status);
    java.util.Optional<StaffApplicationsEntity> findByLogin(String login);
}
