package com.deliveryflow.delivery.Hub;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;

@Getter
@Entity
@Table(name="hubs")
public class HubEntity {
    @Id
    @GeneratedValue(strategy=GenerationType.UUID)
    private UUID id;

    @Column(nullable=false,length=120)
    private String name;

    @Column(nullable=false,length=16)
    @Enumerated(EnumType.STRING)
    private HubType type;

    @Column(name="country_code",nullable=false,length=2)
    @Enumerated(EnumType.STRING)
    private CountryCodeType countrycode;

    @Column(nullable=false,length=120)
    @Enumerated(EnumType.STRING)
    private CityCode city;

    @Column(nullable=false,length=160)
    private String street;

    @Column (nullable=false,length=30)
    private String building;

    @Column(nullable=true,length=30)
    private String apartment;
}
