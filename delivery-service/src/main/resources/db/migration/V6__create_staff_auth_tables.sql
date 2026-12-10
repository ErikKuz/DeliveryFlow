-- One PostgreSQL database is shared by the modules of the current application.
-- Staff tables store hub UUIDs, while auth Java classes do not depend on HubEntity.

CREATE TABLE employment_conditions (
    id UUID PRIMARY KEY,
    role VARCHAR(16) NOT NULL CHECK (role IN ('OPERATOR', 'COURIER', 'DRIVER', 'ADMIN')),
    hub_id UUID NOT NULL REFERENCES hubs (id),
    monthly_salary_rub BIGINT NOT NULL CHECK (monthly_salary_rub >= 0),
    schedule_pattern VARCHAR(20) NOT NULL,
    workday_starts_at TIME NOT NULL,
    workday_ends_at TIME NOT NULL,
    work_mode VARCHAR(10) NOT NULL CHECK (work_mode IN ('ON_SITE', 'REMOTE', 'HYBRID')),
    conditions_version INTEGER NOT NULL CHECK (conditions_version > 0),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_employment_conditions_work_mode
        CHECK (role = 'ADMIN' OR work_mode = 'ON_SITE'),
    CONSTRAINT chk_employment_conditions_workday
        CHECK (workday_starts_at <> workday_ends_at)
);

CREATE INDEX idx_employment_conditions_offer
    ON employment_conditions (role, hub_id, conditions_version, active);

CREATE TABLE staff_applications (
    id UUID PRIMARY KEY,
    login VARCHAR(30) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(150) NOT NULL,
    phone VARCHAR(16) NOT NULL,
    email VARCHAR(254) NOT NULL,
    residence_country_code VARCHAR(2) NOT NULL,
    residence_city VARCHAR(120) NOT NULL,
    residence_street VARCHAR(160) NOT NULL,
    residence_building VARCHAR(30) NOT NULL,
    residence_apartment VARCHAR(30),
    passport_series VARCHAR(4) NOT NULL CHECK (passport_series ~ '^[0-9]{4}$'),
    passport_number VARCHAR(6) NOT NULL CHECK (passport_number ~ '^[0-9]{6}$'),
    passport_issued_by VARCHAR(250) NOT NULL,
    passport_issued_on DATE NOT NULL,
    birth_date DATE NOT NULL,
    has_no_criminal_record_certificate BOOLEAN NOT NULL,
    requested_role VARCHAR(16) NOT NULL
        CHECK (requested_role IN ('OPERATOR', 'COURIER', 'DRIVER', 'ADMIN')),
    preferred_hub_id UUID NOT NULL REFERENCES hubs (id),
    has_driver_license BOOLEAN,
    has_higher_education BOOLEAN NOT NULL,
    condition_id UUID NOT NULL REFERENCES employment_conditions (id),
    conditions_version INTEGER NOT NULL CHECK (conditions_version > 0),
    snapshot_salary_rub BIGINT NOT NULL CHECK (snapshot_salary_rub >= 0),
    snapshot_schedule_pattern VARCHAR(20) NOT NULL,
    snapshot_workday_starts_at TIME NOT NULL,
    snapshot_workday_ends_at TIME NOT NULL,
    snapshot_work_mode VARCHAR(10) NOT NULL
        CHECK (snapshot_work_mode IN ('ON_SITE', 'REMOTE', 'HYBRID')),
    conditions_accepted_at TIMESTAMPTZ NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING_REVIEW'
        CHECK (status IN ('PENDING_REVIEW', 'APPROVED')),
    submitted_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    decided_at TIMESTAMPTZ,
    decided_by UUID,
    version BIGINT NOT NULL DEFAULT 0 CHECK (version >= 0),
    CONSTRAINT chk_staff_applications_login
        CHECK (login ~ '^[a-z][a-z0-9._-]{3,29}$'),
    CONSTRAINT chk_staff_applications_driver_license
        CHECK (requested_role <> 'DRIVER' OR has_driver_license IS NOT NULL),
    CONSTRAINT chk_staff_applications_approval
        CHECK (status <> 'APPROVED' OR decided_at IS NOT NULL)
);

CREATE INDEX idx_staff_applications_pending
    ON staff_applications (submitted_at, id) WHERE status = 'PENDING_REVIEW';

CREATE TABLE staff_accounts (
    id UUID PRIMARY KEY,
    source_application_id UUID UNIQUE REFERENCES staff_applications (id),
    login VARCHAR(30) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(150) NOT NULL,
    phone VARCHAR(16) NOT NULL,
    email VARCHAR(254) NOT NULL,
    residence_country_code VARCHAR(2) NOT NULL,
    residence_city VARCHAR(120) NOT NULL,
    residence_street VARCHAR(160) NOT NULL,
    residence_building VARCHAR(30) NOT NULL,
    residence_apartment VARCHAR(30),
    passport_series VARCHAR(4) NOT NULL CHECK (passport_series ~ '^[0-9]{4}$'),
    passport_number VARCHAR(6) NOT NULL CHECK (passport_number ~ '^[0-9]{6}$'),
    passport_issued_by VARCHAR(250) NOT NULL,
    passport_issued_on DATE NOT NULL,
    birth_date DATE NOT NULL,
    has_no_criminal_record_certificate BOOLEAN NOT NULL,
    requested_role VARCHAR(16) NOT NULL
        CHECK (requested_role IN ('OPERATOR', 'COURIER', 'DRIVER', 'ADMIN')),
    preferred_hub_id UUID NOT NULL REFERENCES hubs (id),
    has_driver_license BOOLEAN,
    has_higher_education BOOLEAN NOT NULL,
    condition_id UUID NOT NULL REFERENCES employment_conditions (id),
    conditions_version INTEGER NOT NULL CHECK (conditions_version > 0),
    snapshot_salary_rub BIGINT NOT NULL CHECK (snapshot_salary_rub >= 0),
    snapshot_schedule_pattern VARCHAR(20) NOT NULL,
    snapshot_workday_starts_at TIME NOT NULL,
    snapshot_workday_ends_at TIME NOT NULL,
    snapshot_work_mode VARCHAR(10) NOT NULL
        CHECK (snapshot_work_mode IN ('ON_SITE', 'REMOTE', 'HYBRID')),
    conditions_accepted_at TIMESTAMPTZ NOT NULL,
    assigned_role VARCHAR(16) NOT NULL
        CHECK (assigned_role IN ('OPERATOR', 'COURIER', 'DRIVER', 'ADMIN')),
    assigned_hub_id UUID NOT NULL REFERENCES hubs (id),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    approved_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_staff_accounts_login
        CHECK (login ~ '^[a-z][a-z0-9._-]{3,29}$'),
    CONSTRAINT chk_staff_accounts_driver_license
        CHECK (requested_role <> 'DRIVER' OR has_driver_license IS NOT NULL)
);

-- Only rejected login names are kept after an application is deleted.
CREATE TABLE rejected_logins (
    login VARCHAR(30) PRIMARY KEY,
    CONSTRAINT chk_rejected_logins_login
        CHECK (login ~ '^[a-z][a-z0-9._-]{3,29}$')
);

-- A new application cannot reserve an accepted or rejected login. The advisory
-- lock serializes simultaneous submissions of the same normalized login.
CREATE FUNCTION check_new_staff_application_login() RETURNS trigger AS $$
BEGIN
    PERFORM pg_advisory_xact_lock(hashtextextended(NEW.login, 0));

    IF EXISTS (SELECT 1 FROM staff_accounts WHERE login = NEW.login)
       OR EXISTS (SELECT 1 FROM rejected_logins WHERE login = NEW.login) THEN
        RAISE EXCEPTION 'Staff login already used: %', NEW.login
            USING ERRCODE = '23505', CONSTRAINT = 'uq_staff_login_across_tables';
    END IF;

    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_check_new_staff_application_login
    BEFORE INSERT ON staff_applications
    FOR EACH ROW EXECUTE FUNCTION check_new_staff_application_login();

-- Approval may copy the login from its own APPROVED application, but may not
-- create an account for another application or a rejected login.
CREATE FUNCTION check_new_staff_account_login() RETURNS trigger AS $$
BEGIN
    PERFORM pg_advisory_xact_lock(hashtextextended(NEW.login, 0));

    IF EXISTS (SELECT 1 FROM rejected_logins WHERE login = NEW.login)
       OR EXISTS (
           SELECT 1 FROM staff_applications
           WHERE login = NEW.login AND id IS DISTINCT FROM NEW.source_application_id
       ) THEN
        RAISE EXCEPTION 'Staff login already used: %', NEW.login
            USING ERRCODE = '23505', CONSTRAINT = 'uq_staff_login_across_tables';
    END IF;

    IF NEW.source_application_id IS NOT NULL
       AND NOT EXISTS (
           SELECT 1 FROM staff_applications
           WHERE id = NEW.source_application_id
             AND login = NEW.login
             AND status = 'APPROVED'
       ) THEN
        RAISE EXCEPTION 'Account source application is not approved for login: %', NEW.login
            USING ERRCODE = '23514', CONSTRAINT = 'chk_staff_account_approved_source';
    END IF;

    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_check_new_staff_account_login
    BEFORE INSERT ON staff_accounts
    FOR EACH ROW EXECUTE FUNCTION check_new_staff_account_login();

CREATE FUNCTION check_new_rejected_login() RETURNS trigger AS $$
BEGIN
    PERFORM pg_advisory_xact_lock(hashtextextended(NEW.login, 0));

    IF EXISTS (SELECT 1 FROM staff_accounts WHERE login = NEW.login) THEN
        RAISE EXCEPTION 'Staff login already used: %', NEW.login
            USING ERRCODE = '23505', CONSTRAINT = 'uq_staff_login_across_tables';
    END IF;

    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_check_new_rejected_login
    BEFORE INSERT ON rejected_logins
    FOR EACH ROW EXECUTE FUNCTION check_new_rejected_login();

-- No foreign key to staff_applications: the application is deleted on rejection.
CREATE TABLE notification_outbox (
    id UUID PRIMARY KEY,
    application_id UUID NOT NULL,
    recipient_email VARCHAR(254) NOT NULL,
    message_type VARCHAR(16) NOT NULL CHECK (message_type IN ('APPROVED', 'REJECTED')),
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'SENT', 'FAILED')),
    attempt_count INTEGER NOT NULL DEFAULT 0 CHECK (attempt_count >= 0),
    last_error VARCHAR(1000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sent_at TIMESTAMPTZ
);

CREATE INDEX idx_notification_outbox_pending
    ON notification_outbox (created_at, id) WHERE status IN ('PENDING', 'FAILED');
