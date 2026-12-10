package com.deliveryflow.delivery.dbForEnter;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

import com.deliveryflow.delivery.Hub.CountryCodeType;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record StaffApplicationRequest(
    @NotBlank @Pattern(regexp = "^[a-z][a-z0-9._-]{3,29}$") String login,
    @NotBlank @Size(min = 12, max = 72) String password,
    @NotBlank String passwordConfirmation,
    @NotBlank @Size(max = 150) String fullname,
    @NotBlank @Pattern(regexp = "^\\+?[0-9]{7,15}$") @Size(max = 16) String phone,
    @NotBlank @Email @Size(max = 254) String email,
    @NotNull CountryCodeType residencecountrycode,
    @NotBlank @Size(max = 120) String residenceCity,
    @NotBlank @Size(max = 160) String residenceStreet,
    @NotBlank @Size(max = 30) String residenceBuilding,
    @Size(max = 30) String residenceApartment,
    @NotBlank @Pattern(regexp = "^[0-9]{4}$") String passportSeries,
    @NotBlank @Pattern(regexp = "^[0-9]{6}$") String passportNumber,
    @NotBlank @Size(max = 250) String passportIssuedBy,
    @NotNull @PastOrPresent LocalDate passportIssuedOn,
    @NotNull LocalDate birdhDate,
    @NotNull Boolean nocriminal,
    @NotNull StaffRole role,
    @NotNull UUID prefferredhubid,
    Boolean driverlisence,
    @NotNull Boolean higherEducation,
    @NotNull UUID employmentconditionsId
) {
    @JsonIgnore
    @AssertTrue(message = "Пароли должны совпадать")
    public boolean isPasswordConfirmed() {
        return password != null && Objects.equals(password, passwordConfirmation);
    }

    @JsonIgnore
    @AssertTrue(message = "Пароль не должен превышать 72 байта в UTF-8")
    public boolean isPasswordLengthValid() {
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    @JsonIgnore
    @AssertTrue(message = "Кандидату должно быть не менее 18 лет")
    public boolean isAdult() {
        return birdhDate == null || !birdhDate.isAfter(LocalDate.now().minusYears(18));
    }

    @JsonIgnore
    @AssertTrue(message = "Для водителя необходимо указать наличие прав")
    public boolean isDriverLicenseSpecified() {
        return role != StaffRole.DRIVER || driverlisence != null;
    }
}
