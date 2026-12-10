package com.deliveryflow.delivery.dbForEnter;

import java.util.Objects;
import java.util.Set;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StaffApplicationService {
    private final StaffApplicationsRepository repository;
    private final JdbcTemplate jdbcTemplate;
    private final Validator validator;
    private final StaffApplicationMapper mapper;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public StaffApplicationService(StaffApplicationsRepository repository, JdbcTemplate jdbcTemplate, Validator validator, StaffApplicationMapper mapper) {
        this.repository = repository;
        this.jdbcTemplate = jdbcTemplate;
        this.validator = validator;
        this.mapper = mapper;
    }

    @Transactional
    public StaffApplicationsEntity save(StaffApplicationRequest request) {
        Objects.requireNonNull(request, "request");
        Set<ConstraintViolation<StaffApplicationRequest>> errors = validator.validate(request);
        if (!errors.isEmpty()) {
            throw new ConstraintViolationException(errors);
        }

        Boolean validCondition = jdbcTemplate.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM employment_conditions c WHERE c.id = ? AND c.role = ? AND c.hub_id = ? AND c.active = true AND c.conditions_version = (SELECT max(e.conditions_version) FROM employment_conditions e WHERE e.role = c.role AND e.hub_id = c.hub_id AND e.active = true))",
            Boolean.class, request.employmentconditionsId(), request.role().name(), request.prefferredhubid()
        );
        if (!Boolean.TRUE.equals(validCondition)) {
            throw new IllegalArgumentException("Условия работы не найдены или не соответствуют должности и хабу");
        }

        String passwordHash = passwordEncoder.encode(request.password());
        StaffApplicationsEntity application = mapper.toEntity(request, passwordHash);
        return repository.save(application);
    }
}
