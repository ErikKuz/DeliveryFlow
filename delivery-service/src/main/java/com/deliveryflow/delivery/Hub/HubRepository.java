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

    @Query(value = """
        SELECT * FROM hubs h
        WHERE h.country_code = :countryCode
          AND replace(lower(btrim(h.city)), 'ё', 'е') =
              replace(lower(btrim(:city)), 'ё', 'е')
        """, nativeQuery = true)
    Optional<HubEntity> findByServedCity(
        @Param("countryCode") CountryCodeType countryCode,
        @Param("city") CityCode city
    );
}
