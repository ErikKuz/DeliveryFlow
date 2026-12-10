package com.deliveryflow.delivery.Administrator;

import static org.junit.jupiter.api.Assertions.*;
import java.lang.reflect.Proxy;
import java.time.LocalTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import com.deliveryflow.delivery.Exception.NotFoundStaffApplicationException;
import com.deliveryflow.delivery.dbForEnter.*;

class AdminServiceTest {
    @Test
    void returnsPendingApplicationWithChosenConditionsAndNoPasswords() {
        UUID id = UUID.randomUUID(), conditionId = UUID.randomUUID();
        var application = StaffApplicationsEntity.builder().id(id).login("test.user").fullname("Тестовый кандидат")
            .passwordhash("secret-hash").employmentconditionsId(conditionId).status(StatusApprove.PENDING_REVIEW).build();
        StaffApplicationsRepository applications = proxy(StaffApplicationsRepository.class, (method, args) ->
            method.equals("findById") ? Optional.of(application) : null);
        var condition = new StaffApplicationDetails.EmploymentCondition(conditionId, 60000, "2/2", LocalTime.of(8, 0), LocalTime.of(20, 0), "ON_SITE");
        JdbcTemplate jdbc = new JdbcTemplate() {
            @Override @SuppressWarnings("unchecked")
            public <T> T queryForObject(String sql, RowMapper<T> mapper, Object... args) {
                assertEquals(conditionId, args[0]);
                return (T) condition;
            }
        };
        AdminService service = new AdminService(applications, jdbc,
            proxy(NotificationOutboxRepository.class, (m, a) -> null),
            proxy(RejectedLoginsRepository.class, (m, a) -> null),
            proxy(StaffAccountRepository.class, (m, a) -> null));
        var result = service.showInfoAboutCandidate(id);
        assertEquals(id, result.applicationId());
        assertEquals(condition, result.acceptedConditions());
        for (var field : StaffApplicationDetails.class.getRecordComponents())
            assertFalse(field.getName().toLowerCase().contains("password"));
        application.setStatus(StatusApprove.APPROVED);
        assertThrows(NotFoundStaffApplicationException.class, () -> service.showInfoAboutCandidate(id));
    }

    private interface Call { Object apply(String name, Object[] args); }
    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, Call call) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
            (p, method, args) -> call.apply(method.getName(), args));
    }
}
