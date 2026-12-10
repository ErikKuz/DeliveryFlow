package com.deliveryflow.delivery.dbForEnter;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/staff")
public class StaffRegistrationController {
    private final StaffApplicationService service;
    private final StaffApplicationsRepository applications;
    private final StaffAccountRepository accounts;
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final String dummyHash;

    public StaffRegistrationController(StaffApplicationService service, StaffApplicationsRepository applications,
            StaffAccountRepository accounts, JdbcTemplate jdbc, PasswordEncoder passwordEncoder) {
        this.service = service; this.applications = applications; this.accounts = accounts;
        this.jdbc = jdbc; this.passwordEncoder = passwordEncoder;
        this.dummyHash = passwordEncoder.encode("temporary-dummy-password");
    }

    public record Offer(UUID id, long salary, String schedule, LocalTime startsAt, LocalTime endsAt, String workMode) {}
    public record RegistrationRequest(@NotNull @Valid StaffApplicationRequest application,
                                      @AssertTrue boolean acceptedConditions) {}
    public record RegistrationResponse(UUID applicationId, String status) {}
    public record StatusRequest(@NotBlank @Size(max = 30) String login, @NotBlank @Size(max = 72) String password) {}
    public record StatusResponse(String status) {}

    @GetMapping("/employment-conditions")
    public List<Offer> conditions(@RequestParam StaffRole role, @RequestParam UUID hubId) {
        return jdbc.query("SELECT id, monthly_salary_rub, workwithgraphics, workday_starts_at, workday_ends_at, work_mode "
            + "FROM employment_conditions c WHERE role = ? AND hub_id = ? AND active = true "
            + "AND conditions_version = (SELECT max(e.conditions_version) FROM employment_conditions e "
            + "WHERE e.role = c.role AND e.hub_id = c.hub_id AND e.active = true) ORDER BY workwithgraphics, workday_starts_at, id",
            (rs, row) -> new Offer(rs.getObject("id", UUID.class), rs.getLong("monthly_salary_rub"),
                rs.getString("workwithgraphics"), rs.getObject("workday_starts_at", LocalTime.class),
                rs.getObject("workday_ends_at", LocalTime.class), rs.getString("work_mode")), role.name(), hubId);
    }

    @PostMapping("/applications")
    public ResponseEntity<RegistrationResponse> register(@Valid @RequestBody RegistrationRequest request) {
        StaffApplicationsEntity application = service.save(request.application());
        return ResponseEntity.status(HttpStatus.CREATED).body(new RegistrationResponse(application.getId(), "PENDING_REVIEW"));
    }

    @PostMapping("/application-status")
    public ResponseEntity<StatusResponse> status(@Valid @RequestBody StatusRequest request) {
        if (request.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        var application = applications.findByLogin(request.login());
        var account = accounts.findByLogin(request.login());
        String hash = account.map(StaffAccountEntity::getPasswordHash)
            .orElseGet(() -> application.map(StaffApplicationsEntity::getPasswordhash).orElse(dummyHash));
        if (!passwordEncoder.matches(request.password(), hash) || (account.isEmpty() && application.isEmpty()))
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        if (account.isPresent()) return ResponseEntity.ok(new StatusResponse("APPROVED"));
        return ResponseEntity.ok(new StatusResponse(application.get().getStatus().name()));
    }
}
