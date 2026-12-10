package com.deliveryflow.delivery.Administrator;

import java.sql.Timestamp;
import java.util.UUID;
import com.deliveryflow.delivery.dbForEnter.StaffRole;

public record StaffApplicationSummary(UUID applicationId, String fullName, String login,
                                      StaffRole requestedRole, UUID preferredHubId, Timestamp submittedAt) {}
