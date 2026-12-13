package com.deliveryflow.delivery.Hub;

import java.util.UUID;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface HubRepository extends JpaRepository<HubEntity,UUID>{
    Optional<HubEntity> findByType(HubType type);

    @Query("select h from HubEntity h where h.countrycode = :countryCode and h.city = :city")
    Optional<HubEntity> findByServedCity(
        @Param("countryCode") CountryCodeType countryCode,
        @Param("city") CityCode city
    );
}
