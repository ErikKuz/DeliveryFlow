package com.deliveryflow.delivery.dbForEnter;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.deliveryflow.delivery.Hub.CountryCodeType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.validation.constraints.Email;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Table(name="staff_applications")
public class StaffApplicationsEntity{

    @Id
    @GeneratedValue(strategy=GenerationType.UUID)
    private UUID id;

    @Column (length=30,unique=true,nullable=false)
    private String login;

    @Column(name="password_hash",length=255,nullable=false)
    private String passwordhash;

    @Column(name="full_name",length=150,nullable=false)
    private String fullname;

    @Column(length=16,nullable=false)
    private String phone;

    @Email
    @Column(length=254,nullable=false)
    private String email;

    @Column(name="residence_country_code",length=2,nullable=false)
    @Enumerated(EnumType.STRING)
    private CountryCodeType residencecountrycode;

    @Column(name="residence_city",length=120,nullable=false)
    private String residenceCity;

    @Column(name="residence_street",length=160,nullable=false)
    private String residenceStreet;

    @Column(name="residence_building",length=30,nullable=false)
    private String residenceBuilding;

    @Column(name="residence_apartment",length=30)
    private String residenceApartment;

    @Column(name="passport_series",length=4,nullable=false)
    private String passportSeries;

    @Column(name="passport_number",length=6,nullable=false)
    private String passportNumber;

    @Column(name="passport_issued_by",length=250,nullable=false)
    private String passportIssuedBy;

    @Column(name="passport_issued_on",nullable=false)
    private LocalDate passportIssuedOn;

    @Column(name="birth_date",nullable=false)
    private LocalDate birdhDate;

    @Column(name="has_no_criminal_record_certificate",nullable=false)
    private boolean nocriminal;

    @Enumerated(EnumType.STRING)
    @Column(name="requested_role",length=16,nullable=false)
    private StaffRole role;

    @Column(name="preferred_hub_id",nullable=false)
    private UUID prefferredhubid;



    @Column(name="has_driver_license")
    private Boolean driverlisence;

    @Column(name="has_higher_education",nullable=false)
    private Boolean higherEducation;

    @Column(name="employmentconditions_id",nullable=false)
    private UUID employmentconditionsId;

    @Enumerated(EnumType.STRING)
    @Builder.Default
    @Column(nullable=false)
    private StatusApprove status=StatusApprove.PENDING_REVIEW;


    @Column(name="submitted_at")
    private Timestamp submittedAt;

    @PrePersist
    public void beforeSave() {
        if (submittedAt == null) {
            submittedAt = Timestamp.from(Instant.now());
        }
    }

    @Column(name="decided_at")
    private Timestamp decidedAt;

    @Column(name="decided_by")
    private UUID decidedBy;

    @Version
    @Column
    private Long version;





}
