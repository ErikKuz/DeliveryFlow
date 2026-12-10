package com.deliveryflow.delivery.deliveries;

import com.deliveryflow.delivery.Hub.CityCode;
import com.deliveryflow.delivery.Hub.CountryCodeType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;


public record Address(
    @NotNull CountryCodeType countryCode,
    @NotNull CityCode city,
    @NotBlank @Size(max = 160) String street,
    @NotBlank @Size(max = 30) String building,
    @Size(max = 30) String apartment){}
