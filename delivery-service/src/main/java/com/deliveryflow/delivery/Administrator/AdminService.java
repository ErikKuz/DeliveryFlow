package com.deliveryflow.delivery.Administrator;


import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.sql.Timestamp;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import java.time.LocalTime;

import com.deliveryflow.delivery.Exception.NotFoundStaffApplicationException;
import com.deliveryflow.delivery.dbForEnter.NotificationOutboxEntity;
import com.deliveryflow.delivery.dbForEnter.NotificationOutboxRepository;
import com.deliveryflow.delivery.dbForEnter.NotificationType;
import com.deliveryflow.delivery.dbForEnter.RejectedLoginEntity;
import com.deliveryflow.delivery.dbForEnter.RejectedLoginsRepository;
import com.deliveryflow.delivery.dbForEnter.StaffAccountEntity;
import com.deliveryflow.delivery.dbForEnter.StaffAccountRepository;
import com.deliveryflow.delivery.dbForEnter.StaffApplicationsEntity;
import com.deliveryflow.delivery.dbForEnter.StaffApplicationsRepository;
import com.deliveryflow.delivery.dbForEnter.StatusApprove;

@Service
public class AdminService{
    private final StaffApplicationsRepository SAR;
    private final JdbcTemplate jdbc;
    private final NotificationOutboxRepository NOR;
    private final RejectedLoginsRepository RLR;
    private final StaffAccountRepository accounts;

    public AdminService(
            StaffApplicationsRepository SAR,
            JdbcTemplate jdbc,
            NotificationOutboxRepository NOR,
            RejectedLoginsRepository RLR,
            StaffAccountRepository accounts
    ) {
        this.SAR = SAR;
        this.jdbc = jdbc;
        this.NOR = NOR;
        this.RLR = RLR;
        this.accounts = accounts;

    }

    public List<StaffApplicationSummary> showAllWaitApplication(){
        return SAR.findAllByStatus(StatusApprove.PENDING_REVIEW).stream()
            .map(a -> new StaffApplicationSummary(a.getId(), a.getFullname(), a.getLogin(),
                a.getRole(), a.getPrefferredhubid(), a.getSubmittedAt())).toList();
    }

    public StaffApplicationDetails showInfoAboutCandidate(UUID id) {
        StaffApplicationsEntity a = SAR.findById(id)
            .filter(application -> application.getStatus() == StatusApprove.PENDING_REVIEW)
            .orElseThrow(() -> new NotFoundStaffApplicationException("Заявка с таким ID не найдена: " + id));
        StaffApplicationDetails.EmploymentCondition condition = jdbc.queryForObject(
            "SELECT id, monthly_salary_rub, workwithgraphics, workday_starts_at, workday_ends_at, work_mode FROM employment_conditions WHERE id = ?",
            (rs, row) -> new StaffApplicationDetails.EmploymentCondition(rs.getObject("id", UUID.class),
                rs.getLong("monthly_salary_rub"), rs.getString("workwithgraphics"),
                rs.getObject("workday_starts_at", LocalTime.class), rs.getObject("workday_ends_at", LocalTime.class),
                rs.getString("work_mode")), a.getEmploymentconditionsId());
        return new StaffApplicationDetails(a.getId(), a.getStatus(), a.getFullname(), a.getLogin(), a.getPhone(), a.getEmail(),
            a.getResidencecountrycode(), a.getResidenceCity(), a.getResidenceStreet(), a.getResidenceBuilding(), a.getResidenceApartment(),
            a.getPassportSeries(), a.getPassportNumber(), a.getPassportIssuedBy(), a.getPassportIssuedOn(), a.getBirdhDate(),
            a.isNocriminal(), a.getRole(), a.getPrefferredhubid(), a.getDriverlisence(), a.getHigherEducation(), a.getSubmittedAt(), condition);
    }

    @Transactional
    public void ApproveApplication(UUID id,UUID adminId){
        StaffApplicationsEntity application = SAR.findById(id)
                .orElseThrow(() ->
                    new NotFoundStaffApplicationException(
                        "Заявка с таким ID не найдена: " + id
                    )
                );

            // 2. Проверяем, что заявка ещё ожидает решения.
            if (application.getStatus() != StatusApprove.PENDING_REVIEW) {
                throw new IllegalStateException(
                    "Решение по этой заявке уже принято"
                );
            }

            // 3. Меняем статус и записываем время решения.
            application.setStatus(StatusApprove.APPROVED);
            application.setDecidedAt(Timestamp.from(Instant.now()));
            application.setDecidedBy(adminId);
        // Триггер БД проверяет, что заявка уже имеет статус APPROVED.

        SAR.saveAndFlush(application);
        accounts.save(StaffAccountEntity.builder()
            .staffapplicationsId(application.getId())
            .login(application.getLogin())
            .passwordHash(application.getPasswordhash())
            .assignedRole(application.getRole())
            .assignedHubId(application.getPrefferredhubid())
            .active(true)
            .build());
        ThrowAcceptLetter(id);
    }

    @Transactional
    public void RejectedApplication(UUID id,UUID adminId) {

        // 1. Находим заявку.
        StaffApplicationsEntity application = SAR.findById(id)
            .orElseThrow(() ->
                new NotFoundStaffApplicationException(
                    "Заявка с таким ID не найдена: " + id
                )
            );

        // 2. Проверяем, что решение ещё не принято.
        if (application.getStatus() != StatusApprove.PENDING_REVIEW) {
            throw new IllegalStateException(
                "Решение по этой заявке уже принято"
            );
        }

        // 3. Создаём запись с логином для таблицы отказов.
        RejectedLoginEntity rejectedLogin = RejectedLoginEntity.builder()
            .login(application.getLogin())
            .build();

        RLR.save(rejectedLogin);

        // 4. Создаём запись о письме, пока заявка ещё существует.
        ThrowRejectedLetter(id);
        application.setDecidedBy(adminId);
        // 5. Удаляем заявку.
        SAR.delete(application);
    }

    @Transactional
    public void ThrowAcceptLetter(UUID id){
        StaffApplicationsEntity application = SAR.findById(id)
            .orElseThrow(() -> new NotFoundStaffApplicationException(
                "Заявка с таким ID не найдена: " + id
            ));

        NotificationOutboxEntity notification = NotificationOutboxEntity.builder()
            .staffapplicationsId(application.getId())
            .email(application.getEmail())
            .messageType(NotificationType.APPROVED)
            .build();
        NOR.save(notification);
    }

    @Transactional
    public void ThrowRejectedLetter(UUID id){
        StaffApplicationsEntity application = SAR.findById(id)
            .orElseThrow(() -> new NotFoundStaffApplicationException(
                "Заявка с таким ID не найдена: " + id
            ));

        NotificationOutboxEntity notification = NotificationOutboxEntity.builder()
            .staffapplicationsId(application.getId())
            .email(application.getEmail())
            .messageType(NotificationType.REJECTED)
            .build();
        NOR.save(notification);
    }
}
