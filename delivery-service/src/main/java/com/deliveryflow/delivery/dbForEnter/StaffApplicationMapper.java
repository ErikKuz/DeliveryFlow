package com.deliveryflow.delivery.dbForEnter;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface StaffApplicationMapper {

    @Mapping(target = "passwordhash", source = "passwordHash")
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "submittedAt", ignore = true)
    @Mapping(target = "decidedAt", ignore = true)
    @Mapping(target = "decidedBy", ignore = true)
    @Mapping(target = "version", ignore = true)
    StaffApplicationsEntity toEntity(StaffApplicationRequest request, String passwordHash);

    @Mapping(target = "password", ignore = true)
    @Mapping(target = "passwordConfirmation", ignore = true)
    StaffApplicationRequest toRequest(StaffApplicationsEntity application);
}
