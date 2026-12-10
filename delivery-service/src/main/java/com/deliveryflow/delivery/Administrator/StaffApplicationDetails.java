package com.deliveryflow.delivery.Administrator;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;
import com.deliveryflow.delivery.Hub.CountryCodeType;
import com.deliveryflow.delivery.dbForEnter.StaffRole;
import com.deliveryflow.delivery.dbForEnter.StatusApprove;

public record StaffApplicationDetails(
    UUID applicationId, StatusApprove status, String fullName, String login, String phone, String email,
    CountryCodeType countryCode, String city, String street, String building, String apartment,
    String passportSeries, String passportNumber, String passportIssuedBy, LocalDate passportIssuedOn,
    LocalDate birthDate, boolean noCriminalRecordCertificate, StaffRole requestedRole, UUID preferredHubId,
    Boolean hasDriverLicense, Boolean hasHigherEducation, Timestamp submittedAt, EmploymentCondition acceptedConditions
) {
    public record EmploymentCondition(UUID id, long salary, String schedule, LocalTime startsAt, LocalTime endsAt, String workMode) {}
}
